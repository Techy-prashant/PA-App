package `in`.prashant.paapp.feature.home

import android.content.Intent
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import `in`.prashant.paapp.core.data.model.AdaptiveMapZoomCalculator
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.LiveLocationState
import `in`.prashant.paapp.core.data.model.LocationAvailabilityState
import `in`.prashant.paapp.core.data.model.LocationFix
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.model.ProjectedSegment
import `in`.prashant.paapp.core.data.model.TodayTravelSnapshot
import `in`.prashant.paapp.core.data.model.TravelActivityMode
import `in`.prashant.paapp.core.data.model.TravelMapProjector
import `in`.prashant.paapp.core.design.Lime
import `in`.prashant.paapp.core.design.MapTileSourceConfig
import `in`.prashant.paapp.core.design.PAAppMapStyle
import `in`.prashant.paapp.core.design.PAAppTheme
import `in`.prashant.paapp.core.design.PeriwinkleDark
import `in`.prashant.paapp.core.design.PeriwinkleLight
import `in`.prashant.paapp.core.design.TangerineDark
import `in`.prashant.paapp.core.design.TangerineLight
import `in`.prashant.paapp.core.design.TealDark
import `in`.prashant.paapp.core.design.TealLight
import `in`.prashant.paapp.core.design.ThemeMode
import `in`.prashant.paapp.core.design.tabularNumbers
import `in`.prashant.paapp.core.permissions.PermissionStatusHelper
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.TransitionOptions
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Topmost themed 2D local area map on Home.
 * Renders a custom-styled MapLibre vector street map centered on the latest local position
 * with deterministic adaptive zoom driven by distance from the user's saved reference location.
 * Keeps existing PA-App card dimensions, colours, attribution, and offline/permission fallbacks.
 */
