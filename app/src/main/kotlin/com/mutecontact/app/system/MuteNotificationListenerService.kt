package com.mutecontact.app.system

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import androidx.core.content.getSystemService
import com.mutecontact.app.system.notification.NotificationSilencer
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Applies the "silence all notifications" switch (see [NotificationSilencer]) and tracks
 * call notifications from other apps, such as WhatsApp calls, so they can be silenced
 * too. Requires the user to grant Notification Listener access in system settings.
 *
 * Per-sender allow-list matching for messages (requirements §4.9, FR-34/FR-35) is
 * follow-up work.
 */
@AndroidEntryPoint
class MuteNotificationListenerService : NotificationListenerService() {

    @Inject
    lateinit var silencer: NotificationSilencer

    override fun onListenerConnected() {
        silencer.onListenerConnected(this)
        activeNotifications?.forEach(::onNotificationPosted)
    }

    override fun onListenerDisconnected() {
        silencer.onListenerDisconnected(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (isOtherAppCall(sbn)) silencer.onOtherAppCallPosted(sbn.key)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        silencer.onOtherAppCallRemoved(sbn.key)
    }

    /** A call notification from an app other than the phone app, e.g. a WhatsApp call. */
    private fun isOtherAppCall(sbn: StatusBarNotification): Boolean {
        if (sbn.notification?.category != Notification.CATEGORY_CALL) return false
        val pkg = sbn.packageName
        val dialer = getSystemService<TelecomManager>()?.defaultDialerPackage
        return pkg != packageName && pkg != dialer && pkg != TELECOM_PACKAGE
    }

    private companion object {
        const val TELECOM_PACKAGE = "com.android.server.telecom"
    }
}
