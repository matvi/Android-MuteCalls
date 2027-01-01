package com.mutecontact.app.system

import android.telecom.Call
import android.telecom.CallScreeningService
import com.mutecontact.app.domain.model.ActivityLogEntry
import com.mutecontact.app.domain.model.CallDecision
import com.mutecontact.app.domain.repository.ActivityLogRepository
import com.mutecontact.app.domain.usecase.ResolveCallDecisionUseCase
import com.mutecontact.app.system.audio.RingerOverrideController
import com.mutecontact.app.system.notification.NotificationSilencer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

/**
 * Screens every incoming call against the allow-list (requirements §3.2). The app must
 * be set as the default call-screening app via RoleManager before this receives calls.
 *
 * For CallDecision.Ring, [ringerOverrideController] forces the ringer audible even if
 * the phone is currently on vibrate/silent/DND - allowed calls are meant to override
 * the phone's own ringer configuration, not just ring if the phone happens to allow it.
 * The override is reverted by CallStateMonitor once the call ends. Other apps'
 * notifications stay silent meanwhile through NotificationSilencer.
 */
@AndroidEntryPoint
class MuteCallScreeningService : CallScreeningService() {

    @Inject
    lateinit var resolveCallDecision: ResolveCallDecisionUseCase

    @Inject
    lateinit var activityLogRepository: ActivityLogRepository

    @Inject
    lateinit var ringerOverrideController: RingerOverrideController

    @Inject
    lateinit var notificationSilencer: NotificationSilencer

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val rawNumber = callDetails.handle?.schemeSpecificPart
        if (rawNumber == null) {
            respondToCall(callDetails, CallResponse.Builder().build())
            return
        }

        serviceScope.launch {
            when (val decision = resolveCallDecision(rawNumber)) {
                is CallDecision.Ring -> {
                    // Keep the "silence notifications" switch from muting this call.
                    notificationSilencer.setAllowedCallRinging(true)
                    ringerOverrideController.applyOverride(decision.volumeTier)
                    respondToCall(
                        callDetails,
                        CallResponse.Builder()
                            .setDisallowCall(false)
                            .setRejectCall(false)
                            .setSilenceCall(false)
                            .setSkipCallLog(false)
                            .setSkipNotification(false)
                            .build(),
                    )
                }

                is CallDecision.Mute -> {
                    respondToCall(
                        callDetails,
                        CallResponse.Builder()
                            .setDisallowCall(false)
                            .setRejectCall(false)
                            .setSilenceCall(true)
                            // Calls stay in the native call log even when silenced (FR-13).
                            .setSkipCallLog(false)
                            .setSkipNotification(false)
                            .build(),
                    )
                    activityLogRepository.log(
                        ActivityLogEntry(
                            timestamp = Instant.now(),
                            rawNumber = rawNumber,
                            callerLabel = decision.callerLabel,
                            reason = decision.reason,
                        ),
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
