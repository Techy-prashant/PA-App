package `in`.prashant.paapp.feature.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.design.LocalUse24HourFormat
import `in`.prashant.paapp.core.design.PAAppDatePickerDialog
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.editorialEyebrow
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarEventEditorBottomSheet(
    uiState: CalendarEventEditorUiState,
    onTitleChanged: (String) -> Unit,
    onDescriptionChanged: (String) -> Unit,
    onStartDateSelected: (LocalDate) -> Unit,
    onStartTimeSelected: (LocalTime) -> Unit,
    onEndDateSelected: (LocalDate) -> Unit,
    onEndTimeSelected: (LocalTime) -> Unit,
    onOptionalLinkChanged: (String) -> Unit,
    onCategorySelected: (CalendarEventCategory) -> Unit,
    onColorSelected: (CalendarEventColor) -> Unit,
    onReminderEnabledChanged: (Boolean) -> Unit,
    onReminderMinutesSelected: (Int) -> Unit,
    onReminderSchedulingModeSelected: (ReminderSchedulingMode) -> Unit,
    onSaveClick: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDeleteConfirmation: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(uiState.saveSucceeded) {
        if (uiState.saveSucceeded) onDismiss()
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val is24Hour = LocalUse24HourFormat.current
    val today = remember { LocalDate.now() }
    val dark = isSystemInDarkTheme()

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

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
                Column {
                    Text(
                        text = "CALENDAR EVENT",
                        style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (uiState.isEditMode) "Edit activity session" else "New activity session",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                if (uiState.isEditMode) {
                    IconButton(
                        onClick = onRequestDelete,
                        enabled = !uiState.isSaving,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete event",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.title,
                onValueChange = onTitleChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Event title") },
                placeholder = { Text("Walking, Studying, Team meeting") },
                isError = uiState.titleError != null,
                supportingText = uiState.titleError?.let { { Text(it) } },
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

            // Start Date / Start Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                ReminderPickerTile(
                    label = "Start date",
                    value = TaskDateTimeUtils.formatDueDate(uiState.startDate, today),
                    icon = Icons.Rounded.CalendarToday,
                    onClick = { showStartDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
                ReminderPickerTile(
                    label = "Start time",
                    value = TaskDateTimeUtils.formatDueTime(uiState.startTime, is24Hour),
                    icon = Icons.Rounded.AccessTime,
                    onClick = { showStartTimePicker = true },
                    modifier = Modifier.weight(1f),
                )
            }

            // End Date / End Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                ReminderPickerTile(
                    label = "End date",
                    value = TaskDateTimeUtils.formatDueDate(uiState.endDate, today),
                    icon = Icons.Rounded.CalendarToday,
                    onClick = { showEndDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
                ReminderPickerTile(
                    label = "End time",
                    value = TaskDateTimeUtils.formatDueTime(uiState.endTime, is24Hour),
                    icon = Icons.Rounded.AccessTime,
                    onClick = { showEndTimePicker = true },
                    modifier = Modifier.weight(1f),
                )
            }

            if (uiState.timeError != null) {
                Text(
                    text = uiState.timeError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Text(
                    text = "Overlapping events are allowed — existing events stay intact side by side.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs)) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CalendarEventCategory.entries.forEach { cat ->
                        SelectableModeChip(
                            label = cat.label,
                            selected = uiState.category == cat,
                            onClick = { onCategorySelected(cat) },
                        )
                    }
                }
            }

            // Event Color swatches
            Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs)) {
                Text(
                    text = "Event color",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CalendarEventColor.entries.forEach { colorOption ->
                        val swatchColor = Color(if (dark) colorOption.darkHex else colorOption.lightHex)
                        val iconInk = Color(if (dark) colorOption.onDarkHex else colorOption.onLightHex)
                        val isSelected = uiState.color == colorOption
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { onColorSelected(colorOption) }
                                .semantics { contentDescription = "Color ${colorOption.label}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = iconInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uiState.description,
                onValueChange = onDescriptionChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Note or description (optional)") },
                placeholder = { Text("Details, route plan, or session focus") },
                minLines = 2,
                maxLines = 3,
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
                value = uiState.optionalLink,
                onValueChange = onOptionalLinkChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Meeting or external link (optional)") },
                placeholder = { Text("https://...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PAAppTheme.colors.subtleSurface,
                    unfocusedContainerColor = PAAppTheme.colors.subtleSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = PAAppTheme.colors.borderSubtle,
                ),
            )

            // Optional notification reminder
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
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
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
                                text = "Event reminder",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Switch(
                            checked = uiState.reminderEnabled,
                            onCheckedChange = onReminderEnabledChanged,
                        )
                    }

                    if (uiState.reminderEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CalendarEvent.REMINDER_LEAD_OPTIONS.forEach { mins ->
                                SelectableModeChip(
                                    label = CalendarEvent.formatLeadMinutes(mins),
                                    selected = uiState.reminderMinutesBefore == mins,
                                    onClick = { onReminderMinutesSelected(mins) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectableModeChip(
                                label = "Flexible nudge",
                                selected = uiState.reminderSchedulingMode == ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
                                onClick = { onReminderSchedulingModeSelected(ReminderSchedulingMode.FLEXIBLE_WORKMANAGER) },
                            )
                            SelectableModeChip(
                                label = "Exact time",
                                selected = uiState.reminderSchedulingMode == ReminderSchedulingMode.EXACT_PREFERRED,
                                onClick = { onReminderSchedulingModeSelected(ReminderSchedulingMode.EXACT_PREFERRED) },
                            )
                        }
                        Text(
                            text = if (uiState.reminderSchedulingMode == ReminderSchedulingMode.EXACT_PREFERRED && uiState.exactAlarmsAllowed) {
                                "Delivered as a normal notification (never launches the full-screen focus alarm)."
                            } else {
                                "Delivered as a normal notification; timing may flex slightly to save battery."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        uiState.isEditMode -> "Save event"
                        else -> "Add event"
                    },
                    onClick = onSaveClick,
                    enabled = !uiState.isSaving,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
    }

    if (showStartDatePicker) {
        PAAppDatePickerDialog(
            title = "Start date",
            initialDate = uiState.startDate,
            today = today,
            onDateSelected = onStartDateSelected,
            onDismiss = { showStartDatePicker = false },
        )
    }

    if (showEndDatePicker) {
        PAAppDatePickerDialog(
            title = "End date",
            initialDate = uiState.endDate,
            today = today,
            minDate = uiState.startDate,
            onDateSelected = onEndDateSelected,
            onDismiss = { showEndDatePicker = false },
        )
    }

    if (showStartTimePicker) {
        val state = rememberTimePickerState(
            initialHour = uiState.startTime.hour,
            initialMinute = uiState.startTime.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            title = { Text("Select start time", style = MaterialTheme.typography.titleLarge) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onStartTimeSelected(LocalTime.of(state.hour, state.minute))
                        showStartTimePicker = false
                    },
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showStartTimePicker = false }) { Text("Cancel") }
            },
        )
    }

    if (showEndTimePicker) {
        val state = rememberTimePickerState(
            initialHour = uiState.endTime.hour,
            initialMinute = uiState.endTime.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            title = { Text("Select end time", style = MaterialTheme.typography.titleLarge) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEndTimeSelected(LocalTime.of(state.hour, state.minute))
                        showEndTimePicker = false
                    },
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showEndTimePicker = false }) { Text("Cancel") }
            },
        )
    }

    if (uiState.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissDeleteConfirmation,
            title = { Text("Delete event?") },
            text = { Text("This permanently removes \"${uiState.title.trim()}\" from your calendar.") },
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
