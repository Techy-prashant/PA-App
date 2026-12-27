package `in`.prashant.paapp.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

data class HomeUiState(
    val greeting: String,
    val dateLabel: String,
    val referenceDate: LocalDate,
    val referenceTime: LocalTime,
    val todayProgressLabel: String,
    val todayProgressFraction: Float,
    val stepsSummary: String,
    val distanceSummary: String,
    val dailyGoalSummary: String,
    val upcomingTasks: List<Task>,
    val remainingUpcomingCount: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class HomeViewModel(
    private val taskRepository: TaskRepository,
    shellRepository: FoundationShellRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val baseSnapshot = shellRepository.getHomeOverview(today)

    val uiState: StateFlow<HomeUiState> = taskRepository.observeAllTasks()
        .map { allTasks ->
            val currentDate = LocalDate.now(clock)
            val currentTime = LocalTime.now(clock)
            val todayTasks = allTasks.filter { it.scheduledDate == currentDate }
            val totalToday = todayTasks.size
            val completedToday = todayTasks.count { it.isCompleted }
            val fraction = if (totalToday == 0) 0f else completedToday.toFloat() / totalToday.toFloat()
            val progressLabel = if (totalToday == 0) {
                "No tasks scheduled for today"
            } else {
                "$completedToday of $totalToday tasks completed today"
            }

            val allUpcoming = allTasks.filterNot { it.isCompleted }
            val previewLimit = 4
            val previewTasks = allUpcoming.take(previewLimit)
            val remaining = (allUpcoming.size - previewTasks.size).coerceAtLeast(0)

            HomeUiState(
                greeting = baseSnapshot.greeting,
                dateLabel = baseSnapshot.dateLabel,
                referenceDate = currentDate,
                referenceTime = currentTime,
                todayProgressLabel = progressLabel,
                todayProgressFraction = fraction,
                stepsSummary = baseSnapshot.stepsSummary,
                distanceSummary = baseSnapshot.distanceSummary,
                dailyGoalSummary = baseSnapshot.dailyGoalSummary,
                upcomingTasks = previewTasks,
                remainingUpcomingCount = remaining,
                isLoading = false,
                errorMessage = null,
            )
        }
        .catch { error ->
            emit(
                HomeUiState(
                    greeting = baseSnapshot.greeting,
                    dateLabel = baseSnapshot.dateLabel,
                    referenceDate = today,
                    referenceTime = LocalTime.now(clock),
                    todayProgressLabel = "No tasks scheduled for today",
                    todayProgressFraction = 0f,
                    stepsSummary = baseSnapshot.stepsSummary,
                    distanceSummary = baseSnapshot.distanceSummary,
                    dailyGoalSummary = baseSnapshot.dailyGoalSummary,
                    upcomingTasks = emptyList(),
                    isLoading = false,
                    errorMessage = error.message ?: "Unable to load today's tasks.",
                ),
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(
                greeting = baseSnapshot.greeting,
                dateLabel = baseSnapshot.dateLabel,
                referenceDate = today,
                referenceTime = LocalTime.now(clock),
                todayProgressLabel = "No tasks scheduled for today",
                todayProgressFraction = 0f,
                stepsSummary = baseSnapshot.stepsSummary,
                distanceSummary = baseSnapshot.distanceSummary,
                dailyGoalSummary = baseSnapshot.dailyGoalSummary,
                upcomingTasks = emptyList(),
                isLoading = true,
            ),
        )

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
                return HomeViewModel(taskRepository, shellRepository) as T
            }
        }
    }
}
