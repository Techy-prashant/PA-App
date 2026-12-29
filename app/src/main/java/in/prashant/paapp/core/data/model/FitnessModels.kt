package `in`.prashant.paapp.core.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

enum class MovementPeriodType(val label: String) {
    INFERRED_WALK("Walk (est.)"),
    INFERRED_RUN("Run (est.)"),
}

data class DailyStepAggregate(
    val localDate: LocalDate,
    val totalSteps: Int = 0,
    val walkingDurationMillis: Long = 0L,
    val runningDurationMillis: Long = 0L,
    val lastUpdatedAtMillis: Long = 0L,
    val sourceNote: String = "Hardware step counter",
)

data class StepSensorState(
    val id: Int = SINGLETON_ID,
    val lastCumulativeSteps: Long? = null,
    val lastBootElapsedRealtimeMs: Long? = null,
    val lastBootWallEpochMs: Long? = null,
    val lastReadingDate: LocalDate? = null,
    val lastReadingTimezone: String? = null,
    val lastSensorType: String = SENSOR_TYPE_NONE,
    val lastEventTimestampNanos: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    companion object {
        const val SINGLETON_ID = 1
        const val SENSOR_TYPE_NONE = "NONE"
        const val SENSOR_TYPE_COUNTER = "TYPE_STEP_COUNTER"
        const val SENSOR_TYPE_DETECTOR = "TYPE_STEP_DETECTOR"
    }
}

data class MovementPeriod(
    val id: Long = 0L,
    val localDate: LocalDate,
    val periodType: MovementPeriodType,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val estimatedSteps: Int,
    val isEstimated: Boolean = true,
) {
    val durationMillis: Long
        get() = (endedAtMillis - startedAtMillis).coerceAtLeast(0L)
}

data class DailyStepTrendPoint(
    val date: LocalDate,
    val steps: Int,
    val estimatedDistanceKm: Double,
)

enum class StepUpdateReason {
    INITIAL_BASELINE,
    NORMAL_INCREMENT,
    DUPLICATE_READING,
    DEVICE_REBOOT_RESET,
    SENSOR_COUNTER_RESET,
    MIDNIGHT_ROLLOVER,
    TIMEZONE_SHIFT_RESET,
    ANOMALOUS_JUMP_REJECTED,
    DETECTOR_INCREMENT,
}

data class StepCounterUpdateResult(
    val nextState: StepSensorState,
    val deltaStepsToAdd: Int,
    val targetDate: LocalDate,
    val reason: StepUpdateReason,
)

/**
 * Pure, deterministic baseline-and-delta engine for Android's cumulative TYPE_STEP_COUNTER
 * and incremental TYPE_STEP_DETECTOR sensors.
 *
 * Guarantees:
 * - First-ever reading records baseline without adding historical boot steps as today's total.
 * - Duplicate sensor values or identical event timestamps yield 0 delta.
 * - Device reboots (elapsedRealtime regression or boot wall-time shift > 60s) record new post-boot
 *   steps conservatively without double-counting previous totals.
 * - Mid-boot sensor resets (cumulative < lastCumulative with same boot epoch) reset baseline safely
 *   with 0 fabricated steps.
 * - Midnight rollovers and timezone changes assign incoming steps honestly to the current local date.
 * - Implausible single-reading spikes (> MAX_SINGLE_DELTA_STEPS) are clamped/rejected safely.
 */
object StepCounterEngine {

    /** Boot wall-time tolerance (60s) to absorb NTP drift and clock jitter without false reboot detection. */
    const val BOOT_TIME_DRIFT_TOLERANCE_MS = 60_000L

    /** Sanity guard rejecting corrupted sensor spikes (e.g., > 60,000 steps in a single reading). */
    const val MAX_SINGLE_DELTA_STEPS = 60_000L

