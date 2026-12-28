package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.ActivitySession
import `in`.prashant.paapp.core.data.model.ActivitySessionStatus
import `in`.prashant.paapp.core.data.model.ActivityType
import java.time.LocalDate

@Entity(
    tableName = "activity_sessions",
    indices = [
        Index(value = ["local_date"]),
        Index(value = ["status"]),
        Index(value = ["started_at_millis"]),
    ],
)
data class ActivitySessionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "activity_type")
    val activityType: ActivityType,
    @ColumnInfo(name = "status")
    val status: ActivitySessionStatus,
    @ColumnInfo(name = "local_date")
    val localDate: LocalDate,
    @ColumnInfo(name = "started_at_millis")
    val startedAtMillis: Long,
    @ColumnInfo(name = "ended_at_millis")
    val endedAtMillis: Long? = null,
    @ColumnInfo(name = "active_duration_millis")
    val activeDurationMillis: Long = 0L,
    @ColumnInfo(name = "last_resumed_at_millis")
    val lastResumedAtMillis: Long? = null,
    @ColumnInfo(name = "distance_km")
    val distanceKm: Double = 0.0,
    @ColumnInfo(name = "steps_count")
    val stepsCount: Int? = null,
    @ColumnInfo(name = "steps_available")
    val stepsAvailable: Boolean = false,
    @ColumnInfo(name = "estimated_calories_kcal")
    val estimatedCaloriesKcal: Int? = null,
    @ColumnInfo(name = "route_tracking_enabled")
    val routeTrackingEnabled: Boolean = false,
    @ColumnInfo(name = "average_accuracy_meters")
    val averageAccuracyMeters: Float? = null,
    @ColumnInfo(name = "accuracy_note")
    val accuracyNote: String = "",
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

fun ActivitySessionEntity.toDomain(): ActivitySession = ActivitySession(
    id = id,
    activityType = activityType,
    status = status,
    localDate = localDate,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    activeDurationMillis = activeDurationMillis,
    lastResumedAtMillis = lastResumedAtMillis,
    distanceKm = distanceKm,
    stepsCount = stepsCount,
    stepsAvailable = stepsAvailable,
    estimatedCaloriesKcal = estimatedCaloriesKcal,
    routeTrackingEnabled = routeTrackingEnabled,
    averageAccuracyMeters = averageAccuracyMeters,
    accuracyNote = accuracyNote,
    notes = notes,
    createdAtMillis = createdAt,
    updatedAtMillis = updatedAt,
)

fun ActivitySession.toEntity(): ActivitySessionEntity = ActivitySessionEntity(
    id = id,
    activityType = activityType,
    status = status,
    localDate = localDate,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    activeDurationMillis = activeDurationMillis,
    lastResumedAtMillis = lastResumedAtMillis,
    distanceKm = distanceKm,
    stepsCount = stepsCount,
    stepsAvailable = stepsAvailable,
    estimatedCaloriesKcal = estimatedCaloriesKcal,
    routeTrackingEnabled = routeTrackingEnabled,
    averageAccuracyMeters = averageAccuracyMeters,
    accuracyNote = accuracyNote,
    notes = notes,
    createdAt = createdAtMillis,
    updatedAt = updatedAtMillis,
)
