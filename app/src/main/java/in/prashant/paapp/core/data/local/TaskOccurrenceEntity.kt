package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.OccurrenceStatus
import `in`.prashant.paapp.core.data.model.TaskOccurrence
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "task_occurrences",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["task_id", "original_date"], unique = true),
        Index(value = ["rescheduled_date"]),
    ],
)
data class TaskOccurrenceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "task_id")
    val taskId: Long,
    @ColumnInfo(name = "original_date")
    val originalDate: LocalDate,
    @ColumnInfo(defaultValue = "PENDING")
    val status: OccurrenceStatus = OccurrenceStatus.PENDING,
    @ColumnInfo(name = "rescheduled_date")
    val rescheduledDate: LocalDate? = null,
    @ColumnInfo(name = "rescheduled_time")
    val rescheduledTime: LocalTime? = null,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

fun TaskOccurrenceEntity.toDomain(): TaskOccurrence = TaskOccurrence(
    id = id,
    taskId = taskId,
    originalDate = originalDate,
    status = status,
    rescheduledDate = rescheduledDate,
    rescheduledTime = rescheduledTime,
    updatedAt = updatedAt,
)
