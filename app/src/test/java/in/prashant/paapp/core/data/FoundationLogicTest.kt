package `in`.prashant.paapp.core.data

import `in`.prashant.paapp.core.common.QuickCreateOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class FoundationLogicTest {

    @Test
    fun buildWeekStrip_returnsSevenConsecutiveDaysStartingMonday() {
        val repository = FoundationShellRepository()
        val reference = LocalDate.of(2026, 12, 27) // Sunday
        val strip = repository.buildWeekStrip(reference)

        assertEquals(7, strip.size)
        assertEquals(DayOfWeek.MONDAY, strip.first().date.dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, strip.last().date.dayOfWeek)
        assertEquals(1, strip.count { it.isToday })
        assertTrue(strip.last().isToday)
    }

    @Test
    fun initialActivityState_isEmpty() {
        val repository = FoundationShellRepository()
        assertTrue(repository.getInitialActivityRecords().isEmpty())
    }

    @Test
    fun quickCreateOptions_exposeAllFourIntendedTypes() {
        val options = QuickCreateOption.entries
        assertEquals(4, options.size)
        assertEquals(
            listOf("Task", "Gentle Reminder", "Focus Alarm", "Activity Session"),
            options.map { it.title },
        )
        assertTrue(options.all { it.subtitle.isNotBlank() && it.tag.isNotBlank() })
    }
}
