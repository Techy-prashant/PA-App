package `in`.prashant.paapp.feature.planner

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.common.TaskDateTimeUtils
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.ScheduledTaskItem
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppMotion
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.rememberPrefersReducedMotion
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskRowCard(
    item: ScheduledTaskItem,
    referenceDate: LocalDate,
    referenceTime: LocalTime,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val reducedMotion = rememberPrefersReducedMotion()
    val isOverdue = remember(item, referenceDate, referenceTime) {
        RecurrenceEngine.isItemOverdue(item, referenceDate, referenceTime)
    }

    val accentBarColor by animateColorAsState(
        targetValue = when {
            item.isCompleted -> MaterialTheme.colorScheme.secondary
            item.isSkipped -> MaterialTheme.colorScheme.outline
            isOverdue -> MaterialTheme.colorScheme.error
            item.effectiveTime != null -> MaterialTheme.colorScheme.primary
            else -> PAAppTheme.colors.highlight
        },
        animationSpec = if (reducedMotion) snap() else PAAppMotion.gentleSpring(),
        label = "taskAccentBar",
    )

    val checkScale by animateFloatAsState(
        targetValue = if (item.isCompleted) 1.08f else 1f,
        animationSpec = if (reducedMotion) snap() else PAAppMotion.iconBounceSpring(),
        label = "taskCheckScale",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = if (item.isCompleted || item.isSkipped) {
            PAAppTheme.colors.subtleSurface.copy(alpha = 0.72f)
        } else {
            PAAppTheme.colors.cardSurface
        },
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentBarColor),
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = PAAppTheme.spacing.xs,
                        end = PAAppTheme.spacing.md,
                        top = PAAppTheme.spacing.sm,
                        bottom = PAAppTheme.spacing.sm,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onToggleComplete,
                    modifier = Modifier
                        .size(PAAppTheme.spacing.minTouchTarget)
                        .graphicsLayer {
                            scaleX = checkScale
                            scaleY = checkScale
                        },
                ) {
                    Icon(
                        imageVector = when {
                            item.isCompleted -> Icons.Rounded.CheckCircle
                            item.isSkipped -> Icons.Rounded.SkipNext
                            else -> Icons.Rounded.RadioButtonUnchecked
                        },
                        contentDescription = when {
                            item.isCompleted -> "Mark ${item.title} incomplete"
                            item.isSkipped -> "Restore ${item.title}"
                            else -> "Mark ${item.title} completed"
                        },
                        tint = when {
                            item.isCompleted -> MaterialTheme.colorScheme.secondary
                            item.isSkipped -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }

                Spacer(modifier = Modifier.width(PAAppTheme.spacing.xxs))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (item.isCompleted) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                        ),
                        color = if (item.isCompleted || item.isSkipped) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (!item.description.isNullOrBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xxs),
                    ) {
                        item.effectiveTime?.let { time ->
                            PAAppBadgePill(
                                text = TaskDateTimeUtils.formatDueTime(time, is24Hour),
                                containerColor = PAAppTheme.colors.reminderContainer,
                                contentColor = PAAppTheme.colors.onReminderContainer,
                            )
                        }
                        PAAppBadgePill(
                            text = TaskDateTimeUtils.formatDueDate(item.effectiveDate, referenceDate),
                            containerColor = PAAppTheme.colors.subtleSurface,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (item.isRecurring) {
                            PAAppBadgePill(
                                text = "Weekly",
                                containerColor = PAAppTheme.colors.activityContainer,
                                contentColor = PAAppTheme.colors.onActivityContainer,
                            )
                        }
                        if (item.isRescheduled) {
                            PAAppBadgePill(
                                text = "Moved",
                                containerColor = PAAppTheme.colors.highlight,
                                contentColor = PAAppTheme.colors.onHighlight,
                            )
                        }
                        if (item.isSkipped) {
                            PAAppBadgePill(
                                text = "Skipped",
                                containerColor = PAAppTheme.colors.subtleSurface,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isOverdue) {
                            PAAppBadgePill(
                                text = "Overdue",
                                containerColor = PAAppTheme.colors.alarmContainer,
                                contentColor = PAAppTheme.colors.onAlarmContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}
