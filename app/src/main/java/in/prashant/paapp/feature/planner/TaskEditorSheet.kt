package `in`.prashant.paapp.feature.planner

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.model.RepeatType
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppSecondaryButton
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorBottomSheet(
    uiState: TaskEditorUiState,
    onTitleChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onTimeSelected: (LocalTime?) -> Unit,
    onRepeatTypeSelected: (RepeatType) -> Unit = {},
    onToggleRecurrenceWeekday: (DayOfWeek) -> Unit = {},
    onRecurrenceEndDateSelected: (LocalDate?) -> Unit = {},
    onCompletionChanged: (Boolean) -> Unit,
    onSaveClick: () -> Unit,
    onRequestStopFuture: () -> Unit = {},
    onDismissStopFutureConfirmation: () -> Unit = {},
    onConfirmStopFuture: () -> Unit = {},
    onRequestDelete: () -> Unit,
    onDismissDeleteConfirmation: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(uiState.isCompletedActionDone) {
        if (uiState.isCompletedActionDone) {
            onDismiss()
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val locale = LocalLocale.current.platformLocale
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val today = remember { LocalDate.now() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PAAppTheme.colors.cardSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PAAppTheme.spacing.screenHorizontal,
                    end = PAAppTheme.spacing.screenHorizontal,
                    bottom = PAAppTheme.spacing.xl,
                ),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        uiState.isEditingRecurringSeries -> "Edit series"
                        uiState.isEditMode -> "Edit task"
                        else -> "New task"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                if (uiState.isEditMode) {
                    IconButton(
                        onClick = onRequestDelete,
                        enabled = !uiState.isSaving,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete task",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Task title") },
                placeholder = { Text("What needs to get done?") },
                isError = uiState.titleError != null,
                supportingText = uiState.titleError?.let { error ->
                    { Text(text = error) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PAAppTheme.colors.subtleSurface,
                    unfocusedContainerColor = PAAppTheme.colors.subtleSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = PAAppTheme.colors.borderSubtle,
                ),
            )

            OutlinedTextField(
                value = uiState.description,
                onValueChange = onDescriptionChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notes (optional)") },
                placeholder = { Text("Add helpful context or details") },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSaveClick() },
                ),
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PAAppTheme.colors.subtleSurface,
                    unfocusedContainerColor = PAAppTheme.colors.subtleSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = PAAppTheme.colors.borderSubtle,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                PickerSelectorField(
                    label = if (uiState.repeatType == RepeatType.WEEKLY) "Start date" else "Due date",
                    value = TaskDateTimeUtils.formatDueDate(uiState.scheduledDate, today),
                    icon = Icons.Rounded.CalendarToday,
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
                PickerSelectorField(
                    label = "Time (optional)",
                    value = uiState.scheduledTime?.let {
                        TaskDateTimeUtils.formatDueTime(it, is24Hour)
                    } ?: "Any time",
                    icon = Icons.Rounded.AccessTime,
                    onClick = { showTimePicker = true },
                    onClear = uiState.scheduledTime?.let { { onTimeSelected(null) } },
                    modifier = Modifier.weight(1f),
                )
            }

            // Repeat rule selector (Never vs Weekly)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = PAAppTheme.colors.subtleSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(PAAppTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventRepeat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Repeat",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RepeatOptionChip(
                                label = "Never",
                                selected = uiState.repeatType == RepeatType.NONE,
                                onClick = { onRepeatTypeSelected(RepeatType.NONE) },
                            )
                            RepeatOptionChip(
                                label = "Weekly",
                                selected = uiState.repeatType == RepeatType.WEEKLY,
                                onClick = { onRepeatTypeSelected(RepeatType.WEEKLY) },
                            )
                        }
                    }

                    if (uiState.repeatType == RepeatType.WEEKLY) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DayOfWeek.entries.forEach { day ->
                                val selected = day in uiState.recurrenceWeekdays
                                val fullDayName = day.getDisplayName(TextStyle.FULL, locale)
                                val shortLetter = day.getDisplayName(TextStyle.NARROW, locale)
                                Surface(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .semantics {
                                            contentDescription = fullDayName
                                        }
                                        .clickable { onToggleRecurrenceWeekday(day) },
                                    shape = CircleShape,
                                    color = if (selected) {
                                        PAAppTheme.colors.highlight
                                    } else {
                                        PAAppTheme.colors.cardSurface
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) {
                                            PAAppTheme.colors.illustrationInk
                                        } else {
                                            PAAppTheme.colors.borderSubtle
                                        },
                                    ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = shortLetter,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) {
                                                PAAppTheme.colors.onHighlight
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        PickerSelectorField(
                            label = "End date (optional)",
                            value = uiState.recurrenceEndDate?.let {
                                TaskDateTimeUtils.formatDueDate(it, today)
                            } ?: "Ongoing",
                            icon = Icons.Rounded.CalendarToday,
                            onClick = { showEndDatePicker = true },
                            onClear = uiState.recurrenceEndDate?.let {
                                { onRecurrenceEndDateSelected(null) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (uiState.recurrenceError != null) {
                            Text(
                                text = uiState.recurrenceError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            if (uiState.isEditMode && uiState.repeatType == RepeatType.NONE) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onCompletionChanged(!uiState.isCompleted) },
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.subtleSurface,
                    border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = PAAppTheme.spacing.md,
                            vertical = PAAppTheme.spacing.sm,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (uiState.isCompleted) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (uiState.isCompleted) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
                        Text(
                            text = if (uiState.isCompleted) "Completed" else "Mark as completed",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (uiState.isEditingRecurringSeries) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(enabled = !uiState.isSaving, onClick = onRequestStopFuture),
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.subtleSurface,
                    border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = PAAppTheme.spacing.md,
                            vertical = PAAppTheme.spacing.sm,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
                        Text(
                            text = "Stop future occurrences",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                PAAppSecondaryButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    enabled = !uiState.isSaving,
                    modifier = Modifier.weight(1f),
                )
                PAAppPrimaryButton(
                    text = when {
                        uiState.isSaving -> "Saving..."
                        uiState.isEditingRecurringSeries -> "Save series"
                        uiState.isEditMode -> "Save changes"
                        else -> "Save task"
                    },
                    onClick = onSaveClick,
                    enabled = !uiState.isSaving,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = uiState.scheduledDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onDateSelected(picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showEndDatePicker) {
        val baseEnd = uiState.recurrenceEndDate ?: uiState.scheduledDate.plusMonths(1)
        val initialMillis = baseEnd
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val endDatePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        endDatePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onRecurrenceEndDateSelected(picked)
                        }
                        showEndDatePicker = false
                    },
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = endDatePickerState)
        }
    }

    if (showTimePicker) {
        val baseTime = uiState.scheduledTime ?: LocalTime.of(9, 0)
        val timePickerState = rememberTimePickerState(
            initialHour = baseTime.hour,
            initialMinute = baseTime.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = {
                Text(
                    text = if (uiState.repeatType == RepeatType.WEEKLY) "Select series time" else "Select due time",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimeSelected(LocalTime.of(timePickerState.hour, timePickerState.minute))
                        showTimePicker = false
                    },
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (uiState.showStopFutureConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissStopFutureConfirmation,
            title = {
                Text(
                    text = "Stop future occurrences?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "Upcoming occurrences of \"${uiState.title.trim()}\" will stop while completed and past history stays preserved.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmStopFuture) {
                    Text("Stop future", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissStopFutureConfirmation) {
                    Text("Cancel")
                }
            },
        )
    }

    if (uiState.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissDeleteConfirmation,
            title = {
                Text(
                    text = if (uiState.isEditingRecurringSeries) "Delete series?" else "Delete task?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = if (uiState.isEditingRecurringSeries) {
                        "This will permanently remove \"${uiState.title.trim()}\" and all of its occurrence records."
                    } else {
                        "This will permanently remove \"${uiState.title.trim()}\" from your planner."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteConfirmation) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun RepeatOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) PAAppTheme.colors.illustrationInk else PAAppTheme.colors.borderSubtle,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun PickerSelectorField(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = PAAppTheme.colors.subtleSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAAppTheme.spacing.sm, vertical = PAAppTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.xs))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
