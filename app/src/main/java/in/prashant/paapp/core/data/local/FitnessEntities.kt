package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.DailyStepAggregate
import `in`.prashant.paapp.core.data.model.MovementPeriod
import `in`.prashant.paapp.core.data.model.MovementPeriodType
import `in`.prashant.paapp.core.data.model.StepSensorState
import java.time.LocalDate

@Entity(tableName = "daily_step_aggregates")
data class DailyStepAggregateEntity(
    @PrimaryKey
    @ColumnInfo(name = "local_date")
    val localDate: LocalDate,
    @ColumnInfo(name = "total_steps")
    val totalSteps: Int = 0,
    @ColumnInfo(name = "walking_duration_millis")
    val walkingDurationMillis: Long = 0L,
    @ColumnInfo(name = "running_duration_millis")
    val runningDurationMillis: Long = 0L,
    @ColumnInfo(name = "last_updated_at")
    val lastUpdatedAt: Long = 0L,
    @ColumnInfo(name = "source_note")
    val sourceNote: String = "Hardware step counter",
)

@Entity(tableName = "step_sensor_state")
data class StepSensorStateEntity(
    @PrimaryKey
    val id: Int = StepSensorState.SINGLETON_ID,
    @ColumnInfo(name = "last_cumulative_steps")
    val lastCumulativeSteps: Long? = null,
    @ColumnInfo(name = "last_boot_elapsed_realtime_ms")
    val lastBootElapsedRealtimeMs: Long? = null,
    @ColumnInfo(name = "last_boot_wall_epoch_ms")
    val lastBootWallEpochMs: Long? = null,
    @ColumnInfo(name = "last_reading_date")
    val lastReadingDate: LocalDate? = null,
    @ColumnInfo(name = "last_reading_timezone")
    val lastReadingTimezone: String? = null,
    @ColumnInfo(name = "last_sensor_type")
    val lastSensorType: String = StepSensorState.SENSOR_TYPE_NONE,
    @ColumnInfo(name = "last_event_timestamp_nanos")
    val lastEventTimestampNanos: Long = 0L,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "movement_periods",
    indices = [
        Index(value = ["local_date", "started_at_millis"]),
    ],
)
data class MovementPeriodEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "local_date")
    val localDate: LocalDate,
    @ColumnInfo(name = "period_type")
    val periodType: String,
    @ColumnInfo(name = "started_at_millis")
    val startedAtMillis: Long,
    @ColumnInfo(name = "ended_at_millis")
    val endedAtMillis: Long,
    @ColumnInfo(name = "estimated_steps")
    val estimatedSteps: Int,
    @ColumnInfo(name = "is_estimated")
    val isEstimated: Boolean = true,
)

fun DailyStepAggregateEntity.toModel(): DailyStepAggregate = DailyStepAggregate(
    localDate = localDate,
    totalSteps = totalSteps,
    walkingDurationMillis = walkingDurationMillis,
    runningDurationMillis = runningDurationMillis,
    lastUpdatedAtMillis = lastUpdatedAt,
    sourceNote = sourceNote,
)

fun DailyStepAggregate.toEntity(): DailyStepAggregateEntity = DailyStepAggregateEntity(
    localDate = localDate,
    totalSteps = totalSteps,
    walkingDurationMillis = walkingDurationMillis,
    runningDurationMillis = runningDurationMillis,
    lastUpdatedAt = lastUpdatedAtMillis,
    sourceNote = sourceNote,
)

fun StepSensorStateEntity.toModel(): StepSensorState = StepSensorState(
    id = id,
    lastCumulativeSteps = lastCumulativeSteps,
    lastBootElapsedRealtimeMs = lastBootElapsedRealtimeMs,
    lastBootWallEpochMs = lastBootWallEpochMs,
    lastReadingDate = lastReadingDate,
    lastReadingTimezone = lastReadingTimezone,
    lastSensorType = lastSensorType,
    lastEventTimestampNanos = lastEventTimestampNanos,
    updatedAtMillis = updatedAt,
)

fun StepSensorState.toEntity(): StepSensorStateEntity = StepSensorStateEntity(
    id = id,
    lastCumulativeSteps = lastCumulativeSteps,
    lastBootElapsedRealtimeMs = lastBootElapsedRealtimeMs,
    lastBootWallEpochMs = lastBootWallEpochMs,
    lastReadingDate = lastReadingDate,
    lastReadingTimezone = lastReadingTimezone,
    lastSensorType = lastSensorType,
    lastEventTimestampNanos = lastEventTimestampNanos,
    updatedAt = updatedAtMillis,
)

fun MovementPeriodEntity.toModel(): MovementPeriod = MovementPeriod(
    id = id,
    localDate = localDate,
    periodType = MovementPeriodType.entries.find { it.name == periodType } ?: MovementPeriodType.INFERRED_WALK,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    estimatedSteps = estimatedSteps,
    isEstimated = isEstimated,
)

fun MovementPeriod.toEntity(): MovementPeriodEntity = MovementPeriodEntity(
    id = id,
    localDate = localDate,
    periodType = periodType.name,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    estimatedSteps = estimatedSteps,
    isEstimated = isEstimated,
)
