package com.mutecontact.app.data.di

import android.content.Context
import androidx.room.Room
import com.mutecontact.app.data.local.AppDatabase
import com.mutecontact.app.data.local.dao.ActivityLogDao
import com.mutecontact.app.data.local.dao.ContactDao
import com.mutecontact.app.data.local.dao.GroupDao
import com.mutecontact.app.data.local.dao.RepeatCallerDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideGroupDao(db: AppDatabase): GroupDao = db.groupDao()

    @Provides
    fun provideContactDao(db: AppDatabase): ContactDao = db.contactDao()

    @Provides
    fun provideActivityLogDao(db: AppDatabase): ActivityLogDao = db.activityLogDao()

    @Provides
    fun provideRepeatCallerDao(db: AppDatabase): RepeatCallerDao = db.repeatCallerDao()
}
