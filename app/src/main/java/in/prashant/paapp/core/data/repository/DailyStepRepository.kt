package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.FitnessDao
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.local.toModel
import `in`.prashant.paapp.core.data.model.DailyStepAggregate
import `in`.prashant.paapp.core.data.model.MovementPeriod
import `in`.prashant.paapp.core.data.model.StepCounterUpdateResult
import `in`.prashant.paapp.core.data.model.StepSensorState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

interface DailyStepRepository {
    fun observeAggregateForDate(date: LocalDate): Flow<DailyStepAggregate?>
    fun observeAggregatesInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<DailyStepAggregate>>
    fun observeAllAggregates(): Flow<List<DailyStepAggregate>>
    suspend fun getAggregateForDate(date: LocalDate): DailyStepAggregate?
    suspend fun getAllAggregatesSnapshot(): List<DailyStepAggregate>
    suspend fun getSensorState(): StepSensorState?
    suspend fun recordCumulativeReading(
        cumulativeSteps: Long,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        eventTimestampNanos: Long,
        zoneId: ZoneId,
        sourceNote: String = "Hardware step counter",
    ): StepCounterUpdateResult

    suspend fun recordDetectorIncrement(
        incrementSteps: Int,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        zoneId: ZoneId,
        sourceNote: String = "Step detector",
    ): StepCounterUpdateResult

    fun observeMovementPeriodsForDate(date: LocalDate): Flow<List<MovementPeriod>>
    suspend fun insertMovementPeriod(period: MovementPeriod): Long
    suspend fun restoreAggregates(aggregates: List<DailyStepAggregate>)
    suspend fun deleteBefore(cutoffDate: LocalDate): Int
    suspend fun deleteAll()
}

class OfflineDailyStepRepository(
    private val dao: FitnessDao,
) : DailyStepRepository {

    override fun observeAggregateForDate(date: LocalDate): Flow<DailyStepAggregate?> =
        dao.observeAggregateForDate(date).map { it?.toModel() }

    override fun observeAggregatesInRange(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<DailyStepAggregate>> =
        dao.observeAggregatesInRange(startDate, endDate).map { list -> list.map { it.toModel() } }

    override fun observeAllAggregates(): Flow<List<DailyStepAggregate>> =
        dao.observeAllAggregates().map { list -> list.map { it.toModel() } }

    override suspend fun getAggregateForDate(date: LocalDate): DailyStepAggregate? =
        dao.getAggregateForDate(date)?.toModel()

    override suspend fun getAllAggregatesSnapshot(): List<DailyStepAggregate> =
        dao.getAllAggregatesSnapshot().map { it.toModel() }

    override suspend fun getSensorState(): StepSensorState? =
        dao.getSensorState()?.toModel()

    override suspend fun recordCumulativeReading(
        cumulativeSteps: Long,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        eventTimestampNanos: Long,
        zoneId: ZoneId,
        sourceNote: String,
    ): StepCounterUpdateResult = dao.recordCumulativeReadingTransaction(
        cumulativeSteps = cumulativeSteps,
        elapsedRealtimeMs = elapsedRealtimeMs,
        wallTimeMillis = wallTimeMillis,
        eventTimestampNanos = eventTimestampNanos,
        zoneId = zoneId,
        sourceNote = sourceNote,
    )

    override suspend fun recordDetectorIncrement(
        incrementSteps: Int,
        elapsedRealtimeMs: Long,
        wallTimeMillis: Long,
        zoneId: ZoneId,
        sourceNote: String,
    ): StepCounterUpdateResult = dao.recordDetectorIncrementTransaction(
        incrementSteps = incrementSteps,
        elapsedRealtimeMs = elapsedRealtimeMs,
        wallTimeMillis = wallTimeMillis,
        zoneId = zoneId,
        sourceNote = sourceNote,
    )

    override fun observeMovementPeriodsForDate(date: LocalDate): Flow<List<MovementPeriod>> =
        dao.observeMovementPeriodsForDate(date).map { list -> list.map { it.toModel() } }

    override suspend fun insertMovementPeriod(period: MovementPeriod): Long =
        dao.insertMovementPeriod(period.toEntity())

    override suspend fun restoreAggregates(aggregates: List<DailyStepAggregate>) {
        aggregates.forEach { dao.upsertAggregate(it.toEntity()) }
    }

    override suspend fun deleteBefore(cutoffDate: LocalDate): Int =
        dao.deleteAggregatesBefore(cutoffDate) + dao.deleteMovementPeriodsBefore(cutoffDate)

    override suspend fun deleteAll() {
        dao.deleteAllAggregates()
        dao.deleteAllMovementPeriods()
        dao.clearSensorState()
    }
}
