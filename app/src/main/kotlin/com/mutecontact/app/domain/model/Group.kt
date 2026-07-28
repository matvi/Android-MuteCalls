package com.mutecontact.app.domain.model

/** The id of the always-present, undeletable default group every contact starts in (§3.1). */
const val UNGROUPED_ID = "ungrouped"

data class Group(
    val id: String,
    val name: String,
    val isSystemDefault: Boolean = false,
    val settings: RingerSettings,
    val isQuickMuted: Boolean = false,
)
