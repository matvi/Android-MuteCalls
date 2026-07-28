package com.mutecontact.app.domain.model

/** A contact from the device address book, tracked by its stable lookup key (§11 edge cases). */
data class ContactRef(
    val lookupKey: String,
    val displayName: String,
    val phoneNumbers: List<String>,
    val groupId: String = UNGROUPED_ID,
    val override: RingerSettings? = null,
)
