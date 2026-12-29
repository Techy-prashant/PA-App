package `in`.prashant.paapp.core.data.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ProductivityModelsTest {

    private val today = LocalDate.of(2026, 12, 29)

    @Test
    fun habitStreak_countsConsecutiveDaysWithTodayGrace() {
        val habit = Habit(id = 1, title = "Reading", frequency = HabitFrequency.DAILY)
        val completions = listOf(
            HabitCompletion(habitId = 1, localDate = today.minusDays(1), completedAtMillis = 1),
            HabitCompletion(habitId = 1, localDate = today.minusDays(2), completedAtMillis = 2),
            HabitCompletion(habitId = 1, localDate = today.minusDays(3), completedAtMillis = 3),
        )
        val stats = HabitStatsCalculator.buildHabitStats(listOf(habit), completions, today)
        assertEquals(1, stats.size)
        assertEquals(3, stats.first().currentStreakDays)
        assertEquals(false, stats.first().isCompletedOnDate)
    }

    @Test
    fun calendarAvailability_mergesOverlapsAndFindsFreeSlots() {
        val events = listOf(
            CalendarEvent(
                id = 1,
                title = "Standup",
                startDate = today,
                startTime = LocalTime.of(9, 0),
                endDate = today,
                endTime = LocalTime.of(10, 0),
            ),
            CalendarEvent(
                id = 2,
                title = "Overlap sync",
                startDate = today,
                startTime = LocalTime.of(9, 30),
                endDate = today,
                endTime = LocalTime.of(11, 0),
            ),
        )
        val free = CalendarAvailabilityCalculator.findFreeSlots(
            date = today,
            events = events,
            dayStart = LocalTime.of(8, 0),
            dayEnd = LocalTime.of(13, 0),
        )
        assertEquals(2, free.size)
        assertEquals(LocalTime.of(8, 0), free[0].startTime)
        assertEquals(LocalTime.of(9, 0), free[0].endTime)
        assertEquals(LocalTime.of(11, 0), free[1].startTime)
        assertEquals(LocalTime.of(13, 0), free[1].endTime)
        assertEquals("3h", CalendarAvailabilityCalculator.formatTotalFreeTime(free))
    }

    @Test
    fun weeklyInsights_keepsAutoStepsSeparateFromGpsDistance() {
        val insights = WeeklyInsightsCalculator.calculate(
            endDate = today,
            dailySteps = listOf(DailyStepAggregate(localDate = today, totalSteps = 10_000)),
            strideLengthMeters = 0.72f,
            gpsSessions = listOf(
                ActivitySession(
                    id = 1,
                    activityType = ActivityType.RUNNING,
                    status = ActivitySessionStatus.COMPLETED,
                    localDate = today,
                    startedAtMillis = 1000L,
                    activeDurationMillis = 1_800_000L,
                    distanceKm = 3.5,
                ),
            ),
            focusSessions = listOf(
                FocusSession(
                    id = 1,
                    label = "Deep work",
                    targetDurationMinutes = 25,
                    actualDurationMillis = 25 * 60_000L,
                    startedAtMillis = 1000L,
                    localDate = today,
                    status = FocusSessionStatus.COMPLETED,
                ),
            ),
            tasks = emptyList(),
            occurrences = emptyList(),
            calendarEvents = emptyList(),
            habits = emptyList(),
            habitCompletions = emptyList(),
        )
        assertEquals(10_000, insights.totalAutoSteps)
        assertEquals(7.2, insights.estimatedStepDistanceKm, 0.001)
        assertEquals(3.5, insights.gpsActivityDistanceKm, 0.001)
        assertEquals(25, insights.focusMinutesTotal)
    }
}
