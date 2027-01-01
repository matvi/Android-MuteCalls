package com.mutecontact.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutecontact.app.domain.model.Group
import com.mutecontact.app.domain.repository.GroupRepository
import com.mutecontact.app.system.notification.NotificationSilencer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject

data class GroupUiState(
    val group: Group,
    val isActiveNow: Boolean,
)

data class HomeUiState(
    val groups: List<GroupUiState> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val groupRepository: GroupRepository,
    private val notificationSilencer: NotificationSilencer,
) : ViewModel() {

    val isSilenceEnabled: StateFlow<Boolean> = notificationSilencer.isEnabled
    val listenerComponent = notificationSilencer.listenerComponent

    fun hasListenerAccess(): Boolean = notificationSilencer.hasListenerAccess()

    fun setSilenceEnabled(enabled: Boolean) = notificationSilencer.setEnabled(enabled)

    val uiState: StateFlow<HomeUiState> = groupRepository.observeGroups()
        .map { groups ->
            val now = LocalDateTime.now()
            HomeUiState(
                groups = groups.map { group ->
                    GroupUiState(
                        group = group,
                        isActiveNow = !group.isQuickMuted && group.settings.schedule.isActiveAt(now),
                    )
                },
                isLoading = false,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun toggleQuickMute(groupId: String, quickMuted: Boolean) {
        viewModelScope.launch {
            groupRepository.setQuickMuted(groupId, quickMuted)
        }
    }
}
