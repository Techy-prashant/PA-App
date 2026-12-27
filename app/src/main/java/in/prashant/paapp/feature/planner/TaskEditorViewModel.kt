package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

data class TaskEditorUiState(
    val editingTaskId: Long? = null,
    val title: String = "",
    val description: String = "",
    val scheduledDate: LocalDate = LocalDate.now(),
    val scheduledTime: LocalTime? = null,
    val isCompleted: Boolean = false,
    val titleError: String? = null,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
    val isCompletedActionDone: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    private val originalCreatedAt: Long? = null,
) {
    val isEditMode: Boolean get() = editingTaskId != null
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
            titleError = null,
            errorMessage = null,
            isSaving = false,
            isCompletedActionDone = false,
            showDeleteConfirmation = false,
        )
    }

    fun startEdit(task: Task) {
        _uiState.value = TaskEditorUiState(
            editingTaskId = task.id,
            title = task.title,
            description = task.description.orEmpty(),
            scheduledDate = task.scheduledDate,
            scheduledTime = task.scheduledTime,
            isCompleted = task.isCompleted,
            titleError = null,
            errorMessage = null,
            isSaving = false,
            isCompletedActionDone = false,
            showDeleteConfirmation = false,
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
        _uiState.update { it.copy(scheduledDate = date) }
    }

    fun onTimeSelected(time: LocalTime?) {
        _uiState.update { it.copy(scheduledTime = time) }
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

    fun saveTask() {
        val current = _uiState.value
        if (current.isSaving) return

        val trimmedTitle = current.title.trim()
        if (trimmedTitle.isEmpty()) {
            _uiState.update { it.copy(titleError = "Please enter a task title.") }
            return
        }

        _uiState.update { it.copy(isSaving = true, titleError = null, errorMessage = null) }

        viewModelScope.launch {
            runCatching {
                val editingId = current.editingTaskId
                if (editingId == null) {
                    taskRepository.createTask(
                        title = trimmedTitle,
                        description = current.description,
                        scheduledDate = current.scheduledDate,
                        scheduledTime = current.scheduledTime,
                    )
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
                            isCompleted = current.isCompleted,
                            createdAt = createdAt,
                            updatedAt = clock.millis(),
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
