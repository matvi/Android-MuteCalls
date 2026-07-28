package com.mutecontact.app.domain.repository

import com.mutecontact.app.domain.model.RepeatCallerConfig
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface RepeatCallerRepository {
    fun observeConfig(): Flow<RepeatCallerConfig>
    suspend fun updateConfig(config: RepeatCallerConfig)

    /** Records an attempt for [rawNumber] at [at] and returns the number of attempts
     *  within the current rolling window (including this one). */
    suspend fun recordAttemptAndCount(rawNumber: String, at: Instant): Int
}