@Composable
fun LocalTravelMapCard(
    snapshot: TodayTravelSnapshot,
    liveLocationState: LiveLocationState,
    themeMode: ThemeMode,
    onRequestLocationPermission: () -> Unit,
    onRetryLocation: () -> Unit,
    onSetAutoFollow: (Boolean) -> Unit,
    onOpenActivityTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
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
    val mapGroundColor = if (dark) Color(0xFF122826) else Color(0xFFF8F5EC)
    val mapParkColor = if (dark) Color(0xFF1B3C39) else Color(0xFFCFE4D7)
    val mapMeadowColor = if (dark) Color(0xFF213825) else Color(0xFFE0F0B8)
    val mapStreetColor = if (dark) Color(0xFF2D4F4C) else Color(0xFFFFFFFF)
    val mapArterialColor = if (dark) Color(0xFF6B483B) else Color(0xFFF5C79E)
    val mapContourColor = if (dark) Color(0xFF365E59) else Color(0xFFB3CCC2)
    val mapBorderColor = if (dark) Color(0xFF376862) else Color(0xFF9AC0B4)
    val mapFooterColor = if (dark) Color(0xFF17312E) else Color(0xFFEAF3EE)

    val badgeInk = if (dark) Color(0xFFF4F1E8) else Color(0xFF1B1C1E)
    val routeDistanceKm = snapshot.todayDistanceKm
    val distanceKm = if (routeDistanceKm > 0.0) routeDistanceKm else liveLocationState.distanceFromReferenceKm
    val isApproximate = liveLocationState.currentLocation?.precision == LocationPrecision.APPROXIMATE ||
        liveLocationState.availabilityState == LocationAvailabilityState.LIVE_APPROXIMATE
    val kmLabel = when {
        routeDistanceKm > 0.0 -> "%.2f km".format(routeDistanceKm)
        isApproximate -> "Approx · ${"%.1f".format(distanceKm)} km"
        else -> "%.1f km".format(distanceKm)
    }
    val hasRealFix = liveLocationState.permissionState.isGranted && liveLocationState.currentLocation != null

    val tileSourceConfig = remember { MapTileSourceConfig() }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var tileLoadFailed by remember { mutableStateOf(false) }
    var mapInitializing by remember(hasRealFix, reloadNonce) { mutableStateOf(hasRealFix) }

    val pulseAlpha by animateFloatAsState(
        targetValue = if (hasRealFix || projected.segments.isNotEmpty()) 1f else 0.65f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "map_pulse",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = if (hasRealFix) {
                    "Today's 2D local area map, $kmLabel from base, zoom ${"%.1f".format(liveLocationState.targetZoom)}"
                } else {
                    "Today's 2D local area map, $kmLabel travelled"
                }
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
                    .then(
                        if (!liveLocationState.permissionState.isGranted) {
                            Modifier.clickable { onRequestLocationPermission() }
                        } else if (!hasRealFix && liveLocationState.availabilityState == LocationAvailabilityState.SERVICES_DISABLED) {
                            Modifier.clickable {
                                runCatching { context.startActivity(PermissionStatusHelper.locationSettingsIntent()) }
                            }
                        } else if (!hasRealFix) {
                            Modifier.clickable { onOpenActivityTab() }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (hasRealFix) {
                    LiveMapLibreSurface(
                        fix = liveLocationState.currentLocation!!,
                        segments = snapshot.segments,
                        focusedMode = focusedMode,
                        targetZoom = liveLocationState.targetZoom,
                        isAutoFollowEnabled = liveLocationState.isAutoFollowEnabled,
                        dark = dark,
                        groundColor = mapGroundColor,
                        tileSourceConfig = tileSourceConfig,
                        reloadNonce = reloadNonce,
                        onUserGesture = { onSetAutoFollow(false) },
                        onTileLoadStateChanged = { failed ->
                            mapInitializing = false
                            tileLoadFailed = failed
                        },
                    )
                    if (mapInitializing && !tileLoadFailed) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = PAAppTheme.spacing.md),
                            shape = CircleShape,
                            color = PAAppTheme.colors.cardSurface.copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, mapBorderColor),
                        ) {
                            Text(
                                text = "Loading street tiles…",
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                } else {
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
                                anchorColor = if (liveLocationState.permissionState.isGranted) walkColor else rideColor,
                                ringColor = mapContourColor,
                                pulseAlpha = pulseAlpha,
                            )
                        }
                    }
                }

                // Top overlay: permission CTA, recenter CTA, and km/distance pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when {
                        !liveLocationState.permissionState.isGranted -> {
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
                        }
                        hasRealFix && !liveLocationState.isAutoFollowEnabled -> {
                            Surface(
                                shape = CircleShape,
                                color = PAAppTheme.colors.cardSurface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, mapBorderColor),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSetAutoFollow(true)
                                    }
                                    .semantics { contentDescription = "Recenter map" },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MyLocation,
                                        contentDescription = null,
                                        tint = rideColor,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "Recenter",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeInk,
                                    )
                                }
                            }
                        }
                        else -> Spacer(modifier = Modifier.width(1.dp))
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

                // Bottom-left cached locality label & offline status (replaces prominent provider pill visually)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = PAAppTheme.spacing.md, vertical = PAAppTheme.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (hasRealFix) {
                        val localityText = liveLocationState.localityLabel?.takeIf { it.isNotBlank() }
                        if (localityText != null) {
                            Surface(
                                shape = CircleShape,
                                color = PAAppTheme.colors.cardSurface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, mapBorderColor),
                            ) {
                                Text(
                                    text = localityText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        if (tileLoadFailed) {
                            Surface(
                                shape = CircleShape,
                                color = PAAppTheme.colors.cardSurface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, mapBorderColor),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        tileLoadFailed = false
                                        reloadNonce += 1
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Retry map tiles",
                                        tint = runColor,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Offline · Retry",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeInk,
                                    )
                                }
                            }
                        }
                    } else if (liveLocationState.permissionState.isGranted) {
                        val statusChip = when (liveLocationState.availabilityState) {
                            LocationAvailabilityState.SERVICES_DISABLED -> "Location off · Turn on"
                            LocationAvailabilityState.SEARCHING -> "Finding local streets…"
                            LocationAvailabilityState.PROVIDER_ERROR -> "Location unavailable · Retry"
                            else -> null
                        }
                        if (statusChip != null) {
                            Surface(
                                shape = CircleShape,
                                color = PAAppTheme.colors.cardSurface.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, mapBorderColor),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        if (liveLocationState.availabilityState == LocationAvailabilityState.SERVICES_DISABLED) {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(PermissionStatusHelper.locationSettingsIntent()),
                                                )
                                            }
                                        } else {
                                            onRetryLocation()
                                        }
                                    },
                            ) {
                                Text(
                                    text = statusChip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeInk,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                // Subtle, accessible, legally compliant OSM/OpenMapTiles attribution link
                if (hasRealFix) {
                    Surface(
                        shape = CircleShape,
                        color = PAAppTheme.colors.cardSurface.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = PAAppTheme.spacing.sm, bottom = PAAppTheme.spacing.xs)
                            .clip(CircleShape)
                            .semantics {
                                contentDescription = tileSourceConfig.attributionText
                            }
                            .clickable {
                                runCatching { uriHandler.openUri(tileSourceConfig.attributionUrl) }
                            },
                    ) {
                        Text(
                            text = "© OSM",
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeInk.copy(alpha = 0.72f),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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
private fun LiveMapLibreSurface(
    fix: LocationFix,
    segments: List<`in`.prashant.paapp.core.data.model.TravelSegment>,
    focusedMode: TravelActivityMode?,
    targetZoom: Double,
    isAutoFollowEnabled: Boolean,
    dark: Boolean,
    groundColor: Color,
    tileSourceConfig: MapTileSourceConfig,
    reloadNonce: Int,
    onUserGesture: () -> Unit,
    onTileLoadStateChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) {
        MapLibre.getInstance(context.applicationContext)
    }

    val mapView = remember(context) {
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true)
            .compassEnabled(false)
            .logoEnabled(false)
            .attributionEnabled(false)
            .rotateGesturesEnabled(false)
            .tiltGesturesEnabled(false)
            .minZoomPreference(AdaptiveMapZoomCalculator.MIN_ZOOM)
            .maxZoomPreference(18.5)
            .foregroundLoadColor(groundColor.toArgb())
        MapView(context, options)
    }

    var mapController by remember { mutableStateOf<MapLibreMap?>(null) }
    var activeStyle by remember { mutableStateOf<Style?>(null) }
    var hasInitialCameraPositioned by remember { mutableStateOf(false) }
    var haloExpanded by remember { mutableStateOf(false) }

    // Restrained 1Hz toggle interpolated smoothly on GPU by MapLibre TransitionOptions,
    // paused whenever reduced motion is requested or Home is not resumed.
    val reducedMotion = `in`.prashant.paapp.core.design.rememberPrefersReducedMotion()
    LaunchedEffect(reducedMotion, lifecycleOwner) {
        if (reducedMotion) return@LaunchedEffect
        while (true) {
            delay(1_150L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                haloExpanded = !haloExpanded
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val failListener = MapView.OnDidFailLoadingMapListener {
            onTileLoadStateChanged(true)
        }
        val finishListener = MapView.OnDidFinishLoadingMapListener {
            onTileLoadStateChanged(false)
        }
        mapView.addOnDidFailLoadingMapListener(failListener)
        mapView.addOnDidFinishLoadingMapListener(finishListener)

        mapView.onCreate(null)
        val currentState = lifecycleOwner.lifecycle.currentState
        if (currentState.isAtLeast(Lifecycle.State.STARTED)) {
            mapView.onStart()
        }
        if (currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onResume()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.removeOnDidFailLoadingMapListener(failListener)
            mapView.removeOnDidFinishLoadingMapListener(finishListener)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Bind MapLibreMap once ready
    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.uiSettings.apply {
                isCompassEnabled = false
                isLogoEnabled = false
                isAttributionEnabled = false
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
            }
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    onUserGesture()
                }
            }
            mapController = map
        }
    }

    // Load or reload custom illustrated style on Light/Dark switch or retry
    LaunchedEffect(mapController, dark, reloadNonce, tileSourceConfig) {
        val map = mapController ?: return@LaunchedEffect
        val styleJson = PAAppMapStyle.buildStyleJson(dark = dark, sourceConfig = tileSourceConfig)
        activeStyle = null
        map.setStyle(Style.Builder().fromJson(styleJson)) { loadedStyle ->
            ensureUserLocationLayers(
                style = loadedStyle,
                fix = fix,
                segments = segments,
                focusedMode = focusedMode,
                zoom = targetZoom,
                dark = dark,
            )
            activeStyle = loadedStyle
            onTileLoadStateChanged(false)
        }
    }

    // Sync route overlay ONLY when segments, filter, or theme change (decoupled from pulse!)
    LaunchedEffect(activeStyle, segments, focusedMode, dark) {
        val style = activeStyle ?: return@LaunchedEffect
        updateTravelRoutesOverlay(
            style = style,
            segments = segments,
            focusedMode = focusedMode,
        )
    }

    // Sync user marker + accuracy radius + GPU-interpolated halo pulse independently
    LaunchedEffect(activeStyle, fix, targetZoom, dark, haloExpanded) {
        val style = activeStyle ?: return@LaunchedEffect
        updateUserLocationMarker(
            style = style,
            fix = fix,
            zoom = targetZoom,
            dark = dark,
            haloExpanded = haloExpanded,
        )
    }

    // Keep camera centred on currentLocation when auto-follow is active
    LaunchedEffect(mapController, activeStyle, fix.point, targetZoom, isAutoFollowEnabled) {
        val map = mapController ?: return@LaunchedEffect
        if (activeStyle == null || !isAutoFollowEnabled) return@LaunchedEffect
        val update = CameraUpdateFactory.newLatLngZoom(
            LatLng(fix.point.latitude, fix.point.longitude),
            targetZoom,
        )
        if (!hasInitialCameraPositioned) {
            map.moveCamera(update)
            hasInitialCameraPositioned = true
        } else {
            map.animateCamera(update, 650)
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun ensureUserLocationLayers(
    style: Style,
    fix: LocationFix,
    segments: List<`in`.prashant.paapp.core.data.model.TravelSegment>,
    focusedMode: TravelActivityMode?,
    zoom: Double,
    dark: Boolean,
) {
    if (style.getSource(PAAppMapStyle.TRAVEL_ROUTES_SOURCE_ID) == null) {
        style.addSource(
            GeoJsonSource(
                PAAppMapStyle.TRAVEL_ROUTES_SOURCE_ID,
                travelSegmentsGeoJson(segments, focusedMode),
            ),
        )
    }
    if (style.getLayer(PAAppMapStyle.TRAVEL_ROUTES_CASING_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(
                PAAppMapStyle.TRAVEL_ROUTES_CASING_LAYER_ID,
                PAAppMapStyle.TRAVEL_ROUTES_SOURCE_ID,
            ).withProperties(
                lineColor(if (dark) "#122826" else "#F8F5EC"),
                lineWidth(6.5f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
                lineOpacity(Expression.get("opacity")),
            ),
        )
    }
    if (style.getLayer(PAAppMapStyle.TRAVEL_ROUTES_LINE_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(
                PAAppMapStyle.TRAVEL_ROUTES_LINE_LAYER_ID,
                PAAppMapStyle.TRAVEL_ROUTES_SOURCE_ID,
            ).withProperties(
                lineColor(Expression.get("color")),
                lineWidth(4.0f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND),
                lineOpacity(Expression.get("opacity")),
            ),
        )
    }
    if (style.getSource(PAAppMapStyle.USER_LOCATION_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(PAAppMapStyle.USER_LOCATION_SOURCE_ID, pointGeoJson(fix.point)))
    }
    val dotHex = markerCoreColorHex(fix.precision, dark)
    val collarHex = if (dark) "#122826" else "#FFFFFF"
    val accRadius = accuracyRadiusPx(fix.point.latitude, fix.accuracyMeters, zoom)

    if (style.getLayer(PAAppMapStyle.USER_ACCURACY_LAYER_ID) == null) {
        val accuracyLayer = CircleLayer(PAAppMapStyle.USER_ACCURACY_LAYER_ID, PAAppMapStyle.USER_LOCATION_SOURCE_ID).withProperties(
            circleRadius(accRadius),
            circleColor(dotHex),
            circleOpacity(0.11f),
            circleStrokeWidth(1.2f),
            circleStrokeColor(dotHex),
            circleStrokeOpacity(0.28f),
        ).apply {
            setCircleRadiusTransition(TransitionOptions(450L, 0L))
        }
        style.addLayer(accuracyLayer)
    }

    if (style.getLayer(PAAppMapStyle.USER_HALO_LAYER_ID) == null) {
        val haloLayer = CircleLayer(PAAppMapStyle.USER_HALO_LAYER_ID, PAAppMapStyle.USER_LOCATION_SOURCE_ID).withProperties(
            circleRadius(14f),
            circleColor(dotHex),
            circleOpacity(0.18f),
        ).apply {
            setCircleRadiusTransition(TransitionOptions(1_100L, 0L))
            setCircleOpacityTransition(TransitionOptions(1_100L, 0L))
        }
        style.addLayer(haloLayer)
    }

    if (style.getLayer(PAAppMapStyle.USER_COLLAR_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(PAAppMapStyle.USER_COLLAR_LAYER_ID, PAAppMapStyle.USER_LOCATION_SOURCE_ID).withProperties(
                circleRadius(8.5f),
                circleColor(collarHex),
                circleOpacity(0.96f),
            ),
        )
    }

    if (style.getLayer(PAAppMapStyle.USER_DOT_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(PAAppMapStyle.USER_DOT_LAYER_ID, PAAppMapStyle.USER_LOCATION_SOURCE_ID).withProperties(
                circleRadius(5.5f),
                circleColor(dotHex),
                circleOpacity(1f),
            ),
        )
    }
}

private fun updateUserLocationMarker(
    style: Style,
    fix: LocationFix,
    zoom: Double,
    dark: Boolean,
    haloExpanded: Boolean,
) {
    style.getSourceAs<GeoJsonSource>(PAAppMapStyle.USER_LOCATION_SOURCE_ID)
        ?.setGeoJson(pointGeoJson(fix.point))

    val dotHex = markerCoreColorHex(fix.precision, dark)
    val collarHex = if (dark) "#122826" else "#FFFFFF"
    val accRadius = accuracyRadiusPx(fix.point.latitude, fix.accuracyMeters, zoom)

    style.getLayerAs<CircleLayer>(PAAppMapStyle.USER_ACCURACY_LAYER_ID)?.setProperties(
        circleRadius(accRadius),
        circleColor(dotHex),
        circleStrokeColor(dotHex),
    )
    style.getLayerAs<CircleLayer>(PAAppMapStyle.USER_HALO_LAYER_ID)?.setProperties(
        circleRadius(if (haloExpanded) 19f else 13.5f),
        circleColor(dotHex),
        circleOpacity(if (haloExpanded) 0.08f else 0.22f),
    )
    style.getLayerAs<CircleLayer>(PAAppMapStyle.USER_COLLAR_LAYER_ID)?.setProperties(
        circleColor(collarHex),
    )
    style.getLayerAs<CircleLayer>(PAAppMapStyle.USER_DOT_LAYER_ID)?.setProperties(
        circleColor(dotHex),
    )
}

private fun markerCoreColorHex(precision: LocationPrecision, dark: Boolean): String = when (precision) {
    LocationPrecision.APPROXIMATE -> if (dark) "#5CC1B8" else "#247E78"
    LocationPrecision.NONE,
    LocationPrecision.PRECISE,
    -> if (dark) "#9BA0F5" else "#777DE8"
}

private fun accuracyRadiusPx(latitude: Double, accuracyMeters: Float, zoom: Double): Float {
    val metersPerDp = (156543.03392 * cos(Math.toRadians(latitude)).coerceAtLeast(0.2)) / 2.0.pow(zoom)
    return (accuracyMeters / metersPerDp).toFloat().coerceIn(14f, 64f)
}

private fun updateTravelRoutesOverlay(
    style: Style,
    segments: List<`in`.prashant.paapp.core.data.model.TravelSegment>,
    focusedMode: TravelActivityMode?,
) {
    style.getSourceAs<GeoJsonSource>(PAAppMapStyle.TRAVEL_ROUTES_SOURCE_ID)
        ?.setGeoJson(travelSegmentsGeoJson(segments, focusedMode))
}

private fun travelSegmentsGeoJson(
    segments: List<`in`.prashant.paapp.core.data.model.TravelSegment>,
    focusedMode: TravelActivityMode?,
): String {
    val features = segments
        .filter { it.points.size >= 2 }
        .joinToString(",") { segment ->
            val colorHex = when (segment.mode) {
                TravelActivityMode.WALK -> "#247E78"
                TravelActivityMode.RUN -> "#F16A43"
                TravelActivityMode.RIDE -> "#777DE8"
            }
            val opacity = if (focusedMode == null || focusedMode == segment.mode) 0.95 else 0.25
            val coords = segment.points.joinToString(",") { "[${it.longitude},${it.latitude}]" }
            """{"type":"Feature","geometry":{"type":"LineString","coordinates":[$coords]},"properties":{"color":"$colorHex","opacity":$opacity}}"""
        }
    return """{"type":"FeatureCollection","features":[$features]}"""
}

private fun pointGeoJson(point: GeoPoint): String =
    """{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[${point.longitude},${point.latitude}]},"properties":{}}]}"""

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

    drawLine(streetColor, Offset(-w * 0.05f, h * 0.32f), Offset(w * 1.05f, h * 0.24f), strokeWidth = 10f, cap = StrokeCap.Round)
    drawLine(streetColor, Offset(-w * 0.05f, h * 0.76f), Offset(w * 1.05f, h * 0.66f), strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(streetColor, Offset(w * 0.24f, -h * 0.05f), Offset(w * 0.32f, h * 1.05f), strokeWidth = 9f, cap = StrokeCap.Round)
    drawLine(streetColor, Offset(w * 0.72f, -h * 0.05f), Offset(w * 0.63f, h * 1.05f), strokeWidth = 11f, cap = StrokeCap.Round)

    val arterial = Path().apply {
        moveTo(-w * 0.04f, h * 0.56f)
        quadraticTo(w * 0.46f, h * 0.40f, w * 1.04f, h * 0.54f)
    }
    drawPath(arterial, color = arterialColor, style = Stroke(width = 12f, cap = StrokeCap.Round))
    drawPath(arterial, color = streetColor, style = Stroke(width = 6.5f, cap = StrokeCap.Round))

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
