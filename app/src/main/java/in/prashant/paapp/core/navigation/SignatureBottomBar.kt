package `in`.prashant.paapp.core.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.R
import `in`.prashant.paapp.core.design.PAAppMotion
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.computeAdaptiveSpec
import `in`.prashant.paapp.core.design.rememberPrefersReducedMotion

/**
 * Icon-first signature bottom navigation dock with a fluid spring-driven active pill
 * and custom multi-part Compose Canvas animations per destination, paired with the separate '+' action.
 */
@Composable
fun SignatureBottomDock(
    destinations: List<TopLevelDestination>,
    selectedDestination: TopLevelDestination,
    onNavigate: (TopLevelDestination) -> Unit,
    onQuickCreateClick: () -> Unit,
    modifier: Modifier = Modifier,
    onVoiceClick: (() -> Unit)? = null,
) {
    val reducedMotion = rememberPrefersReducedMotion()
    val haptic = LocalHapticFeedback.current
    val selectedIndex = destinations.indexOf(selectedDestination).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val adaptive = computeAdaptiveSpec(maxWidth = maxWidth, maxHeight = maxHeight)
        Row(
            modifier = (
                if (adaptive.dockMaxWidth != androidx.compose.ui.unit.Dp.Infinity) {
                    Modifier.widthIn(max = adaptive.dockMaxWidth)
                } else {
                    Modifier
                }
                )
                .fillMaxWidth()
                .padding(
                    horizontal = PAAppTheme.spacing.screenHorizontal,
                    vertical = PAAppTheme.spacing.sm,
                ),
            horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(64.dp),
            shape = CircleShape,
            color = PAAppTheme.colors.cardSurface,
            border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
            shadowElevation = 2.dp,
            tonalElevation = 0.dp,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp),
            ) {
                val slotWidth = maxWidth / destinations.size
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * selectedIndex,
                    animationSpec = if (reducedMotion) snap() else PAAppMotion.dpIndicatorSpring(),
                    label = "navPillOffset",
                )

                // Travelling active pill indicator
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(PAAppTheme.colors.highlight),
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    destinations.forEach { destination ->
                        val isSelected = destination == selectedDestination
                        SignatureNavItem(
                            destination = destination,
                            isSelected = isSelected,
                            reducedMotion = reducedMotion,
                            onClick = {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onNavigate(destination)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }

        // Consistent global microphone entry point (keeps exactly 3 bottom nav tabs)
        if (onVoiceClick != null) {
            val micInteraction = remember { MutableInteractionSource() }
            val micPressed by micInteraction.collectIsPressedAsState()
            val micScale by animateFloatAsState(
                targetValue = if (micPressed) 0.90f else 1f,
                animationSpec = if (reducedMotion) snap() else PAAppMotion.iconBounceSpring(),
                label = "micScale",
            )
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onVoiceClick()
                },
                interactionSource = micInteraction,
                modifier = Modifier
                    .size(52.dp)
                    .semantics { contentDescription = "Voice assistant" }
                    .graphicsLayer {
                        scaleX = micScale
                        scaleY = micScale
                    },
                shape = CircleShape,
                color = PAAppTheme.colors.highlight,
                contentColor = PAAppTheme.colors.onHighlight,
                shadowElevation = 2.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // Separate global '+' quick-create floating action
        val fabInteraction = remember { MutableInteractionSource() }
        val fabPressed by fabInteraction.collectIsPressedAsState()
        val fabScale by animateFloatAsState(
            targetValue = if (fabPressed) 0.91f else 1f,
            animationSpec = if (reducedMotion) snap() else PAAppMotion.iconBounceSpring(),
            label = "fabScale",
        )
        FloatingActionButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onQuickCreateClick()
            },
            interactionSource = fabInteraction,
            modifier = Modifier
                .size(60.dp)
                .graphicsLayer {
                    scaleX = fabScale
                    scaleY = fabScale
                },
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 2.dp,
                pressedElevation = 4.dp,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.fab_quick_create_description),
                modifier = Modifier.size(28.dp),
            )
        }
        }
    }
}

