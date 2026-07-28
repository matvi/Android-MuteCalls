package com.mutecontact.app.presentation.contactpicker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutecontact.app.domain.model.ContactRef
import com.mutecontact.app.domain.repository.ContactRepository
import com.mutecontact.app.domain.repository.GroupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContactPickerUiState(
    val targetGroupName: String = "",
    val searchQuery: String = "",
    val contacts: List<ContactRef> = emptyList(),
    val groupNamesById: Map<String, String> = emptyMap(),
    val pendingMove: ContactRef? = null,
    val isLoading: Boolean = true,
)

@HiltViewModel
class ContactPickerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val contactRepository: ContactRepository,
    groupRepository: GroupRepository,
) : ViewModel() {

    private val targetGroupId: String = checkNotNull(savedStateHandle["groupId"])
    private val pendingMove = MutableStateFlow<ContactRef?>(null)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<ContactPickerUiState> = combine(
        contactRepository.observeContacts(),
        groupRepository.observeGroups(),
        pendingMove,
        searchQuery,
    ) { contacts, groups, pending, query ->
        val namesById = groups.associate { it.id to it.name }
        val filtered = if (query.isBlank()) {
            contacts
        } else {
            val normalizedQuery = query.trim()
            val digitsOnlyQuery = normalizedQuery.filter { it.isDigit() }
            contacts.filter { contact ->
                contact.displayName.contains(normalizedQuery, ignoreCase = true) ||
                    (digitsOnlyQuery.isNotEmpty() && contact.phoneNumbers.any { it.filter(Char::isDigit).contains(digitsOnlyQuery) })
            }
        }
        ContactPickerUiState(
            targetGroupName = namesById[targetGroupId].orEmpty(),
            searchQuery = query,
            contacts = filtered,
            groupNamesById = namesById,
            pendingMove = pending,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactPickerUiState())

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onContactTapped(contact: ContactRef) {
        if (contact.groupId == targetGroupId) return
        pendingMove.value = contact
    }

    fun confirmMove() {
        val contact = pendingMove.value ?: return
        viewModelScope.launch {
            contactRepository.assignToGroup(contact.lookupKey, targetGroupId)
            pendingMove.value = null
        }
    }

    fun cancelMove() {
        pendingMove.value = null
    }
}
