package com.mutecontact.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(tableName = "repeat_caller_attempts")
data class RepeatCallerAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawNumber: String,
    val timestamp: Instant,
)
