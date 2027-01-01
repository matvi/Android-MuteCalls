package com.mutecontact.app.system.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.mutecontact.app.system.notification.NotificationSilencer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Watches call state so [RingerOverrideController] can revert the ringer once a
 * screened call ends (answered, rejected, or missed), instead of permanently leaving
 * the phone's ringer mode/volume changed.
 *
 * Requires READ_PHONE_STATE. If not granted, [startIfPermitted] is simply a no-op -
 * the override still applies to make calls audible, it just won't auto-revert, which
 * is surfaced to the user via the permission banner rather than failing silently.
 */
@Singleton
class CallStateMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ringerOverrideController: RingerOverrideController,
    private val notificationSilencer: NotificationSilencer,
) {
    private val telephonyManager: TelephonyManager? = context.getSystemService()

    @Volatile private var isRegistered = false
    @Volatile private var wasRinging = false

    private val callback by lazy {
        object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                when (state) {
                    TelephonyManager.CALL_STATE_RINGING -> wasRinging = true
                    else -> if (wasRinging) {
                        wasRinging = false
                        ringerOverrideController.revertIfActive()
                        notificationSilencer.setAllowedCallRinging(false)
                    } else {
                        // Also delivered once on registration. Clears an override left
                        // behind by a call that never rang or by a killed process.
                        ringerOverrideController.revertIfStale()
                    }
                }
            }
        }
    }

    fun startIfPermitted() {
        if (isRegistered) return
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return

        telephonyManager?.registerTelephonyCallback(context.mainExecutor, callback)
        isRegistered = true
    }
}
