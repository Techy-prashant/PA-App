package `in`.prashant.paapp.feature.planner

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringOccurrenceSheet(
    item: ScheduledTaskItem,
    referenceDate: LocalDate,
    onToggleComplete: () -> Unit,
    onToggleSkip: () -> Unit,
    onReschedule: (LocalDate, LocalTime?) -> Unit,
    onEditSeries: () -> Unit,
    onStopFuture: () -> Unit,
    onDeleteSeries: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }

    var showRescheduleDatePicker by remember { mutableStateOf(false) }
    var showRescheduleTimePicker by remember { mutableStateOf(false) }
    var pendingRescheduleDate by remember(item) { mutableStateOf(item.effectiveDate) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val dateLabel = TaskDateTimeUtils.formatDueDate(item.effectiveDate, referenceDate)
    val timeLabel = item.effectiveTime?.let { TaskDateTimeUtils.formatDueTime(it, is24Hour) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PAAppTheme.colors.cardSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = PAAppTheme.spacing.screenHorizontal,
                    end = PAAppTheme.spacing.screenHorizontal,
                    bottom = PAAppTheme.spacing.xl,
                ),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                PAAppBadgePill(
                    text = RecurrenceEngine.formatWeekdaysSummary(item.recurrenceWeekdays),
                    containerColor = PAAppTheme.colors.reminderContainer,
                    contentColor = PAAppTheme.colors.onReminderContainer,
                )
                PAAppBadgePill(
                    text = if (timeLabel != null) "$dateLabel · $timeLabel" else dateLabel,
                    containerColor = PAAppTheme.colors.subtleSurface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )

            Text(
                text = "THIS OCCURRENCE ($dateLabel)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OccurrenceActionRow(
                icon = if (item.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                title = if (item.isCompleted) "Reopen occurrence" else "Complete this occurrence",
                tint = if (item.isCompleted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                onClick = {
                    onToggleComplete()
                    onDismiss()
                },
            )

            OccurrenceActionRow(
                icon = Icons.Rounded.SkipNext,
                title = if (item.isSkipped) "Restore occurrence" else "Skip this occurrence",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    onToggleSkip()
                    onDismiss()
                },
            )

            OccurrenceActionRow(
                icon = Icons.Rounded.CalendarMonth,
                title = "Reschedule this occurrence",
                tint = MaterialTheme.colorScheme.primary,
                onClick = {
                    pendingRescheduleDate = item.effectiveDate
                    showRescheduleDatePicker = true
                },
            )

            Spacer(modifier = Modifier.height(2.dp))
            HorizontalDivider(color = PAAppTheme.colors.borderSubtle)
            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "RECURRING SERIES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OccurrenceActionRow(
                icon = Icons.Rounded.Edit,
                title = "Edit entire series",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    onDismiss()
                    onEditSeries()
                },
            )

            OccurrenceActionRow(
                icon = Icons.Rounded.StopCircle,
                title = "Stop future occurrences",
                tint = MaterialTheme.colorScheme.error,
                onClick = { showStopConfirm = true },
            )

            OccurrenceActionRow(
                icon = Icons.Rounded.DeleteOutline,
                title = "Delete entire series",
                tint = MaterialTheme.colorScheme.error,
                onClick = { showDeleteConfirm = true },
            )
        }
    }

    if (showRescheduleDatePicker) {
        val initialMillis = pendingRescheduleDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showRescheduleDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            pendingRescheduleDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showRescheduleDatePicker = false
                        showRescheduleTimePicker = true
                    },
                ) {
                    Text("Next: time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRescheduleDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showRescheduleTimePicker) {
        val baseTime = item.effectiveTime ?: LocalTime.of(9, 0)
        val timePickerState = rememberTimePickerState(
            initialHour = baseTime.hour,
            initialMinute = baseTime.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showRescheduleTimePicker = false },
            icon = {
                Icon(imageVector = Icons.Rounded.Schedule, contentDescription = null)
            },
            title = {
                Text("Occurrence time", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onReschedule(
                            pendingRescheduleDate,
                            LocalTime.of(timePickerState.hour, timePickerState.minute),
                        )
                        showRescheduleTimePicker = false
                        onDismiss()
                    },
                ) {
                    Text("Move occurrence")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onReschedule(pendingRescheduleDate, item.effectiveTime)
                        showRescheduleTimePicker = false
                        onDismiss()
                    },
                ) {
                    Text("Keep existing time")
                }
            },
        )
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            icon = { Icon(imageVector = Icons.Rounded.EventRepeat, contentDescription = null) },
            title = { Text("Stop future occurrences?") },
            text = {
                Text(
                    "Occurrences from $dateLabel onward will stop, while earlier completed or skipped records remain in history.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopConfirm = false
                        onStopFuture()
                        onDismiss()
                    },
                ) {
                    Text("Stop future", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete entire series?") },
            text = {
                Text("This permanently deletes \"${item.title}\" and all its occurrence history.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteSeries()
                        onDismiss()
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun OccurrenceActionRow(
    icon: ImageVector,
    title: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = PAAppTheme.colors.subtleSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAAppTheme.spacing.md, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
        }
    }
}
