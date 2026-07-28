package com.mutecontact.app.presentation.creategroup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutecontact.app.domain.model.RingerSettings
import com.mutecontact.app.domain.model.Schedule
import com.mutecontact.app.domain.model.TimeWindow
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier
import com.mutecontact.app.domain.repository.GroupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject

/** ALWAYS/NEVER are the two fixed extremes; CUSTOM_HOURS is a single daily window.
 *  NEVER exists so the "Ungrouped" system group's always-muted schedule (an empty
 *  Recurring window list) round-trips cleanly through this editor. */
enum class ScheduleMode { ALWAYS, NEVER, CUSTOM_HOURS }

data class CreateGroupUiState(
    val editingGroupId: String? = null,
    val name: String = "",
    val ringtoneUri: String? = null,
    val volumeTier: VolumeTier = VolumeTier.NORMAL,
    val vibrationPattern: VibrationPattern = VibrationPattern.DEFAULT,
    val scheduleMode: ScheduleMode = ScheduleMode.ALWAYS,
    val selectedDays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val startTime: LocalTime = LocalTime.of(9, 0),
    val endTime: LocalTime = LocalTime.of(17, 0),
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
) {
    val isEditMode: Boolean get() = editingGroupId != null
    val canSave: Boolean get() = name.isNotBlank() && (scheduleMode != ScheduleMode.CUSTOM_HOURS || selectedDays.isNotEmpty())
}

@HiltViewModel
class CreateGroupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val groupRepository: GroupRepository,
) : ViewModel() {

    private val editingGroupId: String? = savedStateHandle["groupId"]

    private val _uiState = MutableStateFlow(CreateGroupUiState(editingGroupId = editingGroupId, isLoading = editingGroupId != null))
    val uiState: StateFlow<CreateGroupUiState> = _uiState.asStateFlow()

    init {
        if (editingGroupId != null) {
            viewModelScope.launch {
                val group = groupRepository.getGroup(editingGroupId)
                if (group != null) {
                    val fields = group.settings.schedule.toEditorFields()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            name = group.name,
                            ringtoneUri = group.settings.ringtoneUri,
                            volumeTier = group.settings.volumeTier,
                            vibrationPattern = group.settings.vibrationPattern,
                            scheduleMode = fields.mode,
                            selectedDays = fields.days,
                            startTime = fields.start,
                            endTime = fields.end,
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun onNameChange(name: String) = _uiState.update { it.copy(name = name) }
    fun onRingtoneChange(uri: String?) = _uiState.update { it.copy(ringtoneUri = uri) }
    fun onVolumeTierChange(tier: VolumeTier) = _uiState.update { it.copy(volumeTier = tier) }
    fun onVibrationPatternChange(pattern: VibrationPattern) = _uiState.update { it.copy(vibrationPattern = pattern) }
    fun onScheduleModeChange(mode: ScheduleMode) = _uiState.update { it.copy(scheduleMode = mode) }
    fun onStartTimeChange(time: LocalTime) = _uiState.update { it.copy(startTime = time) }
    fun onEndTimeChange(time: LocalTime) = _uiState.update { it.copy(endTime = time) }

    fun onDayToggle(day: DayOfWeek) = _uiState.update {
        val days = if (day in it.selectedDays) it.selectedDays - day else it.selectedDays + day
        it.copy(selectedDays = days)
    }

    fun save() {
        val state = _uiState.value
        if (!state.canSave) return
        viewModelScope.launch {
            val settings = RingerSettings(
                ringtoneUri = state.ringtoneUri,
                volumeTier = state.volumeTier,
                vibrationPattern = state.vibrationPattern,
                schedule = state.scheduleMode.toSchedule(state.selectedDays, state.startTime, state.endTime),
            )
            val groupId = state.editingGroupId
            if (groupId != null) {
                groupRepository.renameGroup(groupId, state.name.trim())
                groupRepository.updateSettings(groupId, settings)
            } else {
                groupRepository.createGroup(name = state.name.trim(), settings = settings)
            }
            _uiState.update { it.copy(isSaved = true) }
        }
    }
}

private data class EditorScheduleFields(
    val mode: ScheduleMode,
    val days: Set<DayOfWeek>,
    val start: LocalTime,
    val end: LocalTime,
)

private fun Schedule.toEditorFields(): EditorScheduleFields = when (this) {
    is Schedule.AlwaysAllow -> EditorScheduleFields(ScheduleMode.ALWAYS, DayOfWeek.entries.toSet(), LocalTime.of(9, 0), LocalTime.of(17, 0))
    is Schedule.Recurring -> {
        val window = windows.firstOrNull()
        if (window == null) {
            EditorScheduleFields(ScheduleMode.NEVER, DayOfWeek.entries.toSet(), LocalTime.of(9, 0), LocalTime.of(17, 0))
        } else {
            EditorScheduleFields(ScheduleMode.CUSTOM_HOURS, window.daysOfWeek, window.startTime, window.endTime)
        }
    }
}

private fun ScheduleMode.toSchedule(days: Set<DayOfWeek>, start: LocalTime, end: LocalTime): Schedule = when (this) {
    ScheduleMode.ALWAYS -> Schedule.AlwaysAllow
    ScheduleMode.NEVER -> Schedule.Recurring(emptyList())
    ScheduleMode.CUSTOM_HOURS -> Schedule.Recurring(listOf(TimeWindow(days, start, end)))
}
