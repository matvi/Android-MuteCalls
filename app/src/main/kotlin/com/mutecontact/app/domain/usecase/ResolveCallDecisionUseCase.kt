package com.mutecontact.app.domain.usecase

import com.mutecontact.app.domain.model.CallDecision
import com.mutecontact.app.domain.model.MuteReason
import com.mutecontact.app.domain.model.RingerSettings
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier
import com.mutecontact.app.domain.repository.ContactRepository
import com.mutecontact.app.domain.repository.GroupRepository
import com.mutecontact.app.domain.repository.RepeatCallerRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import javax.inject.Inject

/**
 * Resolves an incoming call against the allow-list model (requirements §3.2):
 *   1. Individual contact override
 *   2. The contact's single group (including the default "Ungrouped" group)
 *   3. Unregistered/unknown number -> muted
 *   4. Repeat-caller bypass (§3.3) can override an otherwise-muted outcome
 *
 * Emergency numbers are handled upstream by the telecom framework/CallScreeningService
 * itself and never reach this use case.
 */
class ResolveCallDecisionUseCase @Inject constructor(
    private val contactRepository: ContactRepository,
    private val groupRepository: GroupRepository,
    private val repeatCallerRepository: RepeatCallerRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    suspend operator fun invoke(rawNumber: String): CallDecision {
        val now = Instant.now(clock)
        // Use the injected clock's own zone (not the ambient system default) so the
        // clock fully controls schedule evaluation - this is what makes it testable.
        val nowLocal = LocalDateTime.ofInstant(now, clock.zone)

        val contact = contactRepository.findByPhoneNumber(rawNumber)
        val callerLabel = contact?.displayName

        // The settings that WOULD apply if the call weren't currently muted - used so
        // repeat-caller bypass (below) can still honor the contact's actual ringtone/
        // volume/vibration instead of falling back to generic defaults.
        var effectiveSettings: RingerSettings? = null

        val baseDecision: CallDecision = if (contact == null) {
            CallDecision.Mute(MuteReason.UNREGISTERED)
        } else {
            val override = contact.override
            if (override != null) {
                effectiveSettings = override
                resolveFromSettings(override, nowLocal, MuteReason.INDIVIDUAL_SCHEDULED_OFF, callerLabel)
            } else {
                val group = groupRepository.getGroup(contact.groupId)
                effectiveSettings = group?.settings
                when {
                    // Defensive fallback only: normal group deletion reassigns members to
                    // "Ungrouped" first (GroupRepositoryImpl.deleteGroup), so this shouldn't
                    // happen in practice.
                    group == null -> CallDecision.Mute(MuteReason.UNREGISTERED, callerLabel)
                    group.isQuickMuted -> CallDecision.Mute(MuteReason.GROUP_QUICK_MUTED, callerLabel)
                    else -> resolveFromSettings(group.settings, nowLocal, MuteReason.GROUP_SCHEDULED_OFF, callerLabel)
                }
            }
        }

        if (baseDecision is CallDecision.Ring) return baseDecision

        val muted = baseDecision as CallDecision.Mute
        return applyRepeatCallerBypass(rawNumber, now, isRegistered = contact != null, muted, effectiveSettings)
    }

    private fun resolveFromSettings(
        settings: RingerSettings,
        nowLocal: LocalDateTime,
        offReason: MuteReason,
        callerLabel: String?,
    ): CallDecision {
        return if (settings.schedule.isActiveAt(nowLocal)) {
            CallDecision.Ring(settings.ringtoneUri, settings.volumeTier, settings.vibrationPattern)
        } else {
            CallDecision.Mute(offReason, callerLabel)
        }
    }

    private suspend fun applyRepeatCallerBypass(
        rawNumber: String,
        now: Instant,
        isRegistered: Boolean,
        muted: CallDecision.Mute,
        effectiveSettings: RingerSettings?,
    ): CallDecision {
        val config = repeatCallerRepository.observeConfig().first()

        val enabled = if (isRegistered) config.enabledForRegistered else config.enabledForUnregistered
        if (!enabled) return muted

        val threshold = if (isRegistered) config.registeredThreshold else config.unregisteredThreshold
        val attempts = repeatCallerRepository.recordAttemptAndCount(rawNumber, now)

        if (attempts < threshold) return muted

        // A dedicated bypass ringtone (if configured) takes priority over the contact's
        // own settings, since it's a deliberate "someone broke through the mute" signal
        // meant to be immediately distinguishable from a normal allowed call. Falls back
        // to the contact's own ringtone, then to generic defaults for unregistered
        // numbers with nothing configured at all.
        return CallDecision.Ring(
            ringtoneUri = config.ringtoneUri ?: effectiveSettings?.ringtoneUri,
            volumeTier = effectiveSettings?.volumeTier ?: VolumeTier.NORMAL,
            vibrationPattern = effectiveSettings?.vibrationPattern ?: VibrationPattern.DEFAULT,
            isRepeatCallerBypass = true,
        )
    }
}
