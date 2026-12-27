package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

sealed interface PlannerFilter {
    data object All : PlannerFilter
    data class ByDate(val date: LocalDate) : PlannerFilter
}

data class PlannerUiState(
    val weekDays: List<DayChipItem>,
    val filter: PlannerFilter = PlannerFilter.All,
    val referenceDate: LocalDate = LocalDate.now(),
    val referenceTime: LocalTime = LocalTime.now(),
    val todayTasks: List<Task> = emptyList(),
    val upcomingTasks: List<Task> = emptyList(),
    val completedTasks: List<Task> = emptyList(),
    val filteredActiveTasks: List<Task> = emptyList(),
    val filteredCompletedTasks: List<Task> = emptyList(),
    val totalTaskCount: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasTasksInCurrentView: Boolean
        get() = when (filter) {
            PlannerFilter.All -> todayTasks.isNotEmpty() || upcomingTasks.isNotEmpty() || completedTasks.isNotEmpty()
            is PlannerFilter.ByDate -> filteredActiveTasks.isNotEmpty() || filteredCompletedTasks.isNotEmpty()
        }
}

class PlannerViewModel(
    private val taskRepository: TaskRepository,
    shellRepository: FoundationShellRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val weekDays: List<DayChipItem> = shellRepository.buildWeekStrip(today)
    private val filterFlow = MutableStateFlow<PlannerFilter>(PlannerFilter.All)

    val uiState: StateFlow<PlannerUiState> = combine(
        taskRepository.observeAllTasks(),
        filterFlow,
    ) { allTasks, filter ->
        val currentDate = LocalDate.now(clock)
        val currentTime = LocalTime.now(clock)

        when (filter) {
            PlannerFilter.All -> {
                val active = allTasks.filterNot { it.isCompleted }
                val completed = allTasks
                    .filter { it.isCompleted }
                    .sortedByDescending { it.updatedAt }
                val todayAndOverdue = active.filter { !it.scheduledDate.isAfter(currentDate) }
                val upcoming = active.filter { it.scheduledDate.isAfter(currentDate) }

                PlannerUiState(
                    weekDays = weekDays,
                    filter = filter,
                    referenceDate = currentDate,
                    referenceTime = currentTime,
                    todayTasks = todayAndOverdue,
                    upcomingTasks = upcoming,
                    completedTasks = completed,
                    totalTaskCount = allTasks.size,
                    isLoading = false,
                    errorMessage = null,
                )
            }

            is PlannerFilter.ByDate -> {
                val matching = allTasks.filter { it.scheduledDate == filter.date }
                PlannerUiState(
                    weekDays = weekDays,
                    filter = filter,
                    referenceDate = currentDate,
                    referenceTime = currentTime,
                    filteredActiveTasks = matching.filterNot { it.isCompleted },
                    filteredCompletedTasks = matching.filter { it.isCompleted },
                    totalTaskCount = allTasks.size,
                    isLoading = false,
                    errorMessage = null,
                )
            }
        }
    }.catch { error ->
        emit(
            PlannerUiState(
                weekDays = weekDays,
                filter = filterFlow.value,
                referenceDate = today,
                referenceTime = LocalTime.now(clock),
                isLoading = false,
                errorMessage = error.message ?: "Unable to load tasks.",
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlannerUiState(
            weekDays = weekDays,
            filter = PlannerFilter.All,
            referenceDate = today,
            referenceTime = LocalTime.now(clock),
            isLoading = true,
        ),
    )

    fun selectAllFilter() {
        filterFlow.value = PlannerFilter.All
    }

    fun selectDateFilter(date: LocalDate) {
        filterFlow.value = PlannerFilter.ByDate(date)
    }

    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch {
            runCatching {
                taskRepository.setTaskCompleted(task.id, !task.isCompleted)
            }
        }
    }

    companion object {
        fun provideFactory(
            taskRepository: TaskRepository,
            shellRepository: FoundationShellRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PlannerViewModel(taskRepository, shellRepository) as T
            }
        }
    }
}
