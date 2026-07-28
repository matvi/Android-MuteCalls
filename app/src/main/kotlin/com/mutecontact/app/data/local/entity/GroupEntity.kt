package com.mutecontact.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mutecontact.app.domain.model.Schedule
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isSystemDefault: Boolean,
    val ringtoneUri: String?,
    val volumeTier: VolumeTier,
    val vibrationPattern: VibrationPattern,
    val schedule: Schedule,
    val isQuickMuted: Boolean,
)
