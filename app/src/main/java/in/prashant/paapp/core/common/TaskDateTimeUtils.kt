package `in`.prashant.paapp.core.common

import `in`.prashant.paapp.core.data.model.Task
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object TaskDateTimeUtils {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    private val time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
    private val time12Formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

    fun isTaskOverdue(
        task: Task,
        referenceDate: LocalDate,
        referenceTime: LocalTime,
    ): Boolean {
        if (task.isCompleted) return false
        if (task.scheduledDate.isBefore(referenceDate)) return true
        val time = task.scheduledTime ?: return false
        return task.scheduledDate == referenceDate && time.isBefore(referenceTime)
    }

    fun formatDueDate(date: LocalDate, referenceDate: LocalDate): String = when (date) {
        referenceDate -> "Today"
        referenceDate.plusDays(1) -> "Tomorrow"
        referenceDate.minusDays(1) -> "Yesterday"
        else -> {
            if (date.year == referenceDate.year) {
                date.format(shortDateFormatter)
            } else {
                date.format(fullDateFormatter)
            }
        }
    }

    fun formatDueTime(time: LocalTime, is24Hour: Boolean): String {
        val formatter = if (is24Hour) time24Formatter else time12Formatter
        return time.format(formatter)
    }
}
