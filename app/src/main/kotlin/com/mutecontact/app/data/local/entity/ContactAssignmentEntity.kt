package com.mutecontact.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mutecontact.app.domain.model.Schedule
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier

/**
 * Stores only what the app decides about a contact - which group it's in and any
 * individual override. Display name and phone numbers are NOT duplicated here; they're
 * read live from the device's ContactsContract at query time (NFR-11: no duplicated PII).
 */
@Entity(tableName = "contact_assignments")
data class ContactAssignmentEntity(
    @PrimaryKey val lookupKey: String,
    val groupId: String,
    val overrideRingtoneUri: String?,
    val overrideVolumeTier: VolumeTier?,
    val overrideVibrationPattern: VibrationPattern?,
    val overrideSchedule: Schedule?,
)
