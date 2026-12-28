package `in`.prashant.paapp.core.activity

import `in`.prashant.paapp.core.data.model.ActivityMetricsCalculator
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.ActivityType
import `in`.prashant.paapp.core.data.model.FilterDisposition
import `in`.prashant.paapp.core.data.model.GeoPoint
import `in`.prashant.paapp.core.data.model.LocationFix
import `in`.prashant.paapp.core.data.model.LocationPrecision
import `in`.prashant.paapp.core.data.model.RoutePointDisposition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ActivityMetricsAndTrackingTest {

    private val baseTimeMs = 1_766_900_000_000L

    @Test
    fun activeDuration_accumulatesAcrossPauseAndResumeTransitions() {
        val started = ActivitySession(
            id = 1L,
            activityType = ActivityType.WALKING,
            status = ActivitySessionStatus.ACTIVE,
            localDate = LocalDate.of(2026, 12, 28),
            startedAtMillis = baseTimeMs,
            activeDurationMillis = 0L,
            lastResumedAtMillis = baseTimeMs,
        )
        assertEquals(60_000L, ActivityMetricsCalculator.currentActiveDurationMillis(started, baseTimeMs + 60_000L))

        // Pause after 60s -> stays 60s even 5 minutes later
        val paused = started.copy(
            status = ActivitySessionStatus.PAUSED,
            activeDurationMillis = 60_000L,
            lastResumedAtMillis = null,
        )
        assertEquals(60_000L, ActivityMetricsCalculator.currentActiveDurationMillis(paused, baseTimeMs + 360_000L))

        // Resume at +360s -> at +420s should equal 120s active
        val resumed = paused.copy(
            status = ActivitySessionStatus.ACTIVE,
            lastResumedAtMillis = baseTimeMs + 360_000L,
        )
        assertEquals(120_000L, ActivityMetricsCalculator.currentActiveDurationMillis(resumed, baseTimeMs + 420_000L))
    }

    @Test
    fun evaluateRoutePoint_acceptsValidMovement_andRejectsInvalidInaccurateStaleAndJitter() {
        val origin = ActivityRoutePoint(
            id = 1L,
            sessionId = 1L,
            latitude = 28.6315,
            longitude = 77.2167,
            accuracyMeters = 10f,
            timestampMillis = baseTimeMs,
            precision = LocationPrecision.PRECISE,
            sequenceIndex = 0,
        )

        // 1. Poor accuracy rejected
        val poorAcc = LocationFix(GeoPoint(28.6320, 77.2167), accuracyMeters = 450f, timestampMillis = baseTimeMs + 5_000L, precision = LocationPrecision.PRECISE)
        val poorRes = ActivityMetricsCalculator.evaluateRoutePoint(1L, origin, null, poorAcc, null, 1, baseTimeMs + 6_000L)
        assertTrue(poorRes is RoutePointDisposition.Rejected)
        assertEquals(FilterDisposition.REJECT_POOR_ACCURACY, (poorRes as RoutePointDisposition.Rejected).reason)

        // 2. Stale fix rejected
        val stale = LocationFix(GeoPoint(28.6320, 77.2167), accuracyMeters = 8f, timestampMillis = baseTimeMs - 200_000L, precision = LocationPrecision.PRECISE)
        val staleRes = ActivityMetricsCalculator.evaluateRoutePoint(1L, origin, null, stale, null, 1, baseTimeMs + 6_000L)
        assertTrue(staleRes is RoutePointDisposition.Rejected)
        assertEquals(FilterDisposition.REJECT_STALE, (staleRes as RoutePointDisposition.Rejected).reason)

        // 3. Tiny stationary jitter (< 3m & no big accuracy improvement) rejected cleanly without adding distance
        val tinyJitter = LocationFix(GeoPoint(28.631505, 77.216705), accuracyMeters = 9.5f, timestampMillis = baseTimeMs + 5_000L, precision = LocationPrecision.PRECISE)
        val jitterRes = ActivityMetricsCalculator.evaluateRoutePoint(1L, origin, null, tinyJitter, null, 1, baseTimeMs + 6_000L)
        assertTrue(jitterRes is RoutePointDisposition.Rejected)
        assertEquals(FilterDisposition.IGNORE_JITTER, (jitterRes as RoutePointDisposition.Rejected).reason)

        // 4. Implausible single GPS teleport spike rejected as outlier
        val outlier = LocationFix(GeoPoint(28.7500, 77.2167), accuracyMeters = 10f, timestampMillis = baseTimeMs + 4_000L, precision = LocationPrecision.PRECISE)
        val outlierRes = ActivityMetricsCalculator.evaluateRoutePoint(1L, origin, null, outlier, null, 1, baseTimeMs + 5_000L)
        assertTrue(outlierRes is RoutePointDisposition.Rejected)
        assertEquals(FilterDisposition.REJECT_OUTLIER, (outlierRes as RoutePointDisposition.Rejected).reason)

        // 5. Real ~111m walk north accepted with accurate distance delta
        val validNext = LocationFix(GeoPoint(28.6325, 77.2167), accuracyMeters = 8f, timestampMillis = baseTimeMs + 40_000L, precision = LocationPrecision.PRECISE)
        val acceptRes = ActivityMetricsCalculator.evaluateRoutePoint(1L, origin, null, validNext, 1.8f, 1, baseTimeMs + 41_000L)
        assertTrue(acceptRes is RoutePointDisposition.Accepted)
        val accepted = acceptRes as RoutePointDisposition.Accepted
        assertTrue(accepted.distanceDeltaKm in 0.10..0.13)
    }

    @Test
    fun estimateCaloriesAndPace_areHonestWhenInputsMissingOrShort() {
        // Without weight, calorie estimation returns null rather than fabricating numbers
        assertNull(
            ActivityMetricsCalculator.estimateCaloriesKcal(
                activityType = ActivityType.WALKING,
                activeDurationMillis = 20 * 60_000L,
                distanceKm = 1.5,
                weightKg = null,
            ),
        )
        // Very short session < 10s returns null
        assertNull(
            ActivityMetricsCalculator.estimateCaloriesKcal(
                activityType = ActivityType.RUNNING,
                activeDurationMillis = 5_000L,
                distanceKm = 0.02,
                weightKg = 70f,
            ),
        )
        // Valid running session produces realistic estimate
        val kcal = ActivityMetricsCalculator.estimateCaloriesKcal(
            activityType = ActivityType.RUNNING,
            activeDurationMillis = 30 * 60_000L,
            distanceKm = 5.0,
            weightKg = 70f,
        )
        assertNotNull(kcal)
        assertTrue(kcal!! in 250..450)

        // Pace returns null below 50m threshold
        assertNull(ActivityMetricsCalculator.paceMinutesPerKm(0.02, 120_000L))
        val pace = ActivityMetricsCalculator.paceMinutesPerKm(2.0, 12 * 60_000L)
        assertEquals("6:00 /km", ActivityMetricsCalculator.formatPace(pace))
    }

    @Test
    fun summarizePeriodAndStreak_aggregateCompletedSessionsOnly() {
        val today = LocalDate.of(2026, 12, 28)
        val sessions = listOf(
            ActivitySession(
                id = 1L,
                activityType = ActivityType.WALKING,
                status = ActivitySessionStatus.COMPLETED,
                localDate = today,
                startedAtMillis = baseTimeMs,
                activeDurationMillis = 1_800_000L,
                distanceKm = 2.4,
                stepsCount = 3_100,
                stepsAvailable = true,
                estimatedCaloriesKcal = 140,
            ),
            ActivitySession(
                id = 2L,
                activityType = ActivityType.RUNNING,
                status = ActivitySessionStatus.COMPLETED,
                localDate = today.minusDays(1L),
                startedAtMillis = baseTimeMs - 86_400_000L,
                activeDurationMillis = 900_000L,
                distanceKm = 2.0,
                stepsCount = null,
                stepsAvailable = false,
                estimatedCaloriesKcal = null,
            ),
            ActivitySession(
                id = 3L,
                activityType = ActivityType.WALKING,
                status = ActivitySessionStatus.ACTIVE,
                localDate = today,
                startedAtMillis = baseTimeMs,
                activeDurationMillis = 600_000L,
                distanceKm = 0.8,
            ),
        )

        val weekSummary = ActivityMetricsCalculator.summarizePeriod(sessions, sessions, today)
        assertEquals(2, weekSummary.sessionCount)
        assertEquals(4.4, weekSummary.totalDistanceKm, 0.001)
        assertEquals(2_700_000L, weekSummary.totalActiveDurationMillis)
        assertEquals(3_100, weekSummary.totalSteps)
        assertEquals(140, weekSummary.totalEstimatedCaloriesKcal)
        assertEquals(2, weekSummary.activeDaysCount)
        assertEquals(2, weekSummary.currentStreakDays)

        // Broken gap before today gives 0 streak
        val staleSessions = listOf(sessions[1].copy(localDate = today.minusDays(3L)))
        assertEquals(0, ActivityMetricsCalculator.computeCurrentStreakDays(staleSessions, today))
    }
}
