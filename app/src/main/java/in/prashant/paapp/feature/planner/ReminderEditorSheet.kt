package `in`.prashant.paapp.feature.planner

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.model.ResolvedSchedulePrecision
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderEditorBottomSheet(
    uiState: ReminderEditorUiState,
    onTitleChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    onTimeSelected: (LocalTime) -> Unit,
    onLinkedTaskSelected: (Long?) -> Unit,
    onSchedulingModeSelected: (ReminderSchedulingMode) -> Unit,
    onCompletionChanged: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onDismissNotificationRationale: () -> Unit,
    onRequestExactAlarmAccess: () -> Unit,
    onSaveClick: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDeleteConfirmation: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val today = remember { LocalDate.now() }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.saveSucceeded) {
        if (uiState.saveSucceeded) {
            onDismiss()
        }
    }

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
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PAAppTheme.spacing.screenHorizontal,
                    end = PAAppTheme.spacing.screenHorizontal,
                    bottom = PAAppTheme.spacing.xxl,
                ),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (uiState.isEditMode) "Edit reminder" else "New reminder",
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
                            contentDescription = "Delete reminder",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (!uiState.notificationsGranted && !uiState.rationaleDismissed) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.reminderContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(PAAppTheme.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Text(
                            text = "Notifications are currently paused",
                            style = MaterialTheme.typography.titleSmall,
                            color = PAAppTheme.colors.onReminderContainer,
                        )
                        Text(
                            text = "Allow notifications so PA-App can surface gentle reminders on time. Your reminder still saves locally either way.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PAAppTheme.colors.onReminderContainer.copy(alpha = 0.85f),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                        ) {
                            TextButton(onClick = onRequestNotificationPermission) {
                                Text("Allow notifications")
                            }
                            TextButton(onClick = onDismissNotificationRationale) {
                                Text("Not now")
                            }
                        }
                    }
                }
            } else if (!uiState.notificationsGranted && PermissionStatusHelper.notificationsPermissionNameOrNull() != null) {
                PAAppBadgePill(
                    text = "Notifications off · Saved locally in Planner",
                    containerColor = PAAppTheme.colors.subtleSurface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Reminder title") },
                placeholder = { Text("What should PA-App remind you about?") },
                isError = uiState.titleError != null,
                supportingText = uiState.titleError?.let { error -> { Text(text = error) } },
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
                placeholder = { Text("Helpful detail shown in your notification") },
                minLines = 2,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSaveClick() }),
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
                ReminderPickerTile(
                    label = "Date",
                    value = TaskDateTimeUtils.formatDueDate(uiState.scheduledDate, today),
                    icon = Icons.Rounded.CalendarToday,
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
                ReminderPickerTile(
                    label = "Time",
                    value = TaskDateTimeUtils.formatDueTime(uiState.scheduledTime, is24Hour),
                    icon = Icons.Rounded.AccessTime,
                    onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f),
                )
            }

            // Optional task association (never duplicates tasks)
            if (uiState.availableTasks.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.subtleSurface,
                    border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
                ) {
                    Column(
                        modifier = Modifier.padding(PAAppTheme.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Link to task (optional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SelectableModeChip(
                                label = "Standalone",
                                selected = uiState.linkedTaskId == null,
                                onClick = { onLinkedTaskSelected(null) },
                            )
                            uiState.availableTasks.take(6).forEach { task ->
                                SelectableModeChip(
                                    label = task.title,
                                    selected = uiState.linkedTaskId == task.id,
                                    onClick = { onLinkedTaskSelected(task.id) },
                                )
                            }
                        }
                    }
                }
            }

            // Honest scheduling mechanism & exactness transparency
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = PAAppTheme.colors.subtleSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(PAAppTheme.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Delivery timing",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectableModeChip(
                            label = "Flexible nudge",
                            selected = uiState.schedulingMode == ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
                            onClick = { onSchedulingModeSelected(ReminderSchedulingMode.FLEXIBLE_WORKMANAGER) },
                        )
                        SelectableModeChip(
                            label = "Exact time",
                            selected = uiState.schedulingMode == ReminderSchedulingMode.EXACT_PREFERRED,
                            onClick = { onSchedulingModeSelected(ReminderSchedulingMode.EXACT_PREFERRED) },
                        )
                    }

                    val precision = uiState.resolvedPrecision()
                    val detailText = when (precision) {
                        ResolvedSchedulePrecision.WORKMANAGER_DEFERRABLE ->
                            "Scheduled via WorkManager; Android may align delivery slightly to preserve battery."
                        ResolvedSchedulePrecision.EXACT ->
                            "Scheduled via AlarmManager for the chosen minute."
                        ResolvedSchedulePrecision.INEXACT_WINDOW ->
                            "Exact alarm access is off — Android may delay this alert. You can enable exact alarms in settings."
                        ResolvedSchedulePrecision.PAST_DUE ->
                            "Selected time is already in the past; pick a future time to receive an alert."
                        ResolvedSchedulePrecision.COMPLETED ->
                            "Marked completed or dismissed."
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (precision == ResolvedSchedulePrecision.INEXACT_WINDOW) {
                        TextButton(onClick = onRequestExactAlarmAccess) {
                            Text("Review exact alarm access")
                        }
                    }
                }
            }

            if (uiState.isEditMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.subtleSurface,
                    border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Completed or dismissed",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Switch(
                            checked = uiState.isCompleted,
                            onCheckedChange = onCompletionChanged,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !uiState.isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
                ) {
                    Text("Cancel")
                }
                PAAppPrimaryButton(
                    text = when {
                        uiState.isSaving -> "Saving…"
                        uiState.isEditMode -> "Save reminder"
                        else -> "Schedule reminder"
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
                            onDateSelected(
                                Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate(),
                            )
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

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = uiState.scheduledTime.hour,
            initialMinute = uiState.scheduledTime.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select reminder time", style = MaterialTheme.typography.titleLarge) },
            text = { TimePicker(state = timePickerState) },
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

    if (uiState.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissDeleteConfirmation,
            title = { Text("Delete reminder?") },
            text = { Text("Removes \"${uiState.title}\" and cancels any scheduled alert.") },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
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
internal fun ReminderPickerTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
            modifier = Modifier.padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
internal fun SelectableModeChip(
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}
