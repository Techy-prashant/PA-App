package `in`.prashant.paapp.core.common

import `in`.prashant.paapp.core.data.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TaskDateTimeUtilsTest {

    private val today = LocalDate.of(2026, 12, 27)
    private val now = LocalTime.of(14, 0)

    @Test
    fun isTaskOverdue_evaluatesDateTimeAndCompletionCorrectly() {
        assertTrue(
            TaskDateTimeUtils.isTaskOverdue(
                task = sampleTask(date = today.minusDays(1), time = null, completed = false),
                referenceDate = today,
                referenceTime = now,
            ),
        )
        assertFalse(
            TaskDateTimeUtils.isTaskOverdue(
                task = sampleTask(date = today.minusDays(1), time = null, completed = true),
                referenceDate = today,
                referenceTime = now,
            ),
        )
        assertTrue(
            TaskDateTimeUtils.isTaskOverdue(
                task = sampleTask(date = today, time = LocalTime.of(13, 59), completed = false),
                referenceDate = today,
                referenceTime = now,
            ),
        )
        assertFalse(
            TaskDateTimeUtils.isTaskOverdue(
                task = sampleTask(date = today, time = LocalTime.of(15, 0), completed = false),
                referenceDate = today,
                referenceTime = now,
            ),
        )
        assertFalse(
            TaskDateTimeUtils.isTaskOverdue(
                task = sampleTask(date = today, time = null, completed = false),
                referenceDate = today,
                referenceTime = now,
            ),
        )
        assertFalse(
            TaskDateTimeUtils.isTaskOverdue(
                task = sampleTask(date = today.plusDays(1), time = LocalTime.of(8, 0), completed = false),
                referenceDate = today,
                referenceTime = now,
            ),
        )
    }

    @Test
    fun formatDueDate_formatsRelativeAndCalendarDates() {
        assertEquals("Today", TaskDateTimeUtils.formatDueDate(today, today))
        assertEquals("Tomorrow", TaskDateTimeUtils.formatDueDate(today.plusDays(1), today))
        assertEquals("Yesterday", TaskDateTimeUtils.formatDueDate(today.minusDays(1), today))
    }

    @Test
    fun formatDueTime_formats24HourAnd12Hour() {
        val afternoon = LocalTime.of(15, 5)
        assertEquals("15:05", TaskDateTimeUtils.formatDueTime(afternoon, is24Hour = true))
        assertTrue(TaskDateTimeUtils.formatDueTime(afternoon, is24Hour = false).contains("3:05"))
    }

    private fun sampleTask(
        date: LocalDate,
        time: LocalTime?,
        completed: Boolean,
    ) = Task(
        id = 1L,
        title = "Sample",
        scheduledDate = date,
        scheduledTime = time,
        isCompleted = completed,
        createdAt = 100L,
        updatedAt = 100L,
    )
}
