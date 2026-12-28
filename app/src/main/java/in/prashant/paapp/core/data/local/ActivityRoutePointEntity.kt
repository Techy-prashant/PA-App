package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.ActivityRoutePoint
import `in`.prashant.paapp.core.data.model.LocationPrecision

@Entity(
    tableName = "activity_route_points",
    foreignKeys = [
        ForeignKey(
            entity = ActivitySessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["session_id", "sequence_index"]),
    ],
)
data class ActivityRoutePointEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "latitude")
    val latitude: Double,
    @ColumnInfo(name = "longitude")
    val longitude: Double,
    @ColumnInfo(name = "accuracy_meters")
    val accuracyMeters: Float,
    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long,
    @ColumnInfo(name = "precision")
    val precision: LocationPrecision,
    @ColumnInfo(name = "speed_mps")
    val speedMps: Float? = null,
    @ColumnInfo(name = "sequence_index")
    val sequenceIndex: Int,
)

fun ActivityRoutePointEntity.toDomain(): ActivityRoutePoint = ActivityRoutePoint(
    id = id,
    sessionId = sessionId,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    timestampMillis = timestampMillis,
    precision = precision,
    speedMps = speedMps,
    sequenceIndex = sequenceIndex,
)

fun ActivityRoutePoint.toEntity(): ActivityRoutePointEntity = ActivityRoutePointEntity(
    id = id,
    sessionId = sessionId,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    timestampMillis = timestampMillis,
    precision = precision,
    speedMps = speedMps,
    sequenceIndex = sequenceIndex,
)
