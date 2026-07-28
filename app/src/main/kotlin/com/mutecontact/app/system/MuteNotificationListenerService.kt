package com.mutecontact.app.system

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dagger.hilt.android.AndroidEntryPoint

/**
 * Suppresses SMS/RCS (and, best-effort, third-party messaging) notifications from
 * senders outside the allow-list (requirements §4.9, FR-34/FR-35). Requires the user
 * to grant Notification Listener access in system settings.
 *
 * Sender-matching and suppression logic is follow-up work; this is a scaffold stub.
 */
@AndroidEntryPoint
class MuteNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // TODO: resolve sbn's sender against the allow-list via ResolveCallDecisionUseCase's
        // sibling notification use case, and cancelNotification(sbn.key) when muted.
    }
}
