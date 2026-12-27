package `in`.prashant.paapp.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import `in`.prashant.paapp.core.data.model.ProjectedSegment
import `in`.prashant.paapp.core.data.model.TodayTravelSnapshot
import `in`.prashant.paapp.core.data.model.TravelActivityMode
import `in`.prashant.paapp.core.data.model.TravelMapProjector
import `in`.prashant.paapp.core.design.Lime
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.PeriwinkleDark
import `in`.prashant.paapp.core.design.PeriwinkleLight
import `in`.prashant.paapp.core.design.TangerineDark
import `in`.prashant.paapp.core.design.TangerineLight
import `in`.prashant.paapp.core.design.TealDark
import `in`.prashant.paapp.core.design.TealLight
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.tabularNumbers
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Topmost themed 2D local area map zoomed tightly to today's travelled segments.
 * Renders colored paths + inline mode glyphs for Walk (Teal), Run (Tangerine), and Ride (Periwinkle),
 * or an honest local area canvas when no travel route has been recorded yet today.
 */
@Composable
fun LocalTravelMapCard(
    snapshot: TodayTravelSnapshot,
    themeMode: ThemeMode,
    onRequestLocationPermission: () -> Unit,
    onOpenActivityTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var focusedMode by remember { mutableStateOf<TravelActivityMode?>(null) }
    val projected = remember(snapshot.segments) {
        TravelMapProjector.project(snapshot.segments)
    }

    val walkColor = if (dark) TealDark else TealLight
    val runColor = if (dark) TangerineDark else TangerineLight
    val rideColor = if (dark) PeriwinkleDark else PeriwinkleLight

    val mapGridColor = if (dark) Color(0xFF32312C) else Color(0xFFE3DEC9)
    val mapStreetColor = if (dark) Color(0xFF282722) else Color(0xFFEDE8D8)
    val mapSurface = PAAppTheme.colors.cardSurface
    val cardInk = PAAppTheme.colors.illustrationInk
    val labelSurface = PAAppTheme.colors.subtleSurface

    val kmLabel = "%.1f km".format(snapshot.todayDistanceKm)
    val areaChipLabel = when {
        snapshot.localAreaName != null -> snapshot.localAreaName
        snapshot.hasLocationPermission -> "Local area"
        else -> "Enable location"
    }

    val pulseAlpha by animateFloatAsState(
        targetValue = if (projected.segments.isNotEmpty() || snapshot.hasLocationPermission) 1f else 0.55f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "map_pulse",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Today's 2D local area map, $kmLabel travelled"
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = mapSurface,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clickable {
                        if (!snapshot.hasLocationPermission) {
                            onRequestLocationPermission()
                        } else {
                            onOpenActivityTab()
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawThemedLocalAreaGrid(
                        streetColor = mapStreetColor,
                        gridColor = mapGridColor,
                        dark = dark,
                    )

                    if (projected.segments.isNotEmpty()) {
                        drawTravelSegments(
                            segments = projected.segments,
                            focusedMode = focusedMode,
                            walkColor = walkColor,
                            runColor = runColor,
                            rideColor = rideColor,
                            badgeSurface = mapSurface,
                            badgeInk = cardInk,
                        )
                    } else {
                        drawLocalAnchorHorizon(
                            anchorColor = if (snapshot.hasLocationPermission) walkColor else rideColor,
                            ringColor = mapGridColor,
                            pulseAlpha = pulseAlpha,
                        )
                    }
                }

                // Top bar overlays inside map: area chip (left) & today km chip (right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = mapSurface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                if (!snapshot.hasLocationPermission) {
                                    onRequestLocationPermission()
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = if (snapshot.hasLocationPermission) walkColor else rideColor,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = areaChipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = PAAppTheme.colors.highlight,
                    ) {
                        Text(
                            text = kmLabel,
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = PAAppTheme.colors.onHighlight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // Bottom-left scale bar when path exists, or compact status chip when empty
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.sm),
                ) {
                    if (projected.segments.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)),
                            )
                            Text(
                                text = projected.scaleLabel,
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = labelSurface.copy(alpha = 0.92f),
                        ) {
                            Text(
                                text = if (snapshot.hasLocationPermission) "0 routes today" else "Tap to grant location",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Compact interactive travel-mode key: Walk (Teal) · Run (Tangerine) · Ride (Periwinkle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(labelSurface.copy(alpha = 0.55f))
                    .padding(horizontal = PAAppTheme.spacing.md, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TravelModeLegendChip(
                    mode = TravelActivityMode.WALK,
                    color = walkColor,
                    selected = focusedMode == TravelActivityMode.WALK,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        focusedMode = if (focusedMode == TravelActivityMode.WALK) null else TravelActivityMode.WALK
                    },
                    modifier = Modifier.weight(1f),
                )
                TravelModeLegendChip(
                    mode = TravelActivityMode.RUN,
                    color = runColor,
                    selected = focusedMode == TravelActivityMode.RUN,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        focusedMode = if (focusedMode == TravelActivityMode.RUN) null else TravelActivityMode.RUN
                    },
                    modifier = Modifier.weight(1f),
                )
                TravelModeLegendChip(
                    mode = TravelActivityMode.RIDE,
                    color = rideColor,
                    selected = focusedMode == TravelActivityMode.RIDE,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        focusedMode = if (focusedMode == TravelActivityMode.RIDE) null else TravelActivityMode.RIDE
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TravelModeLegendChip(
    mode: TravelActivityMode,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) color.copy(alpha = 0.16f) else PAAppTheme.colors.cardSurface,
        label = "legend_chip_bg",
    )
    val icon = when (mode) {
        TravelActivityMode.WALK -> Icons.AutoMirrored.Rounded.DirectionsWalk
        TravelActivityMode.RUN -> Icons.AutoMirrored.Rounded.DirectionsRun
        TravelActivityMode.RIDE -> Icons.AutoMirrored.Rounded.DirectionsBike
    }

    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) color else PAAppTheme.colors.borderSubtle,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = mode.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun DrawScope.drawThemedLocalAreaGrid(
    streetColor: Color,
    gridColor: Color,
    dark: Boolean,
) {
    val w = size.width
    val h = size.height

    // Subtle soft park/block washes in app palette
    drawCircle(
        color = (if (dark) TealDark else TealLight).copy(alpha = 0.06f),
        radius = h * 0.42f,
        center = Offset(w * 0.18f, h * 0.72f),
    )
    drawCircle(
        color = (if (dark) Lime else Lime).copy(alpha = if (dark) 0.05f else 0.14f),
        radius = h * 0.34f,
        center = Offset(w * 0.85f, h * 0.25f),
    )

    // Minimalist angled neighborhood street ribs
    val streetStroke = Stroke(width = 6f, cap = StrokeCap.Round)
    drawLine(streetColor, Offset(-w * 0.05f, h * 0.36f), Offset(w * 1.05f, h * 0.28f), strokeWidth = 6f)
    drawLine(streetColor, Offset(-w * 0.05f, h * 0.74f), Offset(w * 1.05f, h * 0.64f), strokeWidth = 5f)
    drawLine(streetColor, Offset(w * 0.28f, -h * 0.05f), Offset(w * 0.34f, h * 1.05f), strokeWidth = 5f)
    drawLine(streetColor, Offset(w * 0.70f, -h * 0.05f), Offset(w * 0.63f, h * 1.05f), strokeWidth = 6f)

    // Contour loop
    val contour = Path().apply {
        moveTo(w * 0.08f, h * 0.56f)
        quadraticTo(w * 0.48f, h * 0.42f, w * 0.92f, h * 0.52f)
    }
    drawPath(contour, color = gridColor.copy(alpha = 0.6f), style = streetStroke)
}

private fun DrawScope.drawLocalAnchorHorizon(
    anchorColor: Color,
    ringColor: Color,
    pulseAlpha: Float,
) {
    val c = Offset(size.width * 0.5f, size.height * 0.52f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
    drawCircle(
        color = ringColor.copy(alpha = 0.85f),
        radius = size.minDimension * 0.34f,
        center = c,
        style = Stroke(width = 2.5f, pathEffect = dash),
    )
    drawCircle(
        color = anchorColor.copy(alpha = 0.12f * pulseAlpha),
        radius = 30f,
        center = c,
    )
    drawCircle(
        color = anchorColor,
        radius = 9f,
        center = c,
    )
}

private fun DrawScope.drawTravelSegments(
    segments: List<ProjectedSegment>,
    focusedMode: TravelActivityMode?,
    walkColor: Color,
    runColor: Color,
    rideColor: Color,
    badgeSurface: Color,
    badgeInk: Color,
) {
    val w = size.width
    val h = size.height

    segments.forEach { segment ->
        val baseColor = when (segment.mode) {
            TravelActivityMode.WALK -> walkColor
            TravelActivityMode.RUN -> runColor
            TravelActivityMode.RIDE -> rideColor
        }
        val alpha = if (focusedMode == null || focusedMode == segment.mode) 1f else 0.25f
        val lineColor = baseColor.copy(alpha = alpha)

        val screenPoints = segment.points.map { Offset(it.xFraction * w, it.yFraction * h) }
        if (screenPoints.size >= 2) {
            val path = Path().apply {
                moveTo(screenPoints.first().x, screenPoints.first().y)
                for (i in 1 until screenPoints.size) {
                    lineTo(screenPoints[i].x, screenPoints[i].y)
                }
            }

            // Soft casing underneath for crisp contrast
            drawPath(
                path = path,
                color = badgeSurface.copy(alpha = 0.85f * alpha),
                style = Stroke(width = 13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Colored direction path
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 7.5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Direction arrowhead near end
            val prev = screenPoints[screenPoints.size - 2]
            val end = screenPoints.last()
            drawDirectionArrow(prev = prev, end = end, color = lineColor)

            // Mode icon badge placed directly on the segment midpoint
            val mid = Offset(segment.midpoint.xFraction * w, segment.midpoint.yFraction * h)
            drawModeBadgeOnLine(
                center = mid,
                mode = segment.mode,
                ringColor = lineColor,
                surfaceColor = badgeSurface,
                inkColor = badgeInk.copy(alpha = alpha),
            )
        }
    }

    // Start & end markers for overall today trail
    val first = segments.firstOrNull()?.points?.firstOrNull()
    val last = segments.lastOrNull()?.points?.lastOrNull()
    if (first != null) {
        val p = Offset(first.xFraction * w, first.yFraction * h)
        drawCircle(color = badgeSurface, radius = 9f, center = p)
        drawCircle(color = badgeInk, radius = 5.5f, center = p)
    }
    if (last != null) {
        val p = Offset(last.xFraction * w, last.yFraction * h)
        drawCircle(color = Lime.copy(alpha = 0.45f), radius = 16f, center = p)
        drawCircle(color = badgeSurface, radius = 9.5f, center = p)
        drawCircle(color = Lime, radius = 6.5f, center = p)
    }
}

private fun DrawScope.drawDirectionArrow(
    prev: Offset,
    end: Offset,
    color: Color,
) {
    val angle = atan2((end.y - prev.y).toDouble(), (end.x - prev.x).toDouble())
    val arrowLen = 13f
    val spread = Math.toRadians(32.0)
    val p1 = Offset(
        x = end.x - (arrowLen * cos(angle - spread)).toFloat(),
        y = end.y - (arrowLen * sin(angle - spread)).toFloat(),
    )
    val p2 = Offset(
        x = end.x - (arrowLen * cos(angle + spread)).toFloat(),
        y = end.y - (arrowLen * sin(angle + spread)).toFloat(),
    )
    drawLine(color = color, start = end, end = p1, strokeWidth = 4.5f, cap = StrokeCap.Round)
    drawLine(color = color, start = end, end = p2, strokeWidth = 4.5f, cap = StrokeCap.Round)
}

private fun DrawScope.drawModeBadgeOnLine(
    center: Offset,
    mode: TravelActivityMode,
    ringColor: Color,
    surfaceColor: Color,
    inkColor: Color,
) {
    val radius = 14.5f
    drawCircle(color = surfaceColor, radius = radius, center = center)
    drawCircle(color = ringColor, radius = radius, center = center, style = Stroke(width = 3f))

    val s = radius * 0.48f
    when (mode) {
        TravelActivityMode.WALK -> {
            // Minimal dual footprints glyph inside line badge
            drawCircle(color = ringColor, radius = s * 0.42f, center = Offset(center.x - s * 0.42f, center.y - s * 0.15f))
            drawCircle(color = ringColor, radius = s * 0.42f, center = Offset(center.x + s * 0.42f, center.y + s * 0.25f))
        }
        TravelActivityMode.RUN -> {
            // Forward speed chevron inside line badge
            val runPath = Path().apply {
                moveTo(center.x - s * 0.55f, center.y - s * 0.45f)
                lineTo(center.x + s * 0.15f, center.y)
                lineTo(center.x - s * 0.55f, center.y + s * 0.45f)
                moveTo(center.x + s * 0.05f, center.y - s * 0.45f)
                lineTo(center.x + s * 0.72f, center.y)
                lineTo(center.x + s * 0.05f, center.y + s * 0.45f)
            }
            drawPath(runPath, color = ringColor, style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        TravelActivityMode.RIDE -> {
            // Dual-wheel bike motif inside line badge
            drawCircle(color = inkColor, radius = s * 0.36f, center = Offset(center.x - s * 0.55f, center.y + s * 0.25f), style = Stroke(width = 2.2f))
            drawCircle(color = inkColor, radius = s * 0.36f, center = Offset(center.x + s * 0.55f, center.y + s * 0.25f), style = Stroke(width = 2.2f))
            drawLine(ringColor, Offset(center.x - s * 0.55f, center.y + s * 0.25f), Offset(center.x, center.y - s * 0.4f), strokeWidth = 2.2f)
            drawLine(ringColor, Offset(center.x, center.y - s * 0.4f), Offset(center.x + s * 0.55f, center.y + s * 0.25f), strokeWidth = 2.2f)
        }
    }
}
