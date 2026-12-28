package `in`.prashant.paapp.core.data.model

import kotlin.math.abs

enum class LocationPrecision {
    NONE,
    APPROXIMATE,
    PRECISE,
}

enum class LocationPermissionState {
    DENIED,
    APPROXIMATE_GRANTED,
    PRECISE_GRANTED,
    ;

    val isGranted: Boolean
        get() = this != DENIED
}

enum class LocationAvailabilityState {
    PERMISSION_REQUIRED,
    SERVICES_DISABLED,
    SEARCHING,
    LIVE_PRECISE,
    LIVE_APPROXIMATE,
    PROVIDER_ERROR,
}

data class LocationFix(
    val point: GeoPoint,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val precision: LocationPrecision,
    val isMock: Boolean = false,
)

data class MapCameraTarget(
    val center: GeoPoint,
    val zoom: Double,
)

data class LiveLocationState(
    val permissionState: LocationPermissionState = LocationPermissionState.DENIED,
    val availabilityState: LocationAvailabilityState = LocationAvailabilityState.PERMISSION_REQUIRED,
    val currentLocation: LocationFix? = null,
    val referenceLocation: GeoPoint? = null,
    val distanceFromReferenceKm: Double = 0.0,
    val targetZoom: Double = AdaptiveMapZoomCalculator.MAX_ZOOM,
    val isAutoFollowEnabled: Boolean = true,
    val isForegroundUpdating: Boolean = false,
    val localityLabel: String? = null,
    val errorMessage: String? = null,
) {
    val locationAccuracyMeters: Float?
        get() = currentLocation?.accuracyMeters

    val cameraTarget: MapCameraTarget?
        get() = currentLocation?.let { fix ->
            MapCameraTarget(
                center = fix.point,
                zoom = targetZoom,
            )
        }
}

/**
 * Pure, deterministic distance-based adaptive zoom calculator.
 * Always pairs with the latest [current] fix as the camera center while adapting zoom
 * from distance between [reference] (saved local home base) and [current].
 */
object AdaptiveMapZoomCalculator {

    const val MIN_ZOOM: Double = 6.0
    const val MAX_ZOOM: Double = 17.5
    const val APPROXIMATE_MAX_ZOOM: Double = 14.2

    private data class ZoomKnot(
        val distanceKm: Double,
        val zoom: Double,
    )

    private val zoomCurve = listOf(
        ZoomKnot(0.0, 17.5),
        ZoomKnot(0.5, 16.5),
        ZoomKnot(1.0, 15.5),
        ZoomKnot(3.0, 14.0),
        ZoomKnot(5.0, 13.5),
        ZoomKnot(10.0, 12.5),
        ZoomKnot(20.0, 11.5),
        ZoomKnot(50.0, 10.0),
        ZoomKnot(150.0, 8.2),
        ZoomKnot(500.0, 6.0),
    )

    fun distanceKm(reference: GeoPoint, current: GeoPoint): Double =
        TravelMapProjector.haversineKm(reference, current).coerceAtLeast(0.0)

    fun zoomForDistanceKm(
        distanceKm: Double,
        precision: LocationPrecision = LocationPrecision.PRECISE,
    ): Double {
        val safeKm = if (distanceKm.isNaN() || distanceKm < 0.0) 0.0 else distanceKm
        val rawZoom = interpolateZoom(safeKm).coerceIn(MIN_ZOOM, MAX_ZOOM)
        return when (precision) {
            LocationPrecision.APPROXIMATE -> minOf(rawZoom, APPROXIMATE_MAX_ZOOM)
            LocationPrecision.NONE,
            LocationPrecision.PRECISE,
            -> rawZoom
        }
    }

    fun calculateZoom(
        reference: GeoPoint?,
        current: GeoPoint,
        precision: LocationPrecision = LocationPrecision.PRECISE,
    ): Double {
        if (reference == null) {
            return zoomForDistanceKm(0.0, precision)
        }
        return zoomForDistanceKm(
            distanceKm = distanceKm(reference, current),
            precision = precision,
        )
    }

    fun cameraTargetFor(
        reference: GeoPoint?,
        current: LocationFix,
    ): MapCameraTarget {
        return MapCameraTarget(
            center = current.point,
            zoom = calculateZoom(reference, current.point, current.precision),
        )
    }

    private fun interpolateZoom(distanceKm: Double): Double {
        if (distanceKm <= zoomCurve.first().distanceKm) {
            return zoomCurve.first().zoom
        }
        for (i in 1 until zoomCurve.size) {
            val prev = zoomCurve[i - 1]
            val next = zoomCurve[i]
            if (distanceKm <= next.distanceKm) {
                val fraction = (distanceKm - prev.distanceKm) / (next.distanceKm - prev.distanceKm)
                return prev.zoom + fraction * (next.zoom - prev.zoom)
            }
        }
        return MIN_ZOOM
    }
}

