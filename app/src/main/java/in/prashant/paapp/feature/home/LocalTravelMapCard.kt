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
 * Uses distinct cartographic terrain & avenue contrast against Light and Dark backgrounds,
 * colored direction lines + inline mode icons for Walk, Run, and Ride, and zero location-name tags.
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

    // Noticeably distinct cartographic ground, park washes, and road contrast in both themes
    val mapGroundColor = if (dark) Color(0xFF122826) else Color(0xFFDCEBE4)
    val mapParkColor = if (dark) Color(0xFF1B3C39) else Color(0xFFC2DCD2)
    val mapMeadowColor = if (dark) Color(0xFF213825) else Color(0xFFE0F0B8)
    val mapStreetColor = if (dark) Color(0xFF2D4F4C) else Color(0xFFFBF8F1)
    val mapArterialColor = if (dark) Color(0xFF6B483B) else Color(0xFFF4C59B)
    val mapContourColor = if (dark) Color(0xFF365E59) else Color(0xFFB3CCC2)
    val mapBorderColor = if (dark) Color(0xFF376862) else Color(0xFF9AC0B4)
    val mapFooterColor = if (dark) Color(0xFF17312E) else Color(0xFFEAF3EE)

    val badgeInk = if (dark) Color(0xFFF4F1E8) else Color(0xFF1B1C1E)
    val kmLabel = "%.1f km".format(snapshot.todayDistanceKm)

    val pulseAlpha by animateFloatAsState(
        targetValue = if (projected.segments.isNotEmpty() || snapshot.hasLocationPermission) 1f else 0.65f,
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
        color = mapGroundColor,
        border = BorderStroke(1.5.dp, mapBorderColor),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(182.dp)
                    .clickable {
                        if (!snapshot.hasLocationPermission) {
                            onRequestLocationPermission()
                        } else {
                            onOpenActivityTab()
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawThemedLocalAreaTerrain(
                        parkColor = mapParkColor,
                        meadowColor = mapMeadowColor,
                        streetColor = mapStreetColor,
                        arterialColor = mapArterialColor,
                        contourColor = mapContourColor,
                    )

                    if (projected.segments.isNotEmpty()) {
                        drawTravelSegments(
                            segments = projected.segments,
                            focusedMode = focusedMode,
                            walkColor = walkColor,
                            runColor = runColor,
                            rideColor = rideColor,
                            badgeSurface = mapGroundColor,
                            badgeInk = badgeInk,
                        )
                    } else {
                        drawLocalAnchorHorizon(
                            anchorColor = if (snapshot.hasLocationPermission) walkColor else rideColor,
                            ringColor = mapContourColor,
                            pulseAlpha = pulseAlpha,
                        )
                    }
                }

                // Clean top overlay: optional GPS button only if location not granted, plus km counter pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!snapshot.hasLocationPermission) {
                        Surface(
                            shape = CircleShape,
                            color = PAAppTheme.colors.cardSurface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, mapBorderColor),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { onRequestLocationPermission() },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = "Enable location",
                                    tint = rideColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Surface(
                        shape = CircleShape,
                        color = PAAppTheme.colors.highlight,
                    ) {
                        Text(
                            text = kmLabel,
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = PAAppTheme.colors.onHighlight,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        )
                    }
                }

                // Bottom-left scale bar when path exists
                if (projected.segments.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(badgeInk.copy(alpha = 0.72f)),
                        )
                        Text(
                            text = projected.scaleLabel,
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = badgeInk.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            // Distinct tinted mode-key strip: Walk (Teal) · Run (Tangerine) · Ride (Periwinkle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(mapFooterColor)
                    .padding(horizontal = PAAppTheme.spacing.md, vertical = 9.dp),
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
        targetValue = if (selected) color.copy(alpha = 0.20f) else PAAppTheme.colors.cardSurface,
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

private fun DrawScope.drawThemedLocalAreaTerrain(
    parkColor: Color,
    meadowColor: Color,
    streetColor: Color,
    arterialColor: Color,
    contourColor: Color,
) {
    val w = size.width
    val h = size.height

    // Distinct cartographic park & meadow zones
    drawCircle(
        color = parkColor,
        radius = h * 0.44f,
        center = Offset(w * 0.14f, h * 0.80f),
    )
    drawCircle(
        color = meadowColor,
        radius = h * 0.36f,
        center = Offset(w * 0.86f, h * 0.22f),
    )
    drawCircle(
        color = parkColor.copy(alpha = 0.72f),
        radius = h * 0.22f,
        center = Offset(w * 0.56f, h * 0.10f),
    )

    // Secondary neighborhood street network
    drawLine(streetColor, Offset(-w * 0.05f, h * 0.32f), Offset(w * 1.05f, h * 0.24f), strokeWidth = 10f, cap = StrokeCap.Round)
    drawLine(streetColor, Offset(-w * 0.05f, h * 0.76f), Offset(w * 1.05f, h * 0.66f), strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(streetColor, Offset(w * 0.24f, -h * 0.05f), Offset(w * 0.32f, h * 1.05f), strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(streetColor, Offset(w * 0.72f, -h * 0.05f), Offset(w * 0.63f, h * 1.05f), strokeWidth = 11f, cap = StrokeCap.Round)

    // Main curved arterial avenue with warm Tangerine casing accent
    val arterial = Path().apply {
        moveTo(-w * 0.04f, h * 0.56f)
        quadraticTo(w * 0.46f, h * 0.40f, w * 1.04f, h * 0.54f)
    }
    drawPath(arterial, color = arterialColor, style = Stroke(width = 12f, cap = StrokeCap.Round))
    drawPath(arterial, color = streetColor, style = Stroke(width = 6.5f, cap = StrokeCap.Round))

    // Subtle elevation contour ring
    val contour = Path().apply {
        moveTo(w * 0.06f, h * 0.18f)
        quadraticTo(w * 0.36f, h * 0.22f, w * 0.54f, -h * 0.04f)
    }
    drawPath(contour, color = contourColor.copy(alpha = 0.7f), style = Stroke(width = 2.5f))
}

private fun DrawScope.drawLocalAnchorHorizon(
    anchorColor: Color,
    ringColor: Color,
    pulseAlpha: Float,
) {
    val c = Offset(size.width * 0.5f, size.height * 0.52f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
    drawCircle(
        color = ringColor,
        radius = size.minDimension * 0.34f,
        center = c,
        style = Stroke(width = 3f, pathEffect = dash),
    )
    drawCircle(
        color = anchorColor.copy(alpha = 0.18f * pulseAlpha),
        radius = 30f,
        center = c,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.9f),
        radius = 12f,
        center = c,
    )
    drawCircle(
        color = anchorColor,
        radius = 8.5f,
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

            drawPath(
                path = path,
                color = badgeSurface.copy(alpha = 0.88f * alpha),
                style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            val prev = screenPoints[screenPoints.size - 2]
            val end = screenPoints.last()
            drawDirectionArrow(prev = prev, end = end, color = lineColor)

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

    val first = segments.firstOrNull()?.points?.firstOrNull()
    val last = segments.lastOrNull()?.points?.lastOrNull()
    if (first != null) {
        val p = Offset(first.xFraction * w, first.yFraction * h)
        drawCircle(color = badgeSurface, radius = 9.5f, center = p)
        drawCircle(color = badgeInk, radius = 5.5f, center = p)
    }
    if (last != null) {
        val p = Offset(last.xFraction * w, last.yFraction * h)
        drawCircle(color = Lime.copy(alpha = 0.48f), radius = 16f, center = p)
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
            drawCircle(color = ringColor, radius = s * 0.42f, center = Offset(center.x - s * 0.42f, center.y - s * 0.15f))
            drawCircle(color = ringColor, radius = s * 0.42f, center = Offset(center.x + s * 0.42f, center.y + s * 0.25f))
        }
        TravelActivityMode.RUN -> {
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
            drawCircle(color = inkColor, radius = s * 0.36f, center = Offset(center.x - s * 0.55f, center.y + s * 0.25f), style = Stroke(width = 2.2f))
            drawCircle(color = inkColor, radius = s * 0.36f, center = Offset(center.x + s * 0.55f, center.y + s * 0.25f), style = Stroke(width = 2.2f))
            drawLine(ringColor, Offset(center.x - s * 0.55f, center.y + s * 0.25f), Offset(center.x, center.y - s * 0.4f), strokeWidth = 2.2f)
            drawLine(ringColor, Offset(center.x, center.y - s * 0.4f), Offset(center.x + s * 0.55f, center.y + s * 0.25f), strokeWidth = 2.2f)
        }
    }
}
