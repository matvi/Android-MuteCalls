package com.mutecontact.app.presentation.repeatcaller

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatCallerSettingsScreen(
    onBack: () -> Unit,
    viewModel: RepeatCallerSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val config = uiState.config

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            viewModel.setRingtone(uri?.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Repeat-caller bypass") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "If the same number calls repeatedly, let it ring through as a safety " +
                    "net - even if it would normally be muted.",
                style = MaterialTheme.typography.bodyMedium,
            )

            Card {
                Column {
                    ListItem(
                        headlineContent = { Text("Registered contacts") },
                        supportingContent = { Text("Applies to contacts currently muted by their group or schedule") },
                        trailingContent = {
                            Switch(
                                checked = config.enabledForRegistered,
                                onCheckedChange = viewModel::setEnabledForRegistered,
                            )
                        },
                    )
                    if (config.enabledForRegistered) {
                        NumberStepperRow(
                            label = "Calls before bypass",
                            value = config.registeredThreshold,
                            onChange = viewModel::setRegisteredThreshold,
                        )
                    }
                }
            }

            Card {
                Column {
                    ListItem(
                        headlineContent = { Text("Unregistered numbers") },
                        supportingContent = { Text("Applies to numbers not in your contacts") },
                        trailingContent = {
                            Switch(
                                checked = config.enabledForUnregistered,
                                onCheckedChange = viewModel::setEnabledForUnregistered,
                            )
                        },
                    )
                    if (config.enabledForUnregistered) {
                        NumberStepperRow(
                            label = "Calls before bypass",
                            value = config.unregisteredThreshold,
                            onChange = viewModel::setUnregisteredThreshold,
                        )
                    }
                }
            }

            Card {
                Column {
                    Text(
                        "Time window",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp),
                    )
                    Text(
                        "How many minutes calls must fall within to count as \"repeated\"",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp, bottom = 4.dp),
                    )
                    NumberStepperRow(
                        label = "Minutes",
                        value = config.windowMinutes.toInt(),
                        step = 5,
                        onChange = { viewModel.setWindowMinutes(it.toLong()) },
                    )
                }
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bypass ringtone", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Plays for any call that breaks through the mute, so it's " +
                            "immediately distinguishable from a normal allowed call. " +
                            "Leave unset to use the contact's own ringtone instead.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val context = LocalContext.current
                    val ringtoneTitle = remember(config.ringtoneUri) {
                        config.ringtoneUri?.let { uriString ->
                            runCatching {
                                RingtoneManager.getRingtone(context, Uri.parse(uriString))?.getTitle(context)
                            }.getOrNull()
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    config.ringtoneUri?.let {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                    }
                                }
                                ringtoneLauncher.launch(intent)
                            },
                        ) {
                            Text(ringtoneTitle ?: "Choose ringtone")
                        }
                        if (config.ringtoneUri != null) {
                            OutlinedButton(onClick = { viewModel.setRingtone(null) }) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberStepperRow(
    label: String,
    value: Int,
    step: Int = 1,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(value - step) }) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
            }
            Text(value.toString(), modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
            IconButton(onClick = { onChange(value + step) }) {
                Icon(Icons.Filled.Add, contentDescription = "Increase")
            }
        }
    }
}
