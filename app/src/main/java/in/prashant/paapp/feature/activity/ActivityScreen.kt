package `in`.prashant.paapp.feature.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.design.ActivityTrailIllustration
import `in`.prashant.paapp.core.design.AnimatedProgressArc
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppIllustratedEmptyState
import `in`.prashant.paapp.core.design.PAAppSectionHeader
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.WarmEditorialBackdrop
import `in`.prashant.paapp.core.design.editorialEyebrow
import `in`.prashant.paapp.core.design.tabularNumbers
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityScreen(
    uiState: ActivityUiState,
    onHistoryDateSelected: (LocalDate) -> Unit,
    onQuickCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = 112.dp,
) {
    val historyRowState = rememberLazyListState()

    LaunchedEffect(uiState.weekDays) {
        val todayIndex = uiState.weekDays.indexOfFirst { it.isToday }
        if (todayIndex >= 0) {
            historyRowState.scrollToItem(todayIndex)
        }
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

            item(key = "activity_goal_banner") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = PAAppTheme.colors.activityContainer,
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
                            PAAppBadgePill(
                                text = "Tracking connects next phase",
                                containerColor = PAAppTheme.colors.cardSurface,
                                contentColor = PAAppTheme.colors.onActivityContainer,
                            )
                            Text(
                                text = if (uiState.dailyGoalType == DailyGoalType.DISTANCE_KM) {
                                    "%.1f km target".format(uiState.dailyDistanceGoalKm)
                                } else {
                                    "%,d steps target".format(uiState.dailyStepGoal)
                                },
                                style = MaterialTheme.typography.headlineSmall.tabularNumbers(),
                                color = PAAppTheme.colors.onActivityContainer,
                            )
                            Text(
                                text = "Units: ${uiState.measurementSystem.label} (${uiState.measurementSystem.distanceUnit}) · Route opt-in: ${if (uiState.routeTrackingEnabled) "On" else "Off"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.85f),
                            )
                            if (uiState.activityPreferences.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    uiState.activityPreferences.forEach { pref ->
                                        PAAppBadgePill(
                                            text = pref.label,
                                            containerColor = PAAppTheme.colors.highlight,
                                            contentColor = PAAppTheme.colors.onHighlight,
                                        )
                                    }
                                }
                            }
                        }
                        AnimatedProgressArc(
                            progress = 0f,
                            trackColor = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.22f),
                            progressColor = PAAppTheme.colors.highlight,
                            modifier = Modifier.size(68.dp),
                            strokeWidthDp = 6f,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.DirectionsRun,
                                contentDescription = null,
                                tint = PAAppTheme.colors.onActivityContainer,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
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
                        caption = "No fabricated count when tracking is inactive",
                        modifier = Modifier.weight(1f),
                    )
                    MetricEditorialBand(
                        label = "Distance",
                        value = uiState.distanceDisplay,
                        caption = "Step & GPS distances remain separate",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "activity_history_by_date") {
                Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm)) {
                    PAAppSectionHeader(
                        title = "History by date",
                        subtitle = "Daily movement sessions and route logs",
                    )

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

                    Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))

                    if (uiState.records.isEmpty()) {
                        PAAppIllustratedEmptyState(
                            illustration = { ActivityTrailIllustration() },
                            title = "No recorded activity",
                            message = "No walking, running, or route records exist for ${uiState.selectedHistoryDate} yet.",
                            actionLabel = "Preview quick create",
                            onActionClick = onQuickCreateClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricEditorialBand(
    label: String,
    value: String,
    caption: String,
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
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
