package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.local.ActivitySessionDao
import `in`.prashant.paapp.core.data.local.ActivitySessionEntity
import `in`.prashant.paapp.core.data.local.toDomain
import `in`.prashant.paapp.core.data.local.toEntity
import `in`.prashant.paapp.core.data.model.ActivityMetricsCalculator
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.ActivityType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

class OfflineActivityRepository(
    private val dao: ActivitySessionDao,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ActivityRepository {

    override fun observeAllSessions(): Flow<List<ActivitySession>> =
        dao.observeAllSessions().map { list -> list.map { it.toDomain() } }

    override fun observeInProgressSession(): Flow<ActivitySession?> =
        dao.observeInProgressSession().map { it?.toDomain() }

    override fun observeSessionsForDate(date: LocalDate): Flow<List<ActivitySession>> =
        dao.observeSessionsForDate(date).map { list -> list.map { it.toDomain() } }

    override fun observeRoutePointsForSession(sessionId: Long): Flow<List<ActivityRoutePoint>> =
        dao.observeRoutePointsForSession(sessionId).map { list -> list.map { it.toDomain() } }

    override fun observeAllRoutePoints(): Flow<List<ActivityRoutePoint>> =
        dao.observeAllRoutePoints().map { list -> list.map { it.toDomain() } }

    override suspend fun getInProgressSession(): ActivitySession? =
        dao.getInProgressSession()?.toDomain()

    override suspend fun getSession(sessionId: Long): ActivitySession? =
        dao.getSessionById(sessionId)?.toDomain()

    override suspend fun getRoutePoints(sessionId: Long): List<ActivityRoutePoint> =
        dao.getRoutePointsForSession(sessionId).map { it.toDomain() }

    override suspend fun startSession(
        activityType: ActivityType,
        routeTrackingEnabled: Boolean,
        stepsAvailable: Boolean,
        accuracyNote: String,
    ): Long {
        val now = clock.millis()
        val existing = dao.getInProgressSession()
        if (existing != null) {
            return existing.id
        }
        val entity = ActivitySessionEntity(
            activityType = activityType,
            status = ActivitySessionStatus.ACTIVE,
            localDate = ActivityMetricsCalculator.resolveLocalDate(now, clock.zone),
            startedAtMillis = now,
            endedAtMillis = null,
            activeDurationMillis = 0L,
            lastResumedAtMillis = now,
            distanceKm = 0.0,
            stepsCount = if (stepsAvailable) 0 else null,
            stepsAvailable = stepsAvailable,
            estimatedCaloriesKcal = null,
            routeTrackingEnabled = routeTrackingEnabled,
            averageAccuracyMeters = null,
            accuracyNote = accuracyNote,
            notes = null,
            createdAt = now,
            updatedAt = now,
        )
        return dao.insertSession(entity)
    }

    override suspend fun pauseSession(sessionId: Long): Boolean {
        val current = dao.getSessionById(sessionId)?.toDomain() ?: return false
        if (current.status != ActivitySessionStatus.ACTIVE) return false
        val now = clock.millis()
        val updatedActive = ActivityMetricsCalculator.currentActiveDurationMillis(current, now)
        val updated = current.copy(
            status = ActivitySessionStatus.PAUSED,
            activeDurationMillis = updatedActive,
            lastResumedAtMillis = null,
            updatedAtMillis = now,
        )
        return dao.updateSession(updated.toEntity()) > 0
    }

    override suspend fun resumeSession(sessionId: Long, routeTrackingEnabled: Boolean): Boolean {
        val current = dao.getSessionById(sessionId)?.toDomain() ?: return false
        if (current.status != ActivitySessionStatus.PAUSED) return false
        val now = clock.millis()
        val updated = current.copy(
            status = ActivitySessionStatus.ACTIVE,
            lastResumedAtMillis = now,
            routeTrackingEnabled = routeTrackingEnabled,
            updatedAtMillis = now,
        )
        return dao.updateSession(updated.toEntity()) > 0
    }

    override suspend fun appendRoutePoint(
        sessionId: Long,
        point: ActivityRoutePoint,
        newDistanceKm: Double,
        newAverageAccuracyMeters: Float?,
    ) {
        dao.appendRoutePointAndUpdateDistance(
            point = point.copy(sessionId = sessionId).toEntity(),
            newDistanceKm = newDistanceKm,
            newAverageAccuracyMeters = newAverageAccuracyMeters,
            updatedAtMillis = clock.millis(),
        )
    }

    override suspend fun updateLiveStepsAndCalories(
        sessionId: Long,
        stepsCount: Int?,
        stepsAvailable: Boolean,
        estimatedCaloriesKcal: Int?,
        accuracyNote: String,
    ) {
        val current = dao.getSessionById(sessionId) ?: return
        dao.updateSession(
            current.copy(
                stepsCount = stepsCount,
                stepsAvailable = stepsAvailable,
                estimatedCaloriesKcal = estimatedCaloriesKcal,
                accuracyNote = accuracyNote,
                updatedAt = clock.millis(),
            ),
        )
    }

    override suspend fun finishSession(
        sessionId: Long,
        finalStepsCount: Int?,
        stepsAvailable: Boolean,
        finalCaloriesKcal: Int?,
        finalAccuracyNote: String,
        notes: String?,
    ): Boolean {
        val current = dao.getSessionById(sessionId)?.toDomain() ?: return false
        if (current.status == ActivitySessionStatus.COMPLETED) return true
        val now = clock.millis()
        val finalDuration = ActivityMetricsCalculator.currentActiveDurationMillis(current, now)
        val updated = current.copy(
            status = ActivitySessionStatus.COMPLETED,
            endedAtMillis = now,
            activeDurationMillis = finalDuration,
            lastResumedAtMillis = null,
            stepsCount = finalStepsCount ?: current.stepsCount,
            stepsAvailable = stepsAvailable || current.stepsAvailable,
            estimatedCaloriesKcal = finalCaloriesKcal ?: current.estimatedCaloriesKcal,
            accuracyNote = finalAccuracyNote,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() } ?: current.notes,
            updatedAtMillis = now,
        )
        return dao.updateSession(updated.toEntity()) > 0
    }

    override suspend fun deleteSession(sessionId: Long): Boolean =
        dao.deleteSessionById(sessionId) > 0

    override suspend fun deleteCompletedBefore(cutoffDate: LocalDate): Int =
        dao.deleteCompletedBefore(cutoffDate)

    override suspend fun restoreSessionsAndRoutes(
        sessions: List<ActivitySession>,
        routesByOldSessionId: Map<Long, List<ActivityRoutePoint>>,
    ) {
        sessions.forEach { session ->
            val oldId = session.id
            val newId = dao.insertSession(session.copy(id = 0L).toEntity())
            val points = routesByOldSessionId[oldId].orEmpty()
            if (points.isNotEmpty()) {
                dao.insertRoutePoints(
                    points.mapIndexed { index, pt ->
                        pt.copy(id = 0L, sessionId = newId, sequenceIndex = index).toEntity()
                    },
                )
            }
        }
    }

    override suspend fun deleteAllSessions() {
        dao.deleteAllSessions()
    }
}
