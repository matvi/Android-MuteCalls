package com.mutecontact.app.system.audio

import android.app.NotificationManager
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import androidx.core.content.getSystemService
import com.mutecontact.app.domain.model.VolumeTier
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Makes an allowed call audible even if the phone's ringer is on vibrate or silent, by
 * setting the ringer to normal and the ring volume to the call's volume tier, then
 * restoring both once the call ends.
 *
 * This deliberately never touches Do Not Disturb. On Android 15 and later, every DND
 * change an app makes turns on an app-owned "mode", and Telecom checks DND at the same
 * time as call screening, not after it, so a DND change made while screening can't let
 * a call through anyway. Keeping other apps' notifications quiet is the job of
 * [com.mutecontact.app.system.notification.NotificationSilencer], which doesn't depend
 * on this class reverting anything.
 *
 * The state saved before the override is persisted, so a revert still works if the
 * process is killed while the call rings.
 *
 * Requires Notification Policy Access (granted via Settings): without it, Android blocks
 * ringer mode changes while the ringer is silent.
 */
@Singleton
class RingerOverrideController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val audioManager: AudioManager? = context.getSystemService()
    private val notificationManager: NotificationManager? = context.getSystemService()
    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val lock = Any()

    fun hasRequiredAccess(): Boolean = notificationManager?.isNotificationPolicyAccessGranted == true

    /** Applies the override for the given [volumeTier]. Safe to call multiple times in a
     *  row for the same call (e.g. re-screening): only the first call's prior state is
     *  remembered, so [revertIfActive] restores what the user actually had before. */
    fun applyOverride(volumeTier: VolumeTier): Unit = synchronized(lock) {
        val am = audioManager ?: return@synchronized
        if (!hasRequiredAccess()) {
            Log.w(TAG, "Cannot override ringer: Notification Policy Access not granted")
            return@synchronized
        }
        try {
            if (!prefs.contains(KEY_APPLIED_AT)) {
                prefs.edit(commit = true) {
                    putLong(KEY_APPLIED_AT, SystemClock.elapsedRealtime())
                    putInt(KEY_RINGER_MODE, am.ringerMode)
                    putInt(KEY_RING_VOLUME, am.getStreamVolume(AudioManager.STREAM_RING))
                }
            }
            // Leaving silent mode also switches the user's Do Not Disturb off. If DND is on,
            // Telecom has already decided whether this call may ring, so leave it alone.
            val dndOn = notificationManager?.currentInterruptionFilter.let {
                it != null && it != NotificationManager.INTERRUPTION_FILTER_ALL
            }
            if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL &&
                !(dndOn && am.ringerMode == AudioManager.RINGER_MODE_SILENT)
            ) {
                am.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
            val maxVolume = am.getStreamMaxVolume(AudioManager.STREAM_RING)
            am.setStreamVolume(AudioManager.STREAM_RING, volumeTier.toStreamVolume(maxVolume), 0)
        } catch (e: SecurityException) {
            Log.w(TAG, "Ringer override rejected by the system", e)
        }
    }

    /** Restores the ringer mode and ring volume in effect before [applyOverride] was
     *  called. Does nothing if there's nothing to revert. */
    fun revertIfActive(): Unit = synchronized(lock) {
        if (!prefs.contains(KEY_APPLIED_AT)) return@synchronized
        val am = audioManager
        try {
            if (am != null) {
                am.setStreamVolume(AudioManager.STREAM_RING, prefs.getInt(KEY_RING_VOLUME, 0), 0)
                am.ringerMode = prefs.getInt(KEY_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Ringer revert rejected by the system", e)
        } finally {
            prefs.edit(commit = true) {
                remove(KEY_APPLIED_AT)
                remove(KEY_RINGER_MODE)
                remove(KEY_RING_VOLUME)
            }
        }
    }

    /** Reverts an override that has outlived any ringing call: for example the caller
     *  hung up before the phone rang, or the process died while it rang. */
    fun revertIfStale() {
        val appliedAt = prefs.getLong(KEY_APPLIED_AT, -1L)
        if (appliedAt < 0) return
        val age = SystemClock.elapsedRealtime() - appliedAt
        // A negative age means the phone rebooted since the override was applied.
        if (age < 0 || age > STALE_AFTER_MS) revertIfActive()
    }

    /** An earlier build switched on a "calls only" DND filter during allowed calls. On
     *  Android 15 and later that creates an app-owned mode that can stay on. Switch it
     *  off and remove it, once. Only this app's own mode is affected. */
    fun removeLegacyDndMode() {
        if (prefs.getBoolean(KEY_LEGACY_DND_CLEANED, false)) return
        val nm = notificationManager ?: return
        if (!hasRequiredAccess()) return
        try {
            // For apps targeting Android 15+, this only switches off the app's own mode.
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            nm.automaticZenRules.keys.forEach { nm.removeAutomaticZenRule(it) }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not remove the earlier DND mode", e)
        }
        prefs.edit {
            LEGACY_KEYS.forEach(::remove)
            putBoolean(KEY_LEGACY_DND_CLEANED, true)
        }
    }

    private fun VolumeTier.toStreamVolume(maxVolume: Int): Int = when (this) {
        VolumeTier.QUIET -> (maxVolume * 0.3f).roundToInt()
        VolumeTier.NORMAL -> (maxVolume * 0.65f).roundToInt()
        VolumeTier.LOUD -> maxVolume
    }.coerceIn(1, maxVolume)

    private companion object {
        const val TAG = "RingerOverride"
        const val PREFS_NAME = "ringer_override"
        const val STALE_AFTER_MS = 2 * 60 * 1000L
        const val KEY_APPLIED_AT = "applied_at"
        const val KEY_RINGER_MODE = "ringer_mode"
        const val KEY_RING_VOLUME = "ring_volume"
        const val KEY_LEGACY_DND_CLEANED = "legacy_dnd_cleaned"
        const val KEY_LEGACY_FILTER = "interruption_filter"
        val LEGACY_KEYS = listOf(
            KEY_LEGACY_FILTER,
            "policy_categories",
            "policy_call_senders",
            "policy_message_senders",
            "policy_visual_effects",
            "policy_conversation_senders",
        )
    }
}
