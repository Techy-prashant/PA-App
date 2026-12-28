package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.Reminder
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["linked_task_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["scheduled_date", "scheduled_time"]),
        Index(value = ["linked_task_id"]),
        Index(value = ["is_completed"]),
    ],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val description: String? = null,
    @ColumnInfo(name = "scheduled_date")
    val scheduledDate: LocalDate,
    @ColumnInfo(name = "scheduled_time")
    val scheduledTime: LocalTime,
    @ColumnInfo(name = "linked_task_id")
    val linkedTaskId: Long? = null,
    @ColumnInfo(name = "is_completed")
    val isCompleted: Boolean = false,
    @ColumnInfo(name = "scheduling_mode")
    val schedulingMode: String = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER.name,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

fun ReminderEntity.toModel(): Reminder = Reminder(
    id = id,
    title = title,
    description = description,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    linkedTaskId = linkedTaskId,
    isCompleted = isCompleted,
    schedulingMode = ReminderSchedulingMode.entries.find { it.name == schedulingMode }
        ?: ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    title = title,
    description = description,
    scheduledDate = scheduledDate,
    scheduledTime = scheduledTime,
    linkedTaskId = linkedTaskId,
    isCompleted = isCompleted,
    schedulingMode = schedulingMode.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
