package com.mutecontact.app.presentation.groupdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mutecontact.app.domain.model.ContactRef
import com.mutecontact.app.domain.model.Group

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    onBack: () -> Unit,
    onAddContact: (groupId: String) -> Unit,
    onEditGroup: (groupId: String) -> Unit,
    viewModel: GroupDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.isDeleted, uiState.isLoading) {
        if (uiState.isDeleted && !uiState.isLoading) onBack()
    }

    val group = uiState.group ?: return

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(group.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onEditGroup(group.id) }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit group settings")
                    }
                    if (!group.isSystemDefault) {
                        IconButton(onClick = viewModel::deleteGroup) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete group")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAddContact(group.id) }) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Add contact")
            }
        },
    ) { padding ->
        GroupDetailContent(
            group = group,
            members = uiState.members,
            padding = padding,
            onQuickMuteToggle = viewModel::toggleQuickMute,
            onRemoveMember = viewModel::removeMember,
        )
    }
}

@Composable
private fun GroupDetailContent(
    group: Group,
    members: List<ContactRef>,
    padding: PaddingValues,
    onQuickMuteToggle: (Boolean) -> Unit,
    onRemoveMember: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Card {
                ListItem(
                    headlineContent = { Text("Quick-mute this group") },
                    supportingContent = { Text("Temporarily silence without changing membership or schedule") },
                    trailingContent = {
                        Switch(checked = group.isQuickMuted, onCheckedChange = onQuickMuteToggle)
                    },
                )
            }
        }
        item {
            val context = LocalContext.current
            val ringtoneTitle = remember(group.settings.ringtoneUri) {
                group.settings.ringtoneUri?.let { uriString ->
                    runCatching {
                        RingtoneManager.getRingtone(context, Uri.parse(uriString))?.getTitle(context)
                    }.getOrNull()
                }
            }
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Volume: ${group.settings.volumeTier.name.lowercase().replaceFirstChar { it.uppercase() }}")
                    Text("Vibration: ${group.settings.vibrationPattern.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }}")
                    Text("Ringtone: ${ringtoneTitle ?: "Default"}")
                }
            }
        }
        item {
            Text("Members (${members.size})", modifier = Modifier.padding(top = 8.dp))
        }
        if (members.isEmpty()) {
            item {
                Text("No contacts assigned yet. Tap + to add someone.")
            }
        } else {
            items(members, key = { it.lookupKey }) { member ->
                Card {
                    ListItem(
                        headlineContent = { Text(member.displayName) },
                        supportingContent = { Text(member.phoneNumbers.firstOrNull().orEmpty()) },
                        trailingContent = {
                            IconButton(onClick = { onRemoveMember(member.lookupKey) }) {
                                Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "Remove from group")
                            }
                        },
                    )
                }
            }
        }
    }
}
