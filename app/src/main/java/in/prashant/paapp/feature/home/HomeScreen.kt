package `in`.prashant.paapp.feature.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.design.AdaptiveLayoutContainer
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.UserAvatarView
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.core.privacy.PAAppBackupDataManager
import `in`.prashant.paapp.feature.profile.ProfileSettingsSheet

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onSaveProfileEdits: (UserProfile) -> Unit,
    onRefreshLocalContext: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onDeleteProfileData: () -> Unit,
    onToggleTaskCompletion: (ScheduledTaskItem) -> Unit,
    onTaskClick: (ScheduledTaskItem) -> Unit,
    onQuickAddTask: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToActivity: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
    onStartLocationUpdates: () -> Unit = onRefreshLocalContext,
    onStopLocationUpdates: () -> Unit = {},
    onSetMapAutoFollow: (Boolean) -> Unit = {},
    onRecalibrateHomeReference: () -> Unit = {},
    onResetHomeReference: () -> Unit = {},
    onToggleReminderCompleted: (Reminder) -> Unit = {},
    onReminderClick: (Reminder) -> Unit = {},
    onAlarmClick: (FocusAlarm) -> Unit = {},
    onSnoozeAlarm: (Long) -> Unit = {},
    onDismissAlarm: (Long) -> Unit = {},
    backupDataManager: PAAppBackupDataManager? = null,
    onWipeAllDataCompleted: () -> Unit = {},
) {
    var showProfileSettings by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        onRefreshLocalContext()
        onStartLocationUpdates()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    onRefreshLocalContext()
                    onStartLocationUpdates()
                }
                Lifecycle.Event.ON_STOP -> onStopLocationUpdates()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            onStopLocationUpdates()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            onSaveProfileEdits(uiState.userProfile.copy(routeTrackingEnabled = true))
        }
        onRefreshLocalContext()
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
                    top = PAAppTheme.spacing.sm,
                    bottom = bottomContentPadding + PAAppTheme.spacing.md,
                ),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
            ) {
                item(key = "home_masthead") {
                    HomeCompactMasthead(
                        dateLabel = uiState.dateLabel,
                        greeting = uiState.greeting,
                        avatar = uiState.avatar,
                        profilePhotoPath = uiState.profilePhotoPath,
                        onProfileClick = { showProfileSettings = true },
                    )
                }

                if (adaptive.isTwoPane) {
                    item(key = "home_two_pane_content") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.lg),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1.05f),
                                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                            ) {
                                LocalTravelMapCard(
                                    snapshot = uiState.travelSnapshot,
                                    liveLocationState = uiState.liveLocationState,
                                    themeMode = currentThemeMode,
                                    onRequestLocationPermission = {
                                        locationLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                            ),
                                        )
                                    },
                                    onRetryLocation = onRefreshLocalContext,
                                    onSetAutoFollow = onSetMapAutoFollow,
                                    onOpenActivityTab = onNavigateToActivity,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                                ) {
                                    PlannerAchievementWidget(
                                        completedCount = uiState.completedTodayCount,
                                        totalCount = uiState.totalTodayCount,
                                        progressFraction = uiState.todayProgressFraction,
                                        overdueCount = uiState.overdueCount,
                                        onOpenPlanner = onNavigateToPlanner,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ActivityDistanceWidget(
                                        todaySteps = uiState.travelSnapshot.todaySteps,
                                        todayDistanceKm = uiState.travelSnapshot.todayDistanceKm,
                                        dailyGoalType = uiState.dailyGoalType,
                                        dailyStepGoal = uiState.dailyStepGoal,
                                        dailyDistanceGoalKm = uiState.dailyDistanceGoalKm,
                                        estimatedStepDistanceKm = uiState.autoEstimatedDistanceKm,
                                        onOpenActivity = onNavigateToActivity,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                            ) {
                                uiState.activeActivitySession?.let { activeSession ->
                                    ActiveActivityHomeStrip(
                                        session = activeSession,
                                        onOpenActivity = onNavigateToActivity,
                                    )
                                }
                                NextUpcomingTaskSection(
                                    nextTask = uiState.nextUpcomingTask,
                                    remainingCount = uiState.remainingUpcomingCount,
                                    referenceDate = uiState.referenceDate,
                                    referenceTime = uiState.referenceTime,
                                    onToggleComplete = onToggleTaskCompletion,
                                    onTaskClick = onTaskClick,
                                    onOpenPlanner = onNavigateToPlanner,
                                    onQuickAddTask = onQuickAddTask,
                                    nextReminder = uiState.nextUpcomingReminder,
                                    nextAlarm = uiState.nextUpcomingAlarm,
                                    nextEvent = uiState.nextUpcomingEvent,
                                    ringingAlarm = uiState.ringingAlarm,
                                    onToggleReminderComplete = onToggleReminderCompleted,
                                    onReminderClick = onReminderClick,
                                    onAlarmClick = onAlarmClick,
                                    onSnoozeAlarm = onSnoozeAlarm,
                                    onDismissAlarm = onDismissAlarm,
                                )
                            }
                        }
                    }
                } else {
                    item(key = "home_local_map") {
                        LocalTravelMapCard(
                            snapshot = uiState.travelSnapshot,
                            liveLocationState = uiState.liveLocationState,
                            themeMode = currentThemeMode,
                            onRequestLocationPermission = {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                    ),
                                )
                            },
                            onRetryLocation = onRefreshLocalContext,
                            onSetAutoFollow = onSetMapAutoFollow,
                            onOpenActivityTab = onNavigateToActivity,
                        )
                    }

                    item(key = "home_interactive_numbers") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                        ) {
                            PlannerAchievementWidget(
                                completedCount = uiState.completedTodayCount,
                                totalCount = uiState.totalTodayCount,
                                progressFraction = uiState.todayProgressFraction,
                                overdueCount = uiState.overdueCount,
                                onOpenPlanner = onNavigateToPlanner,
                                modifier = Modifier.weight(1f),
                            )
                            ActivityDistanceWidget(
                                todaySteps = uiState.travelSnapshot.todaySteps,
                                todayDistanceKm = uiState.travelSnapshot.todayDistanceKm,
                                dailyGoalType = uiState.dailyGoalType,
                                dailyStepGoal = uiState.dailyStepGoal,
                                dailyDistanceGoalKm = uiState.dailyDistanceGoalKm,
                                estimatedStepDistanceKm = uiState.autoEstimatedDistanceKm,
                                onOpenActivity = onNavigateToActivity,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    uiState.activeActivitySession?.let { activeSession ->
                        item(key = "home_active_activity_pill") {
                            ActiveActivityHomeStrip(
                                session = activeSession,
                                onOpenActivity = onNavigateToActivity,
                            )
                        }
                    }

                    item(key = "home_next_upcoming") {
                        NextUpcomingTaskSection(
                            nextTask = uiState.nextUpcomingTask,
                            remainingCount = uiState.remainingUpcomingCount,
                            referenceDate = uiState.referenceDate,
                            referenceTime = uiState.referenceTime,
                            onToggleComplete = onToggleTaskCompletion,
                            onTaskClick = onTaskClick,
                            onOpenPlanner = onNavigateToPlanner,
                            onQuickAddTask = onQuickAddTask,
                            nextReminder = uiState.nextUpcomingReminder,
                            nextAlarm = uiState.nextUpcomingAlarm,
                            nextEvent = uiState.nextUpcomingEvent,
                            ringingAlarm = uiState.ringingAlarm,
                            onToggleReminderComplete = onToggleReminderCompleted,
                            onReminderClick = onReminderClick,
                            onAlarmClick = onAlarmClick,
                            onSnoozeAlarm = onSnoozeAlarm,
                            onDismissAlarm = onDismissAlarm,
                        )
                    }
                }
            }
        }
    }

    if (showProfileSettings) {
        ProfileSettingsSheet(
            userProfile = uiState.userProfile,
            currentThemeMode = currentThemeMode,
            onThemeModeSelected = onThemeModeSelected,
            onSaveProfileEdits = { updated ->
                onSaveProfileEdits(updated)
                onRefreshLocalContext()
            },
            onReplayOnboarding = onReplayOnboarding,
            onDeleteProfileData = onDeleteProfileData,
            onDismiss = { showProfileSettings = false },
            hasHomeReferenceSaved = uiState.liveLocationState.referenceLocation != null,
            hasCurrentFixForRecalibration = uiState.liveLocationState.currentLocation != null,
            onRecalibrateHomeReference = onRecalibrateHomeReference,
            onResetHomeReference = onResetHomeReference,
            isLocationServicesEnabled = uiState.liveLocationState.availabilityState != `in`.prashant.paapp.core.data.model.LocationAvailabilityState.SERVICES_DISABLED,
            locationPermissionState = uiState.liveLocationState.permissionState,
            backupDataManager = backupDataManager,
            onWipeAllDataCompleted = onWipeAllDataCompleted,
        )
    }
}

