package com.mutecontact.app.domain.model

/**
 * Approximated per-group/per-contact volume tier (§6, Option C of the requirements doc:
 * Android has no native per-contact ringer volume, so it's approximated via a small
 * number of global volume nudges applied right before an allowed call rings).
 */
enum class VolumeTier {
    QUIET,
    NORMAL,
    LOUD,
}

enum class VibrationPattern {
    NONE,
    DEFAULT,
    SHORT_PULSE,
    LONG_PULSE,
    DOUBLE_PULSE,
}

/**
 * Ringtone/volume/vibration/schedule bundle shared by both Group and ContactOverride.
 */
data class RingerSettings(
    val ringtoneUri: String?,
    val volumeTier: VolumeTier,
    val vibrationPattern: VibrationPattern,
    val schedule: Schedule,
)
