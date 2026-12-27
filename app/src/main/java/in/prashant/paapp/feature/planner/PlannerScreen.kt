package `in`.prashant.paapp.feature.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppEmptyStateCard
import `in`.prashant.paapp.core.design.PAAppSectionHeader
import `in`.prashant.paapp.core.design.PAAppSurfaceCard
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import java.time.LocalDate

@Composable
fun PlannerScreen(
    uiState: PlannerUiState,
    onDateSelected: (LocalDate) -> Unit,
    onQuickCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekRowState = rememberLazyListState()

    LaunchedEffect(uiState.weekDays) {
        val todayIndex = uiState.weekDays.indexOfFirst { it.isToday }
        if (todayIndex >= 0) {
            weekRowState.scrollToItem(todayIndex)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = PAAppTheme.spacing.screenHorizontal,
            end = PAAppTheme.spacing.screenHorizontal,
            top = PAAppTheme.spacing.md,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sectionGap),
    ) {
        item(key = "planner_header") {
            Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs)) {
                Text(
                    text = "Planner",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Timetable, tasks, deadlines, gentle reminders and alarms",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "planner_week_strip") {
            LazyRow(
                state = weekRowState,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                items(
                    items = uiState.weekDays,
                    key = { it.date.toString() },
                ) { day ->
                    DaySelectorChip(
                        day = day,
                        selected = day.date == uiState.selectedDate,
                        onClick = { onDateSelected(day.date) },
                    )
                }
            }
        }

        item(key = "planner_section_header") {
            PAAppSectionHeader(
                title = "Schedule & tasks",
                subtitle = "Selected day: ${uiState.selectedDate}",
            )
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
        } else if (!uiState.isLoading && uiState.tasks.isEmpty()) {
            item(key = "planner_empty_state") {
                PAAppEmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.EventNote,
                    title = "Your timetable is clear",
                    message = "No tasks, reminders, or alarms are scheduled for this day yet. Use + to start planning.",
                    iconContainerColor = PAAppTheme.colors.reminderContainer,
                    iconTint = PAAppTheme.colors.onReminderContainer,
                    actionLabel = "Add to Planner",
                    onActionClick = onQuickCreateClick,
                )
            }
        } else if (uiState.tasks.isNotEmpty()) {
            items(
                items = uiState.tasks,
                key = { it.id },
            ) { task ->
                PlannerTaskPreviewCard(task = task)
            }
        }

        item(key = "planner_alerts_structure") {
            PAAppSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PAAppBadgePill(
                        text = "Reminder",
                        containerColor = PAAppTheme.colors.reminderContainer,
                        contentColor = PAAppTheme.colors.onReminderContainer,
                    )
                    PAAppBadgePill(
                        text = "Alarm",
                        containerColor = PAAppTheme.colors.alarmContainer,
                        contentColor = PAAppTheme.colors.onAlarmContainer,
                    )
                }
                Spacer(modifier = Modifier.height(PAAppTheme.spacing.sm))
                Text(
                    text = "Reminders vs. Focus Alarms",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))
                Text(
                    text = "Gentle reminders keep deadlines visible without noise, while dedicated alarms protect important time blocks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlannerTaskPreviewCard(task: Task) {
    PAAppSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            val timeLabel = task.scheduledTime?.toString()
            if (timeLabel != null) {
                PAAppBadgePill(
                    text = timeLabel,
                    containerColor = PAAppTheme.colors.subtleSurface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!task.description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))
            Text(
                text = task.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            verticalArrangement = Arrangement.spacedBy(2.dp),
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
