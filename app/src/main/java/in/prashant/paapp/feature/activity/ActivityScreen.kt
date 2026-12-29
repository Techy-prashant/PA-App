package `in`.prashant.paapp.feature.activity

import android.Manifest
import android.content.Intent
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import `in`.prashant.paapp.core.activity.StepSensorAvailability
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.model.ActivityHistoryPeriod
import `in`.prashant.paapp.core.data.model.ActivityMetricsCalculator
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.design.ActivityTrailIllustration
import `in`.prashant.paapp.core.design.AdaptiveLayoutContainer
import `in`.prashant.paapp.core.design.AnimatedProgressArc
import `in`.prashant.paapp.core.design.LocalUse24HourFormat
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppIllustratedEmptyState
import `in`.prashant.paapp.core.design.PAAppPrimaryButton
import `in`.prashant.paapp.core.design.PAAppSectionHeader
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityScreen(
    uiState: ActivityUiState,
    onHistoryDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
    onPeriodSelected: (ActivityHistoryPeriod) -> Unit = {},
    onPreviousPeriod: () -> Unit = {},
    onNextPeriod: () -> Unit = {},
    onSelectStartType: (ActivityType) -> Unit = {},
    onToggleWantRouteTracking: (Boolean) -> Unit = {},
    onStartSession: () -> Unit = {},
    onPauseSession: () -> Unit = {},
    onResumeSession: () -> Unit = {},
    onFinishSession: () -> Unit = {},
    onOpenSessionDetail: (Long) -> Unit = {},
    onCloseSessionDetail: () -> Unit = {},
    onRequestDeleteSession: (Long) -> Unit = {},
    onDismissDeleteSession: () -> Unit = {},
    onConfirmDeleteSession: () -> Unit = {},
    onRefreshCapabilities: () -> Unit = {},
    onToggleHabit: (Long) -> Unit = {},
    onAddHabit: (String, `in`.prashant.paapp.core.data.model.HabitCategory) -> Unit = { _, _ -> },
    onDeleteHabit: (Long) -> Unit = {},
    onStartFocusSession: (String, Int) -> Unit = { _, _ -> },
    onFinishFocusSession: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val historyRowState = rememberLazyListState()

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it }
        onToggleWantRouteTracking(granted)
        onRefreshCapabilities()
    }

    val activityRecognitionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        onRefreshCapabilities()
    }

    LaunchedEffect(Unit) {
        onRefreshCapabilities()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.weekDays, uiState.selectedHistoryDate) {
        val idx = uiState.weekDays.indexOfFirst { it.date == uiState.selectedHistoryDate }
        if (idx >= 0) {
            historyRowState.scrollToItem(idx)
        }
    }

    val goalProgress = when (uiState.dailyGoalType) {
        DailyGoalType.DISTANCE_KM -> if (uiState.dailyDistanceGoalKm > 0f) {
            (uiState.todayDistanceKm.toFloat() / uiState.dailyDistanceGoalKm).coerceIn(0f, 1f)
        } else {
            0f
        }
        DailyGoalType.STEPS -> if (uiState.todaySteps != null && uiState.dailyStepGoal > 0) {
            (uiState.todaySteps.toFloat() / uiState.dailyStepGoal.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    WarmEditorialBackdrop(modifier = modifier) {
        AdaptiveLayoutContainer { adaptive ->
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
                item(key = "activity_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs)) {
                        Text(
                            text = "ACTIVITY",
                            style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Movement & trail history",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                }

                if (adaptive.isTwoPane) {
                    item(key = "activity_two_pane_content") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.lg),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                            ) {
                                val activeSession = uiState.trackingState.activeSession
                                if (activeSession != null) {
                                    ActiveSessionBannerCard(
                                        session = activeSession,
                                        liveElapsedMillis = uiState.trackingState.liveElapsedMillis,
                                        routePoints = uiState.trackingState.routePoints,
                                        isForegroundServiceActive = uiState.trackingState.isForegroundServiceActive,
                                        trackingNotice = uiState.trackingState.trackingNotice,
                                        onPause = onPauseSession,
                                        onResume = onResumeSession,
                                        onFinish = onFinishSession,
                                    )
                                } else {
                                    ActivityIdleLauncherCard(
                                        dailyGoalType = uiState.dailyGoalType,
                                        dailyStepGoal = uiState.dailyStepGoal,
                                        dailyDistanceGoalKm = uiState.dailyDistanceGoalKm,
                                        goalProgress = goalProgress,
                                        selectedType = uiState.selectedStartType,
                                        wantRouteTracking = uiState.wantRouteTracking,
                                        trackingState = uiState.trackingState,
                                        onSelectType = onSelectStartType,
                                        onRouteChipClick = {
                                            if (!uiState.trackingState.locationPermissionGranted) {
                                                locationLauncher.launch(
                                                    arrayOf(
                                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                                    ),
                                                )
                                            } else if (!uiState.trackingState.locationServicesEnabled) {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(PermissionStatusHelper.locationSettingsIntent()),
                                                    )
                                                }
                                            } else {
                                                onToggleWantRouteTracking(!uiState.wantRouteTracking)
                                            }
                                        },
                                        onStepChipClick = {
                                            if (uiState.trackingState.stepSensorAvailability == StepSensorAvailability.PERMISSION_REQUIRED) {
                                                val perm = PermissionStatusHelper.activityPermissionNameOrNull()
                                                if (perm != null) {
                                                    activityRecognitionLauncher.launch(perm)
                                                }
                                            }
                                        },
                                        onStartSession = onStartSession,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                                ) {
                                    MetricEditorialBand(
                                        label = "Steps today",
                                        value = uiState.stepsDisplay,
                                        modifier = Modifier.weight(1f),
                                    )
                                    MetricEditorialBand(
                                        label = "Distance",
                                        value = uiState.distanceDisplay,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                            ) {
                                PAAppSectionHeader(title = "History by date")

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ActivityHistoryPeriod.entries.forEach { period ->
                                            val selected = period == uiState.selectedPeriod
                                            Surface(
                                                shape = CircleShape,
                                                color = if (selected) {
                                                    PAAppTheme.colors.highlight
                                                } else {
                                                    PAAppTheme.colors.cardSurface
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.borderSubtle,
                                                ),
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { onPeriodSelected(period) },
                                            ) {
                                                Text(
                                                    text = period.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) {
                                                        PAAppTheme.colors.onHighlight
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        IconButton(
                                            onClick = onPreviousPeriod,
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                contentDescription = "Previous period",
                                            )
                                        }
                                        IconButton(
                                            onClick = onNextPeriod,
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = "Next period",
                                            )
                                        }
                                    }
                                }

                                if (uiState.selectedPeriod == ActivityHistoryPeriod.DAILY) {
                                    LazyRow(
                                        state = historyRowState,
                                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                                    ) {
                                        items(
                                            items = uiState.weekDays,
                                            key = { it.date.toString() },
                                        ) { day ->
                                            HistoryDatePill(
                                                day = day,
                                                selected = day.date == uiState.selectedHistoryDate,
                                                onClick = { onHistoryDateSelected(day.date) },
                                            )
                                        }
                                    }
                                }

                                if (uiState.sessions.isNotEmpty() || uiState.selectedPeriod != ActivityHistoryPeriod.DAILY) {
                                    PeriodSummaryBanner(
                                        periodTitle = uiState.periodTitle,
                                        summary = uiState.periodSummary,
                                    )
                                }

                                if (uiState.isHistoryLoading) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.large,
                                        color = PAAppTheme.colors.subtleSurface,
                                    ) {
                                        Text(
                                            text = "Loading saved activity history…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(PAAppTheme.spacing.md),
                                        )
                                    }
                                } else if (uiState.sessions.isEmpty()) {
                                    PAAppIllustratedEmptyState(
                                        illustration = { ActivityTrailIllustration() },
                                        title = "No recorded activity",
                                        message = when (uiState.selectedPeriod) {
                                            ActivityHistoryPeriod.DAILY -> "Nothing logged for ${uiState.selectedHistoryDate}."
                                            ActivityHistoryPeriod.WEEKLY -> "Nothing logged for ${uiState.periodTitle}."
                                            ActivityHistoryPeriod.MONTHLY -> "Nothing logged in ${uiState.periodTitle}."
                                        },
                                    )
                                } else {
                                    uiState.sessions.forEach { session ->
                                        ActivityHistorySessionRow(
                                            session = session,
                                            onClick = { onOpenSessionDetail(session.id) },
                                            onDeleteClick = { onRequestDeleteSession(session.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                item(key = "activity_session_studio") {
                val activeSession = uiState.trackingState.activeSession
                if (activeSession != null) {
                    ActiveSessionBannerCard(
                        session = activeSession,
                        liveElapsedMillis = uiState.trackingState.liveElapsedMillis,
                        routePoints = uiState.trackingState.routePoints,
                        isForegroundServiceActive = uiState.trackingState.isForegroundServiceActive,
                        trackingNotice = uiState.trackingState.trackingNotice,
                        onPause = onPauseSession,
                        onResume = onResumeSession,
                        onFinish = onFinishSession,
                    )
                } else {
                    ActivityIdleLauncherCard(
                        dailyGoalType = uiState.dailyGoalType,
                        dailyStepGoal = uiState.dailyStepGoal,
                        dailyDistanceGoalKm = uiState.dailyDistanceGoalKm,
                        goalProgress = goalProgress,
                        selectedType = uiState.selectedStartType,
                        wantRouteTracking = uiState.wantRouteTracking,
                        trackingState = uiState.trackingState,
                        onSelectType = onSelectStartType,
                        onRouteChipClick = {
                            if (!uiState.trackingState.locationPermissionGranted) {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    ),
                                )
                            } else if (!uiState.trackingState.locationServicesEnabled) {
                                runCatching {
                                    context.startActivity(
                                        Intent(PermissionStatusHelper.locationSettingsIntent()),
                                    )
                                }
                            } else {
                                onToggleWantRouteTracking(!uiState.wantRouteTracking)
                            }
                        },
                        onStepChipClick = {
                            if (uiState.trackingState.stepSensorAvailability == StepSensorAvailability.PERMISSION_REQUIRED) {
                                val perm = PermissionStatusHelper.activityPermissionNameOrNull()
                                if (perm != null) {
                                    activityRecognitionLauncher.launch(perm)
                                }
                            }
                        },
                        onStartSession = onStartSession,
                    )
                }
            }

            item(key = "activity_metrics") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    MetricEditorialBand(
                        label = "Steps today",
                        value = uiState.stepsDisplay,
                        modifier = Modifier.weight(1f),
                    )
                    MetricEditorialBand(
                        label = "GPS distance",
                        value = uiState.distanceDisplay,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "activity_history_header") {
                Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm)) {
                    PAAppSectionHeader(
                        title = "History by date",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ActivityHistoryPeriod.entries.forEach { period ->
                                val selected = period == uiState.selectedPeriod
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) {
                                        PAAppTheme.colors.highlight
                                    } else {
                                        PAAppTheme.colors.cardSurface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.borderSubtle,
                                    ),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onPeriodSelected(period) },
                                ) {
                                    Text(
                                        text = period.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
                                            PAAppTheme.colors.onHighlight
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            IconButton(
                                onClick = onPreviousPeriod,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous period",
                                )
                            }
                            IconButton(
                                onClick = onNextPeriod,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next period",
                                )
                            }
                        }
                    }

                    if (uiState.selectedPeriod == ActivityHistoryPeriod.DAILY) {
                        LazyRow(
                            state = historyRowState,
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                        ) {
                            items(
                                items = uiState.weekDays,
                                key = { it.date.toString() },
                            ) { day ->
                                HistoryDatePill(
                                    day = day,
                                    selected = day.date == uiState.selectedHistoryDate,
                                    onClick = { onHistoryDateSelected(day.date) },
                                )
                            }
                        }
                    }

                    if (uiState.sessions.isNotEmpty() || uiState.selectedPeriod != ActivityHistoryPeriod.DAILY) {
                        PeriodSummaryBanner(
                            periodTitle = uiState.periodTitle,
                            summary = uiState.periodSummary,
                        )
                    }
                }
            }

            if (uiState.isHistoryLoading) {
                item(key = "activity_loading") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = PAAppTheme.colors.subtleSurface,
                    ) {
                        Text(
                            text = "Loading saved activity history…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(PAAppTheme.spacing.md),
                        )
                    }
                }
            } else if (uiState.sessions.isEmpty()) {
                item(key = "activity_empty") {
                    Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))
                    PAAppIllustratedEmptyState(
                        illustration = { ActivityTrailIllustration() },
                        title = "No recorded activity",
                        message = when (uiState.selectedPeriod) {
                            ActivityHistoryPeriod.DAILY -> "Nothing logged for ${uiState.selectedHistoryDate}."
                            ActivityHistoryPeriod.WEEKLY -> "Nothing logged for ${uiState.periodTitle}."
                            ActivityHistoryPeriod.MONTHLY -> "Nothing logged in ${uiState.periodTitle}."
                        },
                    )
                }
            } else {
                items(
                    items = uiState.sessions,
                    key = { "activity_session_${it.id}" },
                ) { session ->
                    ActivityHistorySessionRow(
                        session = session,
                        onClick = { onOpenSessionDetail(session.id) },
                        onDeleteClick = { onRequestDeleteSession(session.id) },
                    )
                }
                }

            item(key = "activity_auto_steps_card") {
                AutoStepsDashboardCard(
                    todayAutoSteps = uiState.todayAutoSteps,
                    dailyStepGoal = uiState.dailyStepGoal,
                    strideLengthMeters = uiState.strideLengthMeters,
                    estimatedDistanceKm = uiState.autoEstimatedDistanceKm,
                    estimatedDurationLabel = uiState.autoEstimatedDurationLabel,
                    estimatedCaloriesKcal = uiState.autoEstimatedCaloriesKcal,
                    sensorLabel = uiState.sensorLabel,
                    sensorAvailability = uiState.sensorAvailability,
                    ignoringBatteryOpt = PermissionStatusHelper.isIgnoringBatteryOptimizations(context),
                    onGrantActivityPermission = {
                        val perm = PermissionStatusHelper.activityPermissionNameOrNull()
                        if (perm != null) {
                            activityRecognitionLauncher.launch(perm)
                        }
                    },
                    onOpenBatterySettings = {
                        runCatching {
                            context.startActivity(PermissionStatusHelper.batteryOptimizationSettingsIntent())
                        }
                    },
                )
            }

            item(key = "activity_step_trends") {
                StepTrendChartCard(
                    weeklyPoints = uiState.weeklyStepTrend,
                    monthlyPoints = uiState.monthlyStepTrend,
                    dailyGoal = uiState.dailyStepGoal,
                )
            }

            uiState.weeklyInsights?.let { insights ->
                item(key = "activity_weekly_insights") {
                    WeeklyInsightsSummaryCard(insights = insights)
                }
            }

            item(key = "activity_focus_mode") {
                FocusTimerCard(
                    activeFocusSession = uiState.activeFocusSession,
                    focusRemainingSeconds = uiState.focusRemainingSeconds,
                    onStartFocus = onStartFocusSession,
                    onFinishFocus = onFinishFocusSession,
                )
            }

            item(key = "activity_habits_card") {
                HabitsCompactCard(
                    habits = uiState.habitsWithStats,
                    onToggleHabit = onToggleHabit,
                    onAddHabit = onAddHabit,
                    onDeleteHabit = onDeleteHabit,
                )
            }
            }
        }
        }
    }

    val detail = uiState.selectedSessionDetail
    if (detail != null) {
        ActivitySessionDetailSheet(
            detail = detail,
            pendingDeleteSessionId = uiState.pendingDeleteSessionId,
            onRequestDelete = onRequestDeleteSession,
            onDismissDeleteConfirmation = onDismissDeleteSession,
            onConfirmDelete = onConfirmDeleteSession,
            onDismiss = onCloseSessionDetail,
        )
    } else if (uiState.pendingDeleteSessionId != null) {
        AlertDialog(
            onDismissRequest = onDismissDeleteSession,
            title = { Text("Delete activity session?") },
            text = {
                Text("This permanently removes the session and its recorded route points from your device.")
            },
            confirmButton = {
                TextButton(onClick = onConfirmDeleteSession) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteSession) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivityIdleLauncherCard(
    dailyGoalType: DailyGoalType,
    dailyStepGoal: Int,
    dailyDistanceGoalKm: Float,
    goalProgress: Float,
    selectedType: ActivityType,
    wantRouteTracking: Boolean,
    trackingState: `in`.prashant.paapp.core.activity.LiveActivityTrackingState,
    onSelectType: (ActivityType) -> Unit,
    onRouteChipClick: () -> Unit,
    onStepChipClick: () -> Unit,
    onStartSession: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.activityContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                ) {
                    PAAppBadgePill(
                        text = "Ready to track",
                        containerColor = PAAppTheme.colors.cardSurface,
                        contentColor = PAAppTheme.colors.onActivityContainer,
                    )
                    Text(
                        text = if (dailyGoalType == DailyGoalType.DISTANCE_KM) {
                            "%.1f km target".format(dailyDistanceGoalKm)
                        } else {
                            "%,d steps target".format(dailyStepGoal)
                        },
                        style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
                        color = PAAppTheme.colors.onActivityContainer,
                    )
                }
                AnimatedProgressArc(
                    progress = goalProgress,
                    trackColor = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.22f),
                    progressColor = PAAppTheme.colors.highlight,
                    modifier = Modifier.size(64.dp),
                    strokeWidthDp = 6f,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
                        contentDescription = null,
                        tint = PAAppTheme.colors.onActivityContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActivityType.entries.forEach { type ->
                    val selected = type == selectedType
                    val icon = when (type) {
                        ActivityType.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
                        ActivityType.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
                        ActivityType.MOVEMENT -> Icons.AutoMirrored.Rounded.DirectionsBike
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onSelectType(type) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) PAAppTheme.colors.onHighlight else PAAppTheme.colors.onActivityContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PAAppTheme.colors.onHighlight else PAAppTheme.colors.onActivityContainer,
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val routeLabel = when {
                    !trackingState.locationPermissionGranted -> "Route: Grant location"
                    !trackingState.locationServicesEnabled -> "Route: Location off"
                    wantRouteTracking -> "Route GPS: On"
                    else -> "Route GPS: Off"
                }
                Surface(
                    shape = CircleShape,
                    color = PAAppTheme.colors.cardSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onRouteChipClick),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = null,
                            tint = PAAppTheme.colors.onActivityContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = routeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = PAAppTheme.colors.onActivityContainer,
                        )
                    }
                }

                val stepLabel = when (trackingState.stepSensorAvailability) {
                    StepSensorAvailability.AVAILABLE -> "Steps: Sensor ready"
                    StepSensorAvailability.PERMISSION_REQUIRED -> "Steps: Grant activity"
                    StepSensorAvailability.HARDWARE_UNAVAILABLE -> "Steps: Unavailable"
                }
                Surface(
                    shape = CircleShape,
                    color = PAAppTheme.colors.cardSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(
                            if (trackingState.stepSensorAvailability == StepSensorAvailability.PERMISSION_REQUIRED) {
                                Modifier.clickable(onClick = onStepChipClick)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Text(
                        text = stepLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = PAAppTheme.colors.onActivityContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Text(
                text = "Sessions track only after you press Start. Screen-off route or step tracking uses a foreground service notification.",
                style = MaterialTheme.typography.bodySmall,
                color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.85f),
            )

            PAAppPrimaryButton(
                text = "Start ${selectedType.label.lowercase()}",
                onClick = onStartSession,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSessionBannerCard(
    session: ActivitySession,
    liveElapsedMillis: Long,
    routePoints: List<`in`.prashant.paapp.core.data.model.ActivityRoutePoint>,
    isForegroundServiceActive: Boolean,
    trackingNotice: String?,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
) {
    val isPaused = session.status == ActivitySessionStatus.PAUSED
    val pace = ActivityMetricsCalculator.paceMinutesPerKm(session.distanceKm, liveElapsedMillis)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.activityContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PAAppBadgePill(
                    text = if (isPaused) "${session.activityType.label} · Paused" else "${session.activityType.label} · Live",
                    containerColor = if (isPaused) PAAppTheme.colors.cardSurface else PAAppTheme.colors.highlight,
                    contentColor = if (isPaused) PAAppTheme.colors.onActivityContainer else PAAppTheme.colors.onHighlight,
                )
                PAAppBadgePill(
                    text = when {
                        isForegroundServiceActive -> "Foreground tracking"
                        session.routeTrackingEnabled -> "Screen-on GPS"
                        else -> "Timer local"
                    },
                    containerColor = PAAppTheme.colors.cardSurface,
                    contentColor = PAAppTheme.colors.onActivityContainer,
                )
            }

            Text(
                text = ActivityMetricsCalculator.formatDuration(liveElapsedMillis),
                style = MaterialTheme.typography.displayMedium.tabularNumbers(),
                color = PAAppTheme.colors.onActivityContainer,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "%.2f km".format(session.distanceKm),
                    style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                    color = PAAppTheme.colors.onActivityContainer,
                )
                Text(
                    text = "Pace ${ActivityMetricsCalculator.formatPace(pace)}",
                    style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                    color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.85f),
                )
                Text(
                    text = session.stepsCount?.let { "%,d steps".format(it) } ?: "Steps unavailable",
                    style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                    color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.85f),
                )
            }

            if (routePoints.size >= 2) {
                SessionRoutePreviewCard(
                    activityType = session.activityType,
                    distanceKm = session.distanceKm,
                    points = routePoints,
                    lineColor = MaterialTheme.colorScheme.secondary,
                )
            }

            if (!trackingNotice.isNullOrBlank()) {
                Text(
                    text = trackingNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.85f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                OutlinedButton(
                    onClick = if (isPaused) onResume else onPause,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, PAAppTheme.colors.onActivityContainer.copy(alpha = 0.35f)),
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = PAAppTheme.colors.onActivityContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = if (isPaused) "Resume" else "Pause",
                        color = PAAppTheme.colors.onActivityContainer,
                    )
                }

                Button(
                    onClick = onFinish,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Finish")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodSummaryBanner(
    periodTitle: String,
    summary: `in`.prashant.paapp.core.data.model.ActivitySummaryStats,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = periodTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (summary.currentStreakDays > 0) {
                    PAAppBadgePill(
                        text = "${summary.currentStreakDays}d streak",
                        containerColor = PAAppTheme.colors.highlight,
                        contentColor = PAAppTheme.colors.onHighlight,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${summary.sessionCount} sessions",
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "%.2f km".format(summary.totalDistanceKm),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = ActivityMetricsCalculator.formatDuration(summary.totalActiveDurationMillis),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                summary.totalEstimatedCaloriesKcal?.let { kcal ->
                    Text(
                        text = "~$kcal kcal (est.)",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivityHistorySessionRow(
    session: ActivitySession,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val is24Hour = LocalUse24HourFormat.current
    val fmt = remember(is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    val icon = when (session.activityType) {
        ActivityType.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
        ActivityType.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
        ActivityType.MOVEMENT -> Icons.AutoMirrored.Rounded.DirectionsBike
    }
    val accent = when (session.activityType) {
        ActivityType.WALKING -> MaterialTheme.colorScheme.secondary
        ActivityType.RUNNING -> MaterialTheme.colorScheme.tertiary
        ActivityType.MOVEMENT -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .semantics {
                contentDescription = "View ${session.activityType.label} session details"
            }
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = CircleShape,
                color = PAAppTheme.colors.activityContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = session.activityType.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PAAppBadgePill(
                        text = "%.2f km".format(session.distanceKm),
                        containerColor = PAAppTheme.colors.activityContainer,
                        contentColor = PAAppTheme.colors.onActivityContainer,
                    )
                    PAAppBadgePill(
                        text = ActivityMetricsCalculator.formatDuration(session.activeDurationMillis),
                        containerColor = PAAppTheme.colors.subtleSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PAAppBadgePill(
                        text = fmt.format(Date(session.startedAtMillis)),
                        containerColor = PAAppTheme.colors.subtleSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    session.estimatedCaloriesKcal?.let { kcal ->
                        PAAppBadgePill(
                            text = "~$kcal kcal",
                            containerColor = PAAppTheme.colors.subtleSurface,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${session.activityType.label}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun MetricEditorialBand(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.subtleSurface,
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun HistoryDatePill(
    day: DayChipItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            PAAppTheme.colors.cardSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.secondary
            } else {
                PAAppTheme.colors.borderSubtle
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = PAAppTheme.spacing.sm,
                vertical = PAAppTheme.spacing.xs,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
        ) {
            Text(
                text = day.dayShort,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = day.dayNumber,
                style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}
