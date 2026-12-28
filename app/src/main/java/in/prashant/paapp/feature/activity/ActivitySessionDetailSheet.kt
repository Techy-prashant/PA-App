package `in`.prashant.paapp.feature.activity

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import `in`.prashant.paapp.core.data.model.ActivityMetricsCalculator
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivitySessionWithRoute
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.TravelMapProjector
import `in`.prashant.paapp.core.data.model.TravelSegment
import `in`.prashant.paapp.core.design.LocalUse24HourFormat
import `in`.prashant.paapp.core.design.MapTileSourceConfig
import `in`.prashant.paapp.core.design.PAAppBadgePill
import `in`.prashant.paapp.core.design.PAAppMapStyle
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.tabularNumbers
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActivitySessionDetailSheet(
    detail: ActivitySessionWithRoute,
    pendingDeleteSessionId: Long?,
    onRequestDelete: (Long) -> Unit,
    onDismissDeleteConfirmation: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val is24Hour = LocalUse24HourFormat.current
    val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
    val timeFmt = remember(timePattern) { SimpleDateFormat(timePattern, Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()) }

    val session = detail.session
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = when (session.activityType) {
        ActivityType.WALKING -> MaterialTheme.colorScheme.secondary
        ActivityType.RUNNING -> MaterialTheme.colorScheme.tertiary
        ActivityType.MOVEMENT -> MaterialTheme.colorScheme.primary
    }
    val typeIcon = when (session.activityType) {
        ActivityType.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
        ActivityType.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
        ActivityType.MOVEMENT -> Icons.AutoMirrored.Rounded.DirectionsBike
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PAAppTheme.colors.cardSurface,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PAAppTheme.spacing.screenHorizontal,
                    end = PAAppTheme.spacing.screenHorizontal,
                    bottom = PAAppTheme.spacing.xl,
                ),
            verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.sm),
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp),
                    )
                    Column {
                        Text(
                            text = "${session.activityType.label} session",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        val startStr = timeFmt.format(Date(session.startedAtMillis))
                        val endStr = session.endedAtMillis?.let { timeFmt.format(Date(it)) } ?: "In progress"
                        Text(
                            text = "${dateFmt.format(Date(session.startedAtMillis))} · $startStr – $endStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = { onRequestDelete(session.id) },
                    modifier = Modifier.semantics { contentDescription = "Delete activity session" },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete session",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (detail.routePoints.size >= 2) {
                var showStreetMap by remember(session.id) { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (!showStreetMap) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showStreetMap = false },
                    ) {
                        Text(
                            text = "Trail",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!showStreetMap) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (showStreetMap) PAAppTheme.colors.highlight else PAAppTheme.colors.subtleSurface,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showStreetMap = true },
                    ) {
                        Text(
                            text = "Street map",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showStreetMap) PAAppTheme.colors.onHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                if (showStreetMap) {
                    DetailInteractiveRouteMap(
                        points = detail.routePoints,
                        lineColor = accent,
                    )
                } else {
                    SessionRoutePreviewCard(
                        activityType = session.activityType,
                        distanceKm = session.distanceKm,
                        points = detail.routePoints,
                        lineColor = accent,
                    )
                }
            }

            val pace = ActivityMetricsCalculator.paceMinutesPerKm(
                distanceKm = session.distanceKm,
                activeDurationMillis = session.activeDurationMillis,
            )
            val speedKmh = ActivityMetricsCalculator.averageSpeedKmh(
                distanceKm = session.distanceKm,
                activeDurationMillis = session.activeDurationMillis,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(PAAppTheme.spacing.xs),
                maxItemsInEachRow = 2,
            ) {
                DetailMetricTile(
                    label = "Duration",
                    value = ActivityMetricsCalculator.formatDuration(session.activeDurationMillis),
                    modifier = Modifier.fillMaxWidth(0.48f),
                )
                DetailMetricTile(
                    label = "Distance",
                    value = "%.2f km".format(session.distanceKm),
                    modifier = Modifier.fillMaxWidth(0.48f),
                )
                DetailMetricTile(
                    label = if (session.activityType == ActivityType.MOVEMENT) "Avg speed (est.)" else "Avg pace",
                    value = if (session.activityType == ActivityType.MOVEMENT) {
                        speedKmh?.let { "%.1f km/h".format(it) } ?: "—"
                    } else {
                        ActivityMetricsCalculator.formatPace(pace)
                    },
                    modifier = Modifier.fillMaxWidth(0.48f),
                )
                DetailMetricTile(
                    label = "Steps",
                    value = session.stepsCount?.let { "%,d".format(it) } ?: "Unavailable",
                    modifier = Modifier.fillMaxWidth(0.48f),
                )
                DetailMetricTile(
                    label = "Energy (est.)",
                    value = session.estimatedCaloriesKcal?.let { "~$it kcal" } ?: "Not estimated",
                    modifier = Modifier.fillMaxWidth(0.48f),
                )
                DetailMetricTile(
                    label = "Route points",
                    value = if (session.routeTrackingEnabled) "${detail.routePoints.size} pts" else "Route off",
                    modifier = Modifier.fillMaxWidth(0.48f),
                )
            }

            if (session.accuracyNote.isNotBlank()) {
                PAAppBadgePill(
                    text = session.accuracyNote,
                    containerColor = PAAppTheme.colors.subtleSurface,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "Distance is calculated from filtered GPS route fixes when enabled. Calories are conservative estimates from session duration, movement speed, and optional Profile weight.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(PAAppTheme.spacing.xs))
        }
    }

    if (pendingDeleteSessionId == session.id) {
        AlertDialog(
            onDismissRequest = onDismissDeleteConfirmation,
            title = { Text("Delete activity session?") },
            text = {
                Text("This permanently removes this ${session.activityType.label.lowercase()} session and its recorded route points from your device.")
            },
            confirmButton = {
                TextButton(onClick = onConfirmDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteConfirmation) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun SessionRoutePreviewCard(
    activityType: ActivityType,
    distanceKm: Double,
    points: List<ActivityRoutePoint>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    val projected = remember(points, activityType, distanceKm) {
        TravelMapProjector.project(
            segments = listOf(
                TravelSegment(
                    id = "route_${activityType.name}",
                    mode = activityType.travelMode,
                    points = points.map { it.toGeoPoint() },
                    distanceKm = distanceKm,
                ),
            ),
        )
    }
    val surfaceColor = PAAppTheme.colors.subtleSurface
    val startInk = MaterialTheme.colorScheme.onSurface
    val highlightColor = PAAppTheme.colors.highlight

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = surfaceColor,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .padding(PAAppTheme.spacing.sm),
        ) {
            val seg = projected.segments.firstOrNull() ?: return@Canvas
            if (seg.points.size < 2) return@Canvas
            val screenPts = seg.points.map { Offset(it.xFraction * size.width, it.yFraction * size.height) }
            val path = Path().apply {
                moveTo(screenPts.first().x, screenPts.first().y)
                for (i in 1 until screenPts.size) {
                    lineTo(screenPts[i].x, screenPts[i].y)
                }
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(color = surfaceColor, radius = 9f, center = screenPts.first())
            drawCircle(color = startInk, radius = 5.5f, center = screenPts.first())
            drawCircle(color = surfaceColor, radius = 10f, center = screenPts.last())
            drawCircle(color = highlightColor, radius = 6.5f, center = screenPts.last())
        }
    }
}

@Composable
private fun DetailInteractiveRouteMap(
    points: List<ActivityRoutePoint>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val dark = isSystemInDarkTheme()
    val tileConfig = remember { MapTileSourceConfig() }
    val groundColor = if (dark) Color(0xFF122826) else Color(0xFFF8F5EC)
    val hexColor = remember(lineColor) {
        String.format("#%06X", 0xFFFFFF and lineColor.toArgb())
    }
    val geoJson = remember(points) {
        val coords = points.joinToString(",") { "[${it.longitude},${it.latitude}]" }
        """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[$coords]}}"""
    }

    remember(context) { MapLibre.getInstance(context.applicationContext) }
    val mapView = remember(context) {
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true)
            .compassEnabled(false)
            .logoEnabled(false)
            .attributionEnabled(false)
            .rotateGesturesEnabled(false)
            .tiltGesturesEnabled(false)
            .foregroundLoadColor(groundColor.toArgb())
        MapView(context, options)
    }

    DisposableEffect(mapView, dark, geoJson, hexColor) {
        mapView.onCreate(null)
        mapView.onStart()
        mapView.onResume()
        mapView.getMapAsync { map ->
            val styleJson = PAAppMapStyle.buildStyleJson(dark = dark, sourceConfig = tileConfig)
            map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
                val srcId = "detail_route_src"
                style.addSource(GeoJsonSource(srcId, geoJson))
                style.addLayer(
                    LineLayer("detail_route_line", srcId).withProperties(
                        lineColor(hexColor),
                        lineWidth(4.5f),
                        lineCap(Property.LINE_CAP_ROUND),
                        lineJoin(Property.LINE_JOIN_ROUND),
                    ),
                )
            }
            val bounds = LatLngBounds.Builder().apply {
                points.forEach { include(LatLng(it.latitude, it.longitude)) }
            }.build()
            runCatching { map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, 48)) }
        }
        onDispose {
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp),
        shape = MaterialTheme.shapes.large,
        color = groundColor,
        border = BorderStroke(1.dp, PAAppTheme.colors.borderSubtle),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
            Surface(
                shape = CircleShape,
                color = PAAppTheme.colors.cardSurface.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .clickable { runCatching { uriHandler.openUri(tileConfig.attributionUrl) } },
            ) {
                Text(
                    text = "© OSM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailMetricTile(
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
            modifier = Modifier.padding(PAAppTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
