package `in`.prashant.paapp.feature.planner

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Snooze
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.design.LocalUse24HourFormat
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import java.time.DayOfWeek
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusAlarmEditorBottomSheet(
    uiState: FocusAlarmEditorUiState,
    onLabelChanged: (String) -> Unit,
    onTimeSelected: (Int, Int) -> Unit,
    onToggleWeekday: (DayOfWeek) -> Unit,
    onSnoozeDurationSelected: (Int) -> Unit,
    onEnabledChanged: (Boolean) -> Unit,
    onRequireCameraDismissChanged: (Boolean) -> Unit = {},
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
    val locale = LocalLocale.current.platformLocale
    val is24Hour = LocalUse24HourFormat.current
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
                    text = if (uiState.isEditMode) "Edit focus alarm" else "New focus alarm",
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
                            contentDescription = "Delete focus alarm",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (!uiState.notificationsGranted && !uiState.rationaleDismissed) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.alarmContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(PAAppTheme.spacing.md),
                        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Text(
                            text = "Allow alarm notifications",
                            style = MaterialTheme.typography.titleSmall,
                            color = PAAppTheme.colors.onAlarmContainer,
                        )
                        Text(
                            text = "Focus alarms need notification access to show snooze & dismiss controls when ringing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PAAppTheme.colors.onAlarmContainer.copy(alpha = 0.85f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs)) {
                            TextButton(onClick = onRequestNotificationPermission) {
                                Text("Allow")
                            }
                            TextButton(onClick = onDismissNotificationRationale) {
                                Text("Not now")
                            }
                        }
                    }
                }
            }

            // Prominent clickable alarm time display + active toggle
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable { showTimePicker = true },
                shape = MaterialTheme.shapes.large,
                color = PAAppTheme.colors.alarmContainer,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(PAAppTheme.spacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = PAAppTheme.colors.onAlarmContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Tap to change time",
                                style = MaterialTheme.typography.labelSmall,
                                color = PAAppTheme.colors.onAlarmContainer.copy(alpha = 0.78f),
                            )
                        }
                        Text(
                            text = FocusAlarmScheduleCalculator.formatAlarmTime(
                                hour = uiState.hour,
                                minute = uiState.minute,
                                is24Hour = is24Hour,
                            ),
                            style = MaterialTheme.typography.displaySmall.tabularNumbers(),
                            color = PAAppTheme.colors.onAlarmContainer,
                        )
                        PAAppBadgePill(
                            text = uiState.nextOccurrenceLabel(is24Hour = is24Hour),
                            containerColor = PAAppTheme.colors.cardSurface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Switch(
                        checked = uiState.isEnabled,
                        onCheckedChange = onEnabledChanged,
                    )
                }
            }

            OutlinedTextField(
                value = uiState.label,
                onValueChange = onLabelChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Alarm label") },
                placeholder = { Text("Deep focus, Stand up, Wrap up") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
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

            // Repeat weekdays selector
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
                    Text(
                        text = if (uiState.repeatWeekdays.isEmpty()) "Repeat · One-time" else "Repeat days",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            val selected = day in uiState.repeatWeekdays
                            val fullName = day.getDisplayName(TextStyle.FULL, locale)
                            val shortLetter = day.getDisplayName(TextStyle.NARROW, locale)
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) PAAppTheme.colors.illustrationInk else PAAppTheme.colors.borderSubtle,
                                        shape = CircleShape,
                                    )
                                    .clickable { onToggleWeekday(day) }
                                    .semantics { contentDescription = fullName },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = shortLetter,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Snooze duration + Exact alarm transparency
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
                            imageVector = Icons.Rounded.Snooze,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Snooze length",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusAlarm.SNOOZE_DURATION_OPTIONS.forEach { mins ->
                            SelectableModeChip(
                                label = "${mins}m",
                                selected = uiState.snoozeDurationMinutes == mins,
                                onClick = { onSnoozeDurationSelected(mins) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (uiState.exactAlarmsAllowed) {
                                "Exact clock scheduling is active. Sound respects your Profile alarm setting."
                            } else {
                                "Exact alarm permission is off — Android may delay firing."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!uiState.exactAlarmsAllowed) {
                        TextButton(onClick = onRequestExactAlarmAccess) {
                            Text("Allow exact alarms")
                        }
                    }
                }
            }

            // Camera face-presence dismissal toggle (privacy-first, with guaranteed fallback)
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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = PAAppTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Camera face check to dismiss",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "On-device face presence only. No photos saved, no recognition, fallback available.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.requireCameraDismiss,
                        onCheckedChange = onRequireCameraDismissChanged,
                    )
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
                        uiState.isEditMode -> "Save alarm"
                        else -> "Set focus alarm"
                    },
                    onClick = onSaveClick,
                    enabled = !uiState.isSaving,
                    modifier = Modifier.weight(1.4f),
                )
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = uiState.hour,
            initialMinute = uiState.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select alarm time", style = MaterialTheme.typography.titleLarge) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTimeSelected(timePickerState.hour, timePickerState.minute)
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
            title = { Text("Delete focus alarm?") },
            text = { Text("Removes \"${uiState.label}\" and cancels scheduled ringing.") },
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
