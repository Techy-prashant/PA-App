package `in`.prashant.paapp.core.data.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class TravelActivityMode(val label: String) {
    WALK("Walk"),
    RUN("Run"),
    RIDE("Ride"),
}

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)

data class TravelSegment(
    val id: String,
    val mode: TravelActivityMode,
    val points: List<GeoPoint>,
    val distanceKm: Double,
)

data class TodayTravelSnapshot(
    val localAnchor: GeoPoint? = null,
    val localAreaName: String? = null,
    val hasLocationPermission: Boolean = false,
    val hasActivityPermission: Boolean = false,
    val segments: List<TravelSegment> = emptyList(),
    val todaySteps: Int? = null,
    val todayDistanceKm: Double = 0.0,
) {
    val activeModes: Set<TravelActivityMode>
        get() = segments.map { it.mode }.toSet()
}

data class ProjectedPoint(
    val xFraction: Float,
    val yFraction: Float,
)

data class ProjectedSegment(
    val id: String,
    val mode: TravelActivityMode,
    val points: List<ProjectedPoint>,
    val midpoint: ProjectedPoint,
)

data class ProjectedTravelMap(
    val segments: List<ProjectedSegment>,
    val scaleLabel: String,
    val spanKm: Double,
)

object TravelMapProjector {

    private const val EARTH_RADIUS_KM = 6371.0

    /**
     * Projects today's recorded GPS travel segments tightly to the travelled bounding box
     * so the 2D map only zooms to how much the user travelled today.
     */
    fun project(
        segments: List<TravelSegment>,
        paddingFraction: Float = 0.14f,
    ): ProjectedTravelMap {
        val validSegments = segments.filter { it.points.size >= 2 }
        if (validSegments.isEmpty()) {
            return ProjectedTravelMap(
                segments = emptyList(),
                scaleLabel = "Local area",
                spanKm = 0.0,
            )
        }

        val allPoints = validSegments.flatMap { it.points }
        val minLat = allPoints.minOf { it.latitude }
        val maxLat = allPoints.maxOf { it.latitude }
        val minLon = allPoints.minOf { it.longitude }
        val maxLon = allPoints.maxOf { it.longitude }

        val midLatRad = Math.toRadians((minLat + maxLat) * 0.5)
        val lonScale = cos(midLatRad).coerceAtLeast(0.2)

        val latSpan = (maxLat - minLat).coerceAtLeast(0.0005)
        val lonSpanScaled = ((maxLon - minLon) * lonScale).coerceAtLeast(0.0005)
        val unifiedSpan = max(latSpan, lonSpanScaled)

        val centerLat = (minLat + maxLat) * 0.5
        val centerLon = (minLon + maxLon) * 0.5
        val usable = 1f - (paddingFraction * 2f)

        val projected = validSegments.map { segment ->
            val mapped = segment.points.map { pt ->
                val dx = ((pt.longitude - centerLon) * lonScale) / unifiedSpan
                val dy = (pt.latitude - centerLat) / unifiedSpan
                ProjectedPoint(
                    xFraction = (0.5f + dx.toFloat() * usable).coerceIn(0.06f, 0.94f),
                    yFraction = (0.5f - dy.toFloat() * usable).coerceIn(0.06f, 0.94f),
                )
            }
            val midIndex = mapped.size / 2
            ProjectedSegment(
                id = segment.id,
                mode = segment.mode,
                points = mapped,
                midpoint = mapped[midIndex],
            )
        }

        val spanKm = haversineKm(
            GeoPoint(centerLat - unifiedSpan * 0.5, centerLon),
            GeoPoint(centerLat + unifiedSpan * 0.5, centerLon),
        )
        val scaleKm = spanKm * 0.35
        val scaleLabel = if (scaleKm < 1.0) {
            val meters = ((scaleKm * 1000.0) / 50.0).roundToInt().coerceAtLeast(1) * 50
            "$meters m"
        } else {
            val rounded = (scaleKm * 10.0).roundToInt() / 10.0
            "$rounded km"
        }

        return ProjectedTravelMap(
            segments = projected,
            scaleLabel = scaleLabel,
            spanKm = spanKm,
        )
    }

    fun haversineKm(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val h = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(h), sqrt(1 - h))
        return EARTH_RADIUS_KM * c
    }
}
