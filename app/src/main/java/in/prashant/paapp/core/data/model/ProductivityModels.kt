package `in`.prashant.paapp.core.data.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

enum class HabitFrequency {
    DAILY,
    WEEKLY,
}

enum class HabitCategory(val label: String) {
    STUDY("Studying"),
    READING("Reading"),
    EXERCISE("Exercise"),
    SLEEP("Sleep routine"),
    HYDRATION("Water"),
    PLANNING("Daily planning"),
    CUSTOM("Habit"),
}

data class Habit(
    val id: Long = 0L,
    val title: String,
    val category: HabitCategory = HabitCategory.CUSTOM,
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val targetWeekdays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val targetPerWeek: Int = 7,
    val colorKey: CalendarEventColor = CalendarEventColor.TEAL,
    val isArchived: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class HabitCompletion(
    val id: Long = 0L,
    val habitId: Long,
    val localDate: LocalDate,
    val completedAtMillis: Long,
)

data class HabitWithStats(
    val habit: Habit,
    val isCompletedOnDate: Boolean,
    val currentStreakDays: Int,
    val completedThisWeek: Int,
    val targetThisWeek: Int,
)

enum class FocusSessionStatus {
    ACTIVE,
    COMPLETED,
    CANCELLED,
}

data class FocusSession(
    val id: Long = 0L,
    val label: String,
    val targetDurationMinutes: Int,
    val actualDurationMillis: Long = 0L,
    val linkedEventId: Long? = null,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null,
    val localDate: LocalDate,
    val status: FocusSessionStatus = FocusSessionStatus.ACTIVE,
) {
    companion object {
        val DURATION_PRESETS_MINUTES = listOf(15, 25, 45, 60)
    }
}

data class WeeklyInsights(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalAutoSteps: Int,
    val estimatedStepDistanceKm: Double,
    val gpsActivityDistanceKm: Double,
    val gpsSessionCount: Int,
    val focusMinutesTotal: Int,
    val focusSessionCount: Int,
    val completedTasksCount: Int,
    val plannedTasksCount: Int,
    val calendarEventsCount: Int,
    val habitCompletionsCount: Int,
    val habitTargetsCount: Int,
)

object HabitStatsCalculator {

    fun isDueOnDate(habit: Habit, date: LocalDate): Boolean = when (habit.frequency) {
        HabitFrequency.DAILY -> true
        HabitFrequency.WEEKLY -> habit.targetWeekdays.isEmpty() || date.dayOfWeek in habit.targetWeekdays
    }

    fun computeStreak(
        habit: Habit,
        completedDates: Set<LocalDate>,
        referenceDate: LocalDate,
    ): Int {
        if (completedDates.isEmpty()) return 0
        var cursor = referenceDate
        var streak = 0
        var guard = 0
        while (guard < 366) {
            guard++
            if (isDueOnDate(habit, cursor)) {
                if (cursor in completedDates) {
                    streak++
                } else if (cursor == referenceDate) {
                    // Grace: if today isn't done yet, continue counting streak from previous due day
                } else {
                    break
                }
            }
            cursor = cursor.minusDays(1L)
        }
        return streak
    }

    fun buildHabitStats(
        habits: List<Habit>,
        completions: List<HabitCompletion>,
        referenceDate: LocalDate,
    ): List<HabitWithStats> {
        val (weekStart, weekEnd) = ActivityMetricsCalculator.weekBounds(referenceDate)
        val byHabit = completions.groupBy { it.habitId }
        return habits.filter { !it.isArchived }.map { habit ->
            val dates = byHabit[habit.id].orEmpty().map { it.localDate }.toSet()
            val thisWeekCount = dates.count { !it.isBefore(weekStart) && !it.isAfter(weekEnd) }
            val weeklyTarget = when (habit.frequency) {
                HabitFrequency.DAILY -> 7
                HabitFrequency.WEEKLY -> habit.targetPerWeek.coerceIn(1, 7)
            }
            HabitWithStats(
                habit = habit,
                isCompletedOnDate = referenceDate in dates,
                currentStreakDays = computeStreak(habit, dates, referenceDate),
                completedThisWeek = thisWeekCount,
                targetThisWeek = weeklyTarget,
            )
        }
    }
}

object WeeklyInsightsCalculator {

    fun calculate(
        endDate: LocalDate,
        dailySteps: List<DailyStepAggregate>,
        strideLengthMeters: Float,
        gpsSessions: List<ActivitySession>,
        focusSessions: List<FocusSession>,
        tasks: List<Task>,
        occurrences: List<TaskOccurrence>,
        calendarEvents: List<CalendarEvent>,
        habits: List<Habit>,
        habitCompletions: List<HabitCompletion>,
    ): WeeklyInsights {
        val startDate = endDate.minusDays(6L)

        val stepsInWindow = dailySteps.filter {
            !it.localDate.isBefore(startDate) && !it.localDate.isAfter(endDate)
        }
        val totalAutoSteps = stepsInWindow.sumOf { it.totalSteps }
        val estStepDistKm = FitnessMetricsCalculator.estimateDistanceKm(totalAutoSteps, strideLengthMeters)

        val gpsCompleted = gpsSessions.filter {
            it.status == ActivitySessionStatus.COMPLETED &&
                !it.localDate.isBefore(startDate) && !it.localDate.isAfter(endDate)
        }
        val gpsDistKm = gpsCompleted.sumOf { it.distanceKm }

        val focusCompleted = focusSessions.filter {
            it.status == FocusSessionStatus.COMPLETED &&
                !it.localDate.isBefore(startDate) && !it.localDate.isAfter(endDate)
        }
        val focusMinutes = (focusCompleted.sumOf { it.actualDurationMillis } / 60_000L).toInt()

        val expandedTasks = RecurrenceEngine.expandSchedule(
            tasks = tasks,
            occurrences = occurrences,
            rangeStart = startDate,
            rangeEnd = endDate,
        ).filter { !it.isSkipped }

        val eventsInWindow = CalendarOverlapLayoutEngine.eventsInRange(
            events = calendarEvents,
            rangeStart = startDate,
            rangeEnd = endDate,
        )

        val activeHabits = habits.filter { !it.isArchived }
        var habitTargets = 0
        activeHabits.forEach { habit ->
            var d = startDate
            while (!d.isAfter(endDate)) {
                if (HabitStatsCalculator.isDueOnDate(habit, d)) habitTargets++
                d = d.plusDays(1L)
            }
        }
        val habitDone = habitCompletions.count {
            val h = activeHabits.find { a -> a.id == it.habitId }
            h != null && !it.localDate.isBefore(startDate) && !it.localDate.isAfter(endDate)
        }

        return WeeklyInsights(
            startDate = startDate,
            endDate = endDate,
            totalAutoSteps = totalAutoSteps,
            estimatedStepDistanceKm = estStepDistKm,
            gpsActivityDistanceKm = gpsDistKm,
            gpsSessionCount = gpsCompleted.size,
            focusMinutesTotal = focusMinutes,
            focusSessionCount = focusCompleted.size,
            completedTasksCount = expandedTasks.count { it.isCompleted },
            plannedTasksCount = expandedTasks.size,
            calendarEventsCount = eventsInWindow.size,
            habitCompletionsCount = habitDone,
            habitTargetsCount = habitTargets,
        )
    }
}

data class FreeTimeSlot(
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
) {
    val durationMinutes: Long
        get() = Duration.between(startTime, endTime).toMinutes().coerceAtLeast(0L)
}

/**
 * Computes free calendar intervals within the user's waking window (default 07:00–22:00).
 */
object CalendarAvailabilityCalculator {

    fun findFreeSlots(
        date: LocalDate,
        events: List<CalendarEvent>,
        dayStart: LocalTime = LocalTime.of(7, 0),
        dayEnd: LocalTime = LocalTime.of(22, 0),
        minSlotMinutes: Long = 15L,
    ): List<FreeTimeSlot> {
        val windowStartMin = dayStart.hour * 60 + dayStart.minute
        val windowEndMin = dayEnd.hour * 60 + dayEnd.minute
        if (windowEndMin <= windowStartMin) return emptyList()

        val busyIntervals = events
            .filter { it.occursOn(date) }
            .mapNotNull { ev ->
                val rawStart = if (ev.startDate.isBefore(date)) 0 else ev.startTime.hour * 60 + ev.startTime.minute
                val rawEnd = if (ev.endDate.isAfter(date)) 1440 else ev.endTime.hour * 60 + ev.endTime.minute
                val s = max(rawStart, windowStartMin)
                val e = min(rawEnd, windowEndMin)
                if (e > s) s to e else null
            }
            .sortedBy { it.first }

        // Merge overlapping busy intervals
        val merged = mutableListOf<Pair<Int, Int>>()
        for (interval in busyIntervals) {
            if (merged.isEmpty() || interval.first > merged.last().second) {
                merged.add(interval)
            } else {
                val last = merged.removeAt(merged.lastIndex)
                merged.add(last.first to max(last.second, interval.second))
            }
        }

        val freeSlots = mutableListOf<FreeTimeSlot>()
        var cursor = windowStartMin
        for ((busyStart, busyEnd) in merged) {
            if (busyStart - cursor >= minSlotMinutes) {
                freeSlots.add(
                    FreeTimeSlot(
                        date = date,
                        startTime = LocalTime.of(cursor / 60, cursor % 60),
                        endTime = LocalTime.of(busyStart / 60, busyStart % 60),
                    ),
                )
            }
            cursor = max(cursor, busyEnd)
        }
        if (windowEndMin - cursor >= minSlotMinutes) {
            freeSlots.add(
                FreeTimeSlot(
                    date = date,
                    startTime = LocalTime.of(cursor / 60, cursor % 60),
                    endTime = LocalTime.of(windowEndMin / 60, windowEndMin % 60),
                ),
            )
        }
        return freeSlots
    }

    fun formatTotalFreeTime(slots: List<FreeTimeSlot>): String {
        val totalMin = slots.sumOf { it.durationMinutes }
        val h = totalMin / 60L
        val m = totalMin % 60L
        return when {
            h > 0L && m > 0L -> "${h}h ${m}m"
            h > 0L -> "${h}h"
            else -> "${m}m"
        }
    }
}
