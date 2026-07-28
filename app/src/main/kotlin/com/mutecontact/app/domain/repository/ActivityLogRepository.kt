package com.mutecontact.app.domain.repository

import com.mutecontact.app.domain.model.ActivityLogEntry
import kotlinx.coroutines.flow.Flow

interface ActivityLogRepository {
    fun observeEntries(): Flow<List<ActivityLogEntry>>
    suspend fun log(entry: ActivityLogEntry)
    suspend fun clear()
    suspend fun clearFor(rawNumber: String)
}
