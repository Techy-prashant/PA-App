package `in`.prashant.paapp.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class RecurrenceEngineTest {

    private fun recurringTask(
        id: Long = 1L,
        title: String = "Deep work",
        startDate: LocalDate,
        endDate: LocalDate? = null,
        time: LocalTime? = LocalTime.of(9, 0),
        weekdays: Set<DayOfWeek>,
    ): Task = Task(
        id = id,
        title = title,
        scheduledDate = startDate,
        scheduledTime = time,
        createdAt = 1_000L,
        updatedAt = 1_000L,
        repeatType = RepeatType.WEEKLY,
        recurrenceWeekdays = weekdays,
        recurrenceStartDate = startDate,
        recurrenceEndDate = endDate,
    )

    @Test
    fun expandSingleWeekday_generatesWeeklyDatesStrictlyInRange() {
        val start = LocalDate.of(2026, 12, 2) // Wednesday
        val task = recurringTask(startDate = start, weekdays = setOf(DayOfWeek.WEDNESDAY))

        val items = RecurrenceEngine.expandSchedule(
            tasks = listOf(task),
            occurrences = emptyList(),
            rangeStart = LocalDate.of(2026, 12, 1),
            rangeEnd = LocalDate.of(2026, 12, 25),
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 2),
                LocalDate.of(2026, 12, 9),
                LocalDate.of(2026, 12, 16),
                LocalDate.of(2026, 12, 23),
            ),
            items.map { it.effectiveDate },
        )
    }

    @Test
    fun expandMultipleWeekdays_respectsStartEndAndYearBoundary() {
        // 2026-12-28 is Monday; crosses into Jan 2027 and stops at endDate 2027-01-04
        val start = LocalDate.of(2026, 12, 28)
        val end = LocalDate.of(2027, 1, 4)
        val task = recurringTask(
            startDate = start,
            endDate = end,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )

        val items = RecurrenceEngine.expandSchedule(
            tasks = listOf(task),
            occurrences = emptyList(),
            rangeStart = LocalDate.of(2026, 12, 20),
            rangeEnd = LocalDate.of(2027, 1, 15),
        )

        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 28), // Mon
                LocalDate.of(2026, 12, 30), // Wed
                LocalDate.of(2027, 1, 1),   // Fri
                LocalDate.of(2027, 1, 4),   // Mon
            ),
            items.map { it.effectiveDate },
        )
    }

    @Test
    fun expandAcrossLeapYearBoundary_includesFeb29WhenMatchingWeekday() {
        // 2024-02-29 is Thursday; 2028-02-29 is Tuesday
        val leap2024 = recurringTask(
            id = 10L,
            startDate = LocalDate.of(2024, 2, 15),
            weekdays = setOf(DayOfWeek.THURSDAY),
        )
        val items2024 = RecurrenceEngine.expandSchedule(
            tasks = listOf(leap2024),
            occurrences = emptyList(),
            rangeStart = LocalDate.of(2024, 2, 22),
            rangeEnd = LocalDate.of(2024, 3, 7),
        )
        assertEquals(
            listOf(
                LocalDate.of(2024, 2, 22),
                LocalDate.of(2024, 2, 29),
                LocalDate.of(2024, 3, 7),
            ),
            items2024.map { it.effectiveDate },
        )

        val leap2028 = recurringTask(
            id = 11L,
            startDate = LocalDate.of(2028, 2, 22),
            weekdays = setOf(DayOfWeek.TUESDAY),
        )
        val items2028 = RecurrenceEngine.expandSchedule(
            tasks = listOf(leap2028),
            occurrences = emptyList(),
            rangeStart = LocalDate.of(2028, 2, 28),
            rangeEnd = LocalDate.of(2028, 3, 2),
        )
        assertEquals(listOf(LocalDate.of(2028, 2, 29)), items2028.map { it.effectiveDate })
    }

    @Test
    fun expandOutOfRangeRange_returnsEmptyAndChronologicalOrderPutsTimedFirst() {
        val start = LocalDate.of(2026, 12, 28)
        val timedLate = recurringTask(
            id = 1L,
            title = "Evening stretch",
            startDate = start,
            time = LocalTime.of(19, 30),
            weekdays = setOf(DayOfWeek.MONDAY),
        )
        val untimed = recurringTask(
            id = 2L,
            title = "Laundry",
            startDate = start,
            time = null,
            weekdays = setOf(DayOfWeek.MONDAY),
        )
        val timedEarly = recurringTask(
            id = 3L,
            title = "Morning run",
            startDate = start,
            time = LocalTime.of(6, 45),
            weekdays = setOf(DayOfWeek.MONDAY),
        )

        val emptyBeforeStart = RecurrenceEngine.expandSchedule(
            tasks = listOf(timedEarly),
            occurrences = emptyList(),
            rangeStart = LocalDate.of(2026, 12, 1),
            rangeEnd = LocalDate.of(2026, 12, 27),
        )
        assertTrue(emptyBeforeStart.isEmpty())

        val sameDay = RecurrenceEngine.expandSchedule(
            tasks = listOf(timedLate, untimed, timedEarly),
            occurrences = emptyList(),
            rangeStart = start,
            rangeEnd = start,
        )
        assertEquals(listOf("Morning run", "Evening stretch", "Laundry"), sameDay.map { it.title })
    }

    @Test
    fun occurrenceStates_completeSkipRescheduleAndStopPreserveIndependence() {
        val start = LocalDate.of(2026, 12, 28) // Mon
        val task = recurringTask(
            id = 5L,
            title = "Standup",
            startDate = start,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )

        // Complete Mon Dec 28, Skip Wed Dec 30, Reschedule Fri Jan 1 -> Sat Jan 2 at 11:30
        val occurrences = listOf(
            TaskOccurrence(
                taskId = 5L,
                originalDate = LocalDate.of(2026, 12, 28),
                status = OccurrenceStatus.COMPLETED,
                updatedAt = 2_000L,
            ),
            TaskOccurrence(
                taskId = 5L,
                originalDate = LocalDate.of(2026, 12, 30),
                status = OccurrenceStatus.SKIPPED,
                updatedAt = 3_000L,
            ),
            TaskOccurrence(
                taskId = 5L,
                originalDate = LocalDate.of(2027, 1, 1),
                status = OccurrenceStatus.PENDING,
                rescheduledDate = LocalDate.of(2027, 1, 2),
                rescheduledTime = LocalTime.of(11, 30),
                updatedAt = 4_000L,
            ),
        )

        val expanded = RecurrenceEngine.expandSchedule(
            tasks = listOf(task),
            occurrences = occurrences,
            rangeStart = LocalDate.of(2026, 12, 28),
            rangeEnd = LocalDate.of(2027, 1, 4),
        )

        val mon = expanded.first { it.originalDate == LocalDate.of(2026, 12, 28) }
        val wed = expanded.first { it.originalDate == LocalDate.of(2026, 12, 30) }
        val movedFri = expanded.first { it.originalDate == LocalDate.of(2027, 1, 1) }
        val monNext = expanded.first { it.originalDate == LocalDate.of(2027, 1, 4) }

        assertEquals(OccurrenceStatus.COMPLETED, mon.status)
        assertEquals(OccurrenceStatus.SKIPPED, wed.status)
        assertFalse(RecurrenceEngine.isItemOverdue(wed, LocalDate.of(2027, 1, 3), LocalTime.NOON))
        assertEquals(LocalDate.of(2027, 1, 2), movedFri.effectiveDate)
        assertEquals(LocalTime.of(11, 30), movedFri.effectiveTime)
        assertTrue(movedFri.isRescheduled)
        assertEquals(OccurrenceStatus.PENDING, monNext.status)

        // Nothing should remain effectively scheduled on Fri Jan 1
        assertTrue(expanded.none { it.effectiveDate == LocalDate.of(2027, 1, 1) })

        // Stopping series after Dec 29 removes Jan 4 & untouched future dates while keeping Dec 28 completed history
        val stoppedSeries = task.copy(recurrenceEndDate = LocalDate.of(2026, 12, 29))
        val afterStop = RecurrenceEngine.expandSchedule(
            tasks = listOf(stoppedSeries),
            occurrences = listOf(occurrences.first()),
            rangeStart = LocalDate.of(2026, 12, 28),
            rangeEnd = LocalDate.of(2027, 1, 10),
        )
        assertEquals(listOf(LocalDate.of(2026, 12, 28)), afterStop.map { it.effectiveDate })
        assertEquals(OccurrenceStatus.COMPLETED, afterStop.single().status)
    }
}
