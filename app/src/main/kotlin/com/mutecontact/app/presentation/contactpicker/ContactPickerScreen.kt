package com.mutecontact.app.presentation.contactpicker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mutecontact.app.presentation.common.ContactsPermissionRationale
import com.mutecontact.app.presentation.common.rememberContactsPermissionState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactPickerScreen(
    onBack: () -> Unit,
    viewModel: ContactPickerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val permissionState = rememberContactsPermissionState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add to ${uiState.targetGroupName}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        if (!permissionState.isGranted) {
            ContactsPermissionRationale(
                onRequestPermission = permissionState.request,
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search name or number") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                )

                if (uiState.contacts.isEmpty()) {
                    Text(
                        text = if (uiState.searchQuery.isBlank()) "No contacts found." else "No matches for \"${uiState.searchQuery}\".",
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(uiState.contacts, key = { it.lookupKey }) { contact ->
                            ListItem(
                                headlineContent = { Text(contact.displayName) },
                                supportingContent = {
                                    val currentGroupName = uiState.groupNamesById[contact.groupId].orEmpty()
                                    Text("In: $currentGroupName")
                                },
                                modifier = Modifier.clickable { viewModel.onContactTapped(contact) },
                            )
                        }
                    }
                }
            }
        }

        uiState.pendingMove?.let { pending ->
            val currentGroupName = uiState.groupNamesById[pending.groupId].orEmpty()
            AlertDialog(
                onDismissRequest = viewModel::cancelMove,
                title = { Text("Move ${pending.displayName}?") },
                text = {
                    Text(
                        "${pending.displayName} is currently in \"$currentGroupName\". " +
                            "Move to \"${uiState.targetGroupName}\"?",
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmMove) { Text("Move") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelMove) { Text("Cancel") }
                },
            )
        }
    }
}
