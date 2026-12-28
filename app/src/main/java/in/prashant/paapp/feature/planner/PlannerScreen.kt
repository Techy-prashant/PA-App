package `in`.prashant.paapp.feature.planner

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ResolvedSchedulePrecision
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppIllustratedEmptyState
import `in`.prashant.paapp.core.design.AdaptiveLayoutContainer
import `in`.prashant.paapp.core.design.LocalUse24HourFormat
import `in`.prashant.paapp.core.design.PAAppSectionHeader
import `in`.prashant.paapp.core.design.PAAppSurfaceCard
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.PlannerEmptyIllustration
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.core.design.tabularNumbers
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun PlannerScreen(
    uiState: PlannerUiState,
    onSelectAllFilter: () -> Unit,
    onSelectDateFilter: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onItemClick: (ScheduledTaskItem) -> Unit,
    onToggleItemCompletion: (ScheduledTaskItem) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
    onReminderClick: (Reminder) -> Unit = {},
    onToggleReminderCompleted: (Reminder) -> Unit = {},
    onAlarmClick: (FocusAlarm) -> Unit = {},
    onToggleAlarmEnabled: (FocusAlarm, Boolean) -> Unit = { _, _ -> },
    onSnoozeAlarm: (Long) -> Unit = {},
    onDismissAlarm: (Long) -> Unit = {},
    onViewModeSelected: (PlannerViewMode) -> Unit = {},
    onSelectCalendarDate: (LocalDate) -> Unit = {},
    onShiftCalendarDay: (Long) -> Unit = {},
    onShiftCalendarMonth: (Long) -> Unit = {},
    onEventClick: (CalendarEvent) -> Unit = {},
) {
    val filterRowState = rememberLazyListState()

    LaunchedEffect(uiState.filter, uiState.weekDays) {
        if (uiState.filter is PlannerFilter.ByDate) {
            val idx = uiState.weekDays.indexOfFirst { it.date == uiState.filter.date }
            if (idx >= 0) {
                filterRowState.animateScrollToItem(idx)
            }
        }
    }

    WarmEditorialBackdrop(modifier = modifier) {
        AdaptiveLayoutContainer { adaptive ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = PAAppTheme.spacing.screenHorizontal,
                    end = PAAppTheme.spacing.screenHorizontal,
                    top = PAAppTheme.spacing.md,
                    bottom = bottomContentPadding + PAAppTheme.spacing.md,
                ),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
            ) {
                item(key = "planner_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
                    ) {
                        Text(
                            text = "PLANNER",
                            style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Your schedule",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
                    LiveLocalClockPill()
                }
            }

            item(key = "planner_view_mode_switcher") {
                PlannerViewModeSwitcher(
                    selectedMode = uiState.viewMode,
                    onModeSelected = onViewModeSelected,
                )
            }

            if (uiState.viewMode == PlannerViewMode.LIST) {
            item(key = "planner_filter_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
                ) {
                    AllFilterChip(
                        selected = uiState.filter is PlannerFilter.All,
                        onClick = onSelectAllFilter,
                    )

                    IconButton(
                        onClick = onPreviousWeek,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Previous week",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    LazyRow(
                        state = filterRowState,
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        items(
                            items = uiState.weekDays,
                            key = { it.date.toString() },
                        ) { day ->
                            DaySelectorChip(
                                day = day,
                                selected = uiState.filter is PlannerFilter.ByDate && uiState.filter.date == day.date,
                                onClick = { onSelectDateFilter(day.date) },
                            )
                        }
                    }

                    IconButton(
                        onClick = onNextWeek,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Next week",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            }

            if (uiState.viewMode == PlannerViewMode.DAY) {
                item(key = "planner_day_timeline") {
                    PlannerDayTimelineView(
                        selectedDate = uiState.selectedCalendarDate,
                        today = uiState.referenceDate,
                        nowTime = uiState.referenceTime,
                        events = uiState.calendarEvents,
                        tasksForDate = uiState.tasksForSelectedCalendarDate,
                        onPreviousDay = { onShiftCalendarDay(-1L) },
                        onNextDay = { onShiftCalendarDay(1L) },
                        onEventClick = onEventClick,
                        onTaskClick = onItemClick,
                        onToggleTask = onToggleItemCompletion,
                    )
                }
            } else if (uiState.viewMode == PlannerViewMode.WEEK) {
                item(key = "planner_week_timeline") {
                    val weekStart = uiState.weekDays.firstOrNull()?.date
                        ?: uiState.selectedCalendarDate.with(java.time.DayOfWeek.MONDAY)
                    PlannerWeekTimelineView(
                        weekStart = weekStart,
                        selectedDate = uiState.selectedCalendarDate,
                        today = uiState.referenceDate,
                        nowTime = uiState.referenceTime,
                        events = uiState.calendarEvents,
                        onSelectDate = { d ->
                            onSelectCalendarDate(d)
                            onViewModeSelected(PlannerViewMode.DAY)
                        },
                        onPreviousWeek = onPreviousWeek,
                        onNextWeek = onNextWeek,
                        onEventClick = onEventClick,
                    )
                }
            } else if (uiState.viewMode == PlannerViewMode.MONTH) {
                item(key = "planner_month_calendar") {
                    PlannerMonthCalendarView(
                        displayedMonth = uiState.displayedMonth,
                        selectedDate = uiState.selectedCalendarDate,
                        today = uiState.referenceDate,
                        events = uiState.calendarEvents,
                        tasksForSelectedDate = uiState.tasksForSelectedCalendarDate,
                        taskDatesInMonth = uiState.taskDatesInDisplayedMonth,
                        onPreviousMonth = { onShiftCalendarMonth(-1L) },
                        onNextMonth = { onShiftCalendarMonth(1L) },
                        onSelectDate = onSelectCalendarDate,
                        onEventClick = onEventClick,
                        onTaskClick = onItemClick,
                        onToggleTask = onToggleItemCompletion,
                    )
                }
            } else if (uiState.errorMessage != null) {
                item(key = "planner_error") {
                    PAAppSurfaceCard {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            } else if (!uiState.isLoading && !uiState.hasTasksInCurrentView) {
                item(key = "planner_empty_state") {
                    val emptyMessage = when (val filter = uiState.filter) {
                        PlannerFilter.All -> "No tasks added yet. Tap + in the bar below to create one."
                        is PlannerFilter.ByDate -> {
                            val label = TaskDateTimeUtils.formatDueDate(filter.date, uiState.referenceDate)
                            "No tasks scheduled for $label."
                        }
                    }
                    PAAppIllustratedEmptyState(
                        illustration = { PlannerEmptyIllustration() },
                        title = "Your planner is clear",
                        message = emptyMessage,
                    )
                }
            } else if (!uiState.isLoading) {
                if (adaptive.isTwoPane) {
                    item(key = "planner_two_pane_content") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.lg),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                            ) {
                                when (val filter = uiState.filter) {
                                    PlannerFilter.All -> {
                                        val todayTimed = uiState.todayTasks.filter { it.effectiveTime != null }
                                        val todayUntimed = uiState.todayTasks.filter { it.effectiveTime == null }
                                        TaskColumnSection(
                                            title = if (todayUntimed.isEmpty()) "Today" else "Today · Timed",
                                            items = todayTimed,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                        TaskColumnSection(
                                            title = if (todayTimed.isEmpty()) "Today" else "Today · Any time",
                                            items = todayUntimed,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                        TaskColumnSection(
                                            title = "Upcoming",
                                            items = uiState.upcomingTasks,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                        TaskColumnSection(
                                            title = "Completed",
                                            items = uiState.completedTasks,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                        TaskColumnSection(
                                            title = "Skipped",
                                            items = uiState.skippedTasks,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                    }

                                    is PlannerFilter.ByDate -> {
                                        val dateLabel = TaskDateTimeUtils.formatDueDate(filter.date, uiState.referenceDate)
                                        TaskColumnSection(
                                            title = "$dateLabel · Timed",
                                            items = uiState.filteredTimedTasks,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                        TaskColumnSection(
                                            title = if (uiState.filteredTimedTasks.isEmpty()) dateLabel else "Any time",
                                            items = uiState.filteredUntimedTasks,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                        TaskColumnSection(
                                            title = "Completed",
                                            items = uiState.filteredCompletedTasks,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                        TaskColumnSection(
                                            title = "Skipped",
                                            items = uiState.filteredSkippedTasks,
                                            referenceDate = uiState.referenceDate,
                                            referenceTime = uiState.referenceTime,
                                            onItemClick = onItemClick,
                                            onToggleItemCompletion = onToggleItemCompletion,
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                            ) {
                                when (uiState.filter) {
                                    PlannerFilter.All -> {
                                        ReminderColumnSection(
                                            title = "Reminders",
                                            items = uiState.activeReminders,
                                            referenceDate = uiState.referenceDate,
                                            onReminderClick = onReminderClick,
                                            onToggleCompleted = onToggleReminderCompleted,
                                        )
                                        FocusAlarmColumnSection(
                                            title = "Focus alarms",
                                            items = uiState.focusAlarms,
                                            onAlarmClick = onAlarmClick,
                                            onToggleEnabled = onToggleAlarmEnabled,
                                            onSnoozeAlarm = onSnoozeAlarm,
                                            onDismissAlarm = onDismissAlarm,
                                        )
                                        ReminderColumnSection(
                                            title = "Completed reminders",
                                            items = uiState.completedReminders,
                                            referenceDate = uiState.referenceDate,
                                            onReminderClick = onReminderClick,
                                            onToggleCompleted = onToggleReminderCompleted,
                                        )
                                    }

                                    is PlannerFilter.ByDate -> {
                                        ReminderColumnSection(
                                            title = "Reminders",
                                            items = uiState.filteredReminders,
                                            referenceDate = uiState.referenceDate,
                                            onReminderClick = onReminderClick,
                                            onToggleCompleted = onToggleReminderCompleted,
                                        )
                                        FocusAlarmColumnSection(
                                            title = "Focus alarms",
                                            items = uiState.filteredFocusAlarms,
                                            onAlarmClick = onAlarmClick,
                                            onToggleEnabled = onToggleAlarmEnabled,
                                            onSnoozeAlarm = onSnoozeAlarm,
                                            onDismissAlarm = onDismissAlarm,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                when (val filter = uiState.filter) {
                    PlannerFilter.All -> {
                        val todayTimed = uiState.todayTasks.filter { it.effectiveTime != null }
                        val todayUntimed = uiState.todayTasks.filter { it.effectiveTime == null }
                        taskSection(
                            sectionKey = "today_timed",
                            title = if (todayUntimed.isEmpty()) "Today" else "Today · Timed",
                            items = todayTimed,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                        taskSection(
                            sectionKey = "today_untimed",
                            title = if (todayTimed.isEmpty()) "Today" else "Today · Any time",
                            items = todayUntimed,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                        taskSection(
                            sectionKey = "upcoming",
                            title = "Upcoming",
                            items = uiState.upcomingTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                        reminderSection(
                            sectionKey = "reminders_active",
                            title = "Reminders",
                            items = uiState.activeReminders,
                            referenceDate = uiState.referenceDate,
                            onReminderClick = onReminderClick,
                            onToggleCompleted = onToggleReminderCompleted,
                        )
                        if (uiState.calendarEvents.isNotEmpty()) {
                            item(key = "header_calendar_events_all") {
                                PAAppSectionHeader(
                                    title = "Calendar events",
                                    subtitle = "${uiState.calendarEvents.size} event${if (uiState.calendarEvents.size == 1) "" else "s"}",
                                )
                            }
                            items(
                                items = uiState.calendarEvents,
                                key = { "all_event_${it.id}" },
                            ) { event ->
                                PlannerEventRowCard(
                                    event = event,
                                    referenceDate = uiState.referenceDate,
                                    onClick = { onEventClick(event) },
                                )
                            }
                        }
                        focusAlarmSection(
                            sectionKey = "focus_alarms",
                            title = "Focus alarms",
                            items = uiState.focusAlarms,
                            onAlarmClick = onAlarmClick,
                            onToggleEnabled = onToggleAlarmEnabled,
                            onSnoozeAlarm = onSnoozeAlarm,
                            onDismissAlarm = onDismissAlarm,
                        )
                        taskSection(
                            sectionKey = "completed",
                            title = "Completed",
                            items = uiState.completedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                        reminderSection(
                            sectionKey = "reminders_done",
                            title = "Completed reminders",
                            items = uiState.completedReminders,
                            referenceDate = uiState.referenceDate,
                            onReminderClick = onReminderClick,
                            onToggleCompleted = onToggleReminderCompleted,
                        )
                        taskSection(
                            sectionKey = "skipped",
                            title = "Skipped",
                            items = uiState.skippedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                    }

                    is PlannerFilter.ByDate -> {
                        val dateLabel = TaskDateTimeUtils.formatDueDate(filter.date, uiState.referenceDate)
                        taskSection(
                            sectionKey = "date_timed",
                            title = "$dateLabel · Timed",
                            items = uiState.filteredTimedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                        taskSection(
                            sectionKey = "date_untimed",
                            title = if (uiState.filteredTimedTasks.isEmpty()) dateLabel else "Any time",
                            items = uiState.filteredUntimedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                        reminderSection(
                            sectionKey = "date_reminders",
                            title = "Reminders",
                            items = uiState.filteredReminders,
                            referenceDate = uiState.referenceDate,
                            onReminderClick = onReminderClick,
                            onToggleCompleted = onToggleReminderCompleted,
                        )
                        if (uiState.filteredCalendarEvents.isNotEmpty()) {
                            item(key = "header_calendar_events_date") {
                                PAAppSectionHeader(
                                    title = "Calendar events",
                                    subtitle = "${uiState.filteredCalendarEvents.size} event${if (uiState.filteredCalendarEvents.size == 1) "" else "s"}",
                                )
                            }
                            items(
                                items = uiState.filteredCalendarEvents,
                                key = { "date_event_${it.id}" },
                            ) { event ->
                                PlannerEventRowCard(
                                    event = event,
                                    referenceDate = uiState.referenceDate,
                                    onClick = { onEventClick(event) },
                                )
                            }
                        }
                        focusAlarmSection(
                            sectionKey = "date_alarms",
                            title = "Focus alarms",
                            items = uiState.filteredFocusAlarms,
                            onAlarmClick = onAlarmClick,
                            onToggleEnabled = onToggleAlarmEnabled,
                            onSnoozeAlarm = onSnoozeAlarm,
                            onDismissAlarm = onDismissAlarm,
                        )
                        taskSection(
                            sectionKey = "date_completed",
                            title = "Completed",
                            items = uiState.filteredCompletedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                        taskSection(
                            sectionKey = "date_skipped",
                            title = "Skipped",
                            items = uiState.filteredSkippedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onItemClick = onItemClick,
                            onToggleItemCompletion = onToggleItemCompletion,
                        )
                    }
                }
                }
            }
        }
        }
    }
}

@Composable
private fun TaskColumnSection(
    title: String,
    items: List<ScheduledTaskItem>,
    referenceDate: LocalDate,
    referenceTime: LocalTime,
    onItemClick: (ScheduledTaskItem) -> Unit,
    onToggleItemCompletion: (ScheduledTaskItem) -> Unit,
) {
    if (items.isEmpty()) return
    PAAppSectionHeader(
        title = title,
        subtitle = "${items.size} task${if (items.size == 1) "" else "s"}",
    )
    items.forEach { item ->
        TaskRowCard(
            item = item,
            referenceDate = referenceDate,
            referenceTime = referenceTime,
            onToggleComplete = { onToggleItemCompletion(item) },
            onClick = { onItemClick(item) },
        )
    }
}

@Composable
private fun ReminderColumnSection(
    title: String,
    items: List<ReminderUiItem>,
    referenceDate: LocalDate,
    onReminderClick: (Reminder) -> Unit,
    onToggleCompleted: (Reminder) -> Unit,
) {
    if (items.isEmpty()) return
    PAAppSectionHeader(
        title = title,
        subtitle = "${items.size} reminder${if (items.size == 1) "" else "s"}",
    )
    items.forEach { item ->
        ReminderRowCard(
            item = item,
            referenceDate = referenceDate,
            onToggleCompleted = { onToggleCompleted(item.reminder) },
            onClick = { onReminderClick(item.reminder) },
        )
    }
}

@Composable
private fun FocusAlarmColumnSection(
    title: String,
    items: List<FocusAlarmUiItem>,
    onAlarmClick: (FocusAlarm) -> Unit,
    onToggleEnabled: (FocusAlarm, Boolean) -> Unit,
    onSnoozeAlarm: (Long) -> Unit,
    onDismissAlarm: (Long) -> Unit,
) {
    if (items.isEmpty()) return
    PAAppSectionHeader(
        title = title,
        subtitle = "${items.size} alarm${if (items.size == 1) "" else "s"}",
    )
    items.forEach { item ->
        FocusAlarmRowCard(
            item = item,
            onClick = { onAlarmClick(item.alarm) },
            onToggleEnabled = { enabled -> onToggleEnabled(item.alarm, enabled) },
            onSnoozeAlarm = { onSnoozeAlarm(item.alarm.id) },
            onDismissAlarm = { onDismissAlarm(item.alarm.id) },
        )
    }
}

@Composable
private fun LiveLocalClockPill() {
    val locale = LocalLocale.current.platformLocale
    val is24Hour = LocalUse24HourFormat.current
    var currentTime by remember { mutableStateOf(LocalTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            delay(10_000L)
        }
    }

    val formatter = remember(is24Hour, locale) {
        DateTimeFormatter.ofPattern(
            if (is24Hour) "HH:mm" else "h:mm a",
            locale,
        )
    }
    val formattedTime = remember(currentTime, formatter) {
        currentTime.format(formatter)
    }

    Surface(
        modifier = Modifier.semantics {
            contentDescription = "Local time $formattedTime"
        },
        shape = CircleShape,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
            )
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun LazyListScope.taskSection(
    sectionKey: String,
    title: String,
    items: List<ScheduledTaskItem>,
    referenceDate: LocalDate,
    referenceTime: LocalTime,
    onItemClick: (ScheduledTaskItem) -> Unit,
    onToggleItemCompletion: (ScheduledTaskItem) -> Unit,
) {
    if (items.isEmpty()) return

    item(key = "header_$sectionKey") {
        PAAppSectionHeader(
            title = title,
            subtitle = "${items.size} task${if (items.size == 1) "" else "s"}",
        )
    }

    items(
        items = items,
        key = { "${sectionKey}_${it.stableKey}" },
    ) { item ->
        TaskRowCard(
            item = item,
            referenceDate = referenceDate,
            referenceTime = referenceTime,
            onToggleComplete = { onToggleItemCompletion(item) },
            onClick = { onItemClick(item) },
        )
    }
}

private fun LazyListScope.reminderSection(
    sectionKey: String,
    title: String,
    items: List<ReminderUiItem>,
    referenceDate: LocalDate,
    onReminderClick: (Reminder) -> Unit,
    onToggleCompleted: (Reminder) -> Unit,
) {
    if (items.isEmpty()) return

    item(key = "header_$sectionKey") {
        PAAppSectionHeader(
            title = title,
            subtitle = "${items.size} reminder${if (items.size == 1) "" else "s"}",
        )
    }

    items(
        items = items,
        key = { "${sectionKey}_rem_${it.reminder.id}" },
    ) { item ->
        ReminderRowCard(
            item = item,
            referenceDate = referenceDate,
            onToggleCompleted = { onToggleCompleted(item.reminder) },
            onClick = { onReminderClick(item.reminder) },
        )
    }
}

private fun LazyListScope.focusAlarmSection(
    sectionKey: String,
    title: String,
    items: List<FocusAlarmUiItem>,
    onAlarmClick: (FocusAlarm) -> Unit,
    onToggleEnabled: (FocusAlarm, Boolean) -> Unit,
    onSnoozeAlarm: (Long) -> Unit,
    onDismissAlarm: (Long) -> Unit,
) {
    if (items.isEmpty()) return

    item(key = "header_$sectionKey") {
        PAAppSectionHeader(
            title = title,
            subtitle = "${items.size} alarm${if (items.size == 1) "" else "s"}",
        )
    }

    items(
        items = items,
        key = { "${sectionKey}_alarm_${it.alarm.id}" },
    ) { item ->
        FocusAlarmRowCard(
            item = item,
            onClick = { onAlarmClick(item.alarm) },
            onToggleEnabled = { enabled -> onToggleEnabled(item.alarm, enabled) },
            onSnoozeAlarm = { onSnoozeAlarm(item.alarm.id) },
            onDismissAlarm = { onDismissAlarm(item.alarm.id) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderRowCard(
    item: ReminderUiItem,
    referenceDate: LocalDate,
    onToggleCompleted: () -> Unit,
    onClick: () -> Unit,
) {
    val is24Hour = LocalUse24HourFormat.current
    val reminder = item.reminder
    val dateText = TaskDateTimeUtils.formatDueDate(reminder.scheduledDate, referenceDate)
    val timeText = TaskDateTimeUtils.formatDueTime(reminder.scheduledTime, is24Hour)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAAppTheme.spacing.md, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            IconButton(
                onClick = onToggleCompleted,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = if (reminder.isCompleted) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = if (reminder.isCompleted) {
                        "Reopen ${reminder.title}"
                    } else {
                        "Mark ${reminder.title} done"
                    },
                    tint = if (reminder.isCompleted) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (reminder.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PAAppBadgePill(
                        text = "$dateText · $timeText",
                        containerColor = PAAppTheme.colors.reminderContainer,
                        contentColor = PAAppTheme.colors.onReminderContainer,
                    )
                    if (item.linkedTaskTitle != null) {
                        PAAppBadgePill(
                            text = item.linkedTaskTitle,
                            containerColor = PAAppTheme.colors.subtleSurface,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!reminder.isCompleted) {
                        PAAppBadgePill(
                            text = if (item.isPastDue) ResolvedSchedulePrecision.PAST_DUE.label else item.precision.label,
                            containerColor = if (item.isPastDue) PAAppTheme.colors.alarmContainer else PAAppTheme.colors.subtleSurface,
                            contentColor = if (item.isPastDue) PAAppTheme.colors.onAlarmContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusAlarmRowCard(
    item: FocusAlarmUiItem,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSnoozeAlarm: () -> Unit,
    onDismissAlarm: () -> Unit,
) {
    val alarm = item.alarm
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(
            width = if (alarm.isRinging) 1.5.dp else 1.dp,
            color = if (alarm.isRinging) PAAppTheme.colors.alarmAccent else PAAppTheme.colors.borderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAAppTheme.spacing.md, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = PAAppTheme.colors.alarmContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = PAAppTheme.colors.onAlarmContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val is24Hour = LocalUse24HourFormat.current
                        val nextLabel = remember(alarm, is24Hour) {
                            FocusAlarmScheduleCalculator.formatNextOccurrence(
                                alarm = alarm,
                                now = java.time.ZonedDateTime.now(),
                                is24Hour = is24Hour,
                            )
                        }
                        Text(
                            text = FocusAlarmScheduleCalculator.formatAlarmTime(
                                hour = alarm.hour,
                                minute = alarm.minute,
                                is24Hour = is24Hour,
                            ),
                            style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = alarm.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Switch(
                    checked = alarm.isEnabled,
                    onCheckedChange = onToggleEnabled,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val is24HourPill = LocalUse24HourFormat.current
                val pillOccurrenceLabel = remember(alarm, is24HourPill) {
                    FocusAlarmScheduleCalculator.formatNextOccurrence(
                        alarm = alarm,
                        now = java.time.ZonedDateTime.now(),
                        is24Hour = is24HourPill,
                    )
                }
                PAAppBadgePill(
                    text = pillOccurrenceLabel,
                    containerColor = PAAppTheme.colors.alarmContainer,
                    contentColor = PAAppTheme.colors.onAlarmContainer,
                )
                if (alarm.isRepeating) {
                    PAAppBadgePill(
                        text = RecurrenceEngine.formatWeekdaysSummary(alarm.repeatWeekdays),
                        containerColor = PAAppTheme.colors.subtleSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (alarm.isEnabled && !item.exactAlarmsAllowed) {
                    PAAppBadgePill(
                        text = "Inexact",
                        containerColor = PAAppTheme.colors.subtleSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (alarm.isRinging || alarm.snoozedUntilEpochMillis != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (alarm.isRinging) {
                        TextButton(onClick = onSnoozeAlarm) {
                            Text("Snooze ${alarm.snoozeDurationMinutes}m")
                        }
                    }
                    TextButton(onClick = onDismissAlarm) {
                        Text("Dismiss")
                    }
                }
            }
        }
    }
}

@Composable
private fun AllFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            PAAppTheme.colors.highlight
        } else {
            PAAppTheme.colors.cardSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                PAAppTheme.colors.highlight
            } else {
                PAAppTheme.colors.borderSubtle
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = PAAppTheme.spacing.md,
                vertical = PAAppTheme.spacing.sm,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "All",
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    PAAppTheme.colors.onHighlight
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = "Tasks",
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) {
                    PAAppTheme.colors.onHighlight
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun DaySelectorChip(
    day: DayChipItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            PAAppTheme.colors.highlight
        } else {
            PAAppTheme.colors.cardSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = when {
                selected -> PAAppTheme.colors.highlight
                day.isToday -> MaterialTheme.colorScheme.primary
                else -> PAAppTheme.colors.borderSubtle
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = PAAppTheme.spacing.md,
                vertical = PAAppTheme.spacing.sm,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = day.dayShort,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    PAAppTheme.colors.onHighlight
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = day.dayNumber,
                style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                color = if (selected) {
                    PAAppTheme.colors.onHighlight
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}
