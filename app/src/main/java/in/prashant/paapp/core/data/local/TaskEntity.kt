package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.RecurrenceBitmask
import `in`.prashant.paapp.core.data.model.RepeatType
import `in`.prashant.paapp.core.data.model.Task
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["scheduled_date", "scheduled_time"]),
        Index(value = ["is_completed"]),
    ],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val description: String? = null,
    @ColumnInfo(name = "scheduled_date")
    val scheduledDate: LocalDate,
    @ColumnInfo(name = "scheduled_time")
    val scheduledTime: LocalTime? = null,
    @ColumnInfo(name = "is_completed")
    val isCompleted: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "repeat_type", defaultValue = "NONE")
    val repeatType: RepeatType = RepeatType.NONE,
    @ColumnInfo(name = "recurrence_weekdays", defaultValue = "0")
    val recurrenceWeekdays: Int = 0,
    @ColumnInfo(name = "recurrence_start_date")
    val recurrenceStartDate: LocalDate? = null,
    @ColumnInfo(name = "recurrence_end_date")
    val recurrenceEndDate: LocalDate? = null,
)

fun TaskEntity.toDomain(): Task = Task(
    id = id,
    title = title,
    description = description,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    isCompleted = isCompleted,
    createdAt = createdAt,
    updatedAt = updatedAt,
    repeatType = repeatType,
    recurrenceWeekdays = RecurrenceBitmask.decode(recurrenceWeekdays),
    recurrenceStartDate = recurrenceStartDate ?: scheduledDate,
    recurrenceEndDate = recurrenceEndDate,
)

fun Task.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    isCompleted = isCompleted,
    createdAt = createdAt,
    updatedAt = updatedAt,
    repeatType = repeatType,
    recurrenceWeekdays = if (repeatType == RepeatType.WEEKLY) {
        RecurrenceBitmask.encode(recurrenceWeekdays)
    } else {
        0
    },
    recurrenceStartDate = if (repeatType == RepeatType.WEEKLY) recurrenceStartDate else null,
    recurrenceEndDate = if (repeatType == RepeatType.WEEKLY) recurrenceEndDate else null,
)
