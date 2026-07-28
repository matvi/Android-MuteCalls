package com.mutecontact.app.domain.repository

import com.mutecontact.app.domain.model.ContactRef
import com.mutecontact.app.domain.model.RingerSettings
import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    fun observeContacts(): Flow<List<ContactRef>>
    suspend fun findByPhoneNumber(rawNumber: String): ContactRef?

    /** Moves [lookupKey] into [groupId]. Callers should first confirm via UI if the
     *  contact already belongs to a different group (§3.1). */
    suspend fun assignToGroup(lookupKey: String, groupId: String)

    suspend fun setOverride(lookupKey: String, override: RingerSettings)
    suspend fun clearOverride(lookupKey: String)
}
