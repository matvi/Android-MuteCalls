package com.mutecontact.app.domain.model

import java.time.Instant

enum class MuteReason {
    UNREGISTERED,
    GROUP_SCHEDULED_OFF,
    GROUP_QUICK_MUTED,
    INDIVIDUAL_SCHEDULED_OFF,
}

data class ActivityLogEntry(
    val id: Long = 0,
    val timestamp: Instant,
    val rawNumber: String,
    val callerLabel: String?,
    val reason: MuteReason,
    val wasBypass: Boolean = false,
)