@Composable
private fun HomeCompactMasthead(
    dateLabel: String,
    greeting: String,
    avatar: ProfileAvatar,
    profilePhotoPath: String?,
    onProfileClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }
        Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
        Surface(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "Profile and settings" }
                .clickable(onClick = onProfileClick),
            shape = CircleShape,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.5.dp, PAAppTheme.colors.borderSubtle),
        ) {
            Box(contentAlignment = Alignment.Center) {
                UserAvatarView(
                    avatar = avatar,
                    profilePhotoPath = profilePhotoPath,
                    size = 44.dp,
                )
            }
        }
    }
}

@Composable
private fun ActiveActivityHomeStrip(
    session: ActivitySession,
    onOpenActivity: () -> Unit,
) {
    val label = if (session.status == ActivitySessionStatus.PAUSED) {
        "${session.activityType.label} paused"
    } else {
        "${session.activityType.label} recording"
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenActivity),
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.activityContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PAAppTheme.spacing.md, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = PAAppTheme.colors.onActivityContainer,
                )
                Text(
                    text = "%.2f km · Tap to manage session".format(session.distanceKm),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.8f),
                )
            }
            PAAppBadgePill(
                text = if (session.status == ActivitySessionStatus.PAUSED) "Paused" else "Live",
                containerColor = PAAppTheme.colors.highlight,
                contentColor = PAAppTheme.colors.onHighlight,
            )
        }
    }
}
