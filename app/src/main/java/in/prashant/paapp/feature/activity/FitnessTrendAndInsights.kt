package `in`.prashant.paapp.feature.activity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.activity.StepSensorAvailability
import `in`.prashant.paapp.core.data.model.DailyStepTrendPoint
import `in`.prashant.paapp.core.data.model.FitnessMetricsCalculator
import `in`.prashant.paapp.core.data.model.FocusSession
import `in`.prashant.paapp.core.data.model.HabitCategory
import `in`.prashant.paapp.core.data.model.HabitWithStats
import `in`.prashant.paapp.core.data.model.WeeklyInsights
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoStepsDashboardCard(
    todayAutoSteps: Int,
    dailyStepGoal: Int,
    strideLengthMeters: Float,
    estimatedDistanceKm: Double,
    estimatedDurationLabel: String,
    estimatedCaloriesKcal: Int?,
    sensorLabel: String,
    sensorAvailability: StepSensorAvailability,
    ignoringBatteryOpt: Boolean,
    onGrantActivityPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = if (dailyStepGoal > 0) (todayAutoSteps.toFloat() / dailyStepGoal).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "All-day automatic steps",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                PAAppBadgePill(
                    text = "Auto",
                    containerColor = PAAppTheme.colors.highlight,
                    contentColor = PAAppTheme.colors.onHighlight,
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (sensorAvailability == StepSensorAvailability.HARDWARE_UNAVAILABLE) {
                        "Unavailable"
                    } else {
                        "%,d".format(todayAutoSteps)
                    },
                    style = MaterialTheme.typography.displaySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "of %,d goal".format(dailyStepGoal),
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = PAAppTheme.colors.subtleSurface,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PAAppBadgePill(
                    text = "%.2f km (est. · %.2fm stride)".format(estimatedDistanceKm, strideLengthMeters),
                    containerColor = PAAppTheme.colors.subtleSurface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PAAppBadgePill(
                    text = "Active $estimatedDurationLabel (est.)",
                    containerColor = PAAppTheme.colors.subtleSurface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                estimatedCaloriesKcal?.let { kcal ->
                    PAAppBadgePill(
                        text = "~$kcal kcal (est.)",
                        containerColor = PAAppTheme.colors.subtleSurface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "Sensor: $sensorLabel · Estimated step distance is kept separate from GPS route distance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (sensorAvailability == StepSensorAvailability.PERMISSION_REQUIRED) {
                Button(
                    onClick = onGrantActivityPermission,
                    shape = CircleShape,
                ) {
                    Text("Allow physical activity")
                }
            } else if (!ignoringBatteryOpt) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = PAAppTheme.colors.reminderContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onOpenBatterySettings),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = PAAppTheme.colors.onReminderContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Vivo / Android battery saver may delay step sync. Tap to review Unrestricted battery settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PAAppTheme.colors.onReminderContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StepTrendChartCard(
    weeklyPoints: List<DailyStepTrendPoint>,
    monthlyPoints: List<DailyStepTrendPoint>,
    dailyGoal: Int,
    modifier: Modifier = Modifier,
) {
    var showMonthly by remember { mutableStateOf(false) }
    val points = if (showMonthly) monthlyPoints else weeklyPoints
    val maxSteps = maxOf(points.maxOfOrNull { it.steps } ?: 0, dailyGoal, 1000)
    val barColor = MaterialTheme.colorScheme.secondary
    val highlightColor = PAAppTheme.colors.highlight
    val trackColor = PAAppTheme.colors.subtleSurface

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (showMonthly) "30-day step trend" else "7-day step trend",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(false to "7d", true to "30d").forEach { (isMonth, label) ->
                        val active = showMonthly == isMonth
                        Surface(
                            shape = CircleShape,
                            color = if (active) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { showMonthly = isMonth },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
            ) {
                if (points.isEmpty()) return@Canvas
                val slotWidth = size.width / points.size
                val barWidth = (slotWidth * if (showMonthly) 0.58f else 0.52f).coerceAtLeast(3.dp.toPx())
                points.forEachIndexed { idx, pt ->
                    val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                    // Track background
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(barWidth / 2f),
                    )
                    val h = ((pt.steps.toFloat() / maxSteps.toFloat()) * size.height).coerceIn(0f, size.height)
                    if (h > 0f) {
                        drawRoundRect(
                            color = if (pt.steps >= dailyGoal && dailyGoal > 0) highlightColor else barColor,
                            topLeft = Offset(x, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2f),
                        )
                    }
                }
            }

            if (!showMonthly && weeklyPoints.isNotEmpty()) {
                val activeLocale = LocalLocale.current.platformLocale
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    weeklyPoints.forEach { pt ->
                        Text(
                            text = pt.date.dayOfWeek.getDisplayName(TextStyle.NARROW, activeLocale),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            val totalWindowSteps = points.sumOf { it.steps }
            Text(
                text = "%,d total steps across ${points.size} days · Avg %,d / day".format(
                    totalWindowSteps,
                    if (points.isNotEmpty()) totalWindowSteps / points.size else 0,
                ),
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyInsightsSummaryCard(
    insights: WeeklyInsights,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.subtleSurface,
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            Text(
                text = "Weekly insights (last 7 days)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PAAppBadgePill(
                    text = "Steps: %,d (%.1f km est.)".format(insights.totalAutoSteps, insights.estimatedStepDistanceKm),
                    containerColor = PAAppTheme.colors.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                PAAppBadgePill(
                    text = "GPS routes: %.2f km (%d)".format(insights.gpsActivityDistanceKm, insights.gpsSessionCount),
                    containerColor = PAAppTheme.colors.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                PAAppBadgePill(
                    text = "Focus: ${insights.focusMinutesTotal}m (${insights.focusSessionCount})",
                    containerColor = PAAppTheme.colors.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                PAAppBadgePill(
                    text = "Tasks: ${insights.completedTasksCount}/${insights.plannedTasksCount}",
                    containerColor = PAAppTheme.colors.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                PAAppBadgePill(
                    text = "Events: ${insights.calendarEventsCount}",
                    containerColor = PAAppTheme.colors.cardSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                if (insights.habitTargetsCount > 0) {
                    PAAppBadgePill(
                        text = "Habits: ${insights.habitCompletionsCount}/${insights.habitTargetsCount}",
                        containerColor = PAAppTheme.colors.cardSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerCard(
    activeFocusSession: FocusSession?,
    focusRemainingSeconds: Long,
    onStartFocus: (label: String, minutes: Int) -> Unit,
    onFinishFocus: (completed: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedMinutes by remember { mutableIntStateOf(25) }
    var focusLabel by remember { mutableStateOf("") }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.reminderContainer,
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = PAAppTheme.colors.onReminderContainer)
                Text(
                    text = "Focus mode",
                    style = MaterialTheme.typography.titleMedium,
                    color = PAAppTheme.colors.onReminderContainer,
                )
            }

            if (activeFocusSession != null) {
                val mins = (focusRemainingSeconds / 60L).coerceAtLeast(0L)
                val secs = (focusRemainingSeconds % 60L).coerceAtLeast(0L)
                Text(
                    text = "%02d:%02d".format(mins, secs),
                    style = MaterialTheme.typography.displayMedium.tabularNumbers(),
                    color = PAAppTheme.colors.onReminderContainer,
                )
                Text(
                    text = activeFocusSession.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PAAppTheme.colors.onReminderContainer.copy(alpha = 0.85f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onFinishFocus(false) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onFinishFocus(true) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Complete")
                    }
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FocusSession.DURATION_PRESETS_MINUTES.forEach { preset ->
                        val active = preset == selectedMinutes
                        Surface(
                            shape = CircleShape,
                            color = if (active) PAAppTheme.colors.highlight else PAAppTheme.colors.cardSurface,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { selectedMinutes = preset },
                        ) {
                            Text(
                                text = "${preset}m",
                                style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                                color = if (active) PAAppTheme.colors.onHighlight else PAAppTheme.colors.onReminderContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = focusLabel,
                    onValueChange = { focusLabel = it },
                    placeholder = { Text("Optional focus target (e.g., Study math)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        onStartFocus(focusLabel.ifBlank { "Focus session" }, selectedMinutes)
                        focusLabel = ""
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start ${selectedMinutes}m focus")
                }
            }
        }
    }
}

@Composable
fun HabitsCompactCard(
    habits: List<HabitWithStats>,
    onToggleHabit: (Long) -> Unit,
    onAddHabit: (title: String, category: HabitCategory) -> Unit,
    onDeleteHabit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.cardSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(PAAppTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Daily habits",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = { showAddDialog = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add habit")
                }
            }

            if (habits.isEmpty()) {
                Text(
                    text = "Track reading, exercise, water, or daily planning without cluttering your task list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                habits.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onToggleHabit(item.habit.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (item.isCompletedOnDate) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.isCompletedOnDate) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = item.habit.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${item.completedThisWeek}/${item.targetThisWeek} this week" +
                                        if (item.currentStreakDays > 0) " · ${item.currentStreakDays}d streak" else "",
                                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteHabit(item.habit.id) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete habit ${item.habit.title}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var newTitle by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(HabitCategory.EXERCISE) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New daily habit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Habit name") },
                        placeholder = { Text("e.g., Drink water, Reading") },
                        singleLine = true,
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HabitCategory.entries.take(6).forEach { cat ->
                            val selected = cat == category
                            Surface(
                                shape = CircleShape,
                                color = if (selected) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        category = cat
                                        if (newTitle.isBlank()) newTitle = cat.label
                                    },
                            ) {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            onAddHabit(newTitle.trim(), category)
                            showAddDialog = false
                        }
                    },
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}
