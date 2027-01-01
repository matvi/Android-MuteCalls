package com.mutecontact.app.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mutecontact.app.R
import com.mutecontact.app.presentation.common.CallScreeningRoleBanner
import com.mutecontact.app.presentation.common.ContactsPermissionBanner
import com.mutecontact.app.presentation.common.NotificationSilenceCard
import com.mutecontact.app.presentation.common.SoundOverrideBanner
import com.mutecontact.app.presentation.common.SoundOverrideState
import com.mutecontact.app.presentation.common.rememberCallScreeningRoleState
import com.mutecontact.app.presentation.common.rememberContactsPermissionState
import com.mutecontact.app.presentation.common.rememberSoundOverrideState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onCreateGroup: () -> Unit,
    onOpenGroup: (groupId: String) -> Unit,
    onOpenRepeatCallerSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val isSilenceEnabled by viewModel.isSilenceEnabled.collectAsState()
    val silenceCard: @Composable () -> Unit = {
        NotificationSilenceCard(
            isEnabled = isSilenceEnabled,
            onEnabledChange = viewModel::setSilenceEnabled,
            hasListenerAccess = viewModel::hasListenerAccess,
            listenerComponent = viewModel.listenerComponent,
        )
    }
    val contactsPermissionState = rememberContactsPermissionState()
    val roleState = rememberCallScreeningRoleState()
    val soundOverrideState = rememberSoundOverrideState()
    val showRoleBanner = roleState.isAvailable && !roleState.isHeld
    // Only nag about the sound override once call screening itself is active -
    // otherwise nothing rings at all yet regardless of ringer access.
    val showSoundOverrideBanner = roleState.isHeld && !soundOverrideState.isFullyGranted

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenRepeatCallerSettings) {
                        Icon(Icons.Filled.Repeat, contentDescription = "Repeat-caller bypass settings")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateGroup) {
                Icon(Icons.Filled.Add, contentDescription = "Create group")
            }
        },
    ) { padding ->
        when {
            uiState.isLoading -> LoadingState(padding)
            uiState.groups.isEmpty() -> EmptyState(
                padding = padding,
                silenceCard = silenceCard,
                showRoleBanner = showRoleBanner,
                onRequestRole = roleState.request,
                showSoundOverrideBanner = showSoundOverrideBanner,
                soundOverrideState = soundOverrideState,
                isContactsGranted = contactsPermissionState.isGranted,
                onRequestPermission = contactsPermissionState.request,
            )
            else -> GroupList(
                groups = uiState.groups,
                padding = padding,
                silenceCard = silenceCard,
                showRoleBanner = showRoleBanner,
                onRequestRole = roleState.request,
                showSoundOverrideBanner = showSoundOverrideBanner,
                soundOverrideState = soundOverrideState,
                showContactsBanner = !contactsPermissionState.isGranted,
                onRequestPermission = contactsPermissionState.request,
                onQuickMuteToggle = viewModel::toggleQuickMute,
                onOpenGroup = onOpenGroup,
            )
        }
    }
}

@Composable
private fun LoadingState(padding: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun EmptyState(
    padding: PaddingValues,
    silenceCard: @Composable () -> Unit,
    showRoleBanner: Boolean,
    onRequestRole: () -> Unit,
    showSoundOverrideBanner: Boolean,
    soundOverrideState: SoundOverrideState,
    isContactsGranted: Boolean,
    onRequestPermission: () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            silenceCard()
            Text(stringResource(R.string.home_empty_state))
            if (showRoleBanner) {
                CallScreeningRoleBanner(onRequestRole = onRequestRole)
            }
            if (showSoundOverrideBanner) {
                SoundOverrideBanner(state = soundOverrideState)
            }
            if (!isContactsGranted) {
                ContactsPermissionBanner(onRequestPermission = onRequestPermission)
            }
        }
    }
}

@Composable
private fun GroupList(
    groups: List<GroupUiState>,
    padding: PaddingValues,
    silenceCard: @Composable () -> Unit,
    showRoleBanner: Boolean,
    onRequestRole: () -> Unit,
    showSoundOverrideBanner: Boolean,
    soundOverrideState: SoundOverrideState,
    showContactsBanner: Boolean,
    onRequestPermission: () -> Unit,
    onQuickMuteToggle: (String, Boolean) -> Unit,
    onOpenGroup: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { silenceCard() }
        if (showRoleBanner) {
            item {
                CallScreeningRoleBanner(onRequestRole = onRequestRole)
            }
        }
        if (showSoundOverrideBanner) {
            item {
                SoundOverrideBanner(state = soundOverrideState)
            }
        }
        if (showContactsBanner) {
            item {
                ContactsPermissionBanner(onRequestPermission = onRequestPermission)
            }
        }
        items(groups, key = { it.group.id }) { item ->
            GroupRow(item, onQuickMuteToggle, onOpenGroup)
        }
    }
}

@Composable
private fun GroupRow(
    item: GroupUiState,
    onQuickMuteToggle: (String, Boolean) -> Unit,
    onOpenGroup: (String) -> Unit,
) {
    Card(modifier = Modifier.clickable { onOpenGroup(item.group.id) }) {
        ListItem(
            headlineContent = { Text(item.group.name) },
            supportingContent = {
                Text(
                    if (item.isActiveNow) stringResource(R.string.group_status_can_ring)
                    else stringResource(R.string.group_status_silent),
                )
            },
            leadingContent = {
                Icon(
                    imageVector = if (item.isActiveNow) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                    contentDescription = null,
                )
            },
            trailingContent = {
                Switch(
                    checked = !item.group.isQuickMuted,
                    onCheckedChange = { checked -> onQuickMuteToggle(item.group.id, !checked) },
                )
            },
        )
    }
}