    fun processCumulativeReading(
        previousState: StepSensorState?,
        cumulativeSteps: Long,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        eventTimestampNanos: Long,
        zoneId: ZoneId,
        maxPostRebootInitialCredit: Long = MAX_SINGLE_DELTA_STEPS,
    ): StepCounterUpdateResult {
        val currentDate = Instant.ofEpochMilli(wallTimeMillis).atZone(zoneId).toLocalDate()
        val currentZoneId = zoneId.id
        val currentBootWallMs = wallTimeMillis - elapsedRealtimeMs

        // First-ever baseline reading: record sensor state, do NOT fabricate today's steps from reboot total
        if (previousState == null || previousState.lastCumulativeSteps == null) {
            return StepCounterUpdateResult(
                nextState = StepSensorState(
                    id = StepSensorState.SINGLETON_ID,
                    lastCumulativeSteps = cumulativeSteps.coerceAtLeast(0L),
                    lastBootElapsedRealtimeMs = elapsedRealtimeMs.coerceAtLeast(0L),
                    lastBootWallEpochMs = currentBootWallMs,
                    lastReadingDate = currentDate,
                    lastReadingTimezone = currentZoneId,
                    lastSensorType = StepSensorState.SENSOR_TYPE_COUNTER,
                    lastEventTimestampNanos = eventTimestampNanos,
                    updatedAtMillis = wallTimeMillis,
                ),
                deltaStepsToAdd = 0,
                targetDate = currentDate,
                reason = StepUpdateReason.INITIAL_BASELINE,
            )
        }

        val lastCumulative = previousState.lastCumulativeSteps
        val lastElapsed = previousState.lastBootElapsedRealtimeMs ?: elapsedRealtimeMs
        val lastBootWall = previousState.lastBootWallEpochMs ?: currentBootWallMs

        // Ignore exact duplicate events (same event timestamp nanos and same cumulative count)
        val isDuplicateTimestamp = eventTimestampNanos > 0L &&
            eventTimestampNanos == previousState.lastEventTimestampNanos &&
            cumulativeSteps == lastCumulative
        if (isDuplicateTimestamp || (cumulativeSteps == lastCumulative && previousState.lastReadingDate == currentDate && previousState.lastReadingTimezone == currentZoneId)) {
            return StepCounterUpdateResult(
                nextState = previousState.copy(updatedAtMillis = wallTimeMillis),
                deltaStepsToAdd = 0,
                targetDate = currentDate,
                reason = StepUpdateReason.DUPLICATE_READING,
            )
        }

        val rebootDetected = elapsedRealtimeMs < lastElapsed ||
            abs(currentBootWallMs - lastBootWall) > BOOT_TIME_DRIFT_TOLERANCE_MS

        val nextBaseState = StepSensorState(
            id = StepSensorState.SINGLETON_ID,
            lastCumulativeSteps = cumulativeSteps.coerceAtLeast(0L),
            lastBootElapsedRealtimeMs = elapsedRealtimeMs.coerceAtLeast(0L),
            lastBootWallEpochMs = currentBootWallMs,
            lastReadingDate = currentDate,
            lastReadingTimezone = currentZoneId,
            lastSensorType = StepSensorState.SENSOR_TYPE_COUNTER,
            lastEventTimestampNanos = eventTimestampNanos,
            updatedAtMillis = wallTimeMillis,
        )

        if (rebootDetected) {
            // After reboot Android resets TYPE_STEP_COUNTER to 0, so cumulativeSteps represents steps
            // taken since this boot. Accept cautiously if within realistic bounds.
            val safeRebootSteps = if (cumulativeSteps in 0L..maxPostRebootInitialCredit) {
                cumulativeSteps.toInt()
            } else {
                0
            }
            return StepCounterUpdateResult(
                nextState = nextBaseState,
                deltaStepsToAdd = safeRebootSteps,
                targetDate = currentDate,
                reason = StepUpdateReason.DEVICE_REBOOT_RESET,
            )
        }

        // Sensor reset mid-boot without reboot
        if (cumulativeSteps < lastCumulative) {
            return StepCounterUpdateResult(
                nextState = nextBaseState,
                deltaStepsToAdd = 0,
                targetDate = currentDate,
                reason = StepUpdateReason.SENSOR_COUNTER_RESET,
            )
        }

        val rawDelta = (cumulativeSteps - lastCumulative).coerceAtLeast(0L)
        if (rawDelta > MAX_SINGLE_DELTA_STEPS) {
            return StepCounterUpdateResult(
                nextState = nextBaseState,
                deltaStepsToAdd = 0,
                targetDate = currentDate,
                reason = StepUpdateReason.ANOMALOUS_JUMP_REJECTED,
            )
        }

        val timezoneChanged = previousState.lastReadingTimezone != null &&
            previousState.lastReadingTimezone != currentZoneId
        val midnightRollover = previousState.lastReadingDate != null &&
            previousState.lastReadingDate != currentDate

        val reason = when {
            timezoneChanged -> StepUpdateReason.TIMEZONE_SHIFT_RESET
            midnightRollover -> StepUpdateReason.MIDNIGHT_ROLLOVER
            else -> StepUpdateReason.NORMAL_INCREMENT
        }

        return StepCounterUpdateResult(
            nextState = nextBaseState,
            deltaStepsToAdd = rawDelta.toInt(),
            targetDate = currentDate,
            reason = reason,
        )
    }

