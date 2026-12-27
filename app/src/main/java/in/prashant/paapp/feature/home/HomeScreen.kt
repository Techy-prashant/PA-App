package `in`.prashant.paapp.feature.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.UserAvatarView
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.feature.profile.ProfileSettingsSheet

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onSaveProfileEdits: (UserProfile) -> Unit,
    onRefreshLocalContext: () -> Unit,
    onCycleGreeting: () -> Unit = {},
    onReplayOnboarding: () -> Unit,
    onDeleteProfileData: () -> Unit,
    onToggleTaskCompletion: (Task) -> Unit,
    onTaskClick: (Task) -> Unit,
    onQuickAddTask: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToActivity: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    var showProfileSettings by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        onRefreshLocalContext()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshLocalContext()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                    onGreetingClick = onCycleGreeting,
                    onProfileClick = { showProfileSettings = true },
                )
            }

            item(key = "home_local_map") {
                LocalTravelMapCard(
                    snapshot = uiState.travelSnapshot,
                    themeMode = currentThemeMode,
                    onRequestLocationPermission = {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            ),
                        )
                    },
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
                        onOpenActivity = onNavigateToActivity,
                        modifier = Modifier.weight(1f),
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
                )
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
        )
    }
}

@Composable
private fun HomeCompactMasthead(
    dateLabel: String,
    greeting: String,
    avatar: ProfileAvatar,
    profilePhotoPath: String?,
    onGreetingClick: () -> Unit,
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
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onGreetingClick),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedContent(
                targetState = greeting,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "home_dynamic_greeting",
            ) { currentGreeting ->
                Text(
                    text = currentGreeting,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }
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
