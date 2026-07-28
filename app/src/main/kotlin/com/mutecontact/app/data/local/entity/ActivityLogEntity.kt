package com.mutecontact.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mutecontact.app.domain.model.MuteReason
import java.time.Instant

@Entity(tableName = "activity_log")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Instant,
    val rawNumber: String,
    val callerLabel: String?,
    val reason: MuteReason,
    val wasBypass: Boolean,
)
