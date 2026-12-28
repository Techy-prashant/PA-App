package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderScheduleCalculator
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.model.ResolvedSchedulePrecision
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.preferences.UserPreferencesRepository
import `in`.prashant.paapp.core.data.repository.ReminderRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

data class ReminderEditorUiState(
    val editingId: Long? = null,
    val title: String = "",
    val description: String = "",
    val scheduledDate: LocalDate = LocalDate.now(),
    val scheduledTime: LocalTime = LocalTime.of(9, 0),
    val linkedTaskId: Long? = null,
    val availableTasks: List<Task> = emptyList(),
    val schedulingMode: ReminderSchedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
    val isCompleted: Boolean = false,
    val notificationsGranted: Boolean = true,
    val exactAlarmsAllowed: Boolean = false,
    val rationaleDismissed: Boolean = false,
    val titleError: String? = null,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val saveSucceeded: Boolean = false,
) {
    val isEditMode: Boolean
        get() = editingId != null

    fun resolvedPrecision(clock: Clock = Clock.systemDefaultZone()): ResolvedSchedulePrecision {
        val preview = Reminder(
            id = editingId ?: 0L,
            title = title.ifBlank { "Reminder" },
            description = description.takeIf { it.isNotBlank() },
            scheduledDate = scheduledDate,
            scheduledTime = scheduledTime,
            linkedTaskId = linkedTaskId,
            isCompleted = isCompleted,
            schedulingMode = schedulingMode,
            createdAt = 0L,
            updatedAt = 0L,
        )
        return ReminderScheduleCalculator.resolvePrecision(
            reminder = preview,
            exactAlarmsAllowed = exactAlarmsAllowed,
            nowMillis = clock.millis(),
            zoneId = clock.zone,
        )
    }
}

