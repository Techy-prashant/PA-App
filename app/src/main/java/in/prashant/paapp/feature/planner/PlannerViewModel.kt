package `in`.prashant.paapp.feature.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderScheduleCalculator
import `in`.prashant.paapp.core.data.model.ResolvedSchedulePrecision
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.repository.CalendarEventRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.ReminderRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import `in`.prashant.paapp.core.scheduling.NoOpReminderAlarmScheduler
import `in`.prashant.paapp.core.scheduling.ReminderAlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

data class ReminderUiItem(
    val reminder: Reminder,
    val linkedTaskTitle: String?,
    val precision: ResolvedSchedulePrecision,
    val isPastDue: Boolean,
)

data class FocusAlarmUiItem(
    val alarm: FocusAlarm,
    val nextOccurrenceLabel: String,
    val exactAlarmsAllowed: Boolean,
)

sealed interface PlannerFilter {
    data object All : PlannerFilter
    data class ByDate(val date: LocalDate) : PlannerFilter
}

data class PlannerUiState(
    val weekDays: List<DayChipItem>,
    val weekOffset: Long = 0L,
    val filter: PlannerFilter = PlannerFilter.All,
    val viewMode: PlannerViewMode = PlannerViewMode.LIST,
    val selectedCalendarDate: LocalDate = LocalDate.now(),
    val displayedMonth: YearMonth = YearMonth.now(),
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val filteredCalendarEvents: List<CalendarEvent> = emptyList(),
    val tasksForSelectedCalendarDate: List<ScheduledTaskItem> = emptyList(),
    val taskDatesInDisplayedMonth: Set<LocalDate> = emptySet(),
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
    val activeReminders: List<ReminderUiItem> = emptyList(),
    val completedReminders: List<ReminderUiItem> = emptyList(),
    val filteredReminders: List<ReminderUiItem> = emptyList(),
    val focusAlarms: List<FocusAlarmUiItem> = emptyList(),
    val filteredFocusAlarms: List<FocusAlarmUiItem> = emptyList(),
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
                skippedTasks.isNotEmpty() ||
                activeReminders.isNotEmpty() ||
                completedReminders.isNotEmpty() ||
                focusAlarms.isNotEmpty() ||
                calendarEvents.isNotEmpty()
            is PlannerFilter.ByDate -> filteredTimedTasks.isNotEmpty() ||
                filteredUntimedTasks.isNotEmpty() ||
                filteredCompletedTasks.isNotEmpty() ||
                filteredSkippedTasks.isNotEmpty() ||
                filteredReminders.isNotEmpty() ||
                filteredFocusAlarms.isNotEmpty() ||
                filteredCalendarEvents.isNotEmpty()
        }
}

