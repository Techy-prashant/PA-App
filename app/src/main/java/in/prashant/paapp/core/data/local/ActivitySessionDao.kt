package `in`.prashant.paapp.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface ActivitySessionDao {

    @Query("SELECT * FROM activity_sessions ORDER BY started_at_millis DESC")
    fun observeAllSessions(): Flow<List<ActivitySessionEntity>>

    @Query("SELECT * FROM activity_sessions WHERE status IN ('ACTIVE', 'PAUSED') ORDER BY started_at_millis DESC LIMIT 1")
    fun observeInProgressSession(): Flow<ActivitySessionEntity?>

    @Query("SELECT * FROM activity_sessions WHERE status IN ('ACTIVE', 'PAUSED') ORDER BY started_at_millis DESC LIMIT 1")
    suspend fun getInProgressSession(): ActivitySessionEntity?

    @Query("SELECT * FROM activity_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): ActivitySessionEntity?

    @Query("SELECT * FROM activity_sessions WHERE local_date = :date ORDER BY started_at_millis DESC")
    fun observeSessionsForDate(date: LocalDate): Flow<List<ActivitySessionEntity>>

    @Query("SELECT * FROM activity_route_points WHERE session_id = :sessionId ORDER BY sequence_index ASC")
    fun observeRoutePointsForSession(sessionId: Long): Flow<List<ActivityRoutePointEntity>>

    @Query("SELECT * FROM activity_route_points WHERE session_id = :sessionId ORDER BY sequence_index ASC")
    suspend fun getRoutePointsForSession(sessionId: Long): List<ActivityRoutePointEntity>

    @Query("SELECT * FROM activity_route_points ORDER BY session_id ASC, sequence_index ASC")
    fun observeAllRoutePoints(): Flow<List<ActivityRoutePointEntity>>

    @Insert
    suspend fun insertSession(entity: ActivitySessionEntity): Long

    @Update
    suspend fun updateSession(entity: ActivitySessionEntity): Int

    @Insert
    suspend fun insertRoutePoint(entity: ActivityRoutePointEntity): Long

    @Insert
    suspend fun insertRoutePoints(entities: List<ActivityRoutePointEntity>)

    @Query("DELETE FROM activity_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long): Int

    @Query("DELETE FROM activity_sessions WHERE status = 'COMPLETED' AND local_date < :cutoffDate")
    suspend fun deleteCompletedBefore(cutoffDate: LocalDate): Int

    @Query("DELETE FROM activity_sessions")
    suspend fun deleteAllSessions(): Int

    @Transaction
    suspend fun appendRoutePointAndUpdateDistance(
        point: ActivityRoutePointEntity,
        newDistanceKm: Double,
        newAverageAccuracyMeters: Float?,
        updatedAtMillis: Long,
    ) {
        insertRoutePoint(point)
        updateRouteDistance(
            sessionId = point.sessionId,
            distanceKm = newDistanceKm,
            averageAccuracy = newAverageAccuracyMeters,
            updatedAtMillis = updatedAtMillis,
        )
    }

    @Query(
        """
        UPDATE activity_sessions
        SET distance_km = :distanceKm,
            average_accuracy_meters = :averageAccuracy,
            updated_at = :updatedAtMillis
        WHERE id = :sessionId
        """,
    )
    suspend fun updateRouteDistance(
        sessionId: Long,
        distanceKm: Double,
        averageAccuracy: Float?,
        updatedAtMillis: Long,
    )
}
