package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.model.RepeatType
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

data class TaskEditorUiState(
    val editingTaskId: Long? = null,
    val title: String = "",
    val description: String = "",
    val scheduledDate: LocalDate = LocalDate.now(),
    val scheduledTime: LocalTime? = null,
    val isCompleted: Boolean = false,
    val repeatType: RepeatType = RepeatType.NONE,
    val recurrenceWeekdays: Set<DayOfWeek> = emptySet(),
    val recurrenceEndDate: LocalDate? = null,
    val titleError: String? = null,
    val recurrenceError: String? = null,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val isCompletedActionDone: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val showStopFutureConfirmation: Boolean = false,
    private val originalCreatedAt: Long? = null,
) {
    val isEditMode: Boolean get() = editingTaskId != null
    val isEditingRecurringSeries: Boolean get() = editingTaskId != null && repeatType == RepeatType.WEEKLY
    internal val createdAtForUpdate: Long? get() = originalCreatedAt
}

class TaskEditorViewModel(
    private val taskRepository: TaskRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TaskEditorUiState(scheduledDate = LocalDate.now(clock)),
    )
    val uiState: StateFlow<TaskEditorUiState> = _uiState.asStateFlow()

    fun startCreate(defaultDate: LocalDate = LocalDate.now(clock)) {
        _uiState.value = TaskEditorUiState(
            editingTaskId = null,
            title = "",
            description = "",
            scheduledDate = defaultDate,
            scheduledTime = null,
            isCompleted = false,
            repeatType = RepeatType.NONE,
            recurrenceWeekdays = emptySet(),
            recurrenceEndDate = null,
            titleError = null,
            recurrenceError = null,
            errorMessage = null,
            isSaving = false,
            isCompletedActionDone = false,
            showDeleteConfirmation = false,
            showStopFutureConfirmation = false,
        )
    }

    fun startEdit(task: Task) {
        _uiState.value = TaskEditorUiState(
            editingTaskId = task.id,
            title = task.title,
            description = task.description.orEmpty(),
            scheduledDate = if (task.isRecurring) task.recurrenceStartDate else task.scheduledDate,
            scheduledTime = task.scheduledTime,
            isCompleted = task.isCompleted,
            repeatType = task.repeatType,
            recurrenceWeekdays = task.recurrenceWeekdays,
            recurrenceEndDate = task.recurrenceEndDate,
            titleError = null,
            recurrenceError = null,
            errorMessage = null,
            isSaving = false,
            isCompletedActionDone = false,
            showDeleteConfirmation = false,
            showStopFutureConfirmation = false,
            originalCreatedAt = task.createdAt,
        )
    }

    fun onTitleChanged(newTitle: String) {
        _uiState.update {
            it.copy(
                title = newTitle,
                titleError = null,
                errorMessage = null,
            )
        }
    }

    fun onDescriptionChanged(newDescription: String) {
        _uiState.update {
            it.copy(
                description = newDescription,
                errorMessage = null,
            )
        }
    }

    fun onDateSelected(date: LocalDate) {
        _uiState.update { state ->
            val updatedEndDate = state.recurrenceEndDate?.let { end ->
                if (end.isBefore(date)) date else end
            }
            state.copy(
                scheduledDate = date,
                recurrenceEndDate = updatedEndDate,
                recurrenceError = null,
            )
        }
    }

    fun onTimeSelected(time: LocalTime?) {
        _uiState.update { it.copy(scheduledTime = time) }
    }

    fun onCompletionChanged(completed: Boolean) {
        _uiState.update { it.copy(isCompleted = completed) }
    }

    fun onRepeatTypeSelected(type: RepeatType) {
        _uiState.update { state ->
            val defaultWeekdays = if (type == RepeatType.WEEKLY && state.recurrenceWeekdays.isEmpty()) {
                setOf(state.scheduledDate.dayOfWeek)
            } else {
                state.recurrenceWeekdays
            }
            state.copy(
                repeatType = type,
                recurrenceWeekdays = defaultWeekdays,
                recurrenceEndDate = if (type == RepeatType.NONE) null else state.recurrenceEndDate,
                recurrenceError = null,
            )
        }
    }

    fun onToggleRecurrenceWeekday(day: DayOfWeek) {
        _uiState.update { state ->
            val updated = if (day in state.recurrenceWeekdays) {
                state.recurrenceWeekdays - day
            } else {
                state.recurrenceWeekdays + day
            }
            state.copy(
                recurrenceWeekdays = updated,
                recurrenceError = null,
            )
        }
    }

    fun onRecurrenceEndDateSelected(endDate: LocalDate?) {
        _uiState.update { state ->
            if (endDate != null && endDate.isBefore(state.scheduledDate)) {
                state.copy(
                    recurrenceError = "End date must be on or after the start date.",
                )
            } else {
                state.copy(
                    recurrenceEndDate = endDate,
                    recurrenceError = null,
                )
            }
        }
    }

    fun requestDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun requestStopFutureConfirmation() {
        _uiState.update { it.copy(showStopFutureConfirmation = true) }
    }

    fun dismissStopFutureConfirmation() {
        _uiState.update { it.copy(showStopFutureConfirmation = false) }
    }

    fun saveTask() {
        val current = _uiState.value
        if (current.isSaving) return

        val trimmedTitle = current.title.trim()
        if (trimmedTitle.isEmpty()) {
            _uiState.update { it.copy(titleError = "Please enter a task title.") }
            return
        }

        if (current.repeatType == RepeatType.WEEKLY) {
            if (current.recurrenceWeekdays.isEmpty()) {
                _uiState.update { it.copy(recurrenceError = "Select at least one weekday.") }
                return
            }
            val endDate = current.recurrenceEndDate
            if (endDate != null && endDate.isBefore(current.scheduledDate)) {
                _uiState.update { it.copy(recurrenceError = "End date must be on or after the start date.") }
                return
            }
        }

        _uiState.update {
            it.copy(
                isSaving = true,
                titleError = null,
                recurrenceError = null,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            runCatching {
                val editingId = current.editingTaskId
                if (editingId == null) {
                    if (current.repeatType == RepeatType.WEEKLY) {
                        taskRepository.createRecurringTask(
                            title = trimmedTitle,
                            description = current.description,
                            startDate = current.scheduledDate,
                            endDate = current.recurrenceEndDate,
                            scheduledTime = current.scheduledTime,
                            weekdays = current.recurrenceWeekdays,
                        )
                    } else {
                        taskRepository.createTask(
                            title = trimmedTitle,
                            description = current.description,
                            scheduledDate = current.scheduledDate,
                            scheduledTime = current.scheduledTime,
                        )
                    }
                } else {
                    val existing = taskRepository.getTask(editingId)
                    val createdAt = existing?.createdAt
                        ?: current.createdAtForUpdate
                        ?: clock.millis()
                    val updated = taskRepository.updateTask(
                        Task(
                            id = editingId,
                            title = trimmedTitle,
                            description = current.description,
                            scheduledDate = current.scheduledDate,
                            scheduledTime = current.scheduledTime,
                            isCompleted = if (current.repeatType == RepeatType.WEEKLY) false else current.isCompleted,
                            createdAt = createdAt,
                            updatedAt = clock.millis(),
                            repeatType = current.repeatType,
                            recurrenceWeekdays = if (current.repeatType == RepeatType.WEEKLY) {
                                current.recurrenceWeekdays
                            } else {
                                emptySet()
                            },
                            recurrenceStartDate = current.scheduledDate,
                            recurrenceEndDate = if (current.repeatType == RepeatType.WEEKLY) {
                                current.recurrenceEndDate
                            } else {
                                null
                            },
                        ),
                    )
                    if (!updated) error("Task could not be updated.")
                }
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, isCompletedActionDone = true) }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.message ?: "Unable to save task.",
                    )
                }
            }
        }
    }

    fun confirmStopFutureOccurrences() {
        val current = _uiState.value
        val taskId = current.editingTaskId ?: return
        if (current.isSaving) return

        _uiState.update {
            it.copy(
                isSaving = true,
                showStopFutureConfirmation = false,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            runCatching {
                val stopAfter = LocalDate.now(clock)
                val stopped = taskRepository.stopFutureOccurrences(taskId, stopAfter)
                if (!stopped) error("Recurring series could not be stopped.")
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, isCompletedActionDone = true) }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.message ?: "Unable to stop series.",
                    )
                }
            }
        }
    }

    fun confirmDeleteTask() {
        val current = _uiState.value
        val taskId = current.editingTaskId ?: return
        if (current.isSaving) return

        _uiState.update {
            it.copy(
                isSaving = true,
                showDeleteConfirmation = false,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            runCatching {
                val deleted = taskRepository.deleteTask(taskId)
                if (!deleted) error("Task could not be deleted.")
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, isCompletedActionDone = true) }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = throwable.message ?: "Unable to delete task.",
                    )
                }
            }
        }
    }

    companion object {
        fun provideFactory(
            taskRepository: TaskRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TaskEditorViewModel(taskRepository) as T
            }
        }
    }
}
