package `in`.prashant.paapp.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class StepCounterAndFitnessTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val baseDay = LocalDate.of(2026, 12, 29)
    private val morningMs = ZonedDateTime.of(2026, 12, 29, 9, 0, 0, 0, ist).toInstant().toEpochMilli()

    @Test
    fun firstReading_recordsBaselineWithZeroDelta() {
        val res = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 5_432L,
            elapsedRealtimeMs = 10_000_000L,
            wallTimeMillis = morningMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        )
        assertEquals(StepUpdateReason.INITIAL_BASELINE, res.reason)
        assertEquals(0, res.deltaStepsToAdd)
        assertEquals(5_432L, res.nextState.lastCumulativeSteps)
    }

    @Test
    fun normalIncrement_computesExactDelta() {
        val initial = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 1_000L,
            elapsedRealtimeMs = 5_000_000L,
            wallTimeMillis = morningMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        ).nextState

        val next = StepCounterEngine.processCumulativeReading(
            previousState = initial,
            cumulativeSteps = 1_350L,
            elapsedRealtimeMs = 5_060_000L,
            wallTimeMillis = morningMs + 60_000L,
            eventTimestampNanos = 200L,
            zoneId = ist,
        )
        assertEquals(StepUpdateReason.NORMAL_INCREMENT, next.reason)
        assertEquals(350, next.deltaStepsToAdd)
        assertEquals(1_350L, next.nextState.lastCumulativeSteps)
    }

    @Test
    fun duplicateReading_yieldsZeroDelta() {
        val initial = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 1_200L,
            elapsedRealtimeMs = 5_000_000L,
            wallTimeMillis = morningMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        ).nextState

        val dup = StepCounterEngine.processCumulativeReading(
            previousState = initial,
            cumulativeSteps = 1_200L,
            elapsedRealtimeMs = 5_060_000L,
            wallTimeMillis = morningMs + 60_000L,
            eventTimestampNanos = 100L,
            zoneId = ist,
        )
        assertEquals(StepUpdateReason.DUPLICATE_READING, dup.reason)
        assertEquals(0, dup.deltaStepsToAdd)
    }

    @Test
    fun deviceReboot_detectsElapsedRegressionAndCountsPostBootStepsSafely() {
        val beforeReboot = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 8_000L,
            elapsedRealtimeMs = 50_000_000L,
            wallTimeMillis = morningMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        ).nextState

        val afterReboot = StepCounterEngine.processCumulativeReading(
            previousState = beforeReboot,
            cumulativeSteps = 420L,
            elapsedRealtimeMs = 120_000L,
            wallTimeMillis = morningMs + 300_000L,
            eventTimestampNanos = 50L,
            zoneId = ist,
        )
        assertEquals(StepUpdateReason.DEVICE_REBOOT_RESET, afterReboot.reason)
        assertEquals(420, afterReboot.deltaStepsToAdd)
        assertEquals(420L, afterReboot.nextState.lastCumulativeSteps)
    }

    @Test
    fun midBootSensorReset_resetsBaselineWithZeroFabricatedSteps() {
        val prev = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 5_000L,
            elapsedRealtimeMs = 10_000_000L,
            wallTimeMillis = morningMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        ).nextState

        val reset = StepCounterEngine.processCumulativeReading(
            previousState = prev,
            cumulativeSteps = 200L,
            elapsedRealtimeMs = 10_060_000L,
            wallTimeMillis = morningMs + 60_000L,
            eventTimestampNanos = 200L,
            zoneId = ist,
        )
        assertEquals(StepUpdateReason.SENSOR_COUNTER_RESET, reset.reason)
        assertEquals(0, reset.deltaStepsToAdd)
        assertEquals(200L, reset.nextState.lastCumulativeSteps)
    }

    @Test
    fun midnightRollover_assignsDeltaToNewDate() {
        val lateNightMs = ZonedDateTime.of(2026, 12, 29, 23, 55, 0, 0, ist).toInstant().toEpochMilli()
        val prev = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 3_000L,
            elapsedRealtimeMs = 10_000_000L,
            wallTimeMillis = lateNightMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        ).nextState

        val afterMidnightMs = lateNightMs + 10 * 60_000L // 00:05 Dec 30
        val next = StepCounterEngine.processCumulativeReading(
            previousState = prev,
            cumulativeSteps = 3_150L,
            elapsedRealtimeMs = 10_600_000L,
            wallTimeMillis = afterMidnightMs,
            eventTimestampNanos = 200L,
            zoneId = ist,
        )
        assertEquals(StepUpdateReason.MIDNIGHT_ROLLOVER, next.reason)
        assertEquals(LocalDate.of(2026, 12, 30), next.targetDate)
        assertEquals(150, next.deltaStepsToAdd)
    }

    @Test
    fun timezoneChange_flagsTimezoneShiftAndUsesNewLocalZone() {
        val prev = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 2_000L,
            elapsedRealtimeMs = 10_000_000L,
            wallTimeMillis = morningMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        ).nextState

        val next = StepCounterEngine.processCumulativeReading(
            previousState = prev,
            cumulativeSteps = 2_250L,
            elapsedRealtimeMs = 10_060_000L,
            wallTimeMillis = morningMs + 60_000L,
            eventTimestampNanos = 200L,
            zoneId = ZoneId.of("America/New_York"),
        )
        assertEquals(StepUpdateReason.TIMEZONE_SHIFT_RESET, next.reason)
        assertEquals(250, next.deltaStepsToAdd)
        assertEquals("America/New_York", next.nextState.lastReadingTimezone)
    }

    @Test
    fun anomalousJump_rejectedSafely() {
        val prev = StepCounterEngine.processCumulativeReading(
            previousState = null,
            cumulativeSteps = 1_000L,
            elapsedRealtimeMs = 10_000_000L,
            wallTimeMillis = morningMs,
            eventTimestampNanos = 100L,
            zoneId = ist,
        ).nextState

        val spike = StepCounterEngine.processCumulativeReading(
            previousState = prev,
            cumulativeSteps = 500_000L,
            elapsedRealtimeMs = 10_060_000L,
            wallTimeMillis = morningMs + 60_000L,
            eventTimestampNanos = 200L,
            zoneId = ist,
        )
        assertEquals(StepUpdateReason.ANOMALOUS_JUMP_REJECTED, spike.reason)
        assertEquals(0, spike.deltaStepsToAdd)
    }

    @Test
    fun distanceStrideAndCalories_calculateHonestlyAndRespectMissingWeight() {
        assertEquals(0.80f, FitnessMetricsCalculator.resolveStrideLengthMeters(0.80f, 170f), 0.001f)
        assertEquals(0.7055f, FitnessMetricsCalculator.resolveStrideLengthMeters(null, 170f), 0.001f)
        assertEquals(0.72f, FitnessMetricsCalculator.resolveStrideLengthMeters(null, null), 0.001f)

        val dist = FitnessMetricsCalculator.estimateDistanceKm(10_000, 0.72f)
        assertEquals(7.2, dist, 0.001)
        assertNull(FitnessMetricsCalculator.estimateStepCaloriesKcal(5_000, null))
        assertTrue((FitnessMetricsCalculator.estimateStepCaloriesKcal(5_000, 70f) ?: 0) > 100)
    }

    @Test
    fun trendSeries_fillsMissingDaysWithZero() {
        val aggs = listOf(
            DailyStepAggregate(localDate = baseDay, totalSteps = 4_000),
            DailyStepAggregate(localDate = baseDay.minusDays(2), totalSteps = 6_500),
        )
        val trend = FitnessMetricsCalculator.buildTrendSeries(aggs, baseDay, 7, 0.72f)
        assertEquals(7, trend.size)
        assertEquals(4_000, trend.last().steps)
        assertEquals(0, trend[trend.size - 2].steps)
        assertEquals(6_500, trend[trend.size - 3].steps)
    }
}
