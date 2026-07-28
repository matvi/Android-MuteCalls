package com.mutecontact.app.domain.model

/** The outcome of resolving an incoming call against the allow-list (§3.2). */
sealed class CallDecision {
    data class Ring(
        val ringtoneUri: String?,
        val volumeTier: VolumeTier,
        val vibrationPattern: VibrationPattern,
        val isRepeatCallerBypass: Boolean = false,
    ) : CallDecision()

    data class Mute(val reason: MuteReason, val callerLabel: String? = null) : CallDecision()
}
