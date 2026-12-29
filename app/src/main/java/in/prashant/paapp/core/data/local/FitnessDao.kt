package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import `in`.prashant.paapp.core.data.model.StepCounterEngine
import `in`.prashant.paapp.core.data.model.StepCounterUpdateResult
import `in`.prashant.paapp.core.data.model.StepSensorState
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

@Dao
interface FitnessDao {

    @Query("SELECT * FROM daily_step_aggregates WHERE local_date = :date LIMIT 1")
    fun observeAggregateForDate(date: LocalDate): Flow<DailyStepAggregateEntity?>

    @Query("SELECT * FROM daily_step_aggregates WHERE local_date = :date LIMIT 1")
    suspend fun getAggregateForDate(date: LocalDate): DailyStepAggregateEntity?

    @Query("SELECT * FROM daily_step_aggregates WHERE local_date BETWEEN :startDate AND :endDate ORDER BY local_date ASC")
    fun observeAggregatesInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<DailyStepAggregateEntity>>

    @Query("SELECT * FROM daily_step_aggregates ORDER BY local_date DESC")
    fun observeAllAggregates(): Flow<List<DailyStepAggregateEntity>>

    @Query("SELECT * FROM daily_step_aggregates ORDER BY local_date DESC")
    suspend fun getAllAggregatesSnapshot(): List<DailyStepAggregateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAggregate(entity: DailyStepAggregateEntity)

    @Query("SELECT * FROM step_sensor_state WHERE id = 1 LIMIT 1")
    suspend fun getSensorState(): StepSensorStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSensorState(state: StepSensorStateEntity)

    @Query("SELECT * FROM movement_periods WHERE local_date = :date ORDER BY started_at_millis DESC")
    fun observeMovementPeriodsForDate(date: LocalDate): Flow<List<MovementPeriodEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovementPeriod(period: MovementPeriodEntity): Long

    @Query("DELETE FROM daily_step_aggregates WHERE local_date < :cutoffDate")
    suspend fun deleteAggregatesBefore(cutoffDate: LocalDate): Int

    @Query("DELETE FROM movement_periods WHERE local_date < :cutoffDate")
    suspend fun deleteMovementPeriodsBefore(cutoffDate: LocalDate): Int

    @Query("DELETE FROM daily_step_aggregates")
    suspend fun deleteAllAggregates()

    @Query("DELETE FROM movement_periods")
    suspend fun deleteAllMovementPeriods()

    @Query("DELETE FROM step_sensor_state")
    suspend fun clearSensorState()

    /**
     * Atomically reads the previous sensor baseline, computes the safe delta, updates
     * daily_step_aggregates, and saves the new baseline inside a single SQLite transaction
     * so concurrent foreground/worker callbacks cannot double-count steps.
     */
    @Transaction
    suspend fun recordCumulativeReadingTransaction(
        cumulativeSteps: Long,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        eventTimestampNanos: Long,
        zoneId: ZoneId,
        sourceNote: String,
    ): StepCounterUpdateResult {
        val prev = getSensorState()?.toModel()
        val result = StepCounterEngine.processCumulativeReading(
            previousState = prev,
            cumulativeSteps = cumulativeSteps,
            elapsedRealtimeMs = elapsedRealtimeMs,
            wallTimeMillis = wallTimeMillis,
            eventTimestampNanos = eventTimestampNanos,
            zoneId = zoneId,
        )
        upsertSensorState(result.nextState.toEntity())
        if (result.deltaStepsToAdd > 0) {
            val existing = getAggregateForDate(result.targetDate)
            val newTotal = (existing?.totalSteps ?: 0) + result.deltaStepsToAdd
            upsertAggregate(
                (existing ?: DailyStepAggregateEntity(localDate = result.targetDate)).copy(
                    totalSteps = newTotal,
                    lastUpdatedAt = wallTimeMillis,
                    sourceNote = sourceNote,
                ),
            )
        }
        return result
    }

    @Transaction
    suspend fun recordDetectorIncrementTransaction(
        incrementSteps: Int,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        zoneId: ZoneId,
        sourceNote: String,
    ): StepCounterUpdateResult {
        val prev = getSensorState()?.toModel()
        val result = StepCounterEngine.processDetectorIncrement(
            previousState = prev,
            incrementSteps = incrementSteps,
            elapsedRealtimeMs = elapsedRealtimeMs,
            wallTimeMillis = wallTimeMillis,
            zoneId = zoneId,
        )
        upsertSensorState(result.nextState.toEntity())
        if (result.deltaStepsToAdd > 0) {
            val existing = getAggregateForDate(result.targetDate)
            val newTotal = (existing?.totalSteps ?: 0) + result.deltaStepsToAdd
            upsertAggregate(
                (existing ?: DailyStepAggregateEntity(localDate = result.targetDate)).copy(
                    totalSteps = newTotal,
                    lastUpdatedAt = wallTimeMillis,
                    sourceNote = sourceNote,
                ),
            )
        }
        return result
    }
}
