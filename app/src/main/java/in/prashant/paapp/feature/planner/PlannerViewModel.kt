package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

sealed interface PlannerFilter {
    data object All : PlannerFilter
    data class ByDate(val date: LocalDate) : PlannerFilter
}

data class PlannerUiState(
    val weekDays: List<DayChipItem>,
    val weekOffset: Long = 0L,
    val filter: PlannerFilter = PlannerFilter.All,
    val referenceDate: LocalDate = LocalDate.now(),
    val referenceTime: LocalTime = LocalTime.now(),
    val todayTasks: List<ScheduledTaskItem> = emptyList(),
    val upcomingTasks: List<ScheduledTaskItem> = emptyList(),
    val completedTasks: List<ScheduledTaskItem> = emptyList(),
    val skippedTasks: List<ScheduledTaskItem> = emptyList(),
    val filteredTimedTasks: List<ScheduledTaskItem> = emptyList(),
    val filteredUntimedTasks: List<ScheduledTaskItem> = emptyList(),
    val filteredCompletedTasks: List<ScheduledTaskItem> = emptyList(),
    val filteredSkippedTasks: List<ScheduledTaskItem> = emptyList(),
    val totalTaskCount: Int = 0,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val filteredActiveTasks: List<ScheduledTaskItem>
        get() = filteredTimedTasks + filteredUntimedTasks

    val hasTasksInCurrentView: Boolean
        get() = when (filter) {
            PlannerFilter.All -> todayTasks.isNotEmpty() ||
                upcomingTasks.isNotEmpty() ||
                completedTasks.isNotEmpty() ||
                skippedTasks.isNotEmpty()
            is PlannerFilter.ByDate -> filteredTimedTasks.isNotEmpty() ||
                filteredUntimedTasks.isNotEmpty() ||
                filteredCompletedTasks.isNotEmpty() ||
                filteredSkippedTasks.isNotEmpty()
        }
}

class PlannerViewModel(
    private val taskRepository: TaskRepository,
    shellRepository: FoundationShellRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val initialWeekDays: List<DayChipItem> = shellRepository.buildWeekStrip(today)
    private val filterFlow = MutableStateFlow<PlannerFilter>(PlannerFilter.All)
    private val weekOffsetFlow = MutableStateFlow(0L)

    val uiState: StateFlow<PlannerUiState> = combine(
        taskRepository.observeAllTasks(),
        taskRepository.observeAllOccurrences(),
        filterFlow,
        weekOffsetFlow,
    ) { allTasks, allOccurrences, filter, weekOffset ->
        val currentDate = LocalDate.now(clock)
        val currentTime = LocalTime.now(clock)
        val weekDays = buildWeekStrip(currentDate, weekOffset)

        when (filter) {
            PlannerFilter.All -> {
                val expanded = RecurrenceEngine.buildPlannerItems(
                    tasks = allTasks,
                    occurrences = allOccurrences,
                    referenceDate = currentDate,
                    pastDaysWindow = 14L,
                    futureDaysWindow = 30L,
                )
                val active = expanded.filter { it.isActivePending }
                val completed = expanded
                    .filter { it.isCompleted }
                    .sortedByDescending { it.updatedAt }
                val skipped = expanded
                    .filter { it.isSkipped }
                    .sortedByDescending { it.effectiveDate }

                val todayAndOverdue = active.filter { !it.effectiveDate.isAfter(currentDate) }
                val upcoming = active.filter { it.effectiveDate.isAfter(currentDate) }

                PlannerUiState(
                    weekDays = weekDays,
                    weekOffset = weekOffset,
                    filter = filter,
                    referenceDate = currentDate,
                    referenceTime = currentTime,
                    todayTasks = todayAndOverdue,
                    upcomingTasks = upcoming,
                    completedTasks = completed,
                    skippedTasks = skipped,
                    totalTaskCount = active.size + completed.size,
                    isLoading = false,
                    errorMessage = null,
                )
            }

            is PlannerFilter.ByDate -> {
                val dateItems = RecurrenceEngine.expandSchedule(
                    tasks = allTasks,
                    occurrences = allOccurrences,
                    rangeStart = filter.date,
                    rangeEnd = filter.date,
                )
                val active = dateItems.filter { it.isActivePending }
                PlannerUiState(
                    weekDays = weekDays,
                    weekOffset = weekOffset,
                    filter = filter,
                    referenceDate = currentDate,
                    referenceTime = currentTime,
                    filteredTimedTasks = active.filter { it.effectiveTime != null },
                    filteredUntimedTasks = active.filter { it.effectiveTime == null },
                    filteredCompletedTasks = dateItems.filter { it.isCompleted },
                    filteredSkippedTasks = dateItems.filter { it.isSkipped },
                    totalTaskCount = dateItems.size,
                    isLoading = false,
                    errorMessage = null,
                )
            }
        }
    }.catch { error ->
        emit(
            PlannerUiState(
                weekDays = initialWeekDays,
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
            weekDays = initialWeekDays,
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

    fun previousWeek() {
        shiftWeek(-1L)
    }

    fun nextWeek() {
        shiftWeek(1L)
    }

    private fun shiftWeek(delta: Long) {
        val nextOffset = weekOffsetFlow.value + delta
        weekOffsetFlow.value = nextOffset
        val currentFilter = filterFlow.value
        if (currentFilter is PlannerFilter.ByDate) {
            filterFlow.value = PlannerFilter.ByDate(currentFilter.date.plusWeeks(delta))
        }
    }

    fun toggleItemCompletion(item: ScheduledTaskItem) {
        viewModelScope.launch {
            runCatching {
                val targetStatus = if (item.isCompleted || item.isSkipped) {
                    OccurrenceStatus.PENDING
                } else {
                    OccurrenceStatus.COMPLETED
                }
                taskRepository.setOccurrenceStatus(
                    seriesId = item.seriesId,
                    originalDate = item.originalDate,
                    status = targetStatus,
                )
            }
        }
    }

    fun skipOccurrence(item: ScheduledTaskItem) {
        viewModelScope.launch {
            runCatching {
                val target = if (item.isSkipped) OccurrenceStatus.PENDING else OccurrenceStatus.SKIPPED
                taskRepository.setOccurrenceStatus(
                    seriesId = item.seriesId,
                    originalDate = item.originalDate,
                    status = target,
                )
            }
        }
    }

    fun rescheduleOccurrence(
        item: ScheduledTaskItem,
        newDate: LocalDate,
        newTime: LocalTime?,
    ) {
        viewModelScope.launch {
            runCatching {
                taskRepository.rescheduleOccurrence(
                    seriesId = item.seriesId,
                    originalDate = item.originalDate,
                    newDate = newDate,
                    newTime = newTime,
                )
            }
        }
    }

    fun stopFutureOccurrences(item: ScheduledTaskItem) {
        viewModelScope.launch {
            runCatching {
                taskRepository.stopFutureOccurrences(
                    seriesId = item.seriesId,
                    stopAfterDate = item.originalDate.minusDays(1),
                )
            }
        }
    }

    fun deleteSeries(seriesId: Long) {
        viewModelScope.launch {
            runCatching {
                taskRepository.deleteTask(seriesId)
            }
        }
    }

    private fun buildWeekStrip(referenceToday: LocalDate, weekOffset: Long): List<DayChipItem> {
        val monday = referenceToday.with(DayOfWeek.MONDAY).plusWeeks(weekOffset)
        return (0L..6L).map { offset ->
            val date = monday.plusDays(offset)
            DayChipItem(
                date = date,
                dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                dayNumber = date.dayOfMonth.toString(),
                isToday = date == referenceToday,
            )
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
