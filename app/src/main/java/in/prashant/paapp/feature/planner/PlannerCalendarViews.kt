package `in`.prashant.paapp.feature.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.CalendarOverlapLayoutEngine
import `in`.prashant.paapp.core.data.model.PositionedCalendarEvent
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.design.LocalUse24HourFormat
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

enum class PlannerViewMode(val label: String) {
    LIST("List"),
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
}

@Composable
fun PlannerViewModeSwitcher(
    selectedMode: PlannerViewMode,
    onModeSelected: (PlannerViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = PAAppTheme.colors.subtleSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PlannerViewMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable { onModeSelected(mode) },
                    shape = CircleShape,
                    color = if (selected) PAAppTheme.colors.highlight else Color.Transparent,
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PlannerEventRowCard(
    event: CalendarEvent,
    referenceDate: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val is24Hour = LocalUse24HourFormat.current
    val accent = event.color.composeColor(dark)
    val startText = TaskDateTimeUtils.formatDueTime(event.startTime, is24Hour)
    val endText = TaskDateTimeUtils.formatDueTime(event.endTime, is24Hour)
    val dateLabel = TaskDateTimeUtils.formatDueDate(event.startDate, referenceDate)

    Surface(
        modifier = modifier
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
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "$dateLabel · $startText–$endText",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (event.reminderEnabled) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Reminder enabled",
                            tint = accent,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    if (!event.optionalLink.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Has link",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            PAAppBadgePill(
                text = event.category.label,
                containerColor = accent.copy(alpha = 0.16f),
                contentColor = if (dark) accent else event.color.onChipLight(accent),
            )
        }
    }
}

/**
 * Scrollable Google Calendar-style Day Timeline with side-by-side overlapping columns,
 * hour labels, current-time indicator, and a separate task strip so tasks remain distinct.
 */
@Composable
fun PlannerDayTimelineView(
    selectedDate: LocalDate,
    today: LocalDate,
    nowTime: LocalTime,
    events: List<CalendarEvent>,
    tasksForDate: List<ScheduledTaskItem>,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onTaskClick: (ScheduledTaskItem) -> Unit,
    onToggleTask: (ScheduledTaskItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val is24Hour = LocalUse24HourFormat.current
    val dark = isSystemInDarkTheme()
    val locale = LocalLocale.current.platformLocale
    val hourHeight = 60.dp
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    val positioned = remember(events, selectedDate) {
        CalendarOverlapLayoutEngine.layoutForDay(events, selectedDate)
    }

    LaunchedEffect(selectedDate, positioned.size) {
        val targetHour = when {
            positioned.isNotEmpty() -> (positioned.minOf { it.startMinutesOfDay } / 60 - 1).coerceIn(0, 18)
            selectedDate == today -> (nowTime.hour - 1).coerceIn(0, 18)
            else -> 7
        }
        val px = with(density) { (hourHeight * targetHour).roundToPx() }
        scrollState.scrollTo(px)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
    ) {
        // Date header + prev/next controls
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPreviousDay) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous day")
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = selectedDate.format(DateTimeFormatter.ofPattern("EEEE", locale)),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedDate == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = selectedDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", locale)),
                        style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = onNextDay) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next day")
                }
            }
        }

        // Distinct task lane (tasks stay separate from timed calendar blocks)
        if (tasksForDate.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = PAAppTheme.colors.subtleSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "TASKS · ${tasksForDate.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    tasksForDate.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onTaskClick(item) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (item.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (item.isCompleted) "Reopen task" else "Complete task",
                                tint = if (item.isCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable { onToggleTask(item) },
                            )
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            item.effectiveTime?.let { t ->
                                Text(
                                    text = TaskDateTimeUtils.formatDueTime(t, is24Hour),
                                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 24-hour scrollable timeline
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(end = 10.dp, top = 8.dp, bottom = 16.dp),
            ) {
                val totalHeight = hourHeight * 24
                val gutterWidth = 54.dp

                // Hour lines + labels
                Column(modifier = Modifier.fillMaxWidth()) {
                    for (hour in 0..23) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(hourHeight),
                        ) {
                            Text(
                                text = formatHourLabel(hour, is24Hour),
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .width(gutterWidth - 6.dp)
                                    .padding(start = 6.dp),
                            )
                            HorizontalDivider(
                                modifier = Modifier
                                    .padding(start = gutterWidth)
                                    .padding(top = 6.dp),
                                thickness = 0.75.dp,
                                color = PAAppTheme.colors.borderSubtle.copy(alpha = 0.65f),
                            )
                        }
                    }
                }

                // Event overlay with deterministic overlap columns
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalHeight)
                        .padding(start = gutterWidth + 2.dp, top = 6.dp),
                ) {
                    val colGap = 4.dp
                    val areaWidth = maxWidth

                    positioned.forEach { block ->
                        val colWidth = (areaWidth - colGap * (block.totalColumns - 1)) / block.totalColumns
                        val xOffset = (colWidth + colGap) * block.columnIndex
                        val yOffset = hourHeight * (block.startMinutesOfDay / 60f)
                        val blockHeight = (hourHeight * (block.durationMinutesOnDay / 60f)).coerceAtLeast(26.dp)

                        TimelineEventBlock(
                            positioned = block,
                            dark = dark,
                            is24Hour = is24Hour,
                            modifier = Modifier
                                .offset(x = xOffset, y = yOffset)
                                .width(colWidth)
                                .height(blockHeight),
                            onClick = { onEventClick(block.event) },
                        )
                    }

                    // Current-time indicator line when viewing today
                    if (selectedDate == today) {
                        val nowMinutes = nowTime.hour * 60 + nowTime.minute
                        val nowY = hourHeight * (nowMinutes / 60f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .offset(y = nowY - 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(PAAppTheme.colors.alarmAccent),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(2.dp)
                                    .background(PAAppTheme.colors.alarmAccent),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineEventBlock(
    positioned: PositionedCalendarEvent,
    dark: Boolean,
    is24Hour: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = positioned.event.color.composeColor(dark)
    val textColor = positioned.event.color.onBlockColor(dark)
    val startStr = TaskDateTimeUtils.formatDueTime(positioned.event.startTime, is24Hour)
    val endStr = TaskDateTimeUtils.formatDueTime(positioned.event.endTime, is24Hour)

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "${positioned.event.title}, $startStr to $endStr"
            },
        shape = RoundedCornerShape(10.dp),
        color = bgColor.copy(alpha = if (dark) 0.90f else 0.94f),
        border = BorderStroke(1.dp, bgColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = positioned.event.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = if (positioned.durationMinutesOnDay >= 50) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (positioned.durationMinutesOnDay >= 40) {
                Text(
                    text = if (positioned.isContinuationFromPreviousDay) {
                        "Cont. · $endStr"
                    } else {
                        "$startStr–$endStr"
                    },
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = textColor.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Scrollable Week grid showing all 7 days with distinct colored blocks and overlap columns.
 */
@Composable
fun PlannerWeekTimelineView(
    weekStart: LocalDate,
    selectedDate: LocalDate,
    today: LocalDate,
    nowTime: LocalTime,
    events: List<CalendarEvent>,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val is24Hour = LocalUse24HourFormat.current
    val dark = isSystemInDarkTheme()
    val locale = LocalLocale.current.platformLocale
    val hourHeight = 46.dp
    val gutterWidth = 44.dp
    val dayColWidth = 76.dp
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val density = LocalDensity.current
    val days = remember(weekStart) { (0L..6L).map { weekStart.plusDays(it) } }

    LaunchedEffect(weekStart) {
        val targetHour = (nowTime.hour - 1).coerceIn(0, 16)
        verticalScroll.scrollTo(with(density) { (hourHeight * targetHour).roundToPx() })
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Week nav header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPreviousWeek) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous week")
                }
                val end = weekStart.plusDays(6)
                Text(
                    text = "${weekStart.format(DateTimeFormatter.ofPattern("MMM d", locale))} – ${end.format(DateTimeFormatter.ofPattern("MMM d", locale))}",
                    style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onNextWeek) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next week")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(horizontalScroll),
            ) {
                Column {
                    // Sticky day headers
                    Row(modifier = Modifier.padding(start = gutterWidth)) {
                        days.forEach { date ->
                            val isToday = date == today
                            val isSelected = date == selectedDate
                            Column(
                                modifier = Modifier
                                    .width(dayColWidth)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            isSelected -> PAAppTheme.colors.highlight
                                            isToday -> PAAppTheme.colors.subtleSurface
                                            else -> Color.Transparent
                                        },
                                    )
                                    .clickable { onSelectDate(date) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                                    color = if (isSelected) PAAppTheme.colors.onHighlight else if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = PAAppTheme.colors.borderSubtle, thickness = 0.75.dp)

                    // Scrollable week grid body
                    Box(
                        modifier = Modifier
                            .height(440.dp)
                            .verticalScroll(verticalScroll),
                    ) {
                        val totalWidth = gutterWidth + dayColWidth * 7
                        val totalHeight = hourHeight * 24
                        Box(
                            modifier = Modifier
                                .width(totalWidth)
                                .height(totalHeight),
                        ) {
                            for (hour in 0..23) {
                                val y = hourHeight * hour
                                Text(
                                    text = formatHourLabel(hour, is24Hour),
                                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .offset(x = 4.dp, y = y)
                                        .width(gutterWidth - 6.dp),
                                )
                                HorizontalDivider(
                                    modifier = Modifier
                                        .padding(start = gutterWidth)
                                        .offset(y = y + 6.dp)
                                        .width(dayColWidth * 7),
                                    thickness = 0.5.dp,
                                    color = PAAppTheme.colors.borderSubtle.copy(alpha = 0.6f),
                                )
                            }

                            days.forEachIndexed { dayIndex, date ->
                                val dayEvents = remember(events, date) {
                                    CalendarOverlapLayoutEngine.layoutForDay(events, date)
                                }
                                val colLeft = gutterWidth + dayColWidth * dayIndex
                                Box(
                                    modifier = Modifier
                                        .offset(x = colLeft, y = 6.dp)
                                        .width(dayColWidth)
                                        .height(totalHeight),
                                ) {
                                    // Subtle vertical day divider
                                    Box(
                                        modifier = Modifier
                                            .width(0.5.dp)
                                            .fillMaxHeight()
                                            .background(PAAppTheme.colors.borderSubtle.copy(alpha = 0.45f)),
                                    )
                                    val usableWidth = dayColWidth - 4.dp
                                    dayEvents.forEach { block ->
                                        val w = usableWidth / block.totalColumns
                                        val x = 2.dp + w * block.columnIndex
                                        val y = hourHeight * (block.startMinutesOfDay / 60f)
                                        val h = (hourHeight * (block.durationMinutesOnDay / 60f)).coerceAtLeast(22.dp)
                                        Surface(
                                            modifier = Modifier
                                                .offset(x = x, y = y)
                                                .width(w - 1.dp)
                                                .height(h)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { onEventClick(block.event) },
                                            shape = RoundedCornerShape(6.dp),
                                            color = block.event.color.composeColor(dark),
                                        ) {
                                            Text(
                                                text = block.event.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = block.event.color.onBlockColor(dark),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
                                            )
                                        }
                                    }

                                    if (date == today) {
                                        val nowY = hourHeight * ((nowTime.hour * 60 + nowTime.minute) / 60f)
                                        Box(
                                            modifier = Modifier
                                                .offset(y = nowY)
                                                .fillMaxWidth()
                                                .height(2.dp)
                                                .background(PAAppTheme.colors.alarmAccent),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full Month Calendar View with dot indicators for events/tasks and selected-day agenda below.
 */
@Composable
fun PlannerMonthCalendarView(
    displayedMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    events: List<CalendarEvent>,
    tasksForSelectedDate: List<ScheduledTaskItem>,
    taskDatesInMonth: Set<LocalDate>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onTaskClick: (ScheduledTaskItem) -> Unit,
    onToggleTask: (ScheduledTaskItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSystemInDarkTheme()
    val locale = LocalLocale.current.platformLocale
    val monthFormatter = remember(locale) { DateTimeFormatter.ofPattern("MMMM yyyy", locale) }
    val dayHeaders = remember(locale) { DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW, locale) } }

    val firstOfMonth = displayedMonth.atDay(1)
    val leadingBlanks = (firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
    val daysInMonth = displayedMonth.lengthOfMonth()
    val rowCount = ((leadingBlanks + daysInMonth + 6) / 7)

    val eventColorsByDate = remember(events, displayedMonth) {
        val start = displayedMonth.atDay(1)
        val end = displayedMonth.atEndOfMonth()
        val map = mutableMapOf<LocalDate, MutableList<CalendarEventColor>>()
        events.forEach { ev ->
            var cursor = if (ev.startDate.isBefore(start)) start else ev.startDate
            val stop = if (ev.endDate.isAfter(end)) end else ev.endDate
            while (!cursor.isAfter(stop)) {
                map.getOrPut(cursor) { mutableListOf() }.add(ev.color)
                cursor = cursor.plusDays(1)
            }
        }
        map
    }

    val selectedDayEvents = remember(events, selectedDate) {
        events.filter { it.occursOn(selectedDate) }
            .sortedBy { it.startTime }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
        ) {
            Column(
                modifier = Modifier.padding(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onPreviousMonth) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                    }
                    Text(
                        text = displayedMonth.format(monthFormatter),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    dayHeaders.forEach { h ->
                        Text(
                            text = h,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                for (row in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        for (col in 0..6) {
                            val dayNum = row * 7 + col - leadingBlanks + 1
                            if (dayNum in 1..daysInMonth) {
                                val cellDate = displayedMonth.atDay(dayNum)
                                val isSelected = cellDate == selectedDate
                                val isToday = cellDate == today
                                val dotColors = eventColorsByDate[cellDate].orEmpty().take(3)
                                val hasTask = cellDate in taskDatesInMonth

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.95f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> PAAppTheme.colors.highlight
                                                isToday -> PAAppTheme.colors.subtleSurface
                                                else -> Color.Transparent
                                            },
                                        )
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { onSelectDate(cellDate) }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isSelected -> PAAppTheme.colors.onHighlight
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        dotColors.forEach { c ->
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(c.composeColor(dark)),
                                            )
                                        }
                                        if (hasTask && dotColors.size < 3) {
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)),
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Selected day agenda below the month grid
        Text(
            text = TaskDateTimeUtils.formatDueDate(selectedDate, today),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (selectedDayEvents.isEmpty() && tasksForSelectedDate.isEmpty()) {
            Text(
                text = "Nothing scheduled for this date. Tap + below to add a calendar event or task.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            selectedDayEvents.forEach { ev ->
                PlannerEventRowCard(
                    event = ev,
                    referenceDate = today,
                    onClick = { onEventClick(ev) },
                )
            }
            tasksForSelectedDate.forEach { taskItem ->
                TaskRowCard(
                    item = taskItem,
                    referenceDate = today,
                    referenceTime = LocalTime.now(),
                    onToggleComplete = { onToggleTask(taskItem) },
                    onClick = { onTaskClick(taskItem) },
                )
            }
        }
    }
}

private fun formatHourLabel(hour: Int, is24Hour: Boolean): String = when {
    is24Hour -> "%02d:00".format(hour)
    hour == 0 -> "12 AM"
    hour < 12 -> "$hour AM"
    hour == 12 -> "12 PM"
    else -> "${hour - 12} PM"
}

fun CalendarEventColor.composeColor(dark: Boolean): Color =
    Color(if (dark) darkHex else lightHex)

fun CalendarEventColor.onBlockColor(dark: Boolean): Color =
    Color(if (dark) onDarkHex else onLightHex)

private fun CalendarEventColor.onChipLight(accent: Color): Color =
    if (this == CalendarEventColor.LIME) Color(0xFF2E3806) else accent
