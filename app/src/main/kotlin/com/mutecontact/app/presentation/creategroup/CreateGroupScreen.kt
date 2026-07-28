package com.mutecontact.app.presentation.creategroup

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateGroupScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: CreateGroupViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    if (uiState.isSaved) {
        onSaved()
        return
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            viewModel.onRingtoneChange(uri?.toString())
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (uiState.isEditMode) "Edit group" else "New group") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::save, enabled = uiState.canSave) {
                        Text("Save")
                    }
                },
            )
        },
    ) { padding ->
        if (uiState.isLoading) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.padding(padding).fillMaxWidth(),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                androidx.compose.material3.CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            OutlinedTextField(
                value = uiState.name,
                onValueChange = viewModel::onNameChange,
                label = { Text("Group name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ringtone")
                val context = LocalContext.current
                val ringtoneTitle = remember(uiState.ringtoneUri) {
                    uiState.ringtoneUri?.let { uriString ->
                        runCatching {
                            RingtoneManager.getRingtone(context, Uri.parse(uriString))?.getTitle(context)
                        }.getOrNull()
                    }
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            uiState.ringtoneUri?.let {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                            }
                        }
                        ringtoneLauncher.launch(intent)
                    },
                ) {
                    Text(ringtoneTitle ?: "Choose ringtone")
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Volume")
                SingleChoiceSegmentedButtonRow {
                    VolumeTier.entries.forEachIndexed { index, tier ->
                        SegmentedButton(
                            selected = uiState.volumeTier == tier,
                            onClick = { viewModel.onVolumeTierChange(tier) },
                            shape = SegmentedButtonDefaults.itemShape(index, VolumeTier.entries.size),
                        ) {
                            Text(tier.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Vibration")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VibrationPattern.entries.forEach { pattern ->
                        FilterChip(
                            selected = uiState.vibrationPattern == pattern,
                            onClick = { viewModel.onVibrationPatternChange(pattern) },
                            label = { Text(pattern.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Schedule")
                SingleChoiceSegmentedButtonRow {
                    ScheduleMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = uiState.scheduleMode == mode,
                            onClick = { viewModel.onScheduleModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, ScheduleMode.entries.size),
                        ) {
                            Text(
                                when (mode) {
                                    ScheduleMode.ALWAYS -> "Always allow"
                                    ScheduleMode.NEVER -> "Never allow"
                                    ScheduleMode.CUSTOM_HOURS -> "Custom hours"
                                },
                            )
                        }
                    }
                }

                if (uiState.scheduleMode == ScheduleMode.CUSTOM_HOURS) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DayOfWeek.entries.forEach { day ->
                            FilterChip(
                                selected = day in uiState.selectedDays,
                                onClick = { viewModel.onDayToggle(day) },
                                label = { Text(day.getDisplayName(TextStyle.SHORT, Locale.getDefault())) },
                            )
                        }
                    }

                    var showStartPicker by remember { mutableStateOf(false) }
                    var showEndPicker by remember { mutableStateOf(false) }

                    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showStartPicker = true }) {
                            Text("From ${uiState.startTime}")
                        }
                        OutlinedButton(onClick = { showEndPicker = true }) {
                            Text("To ${uiState.endTime}")
                        }
                    }

                    if (showStartPicker) {
                        TimePickerDialog(
                            initial = uiState.startTime,
                            onDismiss = { showStartPicker = false },
                            onConfirm = { viewModel.onStartTimeChange(it); showStartPicker = false },
                        )
                    }
                    if (showEndPicker) {
                        TimePickerDialog(
                            initial = uiState.endTime,
                            onDismiss = { showEndPicker = false },
                            onConfirm = { viewModel.onEndTimeChange(it); showEndPicker = false },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        text = { TimePicker(state = state) },
    )
}
