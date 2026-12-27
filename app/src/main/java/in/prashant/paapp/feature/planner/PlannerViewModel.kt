package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate

data class PlannerUiState(
    val weekDays: List<DayChipItem>,
    val selectedDate: LocalDate,
    val tasks: List<Task>,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class PlannerViewModel(
    private val taskRepository: TaskRepository,
    shellRepository: FoundationShellRepository,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val weekDays: List<DayChipItem> = shellRepository.buildWeekStrip(today)
    private val selectedDateFlow = MutableStateFlow(today)

    val uiState: StateFlow<PlannerUiState> = selectedDateFlow
        .flatMapLatest { date ->
            taskRepository.observeTasksForDate(date)
                .map { tasks ->
                    PlannerUiState(
                        weekDays = weekDays,
                        selectedDate = date,
                        tasks = tasks,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                .catch { error ->
                    emit(
                        PlannerUiState(
                            weekDays = weekDays,
                            selectedDate = date,
                            tasks = emptyList(),
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to load tasks.",
                        ),
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PlannerUiState(
                weekDays = weekDays,
                selectedDate = today,
                tasks = emptyList(),
                isLoading = true,
            ),
        )

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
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