@Composable
private fun SignatureNavItem(
    destination: TopLevelDestination,
    isSelected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = if (reducedMotion) snap() else PAAppMotion.iconBounceSpring(),
        label = "navPressScale",
    )

    val transition = updateTransition(targetState = isSelected, label = "navSelection_${destination.route}")
    val selectionProgress by transition.animateFloat(
        transitionSpec = {
            if (reducedMotion) snap() else PAAppMotion.iconBounceSpring()
        },
        label = "navSelectionProgress",
    ) { active -> if (active) 1f else 0f }

    // Subtle kick rotation/nudge ONLY when becoming selected
    val nudgeProgress = remember { Animatable(0f) }
    LaunchedEffect(isSelected) {
        if (isSelected && !reducedMotion) {
            nudgeProgress.snapTo(1f)
            nudgeProgress.animateTo(0f, animationSpec = PAAppMotion.iconBounceSpring())
        } else {
            nudgeProgress.snapTo(0f)
        }
    }

    val iconColor by animateColorAsState(
        targetValue = if (isSelected) {
            PAAppTheme.colors.onHighlight
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = if (reducedMotion) snap() else PAAppMotion.gentleSpring(),
        label = "navIconColor",
    )

    val accentColor = when (destination) {
        TopLevelDestination.HOME -> PAAppTheme.colors.alarmAccent
        TopLevelDestination.PLANNER -> MaterialTheme.colorScheme.primary
        TopLevelDestination.ACTIVITY -> MaterialTheme.colorScheme.secondary
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = isSelected
                contentDescription = destination.label
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .graphicsLayer {
                val activeScale = 1f + (selectionProgress * 0.08f)
                scaleX = pressScale * activeScale
                scaleY = pressScale * activeScale
            },
        contentAlignment = Alignment.Center,
    ) {
        when (destination) {
            TopLevelDestination.HOME -> AnimatedHomeNavIcon(
                progress = selectionProgress,
                nudge = nudgeProgress.value,
                inkColor = iconColor,
                accentColor = accentColor,
            )
            TopLevelDestination.PLANNER -> AnimatedPlannerNavIcon(
                progress = selectionProgress,
                nudge = nudgeProgress.value,
                inkColor = iconColor,
                accentColor = accentColor,
            )
            TopLevelDestination.ACTIVITY -> AnimatedActivityNavIcon(
                progress = selectionProgress,
                nudge = nudgeProgress.value,
                inkColor = iconColor,
                accentColor = accentColor,
            )
        }
    }
}

