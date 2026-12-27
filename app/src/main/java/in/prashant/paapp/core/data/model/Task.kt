package `in`.prashant.paapp.core.data.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class RepeatType {
    NONE,
    WEEKLY,
}

enum class OccurrenceStatus {
    PENDING,
    COMPLETED,
    SKIPPED,
}

object RecurrenceBitmask {
    fun encode(days: Set<DayOfWeek>): Int {
        var mask = 0
        days.forEach { day ->
            mask = mask or (1 shl (day.value - 1))
        }
        return mask
    }

    fun decode(mask: Int): Set<DayOfWeek> {
        if (mask == 0) return emptySet()
        return DayOfWeek.entries.filter { day ->
            (mask and (1 shl (day.value - 1))) != 0
        }.toSet()
    }
}

data class Task(
    val id: Long = 0L,
    val title: String,
    val description: String? = null,
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime? = null,
    val isCompleted: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val repeatType: RepeatType = RepeatType.NONE,
    val recurrenceWeekdays: Set<DayOfWeek> = emptySet(),
    val recurrenceStartDate: LocalDate = scheduledDate,
    val recurrenceEndDate: LocalDate? = null,
) {
    val isRecurring: Boolean
        get() = repeatType == RepeatType.WEEKLY && recurrenceWeekdays.isNotEmpty()
}

data class TaskOccurrence(
    val id: Long = 0L,
    val taskId: Long,
    val originalDate: LocalDate,
    val status: OccurrenceStatus = OccurrenceStatus.PENDING,
    val rescheduledDate: LocalDate? = null,
    val rescheduledTime: LocalTime? = null,
    val updatedAt: Long,
)

data class ScheduledTaskItem(
    val seriesId: Long,
    val originalDate: LocalDate,
    val effectiveDate: LocalDate,
    val effectiveTime: LocalTime?,
    val title: String,
    val description: String?,
    val status: OccurrenceStatus,
    val isRecurring: Boolean,
    val isRescheduled: Boolean,
    val recurrenceWeekdays: Set<DayOfWeek>,
    val recurrenceStartDate: LocalDate,
    val recurrenceEndDate: LocalDate?,
    val updatedAt: Long,
    val sourceTask: Task,
) {
    val isCompleted: Boolean get() = status == OccurrenceStatus.COMPLETED
    val isSkipped: Boolean get() = status == OccurrenceStatus.SKIPPED
    val isActivePending: Boolean get() = status == OccurrenceStatus.PENDING
    val stableKey: String get() = "${seriesId}_${originalDate}"
}
