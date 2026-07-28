package com.mutecontact.app.system.audio

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.util.Log
import androidx.core.content.getSystemService
import com.mutecontact.app.domain.model.VolumeTier
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Forces an allowed call to actually be audible, even if the phone's ringer is
 * currently on vibrate/silent or Do Not Disturb is on. This is a deliberate
 * requirement of the app: a call from someone on the allow-list should override the
 * phone's own ringer configuration, not just "ring if the phone happens to allow it."
 *
 * Requires Notification Policy Access (granted via Settings, see
 * NotificationPolicyAccessState) - without it, Android blocks changes to ringer mode
 * and to stream volume while the ringer is muted by Zen mode, and this becomes a no-op.
 */
@Singleton
class RingerOverrideController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audioManager: AudioManager? = context.getSystemService()
    private val notificationManager: NotificationManager? = context.getSystemService()

    @Volatile private var savedRingerMode: Int? = null
    @Volatile private var savedRingVolume: Int? = null

    fun hasRequiredAccess(): Boolean = notificationManager?.isNotificationPolicyAccessGranted == true

    /** Applies the override for the given [volumeTier]. Safe to call multiple times in a
     *  row for the same call (e.g. re-screening) - only the first call's prior state is
     *  remembered, so [revertIfActive] restores what the user actually had before. */
    fun applyOverride(volumeTier: VolumeTier) {
        val am = audioManager ?: return
        if (!hasRequiredAccess()) {
            Log.w(TAG, "Cannot override ringer: Notification Policy Access not granted")
            return
        }
        try {
            if (savedRingerMode == null) {
                savedRingerMode = am.ringerMode
                savedRingVolume = am.getStreamVolume(AudioManager.STREAM_RING)
            }
            am.ringerMode = AudioManager.RINGER_MODE_NORMAL
            val maxVolume = am.getStreamMaxVolume(AudioManager.STREAM_RING)
            val target = volumeTier.toStreamVolume(maxVolume)
            am.setStreamVolume(AudioManager.STREAM_RING, target, 0)
        } catch (e: SecurityException) {
            Log.w(TAG, "Ringer override rejected by the system", e)
        }
    }

    /** Restores whatever ringer mode/volume was in effect before [applyOverride] was
     *  called. No-op if there's nothing to revert. */
    fun revertIfActive() {
        val am = audioManager ?: return
        val mode = savedRingerMode ?: return
        val volume = savedRingVolume
        try {
            if (volume != null) am.setStreamVolume(AudioManager.STREAM_RING, volume, 0)
            am.ringerMode = mode
        } catch (e: SecurityException) {
            Log.w(TAG, "Ringer revert rejected by the system", e)
        } finally {
            savedRingerMode = null
            savedRingVolume = null
        }
    }

    private fun VolumeTier.toStreamVolume(maxVolume: Int): Int = when (this) {
        VolumeTier.QUIET -> (maxVolume * 0.3f).roundToInt()
        VolumeTier.NORMAL -> (maxVolume * 0.65f).roundToInt()
        VolumeTier.LOUD -> maxVolume
    }.coerceIn(1, maxVolume)

    private companion object {
        const val TAG = "RingerOverride"
    }
}
