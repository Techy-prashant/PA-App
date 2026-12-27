package `in`.prashant.paapp.feature.profile

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppSecondaryButton
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ProfileAvatarBadge
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileSettingsSheet(
    userProfile: UserProfile,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onSaveProfileEdits: (UserProfile) -> Unit,
    onReplayOnboarding: () -> Unit,
    onDeleteProfileData: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    var editedName by remember(userProfile) { mutableStateOf(userProfile.preferredName) }
    var editedAvatar by remember(userProfile) { mutableStateOf(userProfile.avatar) }
    var editedUnits by remember(userProfile) { mutableStateOf(userProfile.measurementSystem) }
    var editedStepGoal by remember(userProfile) { mutableStateOf(userProfile.dailyStepGoal) }
    var editedBreakMin by remember(userProfile) { mutableStateOf(userProfile.breakFrequencyMinutes) }
    var editedGoals by remember(userProfile) { mutableStateOf(userProfile.personalGoals) }
    var editedAge by remember(userProfile) { mutableStateOf(userProfile.age?.toString().orEmpty()) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    var permissionsSnapshot by remember {
        mutableStateOf(PermissionStatusHelper.snapshot(context))
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionsSnapshot = PermissionStatusHelper.snapshot(context)
    }
    val activityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        permissionsSnapshot = PermissionStatusHelper.snapshot(context)
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionsSnapshot = PermissionStatusHelper.snapshot(context)
        onSaveProfileEdits(userProfile.copy(routeTrackingEnabled = granted))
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                ProfileAvatarBadge(avatar = editedAvatar, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Profile & settings",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = "Stored locally on your device · No cloud sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Theme selector
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == currentThemeMode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onThemeModeSelected(mode) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            PAAppTheme.colors.subtleSurface
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else PAAppTheme.colors.borderSubtle,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = PAAppTheme.spacing.sm),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(PAAppTheme.spacing.xxs))
                            }
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = PAAppTheme.colors.borderSubtle)

            // Personal profile editing
            Text(
                text = "Personal details",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    modifier = Modifier.weight(1.5f),
                    label = { Text("Preferred name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    value = editedAge,
                    onValueChange = { editedAge = it.filter(Char::isDigit).take(3) },
                    modifier = Modifier.weight(1f),
                    label = { Text("Age") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                ProfileAvatar.entries.forEach { avatar ->
                    val selected = avatar == editedAvatar
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { editedAvatar = avatar },
                        shape = CircleShape,
                        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                        border = BorderStroke(
                            1.dp,
                            if (selected) PAAppTheme.colors.illustrationInk else PAAppTheme.colors.borderSubtle,
                        ),
                    ) {
                        Box(modifier = Modifier.padding(6.dp)) {
                            ProfileAvatarBadge(avatar = avatar, size = 28.dp)
                        }
                    }
                }
            }

            Text(
                text = "Units & daily step goal",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                MeasurementSystem.entries.forEach { sys ->
                    val selected = sys == editedUnits
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable { editedUnits = sys },
                        shape = CircleShape,
                        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                    ) {
                        Text(
                            text = sys.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(
                                horizontal = PAAppTheme.spacing.md,
                                vertical = PAAppTheme.spacing.xs,
                            ),
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                listOf(4_000, 6_000, 8_000, 10_000, 12_000).forEach { goal ->
                    val selected = editedStepGoal == goal
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { editedStepGoal = goal },
                        shape = CircleShape,
                        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                    ) {
                        Text(
                            text = "%,d steps".format(goal),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(
                                horizontal = PAAppTheme.spacing.sm,
                                vertical = PAAppTheme.spacing.xs,
                            ),
                        )
                    }
                }
            }

            Text(
                text = "Break cadence & goals",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                listOf(30, 45, 60, 90).forEach { min ->
                    val selected = editedBreakMin == min
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { editedBreakMin = min },
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            PAAppTheme.colors.subtleSurface
                        },
                    ) {
                        Text(
                            text = "${min}m breaks",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(
                                horizontal = PAAppTheme.spacing.sm,
                                vertical = PAAppTheme.spacing.xs,
                            ),
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                PersonalGoal.entries.forEach { goal ->
                    val selected = goal in editedGoals
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                editedGoals = if (selected) editedGoals - goal else editedGoals + goal
                            },
                        shape = CircleShape,
                        color = if (selected) {
                            PAAppTheme.colors.activityContainer
                        } else {
                            PAAppTheme.colors.subtleSurface
                        },
                    ) {
                        Text(
                            text = goal.shortTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) {
                                PAAppTheme.colors.onActivityContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(
                                horizontal = PAAppTheme.spacing.sm,
                                vertical = PAAppTheme.spacing.xs,
                            ),
                        )
                    }
                }
            }

            PAAppPrimaryButton(
                text = "Save profile changes",
                onClick = {
                    val parsedAge = editedAge.toIntOrNull()?.takeIf { it in 5..120 }
                    onSaveProfileEdits(
                        userProfile.copy(
                            preferredName = editedName.trim(),
                            avatar = editedAvatar,
                            age = parsedAge,
                            measurementSystem = editedUnits,
                            dailyStepGoal = editedStepGoal,
                            breakFrequencyMinutes = editedBreakMin,
                            personalGoals = editedGoals,
                        ),
                    )
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider(color = PAAppTheme.colors.borderSubtle)

            // Permissions revisited
            Text(
                text = "Permissions",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            PermissionStatusRow(
                label = "Notifications",
                granted = permissionsSnapshot.notificationsGranted,
                onAction = {
                    val perm = PermissionStatusHelper.notificationsPermissionNameOrNull()
                    if (perm != null) notificationsLauncher.launch(perm)
                },
            )
            PermissionStatusRow(
                label = "Activity recognition",
                granted = permissionsSnapshot.activityRecognitionGranted,
                onAction = {
                    val perm = PermissionStatusHelper.activityPermissionNameOrNull()
                    if (perm != null) activityLauncher.launch(perm)
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Route recording (location)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = userProfile.routeTrackingEnabled && permissionsSnapshot.locationGranted,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (PermissionStatusHelper.hasLocationPermission(context)) {
                                onSaveProfileEdits(userProfile.copy(routeTrackingEnabled = true))
                            } else {
                                locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        } else {
                            onSaveProfileEdits(userProfile.copy(routeTrackingEnabled = false))
                        }
                    },
                )
            }

            HorizontalDivider(color = PAAppTheme.colors.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                PAAppSecondaryButton(
                    text = "Replay welcome",
                    onClick = {
                        onDismiss()
                        onReplayOnboarding()
                    },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { showDeleteConfirmation = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(PAAppTheme.spacing.xxs))
                    Text(
                        text = "Delete profile",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete personal profile?") },
            text = {
                Text(
                    "This removes your stored name, age, body metrics, routine times, and personal goals from this device. Your tasks stay safe.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDeleteProfileData()
                        onDismiss()
                    },
                ) {
                    Text(
                        text = "Delete",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (granted) {
            PAAppBadgePill(
                text = "Allowed",
                containerColor = PAAppTheme.colors.activityContainer,
                contentColor = PAAppTheme.colors.onActivityContainer,
            )
        } else {
            TextButton(onClick = onAction) {
                Text("Allow")
            }
        }
    }
}
