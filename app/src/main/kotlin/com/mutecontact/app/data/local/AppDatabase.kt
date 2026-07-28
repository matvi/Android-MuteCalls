package com.mutecontact.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.mutecontact.app.data.local.dao.ActivityLogDao
import com.mutecontact.app.data.local.dao.ContactDao
import com.mutecontact.app.data.local.dao.GroupDao
import com.mutecontact.app.data.local.dao.RepeatCallerDao
import com.mutecontact.app.data.local.entity.ActivityLogEntity
import com.mutecontact.app.data.local.entity.ContactAssignmentEntity
import com.mutecontact.app.data.local.entity.GroupEntity
import com.mutecontact.app.data.local.entity.RepeatCallerAttemptEntity

@Database(
    entities = [
        GroupEntity::class,
        ContactAssignmentEntity::class,
        ActivityLogEntity::class,
        RepeatCallerAttemptEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun contactDao(): ContactDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun repeatCallerDao(): RepeatCallerDao

    companion object {
        const val DATABASE_NAME = "mute_contact.db"
    }
}
