package `in`.prashant.paapp.core.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.data.model.FocusSession
import `in`.prashant.paapp.core.data.model.FocusSessionStatus
import `in`.prashant.paapp.core.data.model.Habit
import `in`.prashant.paapp.core.data.model.HabitCategory
import `in`.prashant.paapp.core.data.model.HabitCompletion
import `in`.prashant.paapp.core.data.model.HabitFrequency
import `in`.prashant.paapp.core.data.model.RecurrenceBitmask
import java.time.LocalDate

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val category: String = HabitCategory.CUSTOM.name,
    @ColumnInfo(name = "frequency_type")
    val frequencyType: String = HabitFrequency.DAILY.name,
    @ColumnInfo(name = "target_weekdays_mask")
    val targetWeekdaysMask: Int = 127,
    @ColumnInfo(name = "target_per_week")
    val targetPerWeek: Int = 7,
    @ColumnInfo(name = "color_key")
    val colorKey: String = CalendarEventColor.TEAL.name,
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = 0L,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "habit_completions",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habit_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["habit_id", "local_date"], unique = true),
        Index(value = ["local_date"]),
    ],
)
data class HabitCompletionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "habit_id")
    val habitId: Long,
    @ColumnInfo(name = "local_date")
    val localDate: LocalDate,
    @ColumnInfo(name = "completed_at")
    val completedAt: Long,
)

@Entity(
    tableName = "focus_sessions",
    indices = [
        Index(value = ["local_date"]),
        Index(value = ["status"]),
    ],
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    @ColumnInfo(name = "target_duration_minutes")
    val targetDurationMinutes: Int,
    @ColumnInfo(name = "actual_duration_millis")
    val actualDurationMillis: Long = 0L,
    @ColumnInfo(name = "linked_event_id")
    val linkedEventId: Long? = null,
    @ColumnInfo(name = "started_at_millis")
    val startedAtMillis: Long,
    @ColumnInfo(name = "ended_at_millis")
    val endedAtMillis: Long? = null,
    @ColumnInfo(name = "local_date")
    val localDate: LocalDate,
    val status: String = FocusSessionStatus.ACTIVE.name,
)

fun HabitEntity.toModel(): Habit = Habit(
    id = id,
    title = title,
    category = HabitCategory.entries.find { it.name == category } ?: HabitCategory.CUSTOM,
    frequency = HabitFrequency.entries.find { it.name == frequencyType } ?: HabitFrequency.DAILY,
    targetWeekdays = RecurrenceBitmask.decode(targetWeekdaysMask),
    targetPerWeek = targetPerWeek,
    colorKey = CalendarEventColor.entries.find { it.name == colorKey } ?: CalendarEventColor.TEAL,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Habit.toEntity(): HabitEntity = HabitEntity(
    id = id,
    title = title,
    category = category.name,
    frequencyType = frequency.name,
    targetWeekdaysMask = RecurrenceBitmask.encode(targetWeekdays),
    targetPerWeek = targetPerWeek,
    colorKey = colorKey.name,
    isArchived = isArchived,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun HabitCompletionEntity.toModel(): HabitCompletion = HabitCompletion(
    id = id,
    habitId = habitId,
    localDate = localDate,
    completedAtMillis = completedAt,
)

fun HabitCompletion.toEntity(): HabitCompletionEntity = HabitCompletionEntity(
    id = id,
    habitId = habitId,
    localDate = localDate,
    completedAt = completedAtMillis,
)

fun FocusSessionEntity.toModel(): FocusSession = FocusSession(
    id = id,
    label = label,
    targetDurationMinutes = targetDurationMinutes,
    actualDurationMillis = actualDurationMillis,
    linkedEventId = linkedEventId,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    localDate = localDate,
    status = FocusSessionStatus.entries.find { it.name == status } ?: FocusSessionStatus.COMPLETED,
)

fun FocusSession.toEntity(): FocusSessionEntity = FocusSessionEntity(
    id = id,
    label = label,
    targetDurationMinutes = targetDurationMinutes,
    actualDurationMillis = actualDurationMillis,
    linkedEventId = linkedEventId,
    startedAtMillis = startedAtMillis,
    endedAtMillis = endedAtMillis,
    localDate = localDate,
    status = status.name,
)
