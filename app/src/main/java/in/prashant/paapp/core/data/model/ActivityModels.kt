package `in`.prashant.paapp.core.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import kotlin.math.roundToInt

enum class ActivityType(
    val label: String,
    val travelMode: TravelActivityMode,
    val metBaseline: Double,
) {
    WALKING(
        label = "Walk",
        travelMode = TravelActivityMode.WALK,
        metBaseline = 3.5,
    ),
    RUNNING(
        label = "Run",
        travelMode = TravelActivityMode.RUN,
        metBaseline = 8.3,
    ),
    MOVEMENT(
        label = "Travel & move",
        travelMode = TravelActivityMode.RIDE,
        metBaseline = 2.0,
    ),
}

enum class ActivitySessionStatus {
    ACTIVE,
    PAUSED,
    COMPLETED,
}

data class ActivityRoutePoint(
    val id: Long = 0L,
    val sessionId: Long = 0L,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val precision: LocationPrecision,
    val speedMps: Float? = null,
    val sequenceIndex: Int = 0,
) {
    fun toGeoPoint(): GeoPoint = GeoPoint(latitude = latitude, longitude = longitude)
}

data class ActivitySession(
    val id: Long = 0L,
    val activityType: ActivityType,
    val status: ActivitySessionStatus,
    val localDate: LocalDate,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null,
    val activeDurationMillis: Long = 0L,
    val lastResumedAtMillis: Long? = null,
    val distanceKm: Double = 0.0,
    val stepsCount: Int? = null,
    val stepsAvailable: Boolean = false,
    val estimatedCaloriesKcal: Int? = null,
    val routeTrackingEnabled: Boolean = false,
    val averageAccuracyMeters: Float? = null,
    val accuracyNote: String = "",
    val notes: String? = null,
    val createdAtMillis: Long = startedAtMillis,
    val updatedAtMillis: Long = startedAtMillis,
) {
    val isInProgress: Boolean
        get() = status == ActivitySessionStatus.ACTIVE || status == ActivitySessionStatus.PAUSED
}

data class ActivitySessionWithRoute(
    val session: ActivitySession,
    val routePoints: List<ActivityRoutePoint>,
)

enum class ActivityHistoryPeriod(val label: String) {
    DAILY("Day"),
    WEEKLY("Week"),
    MONTHLY("Month"),
}

data class ActivitySummaryStats(
    val sessionCount: Int,
    val totalActiveDurationMillis: Long,
    val totalDistanceKm: Double,
    val totalSteps: Int?,
    val totalEstimatedCaloriesKcal: Int?,
    val activeDaysCount: Int,
    val currentStreakDays: Int,
)

sealed interface RoutePointDisposition {
    data class Accepted(
        val point: ActivityRoutePoint,
        val distanceDeltaKm: Double,
    ) : RoutePointDisposition

    data class Rejected(
        val reason: FilterDisposition,
        val nextPendingOutlier: LocationFix?,
    ) : RoutePointDisposition
}

/**
 * Pure, deterministic calculations for active duration, route filtering/distance,
 * honest pace & calorie estimates, and daily/weekly/monthly/streak aggregations.
 */
object ActivityMetricsCalculator {

    private const val MIN_ROUTE_DISPLACEMENT_METERS = 3.0
    private const val MIN_DISTANCE_KM_FOR_PACE = 0.05
    private const val MIN_DURATION_MS_FOR_CALORIES = 10_000L

    fun currentActiveDurationMillis(
        session: ActivitySession,
        nowMillis: Long,
    ): Long {
        return when (session.status) {
            ActivitySessionStatus.ACTIVE -> {
                val resumedAt = session.lastResumedAtMillis ?: session.startedAtMillis
                val delta = (nowMillis - resumedAt).coerceAtLeast(0L)
                (session.activeDurationMillis + delta).coerceAtLeast(0L)
            }
            ActivitySessionStatus.PAUSED,
            ActivitySessionStatus.COMPLETED,
            -> session.activeDurationMillis.coerceAtLeast(0L)
        }
    }

