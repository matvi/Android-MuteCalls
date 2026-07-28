package com.mutecontact.app.domain.repository

import com.mutecontact.app.domain.model.Group
import com.mutecontact.app.domain.model.RingerSettings
import kotlinx.coroutines.flow.Flow

interface GroupRepository {
    fun observeGroups(): Flow<List<Group>>
    suspend fun getGroup(id: String): Group?
    suspend fun createGroup(name: String, settings: RingerSettings): Group
    suspend fun renameGroup(id: String, name: String)
    suspend fun updateSettings(id: String, settings: RingerSettings)
    suspend fun deleteGroup(id: String)
    suspend fun setQuickMuted(id: String, quickMuted: Boolean)

    /** Creates the always-present, undeletable "Ungrouped" system group (§3.1) if it
     *  doesn't already exist. Safe to call on every app start. */
    suspend fun ensureUngroupedExists()
}
