package `in`.prashant.paapp.core.data

import `in`.prashant.paapp.core.common.QuickCreateOption
import `in`.prashant.paapp.core.common.ThemeStateHolder
import `in`.prashant.paapp.core.design.ThemeMode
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
    fun initialPlannerAndActivityStates_areEmpty() {
        val repository = FoundationShellRepository()
        assertTrue(repository.getInitialPlannerItems().isEmpty())
        assertTrue(repository.getInitialActivityRecords().isEmpty())
    }

    @Test
    fun themeStateHolder_updatesSelectedThemeMode() {
        val holder = ThemeStateHolder()
        assertEquals(ThemeMode.SYSTEM, holder.themeMode.value)

        holder.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, holder.themeMode.value)

        holder.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, holder.themeMode.value)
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
