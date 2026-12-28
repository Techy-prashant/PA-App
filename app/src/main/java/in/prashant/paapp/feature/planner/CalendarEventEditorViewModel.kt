package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.repository.CalendarEventRepository
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class CalendarEventEditorUiState(
    val editingId: Long? = null,
    val title: String = "",
    val description: String = "",
    val startDate: LocalDate = LocalDate.now(),
    val startTime: LocalTime = LocalTime.of(19, 0),
    val endDate: LocalDate = LocalDate.now(),
    val endTime: LocalTime = LocalTime.of(20, 0),
    val optionalLink: String = "",
    val category: CalendarEventCategory = CalendarEventCategory.PERSONAL,
    val color: CalendarEventColor = CalendarEventColor.PERIWINKLE,
    val reminderEnabled: Boolean = true,
    val reminderMinutesBefore: Int = CalendarEvent.DEFAULT_REMINDER_MINUTES_BEFORE,
    val reminderSchedulingMode: ReminderSchedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
    val exactAlarmsAllowed: Boolean = false,
    val titleError: String? = null,
    val timeError: String? = null,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val saveSucceeded: Boolean = false,
) {
    val isEditMode: Boolean
        get() = editingId != null
}

class CalendarEventEditorViewModel(
    private val calendarEventRepository: CalendarEventRepository,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private var originalCreatedAt: Long? = null

    private val _uiState = MutableStateFlow(
        CalendarEventEditorUiState(
            startDate = LocalDate.now(clock),
            endDate = LocalDate.now(clock),
            exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
        ),
    )
    val uiState: StateFlow<CalendarEventEditorUiState> = _uiState.asStateFlow()

    fun startCreate(
        initialDate: LocalDate = LocalDate.now(clock),
        initialStartTime: LocalTime? = null,
    ) {
        originalCreatedAt = null
        val nowTime = LocalTime.now(clock)
        val roundedStart = initialStartTime ?: LocalTime.of(((nowTime.hour + 1) % 24), 0)
        val defaultEnd = roundedStart.plusHours(1)
        val endDate = if (defaultEnd.isBefore(roundedStart)) initialDate.plusDays(1) else initialDate

        _uiState.value = CalendarEventEditorUiState(
            editingId = null,
            title = "",
            description = "",
            startDate = initialDate,
            startTime = roundedStart,
            endDate = endDate,
            endTime = defaultEnd,
            optionalLink = "",
            category = CalendarEventCategory.PERSONAL,
            color = CalendarEventColor.PERIWINKLE,
            reminderEnabled = true,
            reminderMinutesBefore = CalendarEvent.DEFAULT_REMINDER_MINUTES_BEFORE,
            reminderSchedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
            exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
        )
    }

    fun startEdit(event: CalendarEvent) {
        originalCreatedAt = event.createdAt
        _uiState.value = CalendarEventEditorUiState(
            editingId = event.id,
            title = event.title,
            description = event.description.orEmpty(),
            startDate = event.startDate,
            startTime = event.startTime,
            endDate = event.endDate,
            endTime = event.endTime,
            optionalLink = event.optionalLink.orEmpty(),
            category = event.category,
            color = event.color,
            reminderEnabled = event.reminderEnabled,
            reminderMinutesBefore = event.reminderMinutesBefore,
            reminderSchedulingMode = event.reminderSchedulingMode,
            exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
        )
    }

    fun onTitleChanged(value: String) {
        _uiState.update { it.copy(title = value, titleError = null, errorMessage = null) }
    }

    fun onDescriptionChanged(value: String) {
        _uiState.update { it.copy(description = value, errorMessage = null) }
    }

    fun onStartDateSelected(date: LocalDate) {
        _uiState.update { state ->
            val nextEndDate = if (state.endDate.isBefore(date)) date else state.endDate
            state.copy(startDate = date, endDate = nextEndDate, timeError = null)
        }
    }

    fun onStartTimeSelected(time: LocalTime) {
        _uiState.update { state ->
            val newStartDt = LocalDateTime.of(state.startDate, time)
            val oldEndDt = LocalDateTime.of(state.endDate, state.endTime)
            if (!oldEndDt.isAfter(newStartDt)) {
                val bumped = newStartDt.plusHours(1)
                state.copy(
                    startTime = time,
                    endDate = bumped.toLocalDate(),
                    endTime = bumped.toLocalTime(),
                    timeError = null,
                )
            } else {
                state.copy(startTime = time, timeError = null)
            }
        }
    }

    fun onEndDateSelected(date: LocalDate) {
        _uiState.update { it.copy(endDate = date, timeError = null) }
    }

    fun onEndTimeSelected(time: LocalTime) {
        _uiState.update { it.copy(endTime = time, timeError = null) }
    }

    fun onOptionalLinkChanged(value: String) {
        _uiState.update { it.copy(optionalLink = value, errorMessage = null) }
    }

    fun onCategorySelected(category: CalendarEventCategory) {
        _uiState.update { it.copy(category = category) }
    }

    fun onColorSelected(color: CalendarEventColor) {
        _uiState.update { it.copy(color = color) }
    }

    fun onReminderEnabledChanged(enabled: Boolean) {
        _uiState.update { it.copy(reminderEnabled = enabled) }
    }

    fun onReminderMinutesSelected(minutes: Int) {
        _uiState.update { it.copy(reminderMinutesBefore = minutes) }
    }

    fun onReminderSchedulingModeSelected(mode: ReminderSchedulingMode) {
        _uiState.update { it.copy(reminderSchedulingMode = mode) }
    }

    fun requestDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun saveEvent() {
        val current = _uiState.value
        if (current.isSaving) return

        val cleanTitle = current.title.trim()
        if (cleanTitle.isEmpty()) {
            _uiState.update { it.copy(titleError = "Please enter an event title.") }
            return
        }

        val startDt = LocalDateTime.of(current.startDate, current.startTime)
        val endDt = LocalDateTime.of(current.endDate, current.endTime)
        if (!endDt.isAfter(startDt)) {
            _uiState.update { it.copy(timeError = "End time must be after start time.") }
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        val event = CalendarEvent(
            id = current.editingId ?: 0L,
            title = cleanTitle,
            description = current.description.trim().takeIf { it.isNotEmpty() },
            startDate = current.startDate,
            startTime = current.startTime,
            endDate = current.endDate,
            endTime = current.endTime,
            optionalLink = current.optionalLink.trim().takeIf { it.isNotEmpty() },
            category = current.category,
            color = current.color,
            reminderEnabled = current.reminderEnabled,
            reminderMinutesBefore = current.reminderMinutesBefore,
            reminderSchedulingMode = current.reminderSchedulingMode,
            createdAt = originalCreatedAt ?: clock.millis(),
            updatedAt = clock.millis(),
        )

        viewModelScope.launch {
            runCatching {
                if (current.editingId == null) {
                    calendarEventRepository.createEvent(event)
                } else {
                    calendarEventRepository.updateEvent(event)
                }
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, saveSucceeded = true) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "Unable to save event.",
                    )
                }
            }
        }
    }

    fun confirmDeleteEvent() {
        val id = _uiState.value.editingId ?: return
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, showDeleteConfirmation = false) }
        viewModelScope.launch {
            runCatching {
                calendarEventRepository.deleteEvent(id)
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, saveSucceeded = true) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "Unable to delete event.",
                    )
                }
            }
        }
    }

    companion object {
        fun provideFactory(
            calendarEventRepository: CalendarEventRepository,
            scheduler: ReminderAlarmScheduler,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CalendarEventEditorViewModel(
                    calendarEventRepository = calendarEventRepository,
                    scheduler = scheduler,
                ) as T
            }
        }
    }
}
