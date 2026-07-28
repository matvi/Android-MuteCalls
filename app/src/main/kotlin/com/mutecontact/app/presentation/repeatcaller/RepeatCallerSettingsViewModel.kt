package com.mutecontact.app.presentation.repeatcaller

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutecontact.app.domain.model.RepeatCallerConfig
import com.mutecontact.app.domain.repository.RepeatCallerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RepeatCallerSettingsUiState(
    val config: RepeatCallerConfig = RepeatCallerConfig(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class RepeatCallerSettingsViewModel @Inject constructor(
    private val repeatCallerRepository: RepeatCallerRepository,
) : ViewModel() {

    // Overlaid on top of the persisted config so the UI reflects a change immediately,
    // rather than waiting on the DataStore write + re-read round-trip.
    private val localEdits = MutableStateFlow<RepeatCallerConfig?>(null)

    val uiState: StateFlow<RepeatCallerSettingsUiState> = combine(
        repeatCallerRepository.observeConfig(),
        localEdits,
    ) { persisted, local ->
        RepeatCallerSettingsUiState(config = local ?: persisted, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RepeatCallerSettingsUiState())

    private fun update(transform: (RepeatCallerConfig) -> RepeatCallerConfig) {
        val current = uiState.value.config
        val updated = transform(current)
        localEdits.value = updated
        viewModelScope.launch { repeatCallerRepository.updateConfig(updated) }
    }

    fun setEnabledForRegistered(enabled: Boolean) = update { it.copy(enabledForRegistered = enabled) }
    fun setRegisteredThreshold(value: Int) = update { it.copy(registeredThreshold = value.coerceIn(1, 20)) }
    fun setEnabledForUnregistered(enabled: Boolean) = update { it.copy(enabledForUnregistered = enabled) }
    fun setUnregisteredThreshold(value: Int) = update { it.copy(unregisteredThreshold = value.coerceIn(1, 20)) }
    fun setWindowMinutes(value: Long) = update { it.copy(windowMinutes = value.coerceIn(1, 24 * 60)) }
    fun setRingtone(uri: String?) = update { it.copy(ringtoneUri = uri) }
}
