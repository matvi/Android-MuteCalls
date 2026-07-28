package com.mutecontact.app.data.repository

import com.mutecontact.app.data.contacts.DeviceContact
import com.mutecontact.app.data.contacts.DeviceContactRingtoneWriter
import com.mutecontact.app.data.contacts.DeviceContactsDataSource
import com.mutecontact.app.data.local.dao.ContactDao
import com.mutecontact.app.data.local.dao.GroupDao
import com.mutecontact.app.data.local.entity.ContactAssignmentEntity
import com.mutecontact.app.domain.model.ContactRef
import com.mutecontact.app.domain.model.RingerSettings
import com.mutecontact.app.domain.model.UNGROUPED_ID
import com.mutecontact.app.domain.repository.ContactRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject

class ContactRepositoryImpl @Inject constructor(
    private val contactDao: ContactDao,
    private val groupDao: GroupDao,
    private val deviceContacts: DeviceContactsDataSource,
    private val ringtoneWriter: DeviceContactRingtoneWriter,
) : ContactRepository {

    // Device contacts don't have a reactive API; assignments do (Room). We re-read the
    // device contact list whenever assignments change, which is infrequent.
    override fun observeContacts(): Flow<List<ContactRef>> = channelFlow {
        contactDao.observeAll().collect { assignments ->
            val assignmentsByKey = assignments.associateBy { it.lookupKey }
            val devices = withContext(Dispatchers.IO) { deviceContacts.getAllContacts() }
            send(devices.map { device -> device.toDomain(assignmentsByKey[device.lookupKey]) })
        }
    }

    override suspend fun findByPhoneNumber(rawNumber: String): ContactRef? {
        val device = withContext(Dispatchers.IO) { deviceContacts.findByPhoneNumber(rawNumber) } ?: return null
        val assignment = contactDao.getByLookupKey(device.lookupKey)
        return device.toDomain(assignment)
    }

    override suspend fun assignToGroup(lookupKey: String, groupId: String) {
        contactDao.assignToGroup(lookupKey, groupId)
        syncRingtone(lookupKey)
    }

    override suspend fun setOverride(lookupKey: String, override: RingerSettings) {
        contactDao.setOverrideRaw(
            lookupKey = lookupKey,
            fallbackGroupId = UNGROUPED_ID,
            ringtoneUri = override.ringtoneUri,
            volumeTier = override.volumeTier,
            vibrationPattern = override.vibrationPattern,
            schedule = override.schedule,
        )
        withContext(Dispatchers.IO) { ringtoneWriter.setCustomRingtone(lookupKey, override.ringtoneUri) }
    }

    override suspend fun clearOverride(lookupKey: String) {
        contactDao.clearOverride(lookupKey)
        syncRingtone(lookupKey)
    }

    /** Writes CUSTOM_RINGTONE for [lookupKey] based on whatever now actually applies to
     *  it - its own override if it still has one, otherwise its group's ringtone. */
    private suspend fun syncRingtone(lookupKey: String) {
        val assignment = contactDao.getByLookupKey(lookupKey) ?: return
        val effectiveRingtone = if (assignment.hasOverride) {
            assignment.overrideRingtoneUri
        } else {
            groupDao.getById(assignment.groupId)?.ringtoneUri
        }
        withContext(Dispatchers.IO) { ringtoneWriter.setCustomRingtone(lookupKey, effectiveRingtone) }
    }
}

private val ContactAssignmentEntity.hasOverride: Boolean
    get() = overrideVolumeTier != null && overrideVibrationPattern != null && overrideSchedule != null

private fun DeviceContact.toDomain(assignment: ContactAssignmentEntity?): ContactRef {
    val override = assignment?.let {
        if (it.hasOverride) {
            RingerSettings(it.overrideRingtoneUri, it.overrideVolumeTier!!, it.overrideVibrationPattern!!, it.overrideSchedule!!)
        } else {
            null
        }
    }
    return ContactRef(
        lookupKey = lookupKey,
        displayName = displayName,
        phoneNumbers = phoneNumbers,
        groupId = assignment?.groupId ?: UNGROUPED_ID,
        override = override,
    )
}
