package `in`.prashant.paapp.feature.onboarding

import android.Manifest
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.privacy.LegalDocumentDialog
import `in`.prashant.paapp.core.data.model.ActivityPreference
import `in`.prashant.paapp.core.data.model.MeasurementSystem
import `in`.prashant.paapp.core.data.model.PersonalGoal
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.design.AvatarGalleryDialog
import `in`.prashant.paapp.core.design.AdaptiveLayoutContainer
import `in`.prashant.paapp.core.design.CelebrationSparkIllustration
import `in`.prashant.paapp.core.design.GoalsTargetIllustration
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppIconButton
import `in`.prashant.paapp.core.design.PAAppMotion
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppSecondaryButton
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.PermissionsShieldIllustration
import `in`.prashant.paapp.core.design.ProfileAvatarBadge
import `in`.prashant.paapp.core.design.ProfileMeasurementIllustration
import `in`.prashant.paapp.core.design.RoutineClockIllustration
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.WelcomeCompanionIllustration
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.core.design.rememberPrefersReducedMotion
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

private enum class RoutineTimeField { WAKE, SLEEP, WORK_START, WORK_END }

@Composable
fun OnboardingScreen(
    uiState: OnboardingUiState,
    onNameChanged: (String) -> Unit,
    onAvatarSelected: (ProfileAvatar) -> Unit,
    onAgeChanged: (String) -> Unit,
    onHeightChanged: (String) -> Unit,
    onWeightChanged: (String) -> Unit,
    onMeasurementSelected: (MeasurementSystem) -> Unit,
    onStepGoalSelected: (Int) -> Unit,
    onWakeTimeSelected: (LocalTime) -> Unit,
    onSleepTimeSelected: (LocalTime) -> Unit,
    onWorkStartSelected: (LocalTime) -> Unit,
    onWorkEndSelected: (LocalTime) -> Unit,
    onToggleActiveDay: (DayOfWeek) -> Unit,
    onBreakMinutesSelected: (Int) -> Unit,
    onToggleGoal: (PersonalGoal) -> Unit,
    onToggleActivityPreference: (ActivityPreference) -> Unit,
    onNotificationsStatusChanged: (Boolean) -> Unit,
    onActivityStatusChanged: (Boolean) -> Unit,
    onRouteTrackingChanged: (Boolean) -> Unit,
    onExactAlarmsStatusChanged: (Boolean) -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onSkipClick: () -> Unit,
    onFinishToHomeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val stepFraction by animateFloatAsState(
        targetValue = ((uiState.step.stepIndex + 1).coerceAtMost(5)) / 5f,
        animationSpec = if (reducedMotion) androidx.compose.animation.core.snap() else PAAppMotion.gentleSpring(),
        label = "onboardingProgress",
    )

    WarmEditorialBackdrop(modifier = modifier) {
        AdaptiveLayoutContainer { adaptive ->
            val maxReadingWidth = if (adaptive.maxContentWidth != androidx.compose.ui.unit.Dp.Infinity) {
                640.dp
            } else {
                androidx.compose.ui.unit.Dp.Infinity
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .then(
                        if (maxReadingWidth != androidx.compose.ui.unit.Dp.Infinity) {
                            Modifier.widthIn(max = maxReadingWidth)
                        } else {
                            Modifier
                        },
                    )
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
            if (uiState.step != OnboardingStep.COMPLETE) {
                OnboardingTopBar(
                    step = uiState.step,
                    progressFraction = stepFraction,
                    onBackClick = onPreviousClick,
                    onSkipClick = onSkipClick,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = uiState.step,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn() togetherWith fadeOut()
                        } else {
                            val forward = targetState.stepIndex >= initialState.stepIndex
                            (fadeIn() + slideInHorizontally { width -> if (forward) width / 5 else -width / 5 })
                                .togetherWith(
                                    fadeOut() + slideOutHorizontally { width -> if (forward) -width / 6 else width / 6 },
                                )
                        }
                    },
                    label = "onboardingStepTransition",
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = PAAppTheme.spacing.screenHorizontal,
                                vertical = PAAppTheme.spacing.md,
                            ),
                        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                    ) {
                        when (currentStep) {
                            OnboardingStep.WELCOME -> WelcomeStepContent(
                                preferredName = uiState.preferredName,
                                selectedAvatar = uiState.avatar,
                                onNameChanged = onNameChanged,
                                onAvatarSelected = onAvatarSelected,
                            )

                            OnboardingStep.PROFILE -> ProfileStepContent(
                                uiState = uiState,
                                onAgeChanged = onAgeChanged,
                                onHeightChanged = onHeightChanged,
                                onWeightChanged = onWeightChanged,
                                onMeasurementSelected = onMeasurementSelected,
                                onStepGoalSelected = onStepGoalSelected,
                            )

                            OnboardingStep.ROUTINE -> RoutineStepContent(
                                uiState = uiState,
                                onWakeTimeSelected = onWakeTimeSelected,
                                onSleepTimeSelected = onSleepTimeSelected,
                                onWorkStartSelected = onWorkStartSelected,
                                onWorkEndSelected = onWorkEndSelected,
                                onToggleActiveDay = onToggleActiveDay,
                                onBreakMinutesSelected = onBreakMinutesSelected,
                                onToggleActivityPreference = onToggleActivityPreference,
                            )

                            OnboardingStep.GOALS -> GoalsStepContent(
                                uiState = uiState,
                                onToggleGoal = onToggleGoal,
                            )

                            OnboardingStep.PERMISSIONS -> PermissionsStepContent(
                                uiState = uiState,
                                onNotificationsStatusChanged = onNotificationsStatusChanged,
                                onActivityStatusChanged = onActivityStatusChanged,
                                onRouteTrackingChanged = onRouteTrackingChanged,
                                onExactAlarmsStatusChanged = onExactAlarmsStatusChanged,
                            )

                            OnboardingStep.COMPLETE -> CompletionStepContent(
                                uiState = uiState,
                            )
                        }

                        if (uiState.validationError != null) {
                            Text(
                                text = uiState.validationError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            OnboardingBottomActions(
                step = uiState.step,
                isSaving = uiState.isSaving,
                onNextClick = onNextClick,
                onSkipClick = onSkipClick,
                onFinishToHomeClick = onFinishToHomeClick,
            )
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(
    step: OnboardingStep,
    progressFraction: Float,
    onBackClick: () -> Unit,
    onSkipClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = PAAppTheme.spacing.screenHorizontal,
                vertical = PAAppTheme.spacing.xs,
            ),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step != OnboardingStep.WELCOME) {
                PAAppIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Previous step",
                    onClick = onBackClick,
                )
            } else {
                Spacer(modifier = Modifier.size(PAAppTheme.spacing.minTouchTarget))
            }

            Text(
                text = "STEP ${step.stepIndex + 1} OF 5",
                style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (step.canSkip) {
                TextButton(onClick = onSkipClick) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(PAAppTheme.spacing.minTouchTarget))
            }
        }

        LinearProgressIndicator(
            progress = { progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = PAAppTheme.colors.subtleSurface,
        )
    }
}

@Composable
private fun WelcomeStepContent(
    preferredName: String,
    selectedAvatar: ProfileAvatar,
    onNameChanged: (String) -> Unit,
    onAvatarSelected: (ProfileAvatar) -> Unit,
) {
    var showGallery by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
    ) {
        WelcomeCompanionIllustration()

        Text(
            text = "Your calm daily companion",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "PA-App brings tasks, daily rhythm, and gentle movement together on your device — no account required.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        OutlinedTextField(
            value = preferredName,
            onValueChange = onNameChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("What should we call you? (optional)") },
            placeholder = { Text("e.g. Prashant") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PAAppTheme.colors.cardSurface,
                unfocusedContainerColor = PAAppTheme.colors.cardSurface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = PAAppTheme.colors.borderSubtle,
            ),
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pick a companion avatar",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { showGallery = true },
                    shape = CircleShape,
                    color = PAAppTheme.colors.reminderContainer,
                ) {
                    Text(
                        text = "Gallery (${ProfileAvatar.entries.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = PAAppTheme.colors.onReminderContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                items(
                    items = ProfileAvatar.entries,
                    key = { it.name },
                ) { avatar ->
                    val selected = avatar == selectedAvatar
                    Surface(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onAvatarSelected(avatar) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) PAAppTheme.colors.illustrationInk else PAAppTheme.colors.borderSubtle,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ProfileAvatarBadge(avatar = avatar, size = 40.dp)
                            Text(
                                text = avatar.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        OnboardingLegalFooterRow()
    }

    if (showGallery) {
        AvatarGalleryDialog(
            selectedAvatar = selectedAvatar,
            hasCustomPhoto = false,
            onSelectAvatar = onAvatarSelected,
            onDismiss = { showGallery = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileStepContent(
    uiState: OnboardingUiState,
    onAgeChanged: (String) -> Unit,
    onHeightChanged: (String) -> Unit,
    onWeightChanged: (String) -> Unit,
    onMeasurementSelected: (MeasurementSystem) -> Unit,
    onStepGoalSelected: (Int) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ProfileMeasurementIllustration()
        }

        Text(
            text = "A bit about you",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Everything here is optional. Units and step targets tailor your experience locally; optional metrics only support rough movement estimates and are never medical advice.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PAAppBadgePill(
            text = "Kilometer metric · km · cm · kg",
            containerColor = PAAppTheme.colors.subtleSurface,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            OutlinedTextField(
                value = uiState.ageInput,
                onValueChange = onAgeChanged,
                modifier = Modifier.weight(1f),
                label = { Text("Age") },
                placeholder = { Text("Optional") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = uiState.heightInput,
                onValueChange = onHeightChanged,
                modifier = Modifier.weight(1f),
                label = { Text("Height (${uiState.measurementSystem.heightUnit})") },
                placeholder = { Text("Optional") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = uiState.weightInput,
                onValueChange = onWeightChanged,
                modifier = Modifier.weight(1f),
                label = { Text("Weight (${uiState.measurementSystem.weightUnit})") },
                placeholder = { Text("Optional") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MaterialTheme.shapes.medium,
            )
        }

        Text(
            text = "Daily step goal",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            listOf(4_000, 6_000, 8_000, 10_000, 12_000).forEach { goal ->
                SelectablePillChip(
                    label = "%,d".format(goal),
                    selected = uiState.dailyStepGoal == goal,
                    onClick = { onStepGoalSelected(goal) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun RoutineStepContent(
    uiState: OnboardingUiState,
    onWakeTimeSelected: (LocalTime) -> Unit,
    onSleepTimeSelected: (LocalTime) -> Unit,
    onWorkStartSelected: (LocalTime) -> Unit,
    onWorkEndSelected: (LocalTime) -> Unit,
    onToggleActiveDay: (DayOfWeek) -> Unit,
    onBreakMinutesSelected: (Int) -> Unit,
    onToggleActivityPreference: (ActivityPreference) -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    var editingTimeField by remember { mutableStateOf<RoutineTimeField?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RoutineClockIllustration()
        }

        Text(
            text = "Understand your rhythm",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Share your typical wake, focus, and rest windows so Home offers relevant daily cues.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            RoutineTimeCard(
                label = "Wake up",
                value = TaskDateTimeUtils.formatDueTime(uiState.wakeUpTime, is24Hour),
                onClick = { editingTimeField = RoutineTimeField.WAKE },
                modifier = Modifier.weight(1f),
            )
            RoutineTimeCard(
                label = "Sleep",
                value = TaskDateTimeUtils.formatDueTime(uiState.sleepTime, is24Hour),
                onClick = { editingTimeField = RoutineTimeField.SLEEP },
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            RoutineTimeCard(
                label = "Work / study start",
                value = TaskDateTimeUtils.formatDueTime(uiState.workStartTime, is24Hour),
                onClick = { editingTimeField = RoutineTimeField.WORK_START },
                modifier = Modifier.weight(1f),
            )
            RoutineTimeCard(
                label = "Work / study end",
                value = TaskDateTimeUtils.formatDueTime(uiState.workEndTime, is24Hour),
                onClick = { editingTimeField = RoutineTimeField.WORK_END },
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "Weekly active days",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            val platformLocale = LocalLocale.current.platformLocale
            DayOfWeek.entries.forEach { day ->
                val shortName = day.getDisplayName(TextStyle.NARROW, platformLocale)
                SelectablePillChip(
                    label = shortName,
                    selected = day in uiState.activeWeekDays,
                    onClick = { onToggleActiveDay(day) },
                )
            }
        }

        Text(
            text = "Preferred break rhythm",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            listOf(30, 45, 60, 90).forEach { minutes ->
                SelectablePillChip(
                    label = "Every ${minutes}m",
                    selected = uiState.breakFrequencyMinutes == minutes,
                    onClick = { onBreakMinutesSelected(minutes) },
                )
            }
        }

        Text(
            text = "Movement preferences",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            ActivityPreference.entries.forEach { pref ->
                SelectablePillChip(
                    label = pref.label,
                    selected = pref in uiState.activityPreferences,
                    onClick = { onToggleActivityPreference(pref) },
                )
            }
        }
    }

    editingTimeField?.let { field ->
        val initial = when (field) {
            RoutineTimeField.WAKE -> uiState.wakeUpTime
            RoutineTimeField.SLEEP -> uiState.sleepTime
            RoutineTimeField.WORK_START -> uiState.workStartTime
            RoutineTimeField.WORK_END -> uiState.workEndTime
        }
        val pickerState = rememberTimePickerState(
            initialHour = initial.hour,
            initialMinute = initial.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { editingTimeField = null },
            title = { Text("Select time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = LocalTime.of(pickerState.hour, pickerState.minute)
                        when (field) {
                            RoutineTimeField.WAKE -> onWakeTimeSelected(picked)
                            RoutineTimeField.SLEEP -> onSleepTimeSelected(picked)
                            RoutineTimeField.WORK_START -> onWorkStartSelected(picked)
                            RoutineTimeField.WORK_END -> onWorkEndSelected(picked)
                        }
                        editingTimeField = null
                    },
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTimeField = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun GoalsStepContent(
    uiState: OnboardingUiState,
    onToggleGoal: (PersonalGoal) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            GoalsTargetIllustration()
        }

        Text(
            text = "What matters most right now?",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Select one or more goals to initialise sensible defaults for your daily targets and reminders.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs)) {
            PersonalGoal.entries.forEach { goal ->
                val selected = goal in uiState.personalGoals
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onToggleGoal(goal) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else PAAppTheme.colors.cardSurface,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else PAAppTheme.colors.borderSubtle,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = PAAppTheme.spacing.md,
                            vertical = PAAppTheme.spacing.sm,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = goal.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = PAAppTheme.colors.subtleSurface,
        ) {
            Text(
                text = "Initialised defaults: %,d daily step target · %dm break cadence · editable anytime in Profile.".format(
                    uiState.dailyStepGoal,
                    uiState.breakFrequencyMinutes,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(PAAppTheme.spacing.md),
            )
        }
    }
}

@Composable
private fun PermissionsStepContent(
    uiState: OnboardingUiState,
    onNotificationsStatusChanged: (Boolean) -> Unit,
    onActivityStatusChanged: (Boolean) -> Unit,
    onRouteTrackingChanged: (Boolean) -> Unit,
    onExactAlarmsStatusChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun refreshSnapshot() {
        val snapshot = PermissionStatusHelper.snapshot(context)
        onNotificationsStatusChanged(snapshot.notificationsGranted)
        onActivityStatusChanged(snapshot.activityRecognitionGranted)
        onExactAlarmsStatusChanged(snapshot.exactAlarmsGranted)
    }

    LaunchedEffect(Unit) {
        refreshSnapshot()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onNotificationsStatusChanged(granted)
    }

    val activityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onActivityStatusChanged(granted)
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it }
        if (!granted) {
            onRouteTrackingChanged(false)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            PermissionsShieldIllustration()
        }

        Text(
            text = "Permissions, on your terms",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Every permission is optional. PA-App works smoothly for planning even if you skip all of them.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PermissionCard(
            icon = Icons.Rounded.NotificationsNone,
            title = "Notifications",
            purpose = "Deliver gentle task reminders and focus alerts.",
            granted = uiState.notificationsEnabled,
            actionLabel = if (uiState.notificationsEnabled) "Allowed" else "Allow",
            onActionClick = {
                val perm = PermissionStatusHelper.notificationsPermissionNameOrNull()
                if (perm == null) {
                    onNotificationsStatusChanged(true)
                } else {
                    notificationsLauncher.launch(perm)
                }
            },
        )

        PermissionCard(
            icon = Icons.AutoMirrored.Rounded.DirectionsRun,
            title = "Activity recognition",
            purpose = "Count daily steps and distinguish movement types.",
            granted = uiState.activityTrackingEnabled,
            actionLabel = if (uiState.activityTrackingEnabled) "Allowed" else "Allow",
            onActionClick = {
                val perm = PermissionStatusHelper.activityPermissionNameOrNull()
                if (perm == null) {
                    onActivityStatusChanged(true)
                } else {
                    activityLauncher.launch(perm)
                }
            },
        )

        Surface(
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
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Route recording (optional)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Location is never requested unless you opt in to route recording.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.routeTrackingEnabled,
                        onCheckedChange = { enabled ->
                            onRouteTrackingChanged(enabled)
                            if (enabled && !PermissionStatusHelper.hasLocationPermission(context)) {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }

        PermissionCard(
            icon = Icons.Rounded.Alarm,
            title = "Exact alarms",
            purpose = "Required by Android for dedicated time-critical alarms when enabled.",
            granted = uiState.exactAlarmsEnabled,
            actionLabel = if (uiState.exactAlarmsEnabled) "Ready" else "Review",
            onActionClick = {
                val granted = PermissionStatusHelper.canScheduleExactAlarms(context)
                onExactAlarmsStatusChanged(granted)
                if (!granted) {
                    runCatching {
                        context.startActivity(PermissionStatusHelper.exactAlarmSettingsIntent(context))
                    }
                }
            },
        )

        OnboardingLegalFooterRow()
    }
}

@Composable
private fun OnboardingLegalFooterRow() {
    var activeLegalTitle by remember { mutableStateOf<String?>(null) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { activeLegalTitle = "Privacy Policy" }) {
            Text("Privacy Policy")
        }
        Text(
            text = "·",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { activeLegalTitle = "Terms of Use" }) {
            Text("Terms of Use")
        }
    }
    val openTitle = activeLegalTitle
    if (openTitle != null) {
        LegalDocumentDialog(
            title = openTitle,
            onDismiss = { activeLegalTitle = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompletionStepContent(
    uiState: OnboardingUiState,
) {
    val trimmed = uiState.preferredName.trim()
    val headline = if (trimmed.isNotEmpty()) "You're all set, $trimmed!" else "You're all set!"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = PAAppTheme.spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
    ) {
        CelebrationSparkIllustration()
        Text(
            text = headline,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "Your preferences are saved locally on this device. You can refine or delete them anytime from Home.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            PAAppBadgePill(
                text = "%,d step goal".format(uiState.dailyStepGoal),
                containerColor = PAAppTheme.colors.highlight,
                contentColor = PAAppTheme.colors.onHighlight,
            )
            PAAppBadgePill(
                text = "${uiState.breakFrequencyMinutes}m break rhythm",
                containerColor = PAAppTheme.colors.reminderContainer,
                contentColor = PAAppTheme.colors.onReminderContainer,
            )
            uiState.personalGoals.take(2).forEach { goal ->
                PAAppBadgePill(
                    text = goal.shortTag,
                    containerColor = PAAppTheme.colors.activityContainer,
                    contentColor = PAAppTheme.colors.onActivityContainer,
                )
            }
        }
    }
}

@Composable
private fun OnboardingBottomActions(
    step: OnboardingStep,
    isSaving: Boolean,
    onNextClick: () -> Unit,
    onSkipClick: () -> Unit,
    onFinishToHomeClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = PAAppTheme.spacing.screenHorizontal,
                    vertical = PAAppTheme.spacing.md,
                ),
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            when (step) {
                OnboardingStep.COMPLETE -> {
                    PAAppPrimaryButton(
                        text = "Open Home",
                        onClick = onFinishToHomeClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OnboardingStep.PERMISSIONS -> {
                    PAAppSecondaryButton(
                        text = "Skip for now",
                        onClick = onSkipClick,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f),
                    )
                    PAAppPrimaryButton(
                        text = if (isSaving) "Saving..." else "Finish setup",
                        onClick = onNextClick,
                        enabled = !isSaving,
                        modifier = Modifier.weight(1.3f),
                    )
                }
                else -> {
                    PAAppPrimaryButton(
                        text = if (step == OnboardingStep.WELCOME) "Get started" else "Continue",
                        onClick = onNextClick,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectablePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.borderSubtle,
        ),
    ) {
        Box(
            modifier = Modifier.padding(
                horizontal = PAAppTheme.spacing.md,
                vertical = PAAppTheme.spacing.sm,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RoutineTimeCard(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    purpose: String,
    granted: Boolean,
    actionLabel: String,
    onActionClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (granted) PAAppTheme.colors.activityContainer else PAAppTheme.colors.subtleSurface,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) {
                        PAAppTheme.colors.onActivityContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = purpose,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.xs))
            PAAppSecondaryButton(
                text = actionLabel,
                onClick = onActionClick,
            )
        }
    }
}
