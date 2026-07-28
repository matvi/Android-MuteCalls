package com.mutecontact.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mutecontact.app.data.local.dao.RepeatCallerDao
import com.mutecontact.app.data.local.entity.RepeatCallerAttemptEntity
import com.mutecontact.app.domain.model.RepeatCallerConfig
import com.mutecontact.app.domain.repository.RepeatCallerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class RepeatCallerRepositoryImpl @Inject constructor(
    private val repeatCallerDao: RepeatCallerDao,
    private val dataStore: DataStore<Preferences>,
) : RepeatCallerRepository {

    override fun observeConfig(): Flow<RepeatCallerConfig> = dataStore.data.map { prefs ->
        RepeatCallerConfig(
            enabledForRegistered = prefs[KEY_ENABLED_REGISTERED] ?: true,
            enabledForUnregistered = prefs[KEY_ENABLED_UNREGISTERED] ?: true,
            registeredThreshold = prefs[KEY_THRESHOLD_REGISTERED] ?: 3,
            unregisteredThreshold = prefs[KEY_THRESHOLD_UNREGISTERED] ?: 5,
            windowMinutes = prefs[KEY_WINDOW_MINUTES] ?: 60L,
            ringtoneUri = prefs[KEY_RINGTONE_URI],
        )
    }

    override suspend fun updateConfig(config: RepeatCallerConfig) {
        dataStore.edit { prefs ->
            prefs[KEY_ENABLED_REGISTERED] = config.enabledForRegistered
            prefs[KEY_ENABLED_UNREGISTERED] = config.enabledForUnregistered
            prefs[KEY_THRESHOLD_REGISTERED] = config.registeredThreshold
            prefs[KEY_THRESHOLD_UNREGISTERED] = config.unregisteredThreshold
            prefs[KEY_WINDOW_MINUTES] = config.windowMinutes
            if (config.ringtoneUri != null) {
                prefs[KEY_RINGTONE_URI] = config.ringtoneUri
            } else {
                prefs.remove(KEY_RINGTONE_URI)
            }
        }
    }

    override suspend fun recordAttemptAndCount(rawNumber: String, at: Instant): Int {
        repeatCallerDao.insert(RepeatCallerAttemptEntity(rawNumber = rawNumber, timestamp = at))
        val windowMinutes = observeConfig().first().windowMinutes
        val since = at.minusSeconds(windowMinutes * 60)
        return repeatCallerDao.countSince(rawNumber, since.toEpochMilli())
    }

    private companion object {
        val KEY_ENABLED_REGISTERED = booleanPreferencesKey("repeat_caller_enabled_registered")
        val KEY_ENABLED_UNREGISTERED = booleanPreferencesKey("repeat_caller_enabled_unregistered")
        val KEY_THRESHOLD_REGISTERED = intPreferencesKey("repeat_caller_threshold_registered")
        val KEY_THRESHOLD_UNREGISTERED = intPreferencesKey("repeat_caller_threshold_unregistered")
        val KEY_WINDOW_MINUTES = longPreferencesKey("repeat_caller_window_minutes")
        val KEY_RINGTONE_URI = stringPreferencesKey("repeat_caller_ringtone_uri")
    }
}
