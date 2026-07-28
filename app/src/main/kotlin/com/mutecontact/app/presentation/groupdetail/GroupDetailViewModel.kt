package com.mutecontact.app.presentation.groupdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutecontact.app.domain.model.ContactRef
import com.mutecontact.app.domain.model.Group
import com.mutecontact.app.domain.model.UNGROUPED_ID
import com.mutecontact.app.domain.repository.ContactRepository
import com.mutecontact.app.domain.repository.GroupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GroupDetailUiState(
    val group: Group? = null,
    val members: List<ContactRef> = emptyList(),
    val isLoading: Boolean = true,
    val isDeleted: Boolean = false,
)

@HiltViewModel
class GroupDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val groupRepository: GroupRepository,
    private val contactRepository: ContactRepository,
) : ViewModel() {

    val groupId: String = checkNotNull(savedStateHandle["groupId"])

    val uiState: StateFlow<GroupDetailUiState> = combine(
        groupRepository.observeGroups(),
        contactRepository.observeContacts(),
    ) { groups, contacts ->
        val group = groups.find { it.id == groupId }
        GroupDetailUiState(
            group = group,
            members = contacts.filter { it.groupId == groupId },
            isLoading = false,
            isDeleted = group == null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupDetailUiState())

    fun toggleQuickMute(quickMuted: Boolean) {
        viewModelScope.launch { groupRepository.setQuickMuted(groupId, quickMuted) }
    }

    fun removeMember(lookupKey: String) {
        viewModelScope.launch { contactRepository.assignToGroup(lookupKey, UNGROUPED_ID) }
    }

    fun deleteGroup() {
        viewModelScope.launch { groupRepository.deleteGroup(groupId) }
    }
}
