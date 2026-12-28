package `in`.prashant.paapp.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class CalendarOverlapLayoutEngineTest {

    private val day = LocalDate.of(2026, 12, 28)

    private fun event(
        id: Long,
        title: String,
        startHour: Int,
        startMin: Int,
        endHour: Int,
        endMin: Int,
        startDate: LocalDate = day,
        endDate: LocalDate = day,
        color: CalendarEventColor = CalendarEventColor.PERIWINKLE,
    ) = CalendarEvent(
        id = id,
        title = title,
        startDate = startDate,
        startTime = LocalTime.of(startHour, startMin),
        endDate = endDate,
        endTime = LocalTime.of(endHour, endMin),
        color = color,
    )

    @Test
    fun overlappingEvents_receiveDistinctColumnsWithoutDataLoss() {
        val walk = event(1, "Walking", 19, 0, 20, 0, color = CalendarEventColor.TEAL)
        val study = event(2, "Studying", 19, 30, 20, 30, color = CalendarEventColor.PERIWINKLE)

        val laidOut = CalendarOverlapLayoutEngine.layoutForDay(listOf(walk, study), day)

        assertEquals(2, laidOut.size)
        val walkBlock = laidOut.first { it.event.id == 1L }
        val studyBlock = laidOut.first { it.event.id == 2L }
        assertEquals(2, walkBlock.totalColumns)
        assertEquals(2, studyBlock.totalColumns)
        assertEquals(0, walkBlock.columnIndex)
        assertEquals(1, studyBlock.columnIndex)
        assertEquals(LocalTime.of(19, 0), walkBlock.event.startTime)
        assertEquals(LocalTime.of(20, 0), walkBlock.event.endTime)
        assertEquals(LocalTime.of(19, 30), studyBlock.event.startTime)
        assertEquals(LocalTime.of(20, 30), studyBlock.event.endTime)
    }

    @Test
    fun adjacentEvents_doNotSplitColumns() {
        val first = event(1, "Walk", 18, 0, 19, 0)
        val second = event(2, "Dinner", 19, 0, 20, 0)

        val laidOut = CalendarOverlapLayoutEngine.layoutForDay(listOf(first, second), day)

        assertEquals(2, laidOut.size)
        laidOut.forEach { block ->
            assertEquals(1, block.totalColumns)
            assertEquals(0, block.columnIndex)
        }
    }

    @Test
    fun threeConcurrentEvents_packIntoMinimalColumns() {
        val a = event(1, "A", 10, 0, 12, 0)
        val b = event(2, "B", 10, 30, 11, 15)
        val c = event(3, "C", 11, 0, 12, 30)

        val laidOut = CalendarOverlapLayoutEngine.layoutForDay(listOf(a, b, c), day)

        assertEquals(3, laidOut.size)
        assertTrue(laidOut.all { it.totalColumns == 3 })
        assertEquals(setOf(0, 1, 2), laidOut.map { it.columnIndex }.toSet())
    }

    @Test
    fun nonOverlappingThirdEvent_reusesColumnInCluster() {
        val longBlock = event(1, "Deep Work", 9, 0, 12, 0)
        val morning = event(2, "Standup", 9, 15, 9, 45)
        val lateMorning = event(3, "Sync", 10, 0, 10, 45)

        val laidOut = CalendarOverlapLayoutEngine.layoutForDay(listOf(longBlock, morning, lateMorning), day)

        assertTrue(laidOut.all { it.totalColumns == 2 })
        val byId = laidOut.associateBy { it.event.id }
        assertEquals(0, byId[1L]!!.columnIndex)
        assertEquals(1, byId[2L]!!.columnIndex)
        assertEquals(1, byId[3L]!!.columnIndex)
    }

    @Test
    fun multiDayEvent_clipsCleanlyToQueriedDay() {
        val trip = event(
            id = 9,
            title = "Trip",
            startHour = 21,
            startMin = 0,
            endHour = 9,
            endMin = 30,
            startDate = day.minusDays(1),
            endDate = day.plusDays(1),
        )

        val laidOut = CalendarOverlapLayoutEngine.layoutForDay(listOf(trip), day)

        assertEquals(1, laidOut.size)
        val block = laidOut.single()
        assertEquals(0, block.startMinutesOfDay)
        assertEquals(CalendarOverlapLayoutEngine.MINUTES_PER_DAY, block.endMinutesOfDay)
        assertTrue(block.isContinuationFromPreviousDay)
        assertTrue(block.continuesToNextDay)
    }

    @Test
    fun reminderTriggerEpoch_respectsLeadMinutes() {
        val ev = event(1, "Meeting", 10, 0, 11, 0).copy(
            reminderEnabled = true,
            reminderMinutesBefore = 15,
        )
        val zone = ZoneId.of("Asia/Kolkata")
        val trigger = ev.reminderTriggerEpochMillis(zone)
        val expected = day.atTime(9, 45).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, trigger)
        assertFalse(ev.copy(reminderEnabled = false).reminderTriggerEpochMillis(zone) != null)
    }
}
