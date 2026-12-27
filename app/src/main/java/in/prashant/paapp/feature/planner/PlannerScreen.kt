package `in`.prashant.paapp.feature.planner

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.design.PAAppIllustratedEmptyState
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
import java.util.Locale

@Composable
fun PlannerScreen(
    uiState: PlannerUiState,
    onSelectAllFilter: () -> Unit,
    onSelectDateFilter: (LocalDate) -> Unit,
    onTaskClick: (Task) -> Unit,
    onToggleTaskCompletion: (Task) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    val filterRowState = rememberLazyListState()

    LaunchedEffect(uiState.filter) {
        if (uiState.filter is PlannerFilter.ByDate) {
            val idx = uiState.weekDays.indexOfFirst { it.date == uiState.filter.date }
            if (idx >= 0) {
                filterRowState.animateScrollToItem(idx + 1)
            }
        }
    }

    WarmEditorialBackdrop(modifier = modifier) {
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

            item(key = "planner_filter_strip") {
                LazyRow(
                    state = filterRowState,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                ) {
                    item(key = "filter_all") {
                        AllFilterChip(
                            selected = uiState.filter is PlannerFilter.All,
                            onClick = onSelectAllFilter,
                        )
                    }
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
            }

            if (uiState.errorMessage != null) {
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
                when (val filter = uiState.filter) {
                    PlannerFilter.All -> {
                        taskSection(
                            sectionKey = "today",
                            title = "Today",
                            tasks = uiState.todayTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onTaskClick = onTaskClick,
                            onToggleTaskCompletion = onToggleTaskCompletion,
                        )
                        taskSection(
                            sectionKey = "upcoming",
                            title = "Upcoming",
                            tasks = uiState.upcomingTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onTaskClick = onTaskClick,
                            onToggleTaskCompletion = onToggleTaskCompletion,
                        )
                        taskSection(
                            sectionKey = "completed",
                            title = "Completed",
                            tasks = uiState.completedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onTaskClick = onTaskClick,
                            onToggleTaskCompletion = onToggleTaskCompletion,
                        )
                    }

                    is PlannerFilter.ByDate -> {
                        val dateLabel = TaskDateTimeUtils.formatDueDate(filter.date, uiState.referenceDate)
                        taskSection(
                            sectionKey = "date_active",
                            title = dateLabel,
                            tasks = uiState.filteredActiveTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onTaskClick = onTaskClick,
                            onToggleTaskCompletion = onToggleTaskCompletion,
                        )
                        taskSection(
                            sectionKey = "date_completed",
                            title = "Completed",
                            tasks = uiState.filteredCompletedTasks,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onTaskClick = onTaskClick,
                            onToggleTaskCompletion = onToggleTaskCompletion,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveLocalClockPill() {
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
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
    tasks: List<Task>,
    referenceDate: LocalDate,
    referenceTime: LocalTime,
    onTaskClick: (Task) -> Unit,
    onToggleTaskCompletion: (Task) -> Unit,
) {
    if (tasks.isEmpty()) return

    item(key = "header_$sectionKey") {
        PAAppSectionHeader(
            title = title,
            subtitle = "${tasks.size} task${if (tasks.size == 1) "" else "s"}",
        )
    }

    items(
        items = tasks,
        key = { "${sectionKey}_${it.id}" },
    ) { task ->
        TaskRowCard(
            task = task,
            referenceDate = referenceDate,
            referenceTime = referenceTime,
            onToggleComplete = { onToggleTaskCompletion(task) },
            onClick = { onTaskClick(task) },
        )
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