@Composable
private fun AnimatedHomeNavIcon(
    progress: Float,
    nudge: Float,
    inkColor: Color,
    accentColor: Color,
) {
    Canvas(modifier = Modifier.size(28.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Peeking sun behind roof that rises & scales in when active
        val sunRadius = w * (0.14f * progress.coerceIn(0f, 1.15f))
        if (sunRadius > 0.5f) {
            drawCircle(
                color = accentColor,
                radius = sunRadius,
                center = Offset(w * 0.74f, h * (0.34f - 0.08f * progress)),
            )
        }

        // House silhouette
        rotate(degrees = nudge * -6f, pivot = Offset(w * 0.5f, h * 0.55f)) {
            val roofAndWalls = Path().apply {
                moveTo(w * 0.16f, h * 0.48f)
                lineTo(w * 0.50f, h * 0.18f)
                lineTo(w * 0.84f, h * 0.48f)
                lineTo(w * 0.76f, h * 0.48f)
                lineTo(w * 0.76f, h * 0.82f)
                lineTo(w * 0.24f, h * 0.82f)
                lineTo(w * 0.24f, h * 0.48f)
                close()
            }
            if (progress > 0.1f) {
                drawPath(
                    path = roofAndWalls,
                    color = inkColor.copy(alpha = 0.12f * progress.coerceIn(0f, 1f)),
                )
            }
            drawPath(path = roofAndWalls, color = inkColor, style = stroke)

            // Warm doorway that rises slightly on active
            val doorTop = h * (0.60f - 0.03f * progress)
            drawRoundRect(
                color = if (progress > 0.4f) accentColor else inkColor,
                topLeft = Offset(w * 0.42f, doorTop),
                size = Size(w * 0.16f, h * 0.82f - doorTop),
                cornerRadius = CornerRadius(w * 0.05f),
                style = if (progress > 0.5f) androidx.compose.ui.graphics.drawscope.Fill else stroke,
            )
        }
    }
}

@Composable
private fun AnimatedPlannerNavIcon(
    progress: Float,
    nudge: Float,
    inkColor: Color,
    accentColor: Color,
) {
    Canvas(modifier = Modifier.size(28.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        rotate(degrees = nudge * 7f, pivot = Offset(w * 0.5f, h * 0.55f)) {
            // Card body
            val cardTop = h * 0.24f
            val cardSize = Size(w * 0.68f, h * 0.60f)
            val cardLeft = w * 0.16f

            if (progress > 0.05f) {
                // Header band fill
                drawRoundRect(
                    color = accentColor.copy(alpha = progress.coerceIn(0f, 1f)),
                    topLeft = Offset(cardLeft, cardTop),
                    size = Size(cardSize.width, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.07f),
                )
            }

            drawRoundRect(
                color = inkColor,
                topLeft = Offset(cardLeft, cardTop),
                size = cardSize,
                cornerRadius = CornerRadius(w * 0.10f),
                style = stroke,
            )

            // Calendar binding rings
            drawLine(
                color = inkColor,
                start = Offset(w * 0.34f, h * 0.14f),
                end = Offset(w * 0.34f, h * 0.30f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = inkColor,
                start = Offset(w * 0.66f, h * 0.14f),
                end = Offset(w * 0.66f, h * 0.30f),
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Inner task line + animated check stroke
            val checkScale = 0.55f + 0.45f * progress.coerceIn(0f, 1f)
            val checkPath = Path().apply {
                moveTo(w * 0.34f, h * 0.58f)
                lineTo(w * (0.34f + 0.11f * checkScale), h * (0.58f + 0.10f * checkScale))
                lineTo(w * (0.34f + 0.30f * checkScale), h * (0.58f - 0.08f * checkScale))
            }
            drawPath(
                path = checkPath,
                color = if (progress > 0.3f) accentColor else inkColor,
                style = stroke,
            )
        }
    }
}

@Composable
private fun AnimatedActivityNavIcon(
    progress: Float,
    nudge: Float,
    inkColor: Color,
    accentColor: Color,
) {
    Canvas(modifier = Modifier.size(28.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val activeFill = progress > 0.45f
        val leftLift = nudge * -2.5.dp.toPx()
        val rightLift = nudge * 2.5.dp.toPx()

        // Left footstep (forefoot + heel)
        drawOval(
            color = if (activeFill) accentColor else inkColor,
            topLeft = Offset(w * 0.18f, h * 0.18f + leftLift),
            size = Size(w * 0.24f, h * 0.30f),
            style = if (activeFill) androidx.compose.ui.graphics.drawscope.Fill else stroke,
        )
        drawOval(
            color = if (activeFill) accentColor else inkColor,
            topLeft = Offset(w * 0.21f, h * 0.52f + leftLift),
            size = Size(w * 0.19f, h * 0.17f),
            style = if (activeFill) androidx.compose.ui.graphics.drawscope.Fill else stroke,
        )

        // Right footstep (offset stride, forefoot + heel)
        drawOval(
            color = inkColor,
            topLeft = Offset(w * 0.56f, h * 0.32f + rightLift),
            size = Size(w * 0.24f, h * 0.30f),
            style = if (activeFill) androidx.compose.ui.graphics.drawscope.Fill else stroke,
        )
        drawOval(
            color = inkColor,
            topLeft = Offset(w * 0.58f, h * 0.66f + rightLift),
            size = Size(w * 0.19f, h * 0.17f),
            style = if (activeFill) androidx.compose.ui.graphics.drawscope.Fill else stroke,
        )
    }
}
