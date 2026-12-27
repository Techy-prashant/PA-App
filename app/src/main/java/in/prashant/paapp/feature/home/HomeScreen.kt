package `in`.prashant.paapp.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import `in`.prashant.paapp.core.data.model.ProfileAvatar
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.data.model.UserProfile
import `in`.prashant.paapp.core.design.AnimatedProgressArc
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppIllustratedEmptyState
import `in`.prashant.paapp.core.design.PAAppSectionHeader
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.PlannerEmptyIllustration
import `in`.prashant.paapp.core.design.ProfileAvatarBadge
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.WelcomeCompanionIllustration
import `in`.prashant.paapp.core.design.CelebrationSparkIllustration
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import `in`.prashant.paapp.feature.planner.TaskRowCard
import `in`.prashant.paapp.feature.profile.ProfileSettingsSheet
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onSaveProfileEdits: (UserProfile) -> Unit,
    onReplayOnboarding: () -> Unit,
    onDeleteProfileData: () -> Unit,
    onToggleTaskCompletion: (Task) -> Unit,
    onTaskClick: (Task) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToActivity: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    var showProfileSettings by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val activityPermGranted = remember(context) {
        PermissionStatusHelper.hasActivityRecognitionPermission(context)
    }

    WarmEditorialBackdrop(modifier = modifier) {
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
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.lg),
        ) {
            item(key = "home_masthead") {
                HomeEditorialMasthead(
                    dateLabel = uiState.dateLabel,
                    greeting = uiState.greeting,
                    routineHint = uiState.routineHint,
                    avatar = uiState.avatar,
                    onProfileClick = { showProfileSettings = true },
                )
            }

            item(key = "home_hero_momentum") {
                HomeMomentumHero(
                    uiState = uiState,
                )
            }

            item(key = "home_movement_band") {
                HomeMovementBand(
                    dailyStepGoal = uiState.dailyStepGoal,
                    distanceUnit = uiState.measurementSystem.distanceUnit,
                    activityPermissionGranted = activityPermGranted,
                    onOpenActivity = onNavigateToActivity,
                )
            }

            item(key = "home_upcoming_header") {
                PAAppSectionHeader(
                    title = "Up next",
                    subtitle = "Focus on what matters next",
                    trailing = {
                        TextButton(onClick = onNavigateToPlanner) {
                            Text("Planner")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                )
            }

            if (!uiState.isLoading && uiState.upcomingTasks.isEmpty()) {
                item(key = "home_upcoming_empty") {
                    PAAppIllustratedEmptyState(
                        illustration = { PlannerEmptyIllustration() },
                        title = "Your day is open",
                        message = "Tap + to add a task, or review your schedule inside Planner.",
                        actionLabel = "Open Planner",
                        onActionClick = onNavigateToPlanner,
                    )
                }
            } else if (uiState.upcomingTasks.isNotEmpty()) {
                items(
                    items = uiState.upcomingTasks,
                    key = { "home_task_${it.id}" },
                ) { task ->
                    TaskRowCard(
                        task = task,
                        referenceDate = uiState.referenceDate,
                        referenceTime = uiState.referenceTime,
                        onToggleComplete = { onToggleTaskCompletion(task) },
                        onClick = { onTaskClick(task) },
                    )
                }

                if (uiState.remainingUpcomingCount > 0) {
                    item(key = "home_more_tasks") {
                        Text(
                            text = "+${uiState.remainingUpcomingCount} more task(s) in Planner",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onNavigateToPlanner)
                                .padding(vertical = PAAppTheme.spacing.xxs),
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
            onSaveProfileEdits = onSaveProfileEdits,
            onReplayOnboarding = onReplayOnboarding,
            onDeleteProfileData = onDeleteProfileData,
            onDismiss = { showProfileSettings = false },
        )
    }
}

@Composable
private fun HomeEditorialMasthead(
    dateLabel: String,
    greeting: String,
    routineHint: String,
    avatar: ProfileAvatar,
    onProfileClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall.editorialEyebrow(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Spacer(modifier = Modifier.width(PAAppTheme.spacing.sm))
            Surface(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Profile and settings" }
                    .clickable(onClick = onProfileClick),
                shape = CircleShape,
                color = PAAppTheme.colors.cardSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ProfileAvatarBadge(avatar = avatar, size = 40.dp)
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = PAAppTheme.colors.subtleSurface,
        ) {
            Text(
                text = routineHint,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = PAAppTheme.spacing.sm,
                    vertical = 6.dp,
                ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeMomentumHero(
    uiState: HomeUiState,
) {
    val percent = (uiState.todayProgressFraction * 100).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.heroBanner,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    AnimatedProgressArc(
                        progress = uiState.todayProgressFraction,
                        trackColor = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.18f),
                        progressColor = PAAppTheme.colors.highlight,
                        modifier = Modifier.size(56.dp),
                        strokeWidthDp = 6f,
                    ) {
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                            color = PAAppTheme.colors.onHeroBanner,
                        )
                    }
                    Column {
                        Text(
                            text = "Today's momentum",
                            style = MaterialTheme.typography.titleMedium,
                            color = PAAppTheme.colors.onHeroBanner,
                        )
                        Text(
                            text = uiState.errorMessage ?: uiState.todayProgressLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.80f),
                        )
                    }
                }

                if (uiState.personalGoals.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        uiState.personalGoals.take(2).forEach { goal ->
                            PAAppBadgePill(
                                text = goal.shortTag,
                                containerColor = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.14f),
                                contentColor = PAAppTheme.colors.onHeroBanner,
                            )
                        }
                    }
                }
            }

            if (uiState.allTodayTasksDone) {
                CelebrationSparkIllustration(modifier = Modifier.size(92.dp))
            } else {
                WelcomeCompanionIllustration(modifier = Modifier.size(92.dp))
            }
        }
    }
}

@Composable
private fun HomeMovementBand(
    dailyStepGoal: Int,
    distanceUnit: String,
    activityPermissionGranted: Boolean,
    onOpenActivity: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenActivity),
        shape = MaterialTheme.shapes.large,
        color = PAAppTheme.colors.subtleSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(PAAppTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(PAAppTheme.colors.activityContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    contentDescription = null,
                    tint = PAAppTheme.colors.onActivityContainer,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                ) {
                    Text(
                        text = "Goal %,d steps".format(dailyStepGoal),
                        style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    PAAppBadgePill(
                        text = distanceUnit,
                        containerColor = PAAppTheme.colors.cardSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (activityPermissionGranted) {
                        "Activity sensor tracking connects in the Activity phase — no fabricated steps."
                    } else {
                        "Activity permission not granted · Tracking connects in Activity phase."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Activity",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