enum class FilterDisposition {
    ACCEPT,
    REJECT_INVALID,
    REJECT_STALE,
    REJECT_POOR_ACCURACY,
    REJECT_OUTLIER,
    IGNORE_JITTER,
}

data class FilterResult(
    val disposition: FilterDisposition,
    val acceptedFix: LocationFix? = null,
    val nextPendingOutlier: LocationFix? = null,
)

/**
 * Guards camera & reference tracking against invalid coordinates, stale cached fixes,
 * poor accuracy readings, erratic single-sample GPS jumps, and stationary micro-jitter.
 */
object LocationFixFilter {

    const val MAX_PRECISE_ACCURACY_METERS: Float = 150f
    const val MAX_INITIAL_INDOOR_PRECISE_METERS: Float = 350f
    const val MAX_APPROXIMATE_ACCURACY_METERS: Float = 5_000f
    const val STALE_FIX_MAX_AGE_MS: Long = 120_000L
    const val MAX_PLAUSIBLE_SPEED_MPS: Double = 95.0
    const val OUTLIER_JUMP_DISTANCE_METERS: Double = 350.0
    const val OUTLIER_CONFIRM_RADIUS_METERS: Double = 250.0
    const val MIN_RECENTER_DISPLACEMENT_METERS: Double = 6.0

    fun evaluate(
        previous: LocationFix?,
        candidate: LocationFix,
        pendingOutlier: LocationFix?,
        nowMillis: Long,
    ): FilterResult {
        val lat = candidate.point.latitude
        val lon = candidate.point.longitude
        if (lat.isNaN() || lon.isNaN() || abs(lat) > 90.0 || abs(lon) > 180.0) {
            return FilterResult(FilterDisposition.REJECT_INVALID, nextPendingOutlier = pendingOutlier)
        }
        if (candidate.accuracyMeters.isNaN() || candidate.accuracyMeters <= 0f) {
            return FilterResult(FilterDisposition.REJECT_INVALID, nextPendingOutlier = pendingOutlier)
        }

        val ageMs = nowMillis - candidate.timestampMillis
        if (ageMs > STALE_FIX_MAX_AGE_MS) {
            return FilterResult(FilterDisposition.REJECT_STALE, nextPendingOutlier = pendingOutlier)
        }

        val maxAllowedAccuracy = when (candidate.precision) {
            LocationPrecision.PRECISE -> {
                if (previous == null || previous.accuracyMeters > MAX_PRECISE_ACCURACY_METERS) {
                    MAX_INITIAL_INDOOR_PRECISE_METERS
                } else {
                    MAX_PRECISE_ACCURACY_METERS
                }
            }
            LocationPrecision.APPROXIMATE -> MAX_APPROXIMATE_ACCURACY_METERS
            LocationPrecision.NONE -> return FilterResult(FilterDisposition.REJECT_INVALID)
        }
        if (candidate.accuracyMeters > maxAllowedAccuracy) {
            return FilterResult(FilterDisposition.REJECT_POOR_ACCURACY, nextPendingOutlier = pendingOutlier)
        }

        if (previous != null && !candidate.isMock) {
            val distMeters = TravelMapProjector.haversineKm(previous.point, candidate.point) * 1000.0
            val elapsedSec = ((candidate.timestampMillis - previous.timestampMillis) / 1000.0).coerceAtLeast(1.0)
            val speedMps = distMeters / elapsedSec
            if (distMeters > OUTLIER_JUMP_DISTANCE_METERS && speedMps > MAX_PLAUSIBLE_SPEED_MPS) {
                val confirmedByPending = pendingOutlier != null &&
                    (TravelMapProjector.haversineKm(pendingOutlier.point, candidate.point) * 1000.0) <=
                    OUTLIER_CONFIRM_RADIUS_METERS
                if (!confirmedByPending) {
                    return FilterResult(
                        disposition = FilterDisposition.REJECT_OUTLIER,
                        nextPendingOutlier = candidate,
                    )
                }
            }
        }

        if (previous != null && previous.precision == candidate.precision) {
            val distMeters = TravelMapProjector.haversineKm(previous.point, candidate.point) * 1000.0
            val accuracySignificantlyBetter = candidate.accuracyMeters <= previous.accuracyMeters * 0.75f
            if (distMeters < MIN_RECENTER_DISPLACEMENT_METERS && !accuracySignificantlyBetter) {
                return FilterResult(FilterDisposition.IGNORE_JITTER, nextPendingOutlier = null)
            }
        }

        return FilterResult(
            disposition = FilterDisposition.ACCEPT,
            acceptedFix = candidate,
            nextPendingOutlier = null,
        )
    }
}
