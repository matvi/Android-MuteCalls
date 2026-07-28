package com.mutecontact.app.data.repository

import com.mutecontact.app.data.contacts.DeviceContactRingtoneWriter
import com.mutecontact.app.data.local.dao.ContactDao
import com.mutecontact.app.data.local.dao.GroupDao
import com.mutecontact.app.data.local.entity.GroupEntity
import com.mutecontact.app.domain.model.Group
import com.mutecontact.app.domain.model.RingerSettings
import com.mutecontact.app.domain.model.Schedule
import com.mutecontact.app.domain.model.UNGROUPED_ID
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier
import com.mutecontact.app.domain.repository.GroupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

class GroupRepositoryImpl @Inject constructor(
    private val groupDao: GroupDao,
    private val contactDao: ContactDao,
    private val ringtoneWriter: DeviceContactRingtoneWriter,
) : GroupRepository {

    override fun observeGroups(): Flow<List<Group>> =
        groupDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getGroup(id: String): Group? = groupDao.getById(id)?.toDomain()

    override suspend fun createGroup(name: String, settings: RingerSettings): Group {
        val entity = GroupEntity(
            id = UUID.randomUUID().toString(),
            name = name,
            isSystemDefault = false,
            ringtoneUri = settings.ringtoneUri,
            volumeTier = settings.volumeTier,
            vibrationPattern = settings.vibrationPattern,
            schedule = settings.schedule,
            isQuickMuted = false,
        )
        groupDao.upsert(entity)
        return entity.toDomain()
    }

    override suspend fun renameGroup(id: String, name: String) {
        val existing = groupDao.getById(id) ?: return
        groupDao.update(existing.copy(name = name))
    }

    override suspend fun updateSettings(id: String, settings: RingerSettings) {
        val existing = groupDao.getById(id) ?: return
        groupDao.update(
            existing.copy(
                ringtoneUri = settings.ringtoneUri,
                volumeTier = settings.volumeTier,
                vibrationPattern = settings.vibrationPattern,
                schedule = settings.schedule,
            ),
        )
        // Members without their own override inherit this group's ringtone, so their
        // device contact entry needs to be re-synced to the new one.
        val memberKeys = contactDao.getNonOverriddenMemberKeys(id)
        withContext(Dispatchers.IO) {
            memberKeys.forEach { key -> ringtoneWriter.setCustomRingtone(key, settings.ringtoneUri) }
        }
    }

    override suspend fun deleteGroup(id: String) {
        val existing = groupDao.getById(id) ?: return
        check(!existing.isSystemDefault) { "The default 'Ungrouped' group cannot be deleted" }
        val orphanedKeys = contactDao.getNonOverriddenMemberKeys(id)
        contactDao.reassignGroupMembers(oldGroupId = id, newGroupId = UNGROUPED_ID)
        groupDao.delete(existing)
        // Orphaned members now inherit "Ungrouped"'s ringtone instead of the deleted
        // group's - re-sync so the device contact entry matches.
        val ungroupedRingtone = groupDao.getById(UNGROUPED_ID)?.ringtoneUri
        withContext(Dispatchers.IO) {
            orphanedKeys.forEach { key -> ringtoneWriter.setCustomRingtone(key, ungroupedRingtone) }
        }
    }

    override suspend fun setQuickMuted(id: String, quickMuted: Boolean) {
        groupDao.setQuickMuted(id, quickMuted)
    }

    override suspend fun ensureUngroupedExists() {
        if (groupDao.getById(UNGROUPED_ID) != null) return
        groupDao.upsert(
            GroupEntity(
                id = UNGROUPED_ID,
                name = "Ungrouped",
                isSystemDefault = true,
                ringtoneUri = null,
                volumeTier = VolumeTier.QUIET,
                vibrationPattern = VibrationPattern.NONE,
                schedule = Schedule.Recurring(emptyList()), // never active -> always muted
                isQuickMuted = false,
            ),
        )
    }
}

private fun GroupEntity.toDomain() = Group(
    id = id,
    name = name,
    isSystemDefault = isSystemDefault,
    settings = RingerSettings(ringtoneUri, volumeTier, vibrationPattern, schedule),
    isQuickMuted = isQuickMuted,
)
