package `in`.prashant.paapp.feature.activity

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.DayChipItem
import `in`.prashant.paapp.core.data.FoundationShellRepository
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppEmptyStateCard
import `in`.prashant.paapp.core.design.PAAppSectionHeader
import `in`.prashant.paapp.core.design.PAAppSurfaceCard
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import java.time.LocalDate

@Composable
fun ActivityScreen(
    repository: FoundationShellRepository,
    onQuickCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekDays = remember { repository.buildWeekStrip() }
    val records = remember { repository.getInitialActivityRecords() }
    var selectedHistoryDateIso by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val historyRowState = rememberLazyListState()

    LaunchedEffect(weekDays) {
        val todayIndex = weekDays.indexOfFirst { it.isToday }
        if (todayIndex >= 0) {
            historyRowState.scrollToItem(todayIndex)
        }
    }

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
        item(key = "activity_header") {
            Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs)) {
                Text(
                    text = "Activity",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = "Walking, running, travel movement and date-organised records",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "activity_metrics") {
            Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm)) {
                PAAppSectionHeader(
                    title = "Steps & distance",
                    trailing = {
                        PAAppBadgePill(
                            text = "Tracking inactive",
                            containerColor = PAAppTheme.colors.activityContainer,
                            contentColor = PAAppTheme.colors.onActivityContainer,
                        )
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    ActivitySummaryCard(
                        label = "Steps",
                        value = "0",
                        caption = "Step sensor connects in Activity phase",
                        modifier = Modifier.weight(1f),
                    )
                    ActivitySummaryCard(
                        label = "Distance",
                        value = "0.0 km",
                        caption = "Session & step distances kept distinct",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "activity_history_by_date") {
            Column(verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm)) {
                PAAppSectionHeader(
                    title = "History by date",
                    subtitle = "Daily sessions, route history and streaks",
                )

                LazyRow(
                    state = historyRowState,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                ) {
                    items(
                        items = weekDays,
                        key = { it.date.toString() },
                    ) { day ->
                        HistoryDatePill(
                            day = day,
                            selected = day.date.toString() == selectedHistoryDateIso,
                            onClick = { selectedHistoryDateIso = day.date.toString() },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))

                if (records.isEmpty()) {
                    PAAppEmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                        title = "No recorded activity",
                        message = "No walking, running, or travel records exist for $selectedHistoryDateIso yet. Start an activity once tracking is enabled.",
                        iconContainerColor = PAAppTheme.colors.activityContainer,
                        iconTint = PAAppTheme.colors.onActivityContainer,
                        actionLabel = "Quick create",
                        onActionClick = onQuickCreateClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivitySummaryCard(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
) {
    PAAppSurfaceCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(PAAppTheme.spacing.xs))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(PAAppTheme.spacing.xxs))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
