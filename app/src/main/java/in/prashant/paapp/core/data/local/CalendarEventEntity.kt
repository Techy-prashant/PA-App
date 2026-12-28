package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.CalendarEvent
import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import java.time.LocalDate
import java.time.LocalTime

@Entity(
    tableName = "calendar_events",
    indices = [
        Index(value = ["start_date", "start_time"]),
        Index(value = ["end_date"]),
    ],
)
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val description: String? = null,
    @ColumnInfo(name = "start_date")
    val startDate: LocalDate,
    @ColumnInfo(name = "start_time")
    val startTime: LocalTime,
    @ColumnInfo(name = "end_date")
    val endDate: LocalDate,
    @ColumnInfo(name = "end_time")
    val endTime: LocalTime,
    @ColumnInfo(name = "optional_link")
    val optionalLink: String? = null,
    val category: String = CalendarEventCategory.PERSONAL.name,
    @ColumnInfo(name = "color_key")
    val colorKey: String = CalendarEventColor.PERIWINKLE.name,
    @ColumnInfo(name = "reminder_enabled")
    val reminderEnabled: Boolean = false,
    @ColumnInfo(name = "reminder_minutes_before")
    val reminderMinutesBefore: Int = CalendarEvent.DEFAULT_REMINDER_MINUTES_BEFORE,
    @ColumnInfo(name = "reminder_scheduling_mode")
    val reminderSchedulingMode: String = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER.name,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

fun CalendarEventEntity.toModel(): CalendarEvent = CalendarEvent(
    id = id,
    title = title,
    description = description,
    startDate = startDate,
    startTime = startTime,
    endDate = endDate,
    endTime = endTime,
    optionalLink = optionalLink,
    category = CalendarEventCategory.entries.find { it.name == category } ?: CalendarEventCategory.PERSONAL,
    color = CalendarEventColor.entries.find { it.name == colorKey } ?: CalendarEventColor.PERIWINKLE,
    reminderEnabled = reminderEnabled,
    reminderMinutesBefore = reminderMinutesBefore,
    reminderSchedulingMode = ReminderSchedulingMode.entries.find { it.name == reminderSchedulingMode }
        ?: ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun CalendarEvent.toEntity(): CalendarEventEntity = CalendarEventEntity(
    id = id,
    title = title,
    description = description,
    startDate = startDate,
    startTime = startTime,
    endDate = endDate,
    endTime = endTime,
    optionalLink = optionalLink,
    category = category.name,
    colorKey = color.name,
    reminderEnabled = reminderEnabled,
    reminderMinutesBefore = reminderMinutesBefore,
    reminderSchedulingMode = reminderSchedulingMode.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
