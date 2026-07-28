package com.mutecontact.app.domain.model

/** Repeat-caller bypass configuration (§3.3). [ringtoneUri] is a dedicated ringtone for
 *  bypassed calls, distinct from a contact/group's own ringtone, so a "someone broke
 *  through the mute" call is immediately recognizable. Null falls back to whatever the
 *  contact's own group/override would have played, or the system default for
 *  unregistered numbers. */
data class RepeatCallerConfig(
    val enabledForRegistered: Boolean = true,
    val enabledForUnregistered: Boolean = true,
    val registeredThreshold: Int = 3,
    val unregisteredThreshold: Int = 5,
    val windowMinutes: Long = 60,
    val ringtoneUri: String? = null,
)
