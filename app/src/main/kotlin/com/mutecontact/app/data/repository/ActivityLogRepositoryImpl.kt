package com.mutecontact.app.data.repository

import com.mutecontact.app.data.local.dao.ActivityLogDao
import com.mutecontact.app.data.local.entity.ActivityLogEntity
import com.mutecontact.app.domain.model.ActivityLogEntry
import com.mutecontact.app.domain.repository.ActivityLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ActivityLogRepositoryImpl @Inject constructor(
    private val activityLogDao: ActivityLogDao,
) : ActivityLogRepository {

    override fun observeEntries(): Flow<List<ActivityLogEntry>> =
        activityLogDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun log(entry: ActivityLogEntry) {
        activityLogDao.insert(
            ActivityLogEntity(
                timestamp = entry.timestamp,
                rawNumber = entry.rawNumber,
                callerLabel = entry.callerLabel,
                reason = entry.reason,
                wasBypass = entry.wasBypass,
            ),
        )
    }

    override suspend fun clear() = activityLogDao.clear()

    override suspend fun clearFor(rawNumber: String) = activityLogDao.clearFor(rawNumber)
}

private fun ActivityLogEntity.toDomain() = ActivityLogEntry(
    id = id,
    timestamp = timestamp,
    rawNumber = rawNumber,
    callerLabel = callerLabel,
    reason = reason,
    wasBypass = wasBypass,
)
