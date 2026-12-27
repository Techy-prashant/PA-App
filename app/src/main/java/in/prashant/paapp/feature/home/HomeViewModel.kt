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
import java.time.Clock
import java.time.LocalDate

data class HomeUiState(
    val greeting: String,
    val dateLabel: String,
    val todayProgressLabel: String,
    val todayProgressFraction: Float,
    val stepsSummary: String,
    val distanceSummary: String,
    val dailyGoalSummary: String,
    val upcomingTasks: List<Task>,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class HomeViewModel(
    taskRepository: TaskRepository,
    shellRepository: FoundationShellRepository,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val baseSnapshot = shellRepository.getHomeOverview(today)

    val uiState: StateFlow<HomeUiState> = taskRepository.observeTasksForDate(today)
        .map { tasks ->
            val total = tasks.size
            val completed = tasks.count { it.isCompleted }
            val fraction = if (total == 0) 0f else completed.toFloat() / total.toFloat()
            val progressLabel = "$completed of $total scheduled items completed"
            HomeUiState(
                greeting = baseSnapshot.greeting,
                dateLabel = baseSnapshot.dateLabel,
                todayProgressLabel = progressLabel,
                todayProgressFraction = fraction,
                stepsSummary = baseSnapshot.stepsSummary,
                distanceSummary = baseSnapshot.distanceSummary,
                dailyGoalSummary = baseSnapshot.dailyGoalSummary,
                upcomingTasks = tasks.filterNot { it.isCompleted },
                isLoading = false,
                errorMessage = null,
            )
        }
        .catch { error ->
            emit(
                HomeUiState(
                    greeting = baseSnapshot.greeting,
                    dateLabel = baseSnapshot.dateLabel,
                    todayProgressLabel = baseSnapshot.todayProgressLabel,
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
                todayProgressLabel = baseSnapshot.todayProgressLabel,
                todayProgressFraction = 0f,
                stepsSummary = baseSnapshot.stepsSummary,
                distanceSummary = baseSnapshot.distanceSummary,
                dailyGoalSummary = baseSnapshot.dailyGoalSummary,
                upcomingTasks = emptyList(),
                isLoading = true,
            ),
        )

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