    fun processDetectorIncrement(
        previousState: StepSensorState?,
        incrementSteps: Int,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        zoneId: ZoneId,
    ): StepCounterUpdateResult {
        val currentDate = Instant.ofEpochMilli(wallTimeMillis).atZone(zoneId).toLocalDate()
        val safeIncrement = incrementSteps.coerceIn(0, 500)
        val nextState = (previousState ?: StepSensorState()).copy(
            id = StepSensorState.SINGLETON_ID,
            lastBootElapsedRealtimeMs = elapsedRealtimeMs.coerceAtLeast(0L),
            lastBootWallEpochMs = wallTimeMillis - elapsedRealtimeMs,
            lastReadingDate = currentDate,
            lastReadingTimezone = zoneId.id,
            lastSensorType = StepSensorState.SENSOR_TYPE_DETECTOR,
            updatedAtMillis = wallTimeMillis,
        )
        return StepCounterUpdateResult(
            nextState = nextState,
            deltaStepsToAdd = safeIncrement,
            targetDate = currentDate,
            reason = StepUpdateReason.DETECTOR_INCREMENT,
        )
    }
}

/**
 * Pure distance, duration, calorie (estimated), and trend calculations derived from daily steps.
 * Strictly separates estimated step metrics from measured GPS route metrics.
 */
object FitnessMetricsCalculator {

    const val DEFAULT_STRIDE_LENGTH_METERS = 0.72f
    const val MIN_STRIDE_LENGTH_METERS = 0.45f
    const val MAX_STRIDE_LENGTH_METERS = 1.20f

    /** Standard anthropometric approximation: stride ≈ 0.415 × height. */
    private const val HEIGHT_TO_STRIDE_FACTOR = 0.415f

    /** Moderate walking cadence used solely when estimating duration from steps. */
    private const val ESTIMATED_STEPS_PER_MINUTE = 100.0

    fun resolveStrideLengthMeters(
        customStrideLengthMeters: Float?,
        heightCm: Float?,
    ): Float {
        if (customStrideLengthMeters != null &&
            !customStrideLengthMeters.isNaN() &&
            customStrideLengthMeters in MIN_STRIDE_LENGTH_METERS..MAX_STRIDE_LENGTH_METERS
        ) {
            return customStrideLengthMeters
        }
        if (heightCm != null && !heightCm.isNaN() && heightCm in 100f..250f) {
            return ((heightCm * HEIGHT_TO_STRIDE_FACTOR) / 100f)
                .coerceIn(MIN_STRIDE_LENGTH_METERS, MAX_STRIDE_LENGTH_METERS)
        }
        return DEFAULT_STRIDE_LENGTH_METERS
    }

    fun estimateDistanceKm(
        steps: Int,
        strideLengthMeters: Float,
    ): Double {
        if (steps <= 0) return 0.0
        val safeStride = strideLengthMeters.coerceIn(MIN_STRIDE_LENGTH_METERS, MAX_STRIDE_LENGTH_METERS)
        return (steps.toDouble() * safeStride.toDouble()) / 1_000.0
    }

    /** Estimates approximate walking duration in milliseconds from step count. */
    fun estimateWalkingDurationMillis(steps: Int): Long {
        if (steps <= 0) return 0L
        val minutes = steps / ESTIMATED_STEPS_PER_MINUTE
        return (minutes * 60_000.0).toLong()
    }

    /**
     * Conservative step-based energy estimate requiring user body weight (kg).
     * Returns null rather than fabricating calories when weight is missing.
     */
    fun estimateStepCaloriesKcal(
        steps: Int,
        weightKg: Float?,
    ): Int? {
        if (steps <= 0) return null
        val validWeight = weightKg?.takeIf { !it.isNaN() && it in 25f..300f } ?: return null
        // Approx 0.00055 kcal per step per kg body weight (≈ 38 kcal per 1000 steps for 70kg)
        return (steps.toDouble() * validWeight.toDouble() * 0.00055).roundToInt().takeIf { it > 0 }
    }

    fun formatEstimatedDuration(durationMillis: Long): String {
        val totalMinutes = (durationMillis / 60_000L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours > 0L && mins > 0L -> "~${hours}h ${mins}m"
            hours > 0L -> "~${hours}h"
            totalMinutes > 0L -> "~${mins}m"
            else -> "0m"
        }
    }

    fun buildTrendSeries(
        aggregates: List<DailyStepAggregate>,
        endDate: LocalDate,
        daysCount: Int,
        strideLengthMeters: Float,
    ): List<DailyStepTrendPoint> {
        val byDate = aggregates.associateBy { it.localDate }
        val startDate = endDate.minusDays((daysCount - 1).coerceAtLeast(0).toLong())
        return (0 until daysCount).map { offset ->
            val d = startDate.plusDays(offset.toLong())
            val steps = byDate[d]?.totalSteps ?: 0
            DailyStepTrendPoint(
                date = d,
                steps = steps,
                estimatedDistanceKm = estimateDistanceKm(steps, strideLengthMeters),
            )
        }
    }
}
