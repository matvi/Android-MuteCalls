package com.mutecontact.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mutecontact.app.data.local.entity.RepeatCallerAttemptEntity

@Dao
interface RepeatCallerDao {
    @Insert
    suspend fun insert(attempt: RepeatCallerAttemptEntity)

    @Query("SELECT COUNT(*) FROM repeat_caller_attempts WHERE rawNumber = :rawNumber AND timestamp >= :sinceEpochMilli")
    suspend fun countSince(rawNumber: String, sinceEpochMilli: Long): Int

    @Query("DELETE FROM repeat_caller_attempts WHERE timestamp < :beforeEpochMilli")
    suspend fun deleteOlderThan(beforeEpochMilli: Long)
}
