package `in`.prashant.paapp.feature.home

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.DailyGoalType
import `in`.prashant.paapp.core.data.model.FocusAlarm
import `in`.prashant.paapp.core.data.model.FocusAlarmScheduleCalculator
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.design.AnimatedProgressArc
import `in`.prashant.paapp.core.design.LocalUse24HourFormat
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppMotion
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.feature.planner.FocusAlarmUiItem
import `in`.prashant.paapp.feature.planner.ReminderUiItem
import `in`.prashant.paapp.feature.planner.TaskRowCard
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Animated interactive numeric widget for Planner achievements on Home.
 * Displays completed / total tasks and animated percentage, expanding concise counts on tap.
 */
@Composable
fun PlannerAchievementWidget(
    completedCount: Int,
    totalCount: Int,
    progressFraction: Float,
    overdueCount: Int,
    onOpenPlanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "planner_widget_scale",
    )

    var expanded by remember { mutableStateOf(false) }

    val animatedDone by animateIntAsState(
        targetValue = completedCount,
        animationSpec = tween(durationMillis = 480),
        label = "planner_done_count",
    )
    val animatedPercent by animateIntAsState(
        targetValue = (progressFraction * 100f).roundToInt(),
        animationSpec = tween(durationMillis = 520),
        label = "planner_pct",
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .animateContentSize(PAAppMotion.gentleSpring())
            .clip(MaterialTheme.shapes.extraLarge)
            .semantics {
                contentDescription = "Planner achieved $completedCount of $totalCount tasks, $animatedPercent percent"
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                expanded = !expanded
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.heroBanner,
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
                    text = "ACHIEVED",
                    style = MaterialTheme.typography.labelSmall,
                    color = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.72f),
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(PAAppTheme.colors.onHeroBanner.copy(alpha = 0.14f))
                        .clickable(onClick = onOpenPlanner),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Planner",
                        tint = PAAppTheme.colors.onHeroBanner,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                AnimatedProgressArc(
                    progress = progressFraction,
                    trackColor = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.18f),
                    progressColor = PAAppTheme.colors.highlight,
                    modifier = Modifier.size(46.dp),
                    strokeWidthDp = 5f,
                ) {
                    Text(
                        text = "$animatedPercent%",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PAAppTheme.colors.onHeroBanner,
                    )
                }

                Column {
                    Text(
                        text = "$animatedDone/$totalCount",
                        style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
                        color = PAAppTheme.colors.onHeroBanner,
                    )
                    Text(
                        text = "tasks today",
                        style = MaterialTheme.typography.bodySmall,
                        color = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.74f),
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val leftCount = (totalCount - completedCount).coerceAtLeast(0)
                    PAAppBadgePill(
                        text = "$leftCount left",
                        containerColor = PAAppTheme.colors.onHeroBanner.copy(alpha = 0.14f),
                        contentColor = PAAppTheme.colors.onHeroBanner,
                    )
                    if (overdueCount > 0) {
                        PAAppBadgePill(
                            text = "$overdueCount due",
                            containerColor = PAAppTheme.colors.alarmAccent,
                            contentColor = PAAppTheme.colors.onAlarmAccent,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated interactive numeric widget for Activity steps & kilometer distance on Home.
 * Tapping flips between Steps focus and Distance (km) focus while strictly honoring metric km
 * and never fabricating step counts when tracking is inactive.
 */
@Composable
fun ActivityDistanceWidget(
    todaySteps: Int?,
    todayDistanceKm: Double,
    dailyGoalType: DailyGoalType,
    dailyStepGoal: Int,
    dailyDistanceGoalKm: Float,
    onOpenActivity: () -> Unit,
    modifier: Modifier = Modifier,
    estimatedStepDistanceKm: Double = 0.0,
) {
    val haptics = LocalHapticFeedback.current
    var showDistancePrimary by remember(dailyGoalType) {
        mutableStateOf(dailyGoalType == DailyGoalType.DISTANCE_KM)
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "activity_widget_scale",
    )

    val stepProgress = if (todaySteps != null && dailyStepGoal > 0) {
        (todaySteps.toFloat() / dailyStepGoal.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayDistKm = if (todayDistanceKm > 0.0) todayDistanceKm else estimatedStepDistanceKm
    val isEstDist = todayDistanceKm <= 0.0 && estimatedStepDistanceKm > 0.0
    val distanceProgress = if (dailyDistanceGoalKm > 0f) {
        (displayDistKm.toFloat() / dailyDistanceGoalKm).coerceIn(0f, 1f)
    } else {
        0f
    }
    val activeProgress = if (showDistancePrimary) distanceProgress else stepProgress

    val animatedSteps by animateIntAsState(
        targetValue = todaySteps ?: 0,
        animationSpec = tween(durationMillis = 520),
        label = "activity_steps_anim",
    )
    val animatedKm by animateFloatAsState(
        targetValue = displayDistKm.toFloat(),
        animationSpec = tween(durationMillis = 520),
        label = "activity_km_anim",
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(MaterialTheme.shapes.extraLarge)
            .semantics {
                contentDescription = "Activity today: ${todaySteps?.toString() ?: "no"} steps, %.1f km travelled".format(todayDistanceKm)
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showDistancePrimary = !showDistancePrimary
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = PAAppTheme.colors.activityContainer,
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
                PAAppBadgePill(
                    text = if (showDistancePrimary) "KM" else "STEPS",
                    containerColor = PAAppTheme.colors.highlight,
                    contentColor = PAAppTheme.colors.onHighlight,
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(PAAppTheme.colors.onActivityContainer.copy(alpha = 0.14f))
                        .clickable(onClick = onOpenActivity),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Activity",
                        tint = PAAppTheme.colors.onActivityContainer,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            ) {
                AnimatedProgressArc(
                    progress = activeProgress,
                    trackColor = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.18f),
                    progressColor = PAAppTheme.colors.onActivityContainer,
                    modifier = Modifier.size(46.dp),
                    strokeWidthDp = 5f,
                ) {
                    Text(
                        text = "${(activeProgress * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = PAAppTheme.colors.onActivityContainer,
                    )
                }

                AnimatedContent(
                    targetState = showDistancePrimary,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "steps_km_flip",
                ) { isKm ->
                    Column {
                        if (isKm) {
                            Text(
                                text = "%.1f km".format(animatedKm),
                                style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
                                color = PAAppTheme.colors.onActivityContainer,
                            )
                            Text(
                                text = "of %.1f km${if (isEstDist) " (est.)" else ""}".format(dailyDistanceGoalKm),
                                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.78f),
                            )
                        } else {
                            Text(
                                text = if (todaySteps != null) "%,d".format(animatedSteps) else "—",
                                style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
                                color = PAAppTheme.colors.onActivityContainer,
                            )
                            Text(
                                text = "of %,d · %.1f km${if (isEstDist) " est." else ""}".format(dailyStepGoal, animatedKm),
                                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                color = PAAppTheme.colors.onActivityContainer.copy(alpha = 0.78f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Concise single-task spotlight on Home so the user immediately sees what is up next
 * without verbose text or stacked clutter.
 */
@Composable
fun NextUpcomingTaskSection(
    nextTask: ScheduledTaskItem?,
    remainingCount: Int,
    referenceDate: LocalDate,
    referenceTime: LocalTime,
    onToggleComplete: (ScheduledTaskItem) -> Unit,
    onTaskClick: (ScheduledTaskItem) -> Unit,
    onOpenPlanner: () -> Unit,
    onQuickAddTask: () -> Unit,
    modifier: Modifier = Modifier,
    nextReminder: ReminderUiItem? = null,
    nextAlarm: FocusAlarmUiItem? = null,
    nextEvent: CalendarEvent? = null,
    ringingAlarm: FocusAlarm? = null,
    onToggleReminderComplete: (Reminder) -> Unit = {},
    onReminderClick: (Reminder) -> Unit = {},
    onAlarmClick: (FocusAlarm) -> Unit = {},
    onSnoozeAlarm: (Long) -> Unit = {},
    onDismissAlarm: (Long) -> Unit = {},
) {
    val is24Hour = LocalUse24HourFormat.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
    ) {
        if (ringingAlarm != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = PAAppTheme.colors.alarmContainer,
                border = BorderStroke(1.5.dp, PAAppTheme.colors.alarmAccent),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(PAAppTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = PAAppTheme.colors.onAlarmContainer,
                        )
                        Column {
                            Text(
                                text = ringingAlarm.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = PAAppTheme.colors.onAlarmContainer,
                            )
                            Text(
                                text = "Focus alarm ringing · ${FocusAlarmScheduleCalculator.formatAlarmTime(ringingAlarm.hour, ringingAlarm.minute, is24Hour = is24Hour)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = PAAppTheme.colors.onAlarmContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(onClick = { onSnoozeAlarm(ringingAlarm.id) }) {
                            Text("Snooze")
                        }
                        TextButton(onClick = { onDismissAlarm(ringingAlarm.id) }) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Up next",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            TextButton(onClick = onOpenPlanner) {
                Text(if (remainingCount > 0) "Planner ($remainingCount)" else "Planner")
            }
        }

        if (nextEvent != null) {
            val eventDateLabel = TaskDateTimeUtils.formatDueDate(nextEvent.startDate, referenceDate)
            val startLabel = TaskDateTimeUtils.formatDueTime(nextEvent.startTime, is24Hour)
            val endLabel = TaskDateTimeUtils.formatDueTime(nextEvent.endTime, is24Hour)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClick = onOpenPlanner),
                shape = MaterialTheme.shapes.large,
                color = PAAppTheme.colors.cardSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nextEvent.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$eventDateLabel · $startLabel–$endLabel",
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PAAppBadgePill(
                        text = nextEvent.category.label,
                        containerColor = PAAppTheme.colors.reminderContainer,
                        contentColor = PAAppTheme.colors.onReminderContainer,
                    )
                }
            }
        }

        if (nextTask == null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable(onClick = onQuickAddTask),
                shape = MaterialTheme.shapes.large,
                color = PAAppTheme.colors.cardSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier.padding(PAAppTheme.spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "No upcoming tasks",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add task",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        } else {
            TaskRowCard(
                item = nextTask,
                referenceDate = referenceDate,
                referenceTime = referenceTime,
                onToggleComplete = { onToggleComplete(nextTask) },
                onClick = { onTaskClick(nextTask) },
            )
            Spacer(modifier = Modifier.height(2.dp))
        }

        if (nextReminder != null) {
            val rem = nextReminder.reminder
            val dateText = TaskDateTimeUtils.formatDueDate(rem.scheduledDate, referenceDate)
            val timeText = TaskDateTimeUtils.formatDueTime(rem.scheduledTime, is24Hour)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable { onReminderClick(rem) },
                shape = MaterialTheme.shapes.large,
                color = PAAppTheme.colors.cardSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    IconButton(
                        onClick = { onToggleReminderComplete(rem) },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "Mark ${rem.title} done",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rem.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$dateText · $timeText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PAAppBadgePill(
                        text = if (nextReminder.isPastDue) "Past due" else "Reminder",
                        containerColor = PAAppTheme.colors.reminderContainer,
                        contentColor = PAAppTheme.colors.onReminderContainer,
                    )
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (nextAlarm != null) {
            val alarm = nextAlarm.alarm
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable { onAlarmClick(alarm) },
                shape = MaterialTheme.shapes.large,
                color = PAAppTheme.colors.cardSurface,
                border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = PAAppTheme.colors.onAlarmContainer,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = alarm.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val occurrenceLabel = remember(alarm, is24Hour) {
                                FocusAlarmScheduleCalculator.formatNextOccurrence(
                                    alarm = alarm,
                                    now = java.time.ZonedDateTime.now(),
                                    is24Hour = is24Hour,
                                )
                            }
                            Text(
                                text = occurrenceLabel,
                                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    PAAppBadgePill(
                        text = "Focus alarm",
                        containerColor = PAAppTheme.colors.alarmContainer,
                        contentColor = PAAppTheme.colors.onAlarmContainer,
                    )
                }
            }
        }
    }
}