class ReminderEditorViewModel(
    private val reminderRepository: ReminderRepository,
    private val taskRepository: TaskRepository,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private var originalCreatedAt: Long? = null

    private val _uiState = MutableStateFlow(
        ReminderEditorUiState(
            scheduledDate = LocalDate.now(clock),
            scheduledTime = defaultSuggestedTime(),
            exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
        ),
    )
    val uiState: StateFlow<ReminderEditorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            taskRepository.observeAllTasks().collect { tasks ->
                _uiState.update { state ->
                    state.copy(availableTasks = tasks.filter { !it.isCompleted || it.id == state.linkedTaskId })
                }
            }
        }
        viewModelScope.launch {
            userPreferencesRepository?.notificationRationaleDismissed?.collect { dismissed ->
                _uiState.update { it.copy(rationaleDismissed = dismissed) }
            }
        }
    }

    fun startCreate(
        defaultDate: LocalDate = LocalDate.now(clock),
        defaultLinkedTaskId: Long? = null,
        notificationsGranted: Boolean = true,
    ) {
        originalCreatedAt = null
        val exactAllowed = scheduler.canScheduleExactAlarms()
        _uiState.update { state ->
            state.copy(
                editingId = null,
                title = "",
                description = "",
                scheduledDate = defaultDate,
                scheduledTime = defaultSuggestedTime(),
                linkedTaskId = defaultLinkedTaskId,
                schedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
                isCompleted = false,
                notificationsGranted = notificationsGranted,
                exactAlarmsAllowed = exactAllowed,
                titleError = null,
                errorMessage = null,
                isSaving = false,
                showDeleteConfirmation = false,
                saveSucceeded = false,
            )
        }
    }

    fun startEdit(
        reminder: Reminder,
        notificationsGranted: Boolean = true,
    ) {
        originalCreatedAt = reminder.createdAt
        val exactAllowed = scheduler.canScheduleExactAlarms()
        _uiState.update { state ->
            state.copy(
                editingId = reminder.id,
                title = reminder.title,
                description = reminder.description.orEmpty(),
                scheduledDate = reminder.scheduledDate,
                scheduledTime = reminder.scheduledTime,
                linkedTaskId = reminder.linkedTaskId,
                schedulingMode = reminder.schedulingMode,
                isCompleted = reminder.isCompleted,
                notificationsGranted = notificationsGranted,
                exactAlarmsAllowed = exactAllowed,
                titleError = null,
                errorMessage = null,
                isSaving = false,
                showDeleteConfirmation = false,
                saveSucceeded = false,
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

    fun onTitleChanged(title: String) {
        _uiState.update { it.copy(title = title, titleError = null, errorMessage = null) }
    }

    fun onDescriptionChanged(description: String) {
        _uiState.update { it.copy(description = description, errorMessage = null) }
    }

    fun onDateSelected(date: LocalDate) {
        _uiState.update { it.copy(scheduledDate = date, errorMessage = null) }
    }

    fun onTimeSelected(time: LocalTime) {
        _uiState.update { it.copy(scheduledTime = time, errorMessage = null) }
    }

    fun onLinkedTaskSelected(taskId: Long?) {
        _uiState.update { state ->
            val matched = taskId?.let { id -> state.availableTasks.firstOrNull { it.id == id } }
            val nextTitle = if (state.title.isBlank() && matched != null) {
                matched.title
            } else {
                state.title
            }
            state.copy(linkedTaskId = taskId, title = nextTitle)
        }
    }

    fun onSchedulingModeSelected(mode: ReminderSchedulingMode) {
        _uiState.update {
            it.copy(
                schedulingMode = mode,
                exactAlarmsAllowed = scheduler.canScheduleExactAlarms(),
            )
        }
    }

    fun onCompletionChanged(completed: Boolean) {
        _uiState.update { it.copy(isCompleted = completed) }
    }

    fun requestDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun saveReminder() {
        val current = _uiState.value
        if (current.isSaving) return
        val trimmedTitle = current.title.trim()
        if (trimmedTitle.isEmpty()) {
            _uiState.update { it.copy(titleError = "Please enter a reminder title") }
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                val editId = current.editingId
                if (editId == null) {
                    reminderRepository.createReminder(
                        title = trimmedTitle,
                        description = current.description,
                        scheduledDate = current.scheduledDate,
                        scheduledTime = current.scheduledTime,
                        linkedTaskId = current.linkedTaskId,
                        schedulingMode = current.schedulingMode,
                    )
                } else {
                    reminderRepository.updateReminder(
                        Reminder(
                            id = editId,
                            title = trimmedTitle,
                            description = current.description.trim().takeIf { it.isNotEmpty() },
                            scheduledDate = current.scheduledDate,
                            scheduledTime = current.scheduledTime,
                            linkedTaskId = current.linkedTaskId,
                            isCompleted = current.isCompleted,
                            schedulingMode = current.schedulingMode,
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
                        errorMessage = err.message ?: "Unable to save reminder.",
                    )
                }
            }
        }
    }

    fun confirmDeleteReminder() {
        val id = _uiState.value.editingId ?: return
        if (_uiState.value.isSaving) return
        _uiState.update { it.copy(isSaving = true, showDeleteConfirmation = false) }
        viewModelScope.launch {
            runCatching {
                reminderRepository.deleteReminder(id)
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, saveSucceeded = true) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "Unable to delete reminder.",
                    )
                }
            }
        }
    }

    private fun defaultSuggestedTime(): LocalTime {
        val now = LocalTime.now(clock)
        return now.plusHours(1).withMinute(0).withSecond(0).withNano(0)
    }

    companion object {
        fun provideFactory(
            reminderRepository: ReminderRepository,
            taskRepository: TaskRepository,
            userPreferencesRepository: UserPreferencesRepository,
            scheduler: ReminderAlarmScheduler,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReminderEditorViewModel(
                    reminderRepository = reminderRepository,
                    taskRepository = taskRepository,
                    userPreferencesRepository = userPreferencesRepository,
                    scheduler = scheduler,
                ) as T
            }
        }
    }
}