    fun evaluateRoutePoint(
        sessionId: Long,
        previousPoint: ActivityRoutePoint?,
        pendingOutlier: LocationFix?,
        candidateFix: LocationFix,
        speedMps: Float?,
        nextSequenceIndex: Int,
        nowMillis: Long,
    ): RoutePointDisposition {
        val prevFix = previousPoint?.let {
            LocationFix(
                point = it.toGeoPoint(),
                accuracyMeters = it.accuracyMeters,
                timestampMillis = it.timestampMillis,
                precision = it.precision,
                isMock = candidateFix.isMock,
            )
        }
        val filterResult = LocationFixFilter.evaluate(
            previous = prevFix,
            candidate = candidateFix,
            pendingOutlier = pendingOutlier,
            nowMillis = nowMillis,
        )
        return when (filterResult.disposition) {
            FilterDisposition.ACCEPT -> {
                val accepted = filterResult.acceptedFix!!
                val deltaKm = if (previousPoint == null) {
                    0.0
                } else {
                    val distKm = TravelMapProjector.haversineKm(
                        previousPoint.toGeoPoint(),
                        accepted.point,
                    )
                    if (distKm * 1000.0 < MIN_ROUTE_DISPLACEMENT_METERS) {
                        return RoutePointDisposition.Rejected(
                            reason = FilterDisposition.IGNORE_JITTER,
                            nextPendingOutlier = null,
                        )
                    }
                    distKm
                }
                RoutePointDisposition.Accepted(
                    point = ActivityRoutePoint(
                        sessionId = sessionId,
                        latitude = accepted.point.latitude,
                        longitude = accepted.point.longitude,
                        accuracyMeters = accepted.accuracyMeters,
                        timestampMillis = accepted.timestampMillis,
                        precision = accepted.precision,
                        speedMps = speedMps?.takeIf { !it.isNaN() && it >= 0f },
                        sequenceIndex = nextSequenceIndex,
                    ),
                    distanceDeltaKm = deltaKm,
                )
            }
            else -> RoutePointDisposition.Rejected(
                reason = filterResult.disposition,
                nextPendingOutlier = filterResult.nextPendingOutlier,
            )
        }
    }

    fun averageSpeedKmh(
        distanceKm: Double,
        activeDurationMillis: Long,
    ): Double? {
        if (distanceKm <= 0.0 || activeDurationMillis < 5_000L) return null
        val hours = activeDurationMillis / 3_600_000.0
        if (hours <= 0.0) return null
        return distanceKm / hours
    }

    fun paceMinutesPerKm(
        distanceKm: Double,
        activeDurationMillis: Long,
    ): Double? {
        if (distanceKm < MIN_DISTANCE_KM_FOR_PACE || activeDurationMillis <= 0L) return null
        val minutes = activeDurationMillis / 60_000.0
        return minutes / distanceKm
    }

    /**
     * Conservative MET-based energy estimate requiring valid active duration (>= 10 s)
     * and user-supplied body weight (kg). Returns null rather than fabricating a number
     * when body weight is missing or activity is Travel/Movement without step energy basis.
     */
    fun estimateCaloriesKcal(
        activityType: ActivityType,
        activeDurationMillis: Long,
        distanceKm: Double,
        weightKg: Float?,
    ): Int? {
        val validWeight = weightKg?.takeIf { !it.isNaN() && it in 25f..300f } ?: return null
        if (activeDurationMillis < MIN_DURATION_MS_FOR_CALORIES) return null
        val hours = activeDurationMillis / 3_600_000.0
        val speedKmh = averageSpeedKmh(distanceKm, activeDurationMillis)
        val met = when (activityType) {
            ActivityType.WALKING -> when {
                speedKmh == null -> 3.3
                speedKmh < 3.5 -> 2.8
                speedKmh < 5.5 -> 3.8
                else -> 4.8
            }
            ActivityType.RUNNING -> when {
                speedKmh == null -> 8.0
                speedKmh < 8.0 -> 7.5
                speedKmh < 11.0 -> 9.8
                else -> 11.5
            }
            ActivityType.MOVEMENT -> 1.8
        }
        return (met * validWeight * hours).roundToInt().takeIf { it > 0 }
    }

