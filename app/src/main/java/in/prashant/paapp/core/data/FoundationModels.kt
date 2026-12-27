package `in`.prashant.paapp.core.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class DayChipItem(
    val date: LocalDate,
    val dayShort: String,
    val dayNumber: String,
    val isToday: Boolean,
)

data class UpcomingCuePreview(
    val id: String,
    val title: String,
    val timeLabel: String,
    val kindLabel: String,
    val isAlarm: Boolean,
)

data class HomeOverviewSnapshot(
    val greeting: String,
    val dateLabel: String,
    val todayProgressLabel: String,
    val todayProgressFraction: Float,
    val stepsSummary: String,
    val distanceSummary: String,
    val dailyGoalSummary: String,
    val upcomingCues: List<UpcomingCuePreview>,
)

data class PlannerTaskItem(
    val id: String,
    val title: String,
    val timeRange: String,
    val category: String,
    val isAlarm: Boolean,
)

data class ActivityRecordItem(
    val id: String,
    val title: String,
    val summary: String,
    val durationLabel: String,
)

class FoundationShellRepository {

    fun buildWeekStrip(referenceDate: LocalDate = LocalDate.now()): List<DayChipItem> {
        val monday = referenceDate.with(DayOfWeek.MONDAY)
        return (0L..6L).map { offset ->
            val date = monday.plusDays(offset)
            DayChipItem(
                date = date,
                dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                dayNumber = date.dayOfMonth.toString(),
                isToday = date == referenceDate,
            )
        }
    }

    fun getHomeOverview(referenceDate: LocalDate = LocalDate.now()): HomeOverviewSnapshot {
        val dayName = referenceDate.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val monthName = referenceDate.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        return HomeOverviewSnapshot(
            greeting = "Good day",
            dateLabel = "$dayName, $monthName ${referenceDate.dayOfMonth}",
            todayProgressLabel = "0 of 0 scheduled items completed",
            todayProgressFraction = 0f,
            stepsSummary = "—",
            distanceSummary = "—",
            dailyGoalSummary = "Daily step & movement tracking will connect in the Activity phase.",
            upcomingCues = emptyList(),
        )
    }

    fun getInitialPlannerItems(): List<PlannerTaskItem> = emptyList()

    fun getInitialActivityRecords(): List<ActivityRecordItem> = emptyList()
}
