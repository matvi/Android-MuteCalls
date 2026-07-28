package com.mutecontact.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mutecontact.app.data.local.entity.ContactAssignmentEntity
import com.mutecontact.app.domain.model.Schedule
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM contact_assignments")
    fun observeAll(): Flow<List<ContactAssignmentEntity>>

    @Query("SELECT * FROM contact_assignments WHERE lookupKey = :lookupKey")
    suspend fun getByLookupKey(lookupKey: String): ContactAssignmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(assignment: ContactAssignmentEntity)

    @Query(
        "INSERT OR REPLACE INTO contact_assignments (lookupKey, groupId, overrideRingtoneUri, overrideVolumeTier, overrideVibrationPattern, overrideSchedule) " +
            "VALUES (:lookupKey, :groupId, " +
            "(SELECT overrideRingtoneUri FROM contact_assignments WHERE lookupKey = :lookupKey), " +
            "(SELECT overrideVolumeTier FROM contact_assignments WHERE lookupKey = :lookupKey), " +
            "(SELECT overrideVibrationPattern FROM contact_assignments WHERE lookupKey = :lookupKey), " +
            "(SELECT overrideSchedule FROM contact_assignments WHERE lookupKey = :lookupKey))",
    )
    suspend fun assignToGroup(lookupKey: String, groupId: String)

    @Query(
        "INSERT OR REPLACE INTO contact_assignments (lookupKey, groupId, overrideRingtoneUri, overrideVolumeTier, overrideVibrationPattern, overrideSchedule) " +
            "VALUES (:lookupKey, COALESCE((SELECT groupId FROM contact_assignments WHERE lookupKey = :lookupKey), :fallbackGroupId), " +
            ":ringtoneUri, :volumeTier, :vibrationPattern, :schedule)",
    )
    suspend fun setOverrideRaw(
        lookupKey: String,
        fallbackGroupId: String,
        ringtoneUri: String?,
        volumeTier: VolumeTier,
        vibrationPattern: VibrationPattern,
        schedule: Schedule,
    )

    @Query(
        "UPDATE contact_assignments SET overrideRingtoneUri = NULL, overrideVolumeTier = NULL, " +
            "overrideVibrationPattern = NULL, overrideSchedule = NULL WHERE lookupKey = :lookupKey",
    )
    suspend fun clearOverride(lookupKey: String)

    /** Used when a group is deleted, so its members fall back to "Ungrouped" instead of
     *  being left pointing at a group that no longer exists (§3.1 invariant: every
     *  contact belongs to exactly one group, always). */
    @Query("UPDATE contact_assignments SET groupId = :newGroupId WHERE groupId = :oldGroupId")
    suspend fun reassignGroupMembers(oldGroupId: String, newGroupId: String)

    /** Members of [groupId] who inherit its ringtone (no individual override) - used to
     *  re-sync CUSTOM_RINGTONE when the group's own ringtone changes or the group is
     *  deleted and its members fall back to another group. overrideVolumeTier is a
     *  reliable "has an override at all" sentinel since it's always set alongside the
     *  other override fields (see ContactAssignmentEntity.hasOverride). */
    @Query("SELECT lookupKey FROM contact_assignments WHERE groupId = :groupId AND overrideVolumeTier IS NULL")
    suspend fun getNonOverriddenMemberKeys(groupId: String): List<String>
}
