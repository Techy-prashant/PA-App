package `in`.prashant.paapp.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.model.Task
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppEmptyStateCard
import `in`.prashant.paapp.core.design.PAAppIconButton
import `in`.prashant.paapp.core.design.PAAppSecondaryButton
import `in`.prashant.paapp.core.design.PAAppSectionHeader
import `in`.prashant.paapp.core.design.PAAppSurfaceCard
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.feature.planner.TaskRowCard
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onToggleTaskCompletion: (Task) -> Unit,
    onTaskClick: (Task) -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToActivity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showProfileSettings by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = PAAppTheme.spacing.screenHorizontal,
            end = PAAppTheme.spacing.screenHorizontal,
            top = PAAppTheme.spacing.md,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sectionGap),
    ) {
        item(key = "home_header") {
            HomeHeader(
                dateLabel = uiState.dateLabel,
                greeting = uiState.greeting,
                onProfileClick = { showProfileSettings = true },
            )
        }

        item(key = "home_daily_progress") {
            val percentLabel = "${(uiState.todayProgressFraction * 100).roundToInt()}%"
            PAAppSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Today's progress",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    PAAppBadgePill(
                        text = percentLabel,
                        containerColor = PAAppTheme.colors.highlight,
                        contentColor = PAAppTheme.colors.onHighlight,
                    )
                }
                Spacer(modifier = Modifier.height(PAAppTheme.spacing.sm))
                LinearProgressIndicator(
                    progress = { uiState.todayProgressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = PAAppTheme.colors.subtleSurface,
                )
                Spacer(modifier = Modifier.height(PAAppTheme.spacing.sm))
                Text(
                    text = uiState.errorMessage ?: uiState.todayProgressLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (uiState.errorMessage != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        item(key = "home_activity_summary") {
            Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm)) {
                PAAppSectionHeader(
                    title = "Movement & daily goal",
                    trailing = {
                        PAAppSecondaryButton(
                            text = "Open Activity",
                            onClick = onNavigateToActivity,
                        )
                    },
                )
                PAAppSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
                    ) {
                        MetricTile(
                            label = "Steps today",
                            value = uiState.stepsSummary,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Distance",
                            value = uiState.distanceSummary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(PAAppTheme.spacing.sm))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.DirectionsWalk,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = uiState.dailyGoalSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item(key = "home_upcoming_header") {
            PAAppSectionHeader(
                title = "Upcoming tasks",
                subtitle = "Next tasks saved on your device",
                trailing = if (uiState.upcomingTasks.isNotEmpty()) {
                    {
                        PAAppSecondaryButton(
                            text = "Open Planner",
                            onClick = onNavigateToPlanner,
                        )
                    }
                } else {
                    null
                },
            )
        }

        if (!uiState.isLoading && uiState.upcomingTasks.isEmpty()) {
            item(key = "home_upcoming_empty") {
                PAAppEmptyStateCard(
                    icon = Icons.Rounded.NotificationsNone,
                    title = "Nothing scheduled yet",
                    message = "Tasks created with + or inside Planner will appear here automatically.",
                    iconContainerColor = PAAppTheme.colors.reminderContainer,
                    iconTint = PAAppTheme.colors.onReminderContainer,
                    actionLabel = "Go to Planner",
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

    if (showProfileSettings) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProfileSettings = false },
            sheetState = sheetState,
            containerColor = PAAppTheme.colors.cardSurface,
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            ProfileSettingsSheetContent(
                currentThemeMode = currentThemeMode,
                onThemeModeSelected = onThemeModeSelected,
            )
        }
    }
}

@Composable
private fun HomeHeader(
    dateLabel: String,
    greeting: String,
    onProfileClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = greeting,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
        }
        PAAppIconButton(
            icon = Icons.Rounded.PersonOutline,
            contentDescription = "Profile and settings",
            onClick = onProfileClick,
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = PAAppTheme.colors.subtleSurface,
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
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
private fun ProfileSettingsSheetContent(
    currentThemeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = PAAppTheme.spacing.screenHorizontal,
                end = PAAppTheme.spacing.screenHorizontal,
                bottom = PAAppTheme.spacing.xxl,
            ),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
    ) {
        Text(
            text = "Profile & settings",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = "PA-App runs local-first on your device without requiring a cloud account.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            PAAppTheme.colors.borderSubtle
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = PAAppTheme.spacing.sm,
                            vertical = PAAppTheme.spacing.sm,
                        ),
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
    }
}
