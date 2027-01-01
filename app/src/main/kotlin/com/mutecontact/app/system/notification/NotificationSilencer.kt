package com.mutecontact.app.system.notification

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.content.edit
import androidx.core.content.getSystemService
import com.mutecontact.app.system.MuteNotificationListenerService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The "silence all notifications" switch. While it is on, no app's notification makes a
 * sound or vibrates (WhatsApp messages, email, everything), but notifications still
 * appear in the shade. Calls from allowed contacts still ring.
 *
 * This works through [MuteNotificationListenerService]'s listener hints, not through Do
 * Not Disturb or the ringer:
 *  - HINT_HOST_DISABLE_NOTIFICATION_EFFECTS silences every notification except ones
 *    with ringtone audio. Phone calls ring through Telecom with ringtone audio, so
 *    allowed phone calls are untouched.
 *  - Calls from other apps (WhatsApp calls) also ring with ringtone audio. While such
 *    a call notification is showing, the hint is widened to HINT_HOST_DISABLE_EFFECTS,
 *    which silences those calls too. It is narrowed again while an allowed phone call
 *    rings, so that call is never muted by it.
 *
 * Android drops the hints if the listener disconnects, so they are applied again every
 * time the listener connects. Requires Notification Listener access.
 */
@Singleton
class NotificationSilencer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs by lazy { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    private val notificationManager: NotificationManager? = context.getSystemService()
    private val lock = Any()

    private val _isEnabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, DEFAULT_ENABLED))
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private var listener: NotificationListenerService? = null
    private val otherAppCallKeys = mutableSetOf<String>()
    /** When an allowed call started ringing, or -1. Expires by itself in case the end
     *  of the call is never reported. */
    private var allowedCallSince = -1L

    val listenerComponent: ComponentName
        get() = ComponentName(context, MuteNotificationListenerService::class.java)

    fun hasListenerAccess(): Boolean =
        notificationManager?.isNotificationListenerAccessGranted(listenerComponent) == true

    fun setEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_ENABLED, enabled) }
        _isEnabled.value = enabled
        if (enabled && listener == null && hasListenerAccess()) {
            // The system may have unbound the listener; ask for it back.
            NotificationListenerService.requestRebind(listenerComponent)
        }
        applyHints()
    }

    fun onListenerConnected(service: NotificationListenerService) {
        synchronized(lock) {
            listener = service
            otherAppCallKeys.clear()
        }
        applyHints()
    }

    fun onListenerDisconnected(service: NotificationListenerService) {
        synchronized(lock) {
            if (listener === service) listener = null
            otherAppCallKeys.clear()
        }
    }

    fun onOtherAppCallPosted(key: String) {
        val changed = synchronized(lock) { otherAppCallKeys.add(key) }
        if (changed) applyHints()
    }

    fun onOtherAppCallRemoved(key: String) {
        val changed = synchronized(lock) { otherAppCallKeys.remove(key) }
        if (changed) applyHints()
    }

    /** Called when an allowed phone call starts and stops ringing. */
    fun setAllowedCallRinging(ringing: Boolean) {
        synchronized(lock) {
            allowedCallSince = if (ringing) SystemClock.elapsedRealtime() else -1L
        }
        applyHints()
    }

    private fun applyHints() {
        val (service, hints) = synchronized(lock) {
            val allowedCallRinging = allowedCallSince >= 0 &&
                SystemClock.elapsedRealtime() - allowedCallSince < ALLOWED_CALL_MAX_MS
            val hints = when {
                !_isEnabled.value -> 0
                otherAppCallKeys.isNotEmpty() && !allowedCallRinging ->
                    NotificationListenerService.HINT_HOST_DISABLE_EFFECTS
                else -> NotificationListenerService.HINT_HOST_DISABLE_NOTIFICATION_EFFECTS
            }
            listener to hints
        }
        if (service == null) {
            if (_isEnabled.value) Log.w(TAG, "Listener not connected: notifications not silenced yet")
            return
        }
        try {
            service.requestListenerHints(hints)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not apply listener hints", e)
        }
    }

    private companion object {
        const val TAG = "NotificationSilencer"
        const val PREFS_NAME = "notification_silencer"
        const val KEY_ENABLED = "enabled"
        const val DEFAULT_ENABLED = true
        const val ALLOWED_CALL_MAX_MS = 2 * 60 * 1000L
    }
}
