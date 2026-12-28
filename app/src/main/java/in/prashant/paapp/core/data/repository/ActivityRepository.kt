package `in`.prashant.paapp.core.data.repository

import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivityType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface ActivityRepository {
    fun observeAllSessions(): Flow<List<ActivitySession>>
    fun observeInProgressSession(): Flow<ActivitySession?>
    fun observeSessionsForDate(date: LocalDate): Flow<List<ActivitySession>>
    fun observeRoutePointsForSession(sessionId: Long): Flow<List<ActivityRoutePoint>>
    fun observeAllRoutePoints(): Flow<List<ActivityRoutePoint>>

    suspend fun getInProgressSession(): ActivitySession?
    suspend fun getSession(sessionId: Long): ActivitySession?
    suspend fun getRoutePoints(sessionId: Long): List<ActivityRoutePoint>

    suspend fun startSession(
        activityType: ActivityType,
        routeTrackingEnabled: Boolean,
        stepsAvailable: Boolean,
        accuracyNote: String,
    ): Long

    suspend fun pauseSession(sessionId: Long): Boolean
    suspend fun resumeSession(sessionId: Long, routeTrackingEnabled: Boolean): Boolean
    suspend fun appendRoutePoint(
        sessionId: Long,
        point: ActivityRoutePoint,
        newDistanceKm: Double,
        newAverageAccuracyMeters: Float?,
    )
    suspend fun updateLiveStepsAndCalories(
        sessionId: Long,
        stepsCount: Int?,
        stepsAvailable: Boolean,
        estimatedCaloriesKcal: Int?,
        accuracyNote: String,
    )
    suspend fun finishSession(
        sessionId: Long,
        finalStepsCount: Int?,
        stepsAvailable: Boolean,
        finalCaloriesKcal: Int?,
        finalAccuracyNote: String,
        notes: String? = null,
    ): Boolean

    suspend fun deleteSession(sessionId: Long): Boolean
    suspend fun deleteCompletedBefore(cutoffDate: LocalDate): Int
    suspend fun restoreSessionsAndRoutes(
        sessions: List<ActivitySession>,
        routesByOldSessionId: Map<Long, List<ActivityRoutePoint>>,
    )
    suspend fun deleteAllSessions()
}