    fun buildAccuracyNote(
        routeTrackingEnabled: Boolean,
        precision: LocationPrecision,
        averageAccuracyMeters: Float?,
        stepsAvailable: Boolean,
        estimatedCaloriesKcal: Int?,
        weightKg: Float?,
    ): String {
        val parts = mutableListOf<String>()
        when {
            !routeTrackingEnabled -> parts += "GPS route off"
            precision == LocationPrecision.PRECISE && averageAccuracyMeters != null ->
                parts += "GPS route (±${averageAccuracyMeters.roundToInt()} m avg)"
            precision == LocationPrecision.APPROXIMATE ->
                parts += "Approx location only"
            else -> parts += "GPS awaiting fix"
        }
        if (!stepsAvailable) {
            parts += "Steps unavailable"
        }
        if (estimatedCaloriesKcal != null) {
            parts += "Calories estimated"
        } else if (weightKg == null) {
            parts += "Set weight in Profile for kcal est."
        }
        return parts.joinToString(" · ")
    }

    fun formatDuration(durationMillis: Long): String {
        val totalSec = (durationMillis / 1_000L).coerceAtLeast(0L)
        val hours = totalSec / 3_600L
        val minutes = (totalSec % 3_600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatPace(paceMinutesPerKm: Double?): String {
        if (paceMinutesPerKm == null || paceMinutesPerKm.isNaN() || paceMinutesPerKm <= 0.0 || paceMinutesPerKm > 60.0) {
            return "—"
        }
        val totalSeconds = (paceMinutesPerKm * 60.0).roundToInt()
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return "%d:%02d /km".format(mins, secs)
    }

    fun summarizePeriod(
        sessions: List<ActivitySession>,
        allCompletedSessions: List<ActivitySession>,
        referenceDate: LocalDate,
    ): ActivitySummaryStats {
        val completed = sessions.filter { it.status == ActivitySessionStatus.COMPLETED }
        val stepsValues = completed.mapNotNull { it.stepsCount }
        val calorieValues = completed.mapNotNull { it.estimatedCaloriesKcal }
        return ActivitySummaryStats(
            sessionCount = completed.size,
            totalActiveDurationMillis = completed.sumOf { it.activeDurationMillis },
            totalDistanceKm = completed.sumOf { it.distanceKm },
            totalSteps = if (stepsValues.isEmpty()) null else stepsValues.sum(),
            totalEstimatedCaloriesKcal = if (calorieValues.isEmpty()) null else calorieValues.sum(),
            activeDaysCount = completed.map { it.localDate }.distinct().size,
            currentStreakDays = computeCurrentStreakDays(allCompletedSessions, referenceDate),
        )
    }

    /**
     * Streak counts consecutive local calendar days ending at [referenceDate] (or yesterday if
     * today has no completed session yet) with at least one completed session.
     */
    fun computeCurrentStreakDays(
        allSessions: List<ActivitySession>,
        referenceDate: LocalDate,
    ): Int {
        val activeDates = allSessions
            .asSequence()
            .filter { it.status == ActivitySessionStatus.COMPLETED }
            .map { it.localDate }
            .toSet()
        if (activeDates.isEmpty()) return 0

        var cursor = if (referenceDate in activeDates) {
            referenceDate
        } else if (referenceDate.minusDays(1L) in activeDates) {
            referenceDate.minusDays(1L)
        } else {
            return 0
        }
        var streak = 0
        while (cursor in activeDates) {
            streak += 1
            cursor = cursor.minusDays(1L)
        }
        return streak
    }

    fun weekBounds(date: LocalDate): Pair<LocalDate, LocalDate> {
        val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return start to start.plusDays(6L)
    }

    fun monthBounds(date: LocalDate): Pair<LocalDate, LocalDate> {
        val ym = YearMonth.from(date)
        return ym.atDay(1) to ym.atEndOfMonth()
    }

    fun resolveLocalDate(epochMillis: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
}
