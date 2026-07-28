package com.mutecontact.app.data.di

import com.mutecontact.app.data.repository.ActivityLogRepositoryImpl
import com.mutecontact.app.data.repository.ContactRepositoryImpl
import com.mutecontact.app.data.repository.GroupRepositoryImpl
import com.mutecontact.app.data.repository.RepeatCallerRepositoryImpl
import com.mutecontact.app.domain.repository.ActivityLogRepository
import com.mutecontact.app.domain.repository.ContactRepository
import com.mutecontact.app.domain.repository.GroupRepository
import com.mutecontact.app.domain.repository.RepeatCallerRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindGroupRepository(impl: GroupRepositoryImpl): GroupRepository

    @Binds
    @Singleton
    abstract fun bindContactRepository(impl: ContactRepositoryImpl): ContactRepository

    @Binds
    @Singleton
    abstract fun bindActivityLogRepository(impl: ActivityLogRepositoryImpl): ActivityLogRepository

    @Binds
    @Singleton
    abstract fun bindRepeatCallerRepository(impl: RepeatCallerRepositoryImpl): RepeatCallerRepository
}