class PlannerViewModel(
    private val taskRepository: TaskRepository,
    shellRepository: FoundationShellRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val reminderRepository: ReminderRepository? = null,
    private val focusAlarmRepository: FocusAlarmRepository? = null,
    private val scheduler: ReminderAlarmScheduler = NoOpReminderAlarmScheduler,
    private val calendarEventRepository: CalendarEventRepository? = null,
) : ViewModel() {

    private val today: LocalDate = LocalDate.now(clock)
    private val initialWeekDays: List<DayChipItem> = shellRepository.buildWeekStrip(today)
    private val filterFlow = MutableStateFlow<PlannerFilter>(PlannerFilter.All)
    private val weekOffsetFlow = MutableStateFlow(0L)
    private val viewModeFlow = MutableStateFlow(PlannerViewMode.LIST)
    private val selectedCalendarDateFlow = MutableStateFlow(today)
    private val displayedMonthFlow = MutableStateFlow(YearMonth.from(today))

    private val taskTupleFlow = combine(
        taskRepository.observeAllTasks(),
        taskRepository.observeAllOccurrences(),
    ) { tasks, occurrences -> tasks to occurrences }

    private val alertsTupleFlow = combine(
        reminderRepository?.observeAllReminders() ?: flowOf(emptyList()),
        focusAlarmRepository?.observeAllAlarms() ?: flowOf(emptyList()),
        calendarEventRepository?.observeAllEvents() ?: flowOf(emptyList()),
    ) { reminders, alarms, events -> Triple(reminders, alarms, events) }

    private val calendarUiStateFlow = combine(
        viewModeFlow,
        selectedCalendarDateFlow,
        displayedMonthFlow,
    ) { mode, selectedDate, displayedMonth -> Triple(mode, selectedDate, displayedMonth) }

    val uiState: StateFlow<PlannerUiState> = combine(
        taskTupleFlow,
        alertsTupleFlow,
        filterFlow,
        weekOffsetFlow,
        calendarUiStateFlow,
    ) { (allTasks, allOccurrences), (allReminders, allAlarms, allEvents), filter, weekOffset, (viewMode, selectedCalDate, displayedMonth) ->
        val currentDate = LocalDate.now(clock)
        val currentTime = LocalTime.now(clock)
        val nowZoned = ZonedDateTime.now(clock)
        val nowMillis = clock.millis()
        val exactAllowed = scheduler.canScheduleExactAlarms()
        val taskTitlesById = allTasks.associate { it.id to it.title }
        val weekDays = buildWeekStrip(currentDate, weekOffset)

        val monthTasksExpanded = RecurrenceEngine.expandSchedule(
            tasks = allTasks,
            occurrences = allOccurrences,
            rangeStart = displayedMonth.atDay(1),
            rangeEnd = displayedMonth.atEndOfMonth(),
        )
        val taskDatesInMonth = monthTasksExpanded.map { it.effectiveDate }.toSet()
        val selectedDateTasks = RecurrenceEngine.expandSchedule(
            tasks = allTasks,
            occurrences = allOccurrences,
            rangeStart = selectedCalDate,
            rangeEnd = selectedCalDate,
        )

        val reminderUiItems = allReminders.map { rem ->
            ReminderUiItem(
                reminder = rem,
                linkedTaskTitle = rem.linkedTaskId?.let { id -> taskTitlesById[id] },
                precision = ReminderScheduleCalculator.resolvePrecision(
                    reminder = rem,
                    exactAlarmsAllowed = exactAllowed,
                    nowMillis = nowMillis,
                    zoneId = clock.zone,
                ),
                isPastDue = ReminderScheduleCalculator.isPastDue(rem, nowMillis, clock.zone),
            )
        }
        val activeReminders = reminderUiItems.filter { !it.reminder.isCompleted }
        val completedReminders = reminderUiItems
            .filter { it.reminder.isCompleted }
            .sortedByDescending { it.reminder.updatedAt }

        val alarmUiItems = allAlarms.map { alarm ->
            FocusAlarmUiItem(
                alarm = alarm,
                nextOccurrenceLabel = FocusAlarmScheduleCalculator.formatNextOccurrence(alarm, nowZoned),
                exactAlarmsAllowed = exactAllowed,
            )
        }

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
                    viewMode = viewMode,
                    selectedCalendarDate = selectedCalDate,
                    displayedMonth = displayedMonth,
                    calendarEvents = allEvents,
                    filteredCalendarEvents = allEvents.filter { it.occursOn(currentDate) },
                    tasksForSelectedCalendarDate = selectedDateTasks,
                    taskDatesInDisplayedMonth = taskDatesInMonth,
                    referenceDate = currentDate,
                    referenceTime = currentTime,
                    todayTasks = todayAndOverdue,
                    upcomingTasks = upcoming,
                    completedTasks = completed,
                    skippedTasks = skipped,
                    activeReminders = activeReminders,
                    completedReminders = completedReminders,
                    focusAlarms = alarmUiItems,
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
                val dateReminders = reminderUiItems.filter { it.reminder.scheduledDate == filter.date }
                val dateAlarms = alarmUiItems.filter { item ->
                    val nextDate = FocusAlarmScheduleCalculator.nextTriggerDateTime(item.alarm, nowZoned)?.toLocalDate()
                    (item.alarm.isRepeating && filter.date.dayOfWeek in item.alarm.repeatWeekdays) ||
                        nextDate == filter.date
                }
                PlannerUiState(
                    weekDays = weekDays,
                    weekOffset = weekOffset,
                    filter = filter,
                    viewMode = viewMode,
                    selectedCalendarDate = selectedCalDate,
                    displayedMonth = displayedMonth,
                    calendarEvents = allEvents,
                    filteredCalendarEvents = allEvents.filter { it.occursOn(filter.date) },
                    tasksForSelectedCalendarDate = selectedDateTasks,
                    taskDatesInDisplayedMonth = taskDatesInMonth,
                    referenceDate = currentDate,
                    referenceTime = currentTime,
                    filteredTimedTasks = active.filter { it.effectiveTime != null },
                    filteredUntimedTasks = active.filter { it.effectiveTime == null },
                    filteredCompletedTasks = dateItems.filter { it.isCompleted },
                    filteredSkippedTasks = dateItems.filter { it.isSkipped },
                    filteredReminders = dateReminders,
                    filteredFocusAlarms = dateAlarms,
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
        selectedCalendarDateFlow.value = date
        displayedMonthFlow.value = YearMonth.from(date)
    }

    fun setViewMode(mode: PlannerViewMode) {
        viewModeFlow.value = mode
    }

    fun selectCalendarDate(date: LocalDate) {
        selectedCalendarDateFlow.value = date
        displayedMonthFlow.value = YearMonth.from(date)
    }

    fun shiftCalendarDay(days: Long) {
        val next = selectedCalendarDateFlow.value.plusDays(days)
        selectedCalendarDateFlow.value = next
        displayedMonthFlow.value = YearMonth.from(next)
    }

    fun shiftCalendarMonth(months: Long) {
        displayedMonthFlow.value = displayedMonthFlow.value.plusMonths(months)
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
        val nextCalDate = selectedCalendarDateFlow.value.plusWeeks(delta)
        selectedCalendarDateFlow.value = nextCalDate
        displayedMonthFlow.value = YearMonth.from(nextCalDate)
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

    fun toggleReminderCompleted(reminder: Reminder) {
        val repo = reminderRepository ?: return
        viewModelScope.launch {
            runCatching {
                repo.setReminderCompleted(
                    reminderId = reminder.id,
                    completed = !reminder.isCompleted,
                )
            }
        }
    }

    fun toggleAlarmEnabled(alarm: FocusAlarm, enabled: Boolean) {
        val repo = focusAlarmRepository ?: return
        viewModelScope.launch {
            runCatching {
                repo.setAlarmEnabled(alarmId = alarm.id, enabled = enabled)
            }
        }
    }

    fun snoozeAlarm(alarmId: Long) {
        val repo = focusAlarmRepository ?: return
        viewModelScope.launch {
            runCatching {
                repo.snoozeAlarm(alarmId)
            }
        }
    }

    fun dismissAlarm(alarmId: Long) {
        val repo = focusAlarmRepository ?: return
        viewModelScope.launch {
            runCatching {
                repo.dismissAlarm(alarmId)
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
            reminderRepository: ReminderRepository,
            focusAlarmRepository: FocusAlarmRepository,
            scheduler: ReminderAlarmScheduler,
            calendarEventRepository: CalendarEventRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PlannerViewModel(
                    taskRepository = taskRepository,
                    shellRepository = shellRepository,
                    reminderRepository = reminderRepository,
                    focusAlarmRepository = focusAlarmRepository,
                    scheduler = scheduler,
                    calendarEventRepository = calendarEventRepository,
                ) as T
            }
        }
    }
}
