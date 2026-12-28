package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

data class FocusAlarmEditorUiState(
    val editingId: Long? = null,
    val label: String = "Focus alarm",
    val hour: Int = 9,
    val minute: Int = 0,
    val repeatWeekdays: Set<DayOfWeek> = emptySet(),
    val isEnabled: Boolean = true,
    val snoozeDurationMinutes: Int = FocusAlarm.DEFAULT_SNOOZE_MINUTES,
    val requireCameraDismiss: Boolean = true,
    val notificationsGranted: Boolean = true,
    val exactAlarmsAllowed: Boolean = false,
    val rationaleDismissed: Boolean = false,
    val isSaving: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val saveSucceeded: Boolean = false,
    val errorMessage: String? = null,
) {
    val isEditMode: Boolean
        get() = editingId != null

    fun nextOccurrenceLabel(
        now: ZonedDateTime = ZonedDateTime.now(),
        is24Hour: Boolean = false,
    ): String {
        val preview = FocusAlarm(
            id = editingId ?: 0L,
            label = label.ifBlank { "Focus alarm" },
            hour = hour,
            minute = minute,
            repeatWeekdays = repeatWeekdays,
            isEnabled = isEnabled,
            snoozeDurationMinutes = snoozeDurationMinutes,
            requireCameraDismiss = requireCameraDismiss,
            createdAt = 0L,
            updatedAt = 0L,
        )
        return FocusAlarmScheduleCalculator.formatNextOccurrence(preview, now, is24Hour = is24Hour)
    }
}

class FocusAlarmEditorViewModel(
    private val focusAlarmRepository: FocusAlarmRepository,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private var originalCreatedAt: Long? = null

    private val _uiState = MutableStateFlow(
        FocusAlarmEditorUiState(
            exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
        ),
    )
    val uiState: StateFlow<FocusAlarmEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userPreferencesRepository?.notificationRationaleDismissed?.collect { dismissed ->
                _uiState.update { it.copy(rationaleDismissed = dismissed) }
            }
        }
    }

    fun startCreate(notificationsGranted: Boolean = true) {
        originalCreatedAt = null
        val suggested = LocalTime.now(clock).plusHours(1).withMinute(0)
        _uiState.update { state ->
            state.copy(
                editingId = null,
                label = "Focus session",
                hour = suggested.hour,
                minute = suggested.minute,
                repeatWeekdays = emptySet(),
                isEnabled = true,
                snoozeDurationMinutes = FocusAlarm.DEFAULT_SNOOZE_MINUTES,
                requireCameraDismiss = true,
                notificationsGranted = notificationsGranted,
                exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
                isSaving = false,
                showDeleteConfirmation = false,
                saveSucceeded = false,
                errorMessage = null,
            )
        }
    }

    fun startEdit(
        alarm: FocusAlarm,
        notificationsGranted: Boolean = true,
    ) {
        originalCreatedAt = alarm.createdAt
        _uiState.update { state ->
            state.copy(
                editingId = alarm.id,
                label = alarm.label,
                hour = alarm.hour,
                minute = alarm.minute,
                repeatWeekdays = alarm.repeatWeekdays,
                isEnabled = alarm.isEnabled,
                snoozeDurationMinutes = alarm.snoozeDurationMinutes,
                requireCameraDismiss = alarm.requireCameraDismiss,
                notificationsGranted = notificationsGranted,
                exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
                isSaving = false,
                showDeleteConfirmation = false,
                saveSucceeded = false,
                errorMessage = null,
            )
        }
    }

    fun refreshPermissionFlags(notificationsGranted: Boolean) {
        _uiState.update {
            it.copy(
                notificationsGranted = notificationsGranted,
                exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
            )
        }
    }

    fun dismissNotificationRationale() {
        _uiState.update { it.copy(rationaleDismissed = true) }
        viewModelScope.launch {
            userPreferencesRepository?.setNotificationRationaleDismissed(true)
        }
    }

    fun onLabelChanged(label: String) {
        _uiState.update { it.copy(label = label, errorMessage = null) }
    }

    fun onTimeSelected(hour: Int, minute: Int) {
        _uiState.update {
            it.copy(
                hour = hour.coerceIn(0, 23),
                minute = minute.coerceIn(0, 59),
                errorMessage = null,
            )
        }
    }

    fun onToggleWeekday(day: DayOfWeek) {
        _uiState.update { state ->
            val next = if (day in state.repeatWeekdays) {
                state.repeatWeekdays - day
            } else {
                state.repeatWeekdays + day
            }
            state.copy(repeatWeekdays = next)
        }
    }

    fun onSnoozeDurationSelected(minutes: Int) {
        _uiState.update { it.copy(snoozeDurationMinutes = minutes.coerceIn(1, 60)) }
    }

    fun onEnabledChanged(enabled: Boolean) {
        _uiState.update { it.copy(isEnabled = enabled) }
    }

    fun onRequireCameraDismissChanged(required: Boolean) {
        _uiState.update { it.copy(requireCameraDismiss = required) }
    }

    fun requestDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun saveAlarm() {
        val current = _uiState.value
        if (current.isSaving) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        val cleanLabel = current.label.trim().ifEmpty { "Focus alarm" }
        viewModelScope.launch {
            runCatching {
                val editId = current.editingId
                if (editId == null) {
                    focusAlarmRepository.createAlarm(
                        label = cleanLabel,
                        hour = current.hour,
                        minute = current.minute,
                        repeatWeekdays = current.repeatWeekdays,
                        isEnabled = current.isEnabled,
                        snoozeDurationMinutes = current.snoozeDurationMinutes,
                        requireCameraDismiss = current.requireCameraDismiss,
                    )
                } else {
                    focusAlarmRepository.updateAlarm(
                        FocusAlarm(
                            id = editId,
                            label = cleanLabel,
                            hour = current.hour,
                            minute = current.minute,
                            repeatWeekdays = current.repeatWeekdays,
                            isEnabled = current.isEnabled,
                            snoozeDurationMinutes = current.snoozeDurationMinutes,
                            requireCameraDismiss = current.requireCameraDismiss,
                            createdAt = originalCreatedAt ?: clock.millis(),
                            updatedAt = clock.millis(),
                        ),
                    )
                }
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, saveSucceeded = true) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "Unable to save focus alarm.",
                    )
                }
            }
        }
    }

    fun confirmDeleteAlarm() {
        val id = _uiState.value.editingId ?: return
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, showDeleteConfirmation = false) }
        viewModelScope.launch {
            runCatching {
                focusAlarmRepository.deleteAlarm(id)
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, saveSucceeded = true) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "Unable to delete focus alarm.",
                    )
                }
            }
        }
    }

    companion object {
        fun provideFactory(
            focusAlarmRepository: FocusAlarmRepository,
            userPreferencesRepository: UserPreferencesRepository,
            scheduler: ReminderAlarmScheduler,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return FocusAlarmEditorViewModel(
                    focusAlarmRepository = focusAlarmRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    scheduler = scheduler,
                ) as T
            }
        }
    }
}
