package `in`.prashant.paapp.core.data.model

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

enum class CalendarEventCategory(val label: String) {
    PERSONAL("Personal"),
    STUDY("Study"),
    WORK("Work"),
    FITNESS("Fitness"),
    MEETING("Meeting"),
    SOCIAL("Social"),
    OTHER("Other"),
}

enum class CalendarEventColor(
    val label: String,
    val lightHex: Long,
    val darkHex: Long,
    val onLightHex: Long = 0xFFFFFFFF,
    val onDarkHex: Long = 0xFF151412,
) {
    PERIWINKLE("Periwinkle", 0xFF777DE8, 0xFF9297F2, 0xFFFFFFFF, 0xFF151412),
    TEAL("Teal", 0xFF247E78, 0xFF4DB6AE, 0xFFFFFFFF, 0xFF0E2220),
    TANGERINE("Tangerine", 0xFFF16A43, 0xFFFF8A67, 0xFFFFFFFF, 0xFF2E0D04),
    CORAL("Coral", 0xFFC64E49, 0xFFE5736E, 0xFFFFFFFF, 0xFF2E0B0A),
    LIME("Lime", 0xFFB5D23B, 0xFFC8E25A, 0xFF1B1C1E, 0xFF1B1C1E),
    SLATE("Slate", 0xFF5E5C54, 0xFFB8B4A7, 0xFFFFFFFF, 0xFF151412),
}

data class CalendarEvent(
    val id: Long = 0L,
    val title: String,
    val description: String? = null,
    val startDate: LocalDate,
    val startTime: LocalTime,
    val endDate: LocalDate,
    val endTime: LocalTime,
    val optionalLink: String? = null,
    val category: CalendarEventCategory = CalendarEventCategory.PERSONAL,
    val color: CalendarEventColor = CalendarEventColor.PERIWINKLE,
    val reminderEnabled: Boolean = false,
    val reminderMinutesBefore: Int = DEFAULT_REMINDER_MINUTES_BEFORE,
    val reminderSchedulingMode: ReminderSchedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val startDateTime: LocalDateTime
        get() = LocalDateTime.of(startDate, startTime)

    val endDateTime: LocalDateTime
        get() = LocalDateTime.of(endDate, endTime)

    val durationMinutes: Long
        get() = Duration.between(startDateTime, endDateTime).toMinutes().coerceAtLeast(1L)

    fun occursOn(date: LocalDate): Boolean =
        !date.isBefore(startDate) && !date.isAfter(endDate)

    fun reminderTriggerEpochMillis(zoneId: ZoneId): Long? {
        if (!reminderEnabled) return null
        val triggerDateTime = startDateTime.minusMinutes(reminderMinutesBefore.coerceAtLeast(0).toLong())
        return triggerDateTime.atZone(zoneId).toInstant().toEpochMilli()
    }

    companion object {
        const val DEFAULT_REMINDER_MINUTES_BEFORE = 10
        val REMINDER_LEAD_OPTIONS = listOf(0, 5, 10, 15, 30, 60)

        fun formatLeadMinutes(minutes: Int): String = when {
            minutes <= 0 -> "At start"
            minutes < 60 -> "$minutes min before"
            minutes == 60 -> "1 hour before"
            else -> "${minutes / 60}h ${minutes % 60}m before"
        }
    }
}

/**
 * Computed visual placement for a single event on a specific day's timeline.
 * Overlapping events receive distinct column indices within the same cluster totalColumns count,
 * while never modifying or deleting any underlying stored event.
 */
data class PositionedCalendarEvent(
    val event: CalendarEvent,
    val dayDate: LocalDate,
    val startMinutesOfDay: Int,
    val endMinutesOfDay: Int,
    val columnIndex: Int,
    val totalColumns: Int,
    val isContinuationFromPreviousDay: Boolean = false,
    val continuesToNextDay: Boolean = false,
) {
    val durationMinutesOnDay: Int
        get() = (endMinutesOfDay - startMinutesOfDay).coerceAtLeast(MIN_RENDER_MINUTES)

    companion object {
        const val MIN_RENDER_MINUTES = 15
    }
}

/**
 * Deterministic side-by-side column layout engine for Google Calendar-like overlapping blocks.
 * - Adjacent events (end == next start) DO NOT overlap and stay full width.
 * - Overlapping events share a connected cluster and pack greedily into minimal columns.
 * - Multi-day events are clipped cleanly to [0, 1440] for the queried day.
 */
object CalendarOverlapLayoutEngine {

    const val MINUTES_PER_DAY = 24 * 60

    fun layoutForDay(
        events: List<CalendarEvent>,
        day: LocalDate,
    ): List<PositionedCalendarEvent> {
        if (events.isEmpty()) return emptyList()

        data class DaySlice(
            val event: CalendarEvent,
            val startMin: Int,
            val endMin: Int,
            val fromPrev: Boolean,
            val toNext: Boolean,
        )

        val slices = events
            .filter { it.occursOn(day) }
            .mapNotNull { ev ->
                val fromPrev = ev.startDate.isBefore(day)
                val toNext = ev.endDate.isAfter(day)
                val rawStart = if (fromPrev) 0 else ev.startTime.hour * 60 + ev.startTime.minute
                val rawEnd = if (toNext) {
                    MINUTES_PER_DAY
                } else {
                    val endM = ev.endTime.hour * 60 + ev.endTime.minute
                    if (endM == 0 && ev.endDate.isAfter(ev.startDate)) MINUTES_PER_DAY else endM
                }
                if (rawEnd <= rawStart && !toNext && !fromPrev) {
                    // Preserve degenerate 0-minute events with minimal height so they stay visible/editable
                    DaySlice(ev, rawStart, min(MINUTES_PER_DAY, rawStart + PositionedCalendarEvent.MIN_RENDER_MINUTES), fromPrev, toNext)
                } else if (rawEnd > rawStart) {
                    DaySlice(ev, rawStart.coerceIn(0, MINUTES_PER_DAY - 1), rawEnd.coerceIn(1, MINUTES_PER_DAY), fromPrev, toNext)
                } else {
                    null
                }
            }
            .sortedWith(
                compareBy<DaySlice> { it.startMin }
                    .thenByDescending { it.endMin - it.startMin }
                    .thenBy { it.event.id }
                    .thenBy { it.event.title },
            )

        if (slices.isEmpty()) return emptyList()

        val result = mutableListOf<PositionedCalendarEvent>()

        // Partition into connected overlap clusters.
        // Using strict inequality (slice.startMin < clusterEnd) guarantees adjacent events do NOT collide.
        var cluster = mutableListOf<DaySlice>()
        var clusterEnd = -1

        fun flushCluster() {
            if (cluster.isEmpty()) return
            // Greedy interval graph coloring
            val columnEndTimes = mutableListOf<Int>()
            val assignedCols = IntArray(cluster.size)

            cluster.forEachIndexed { idx, slice ->
                var chosenCol = -1
                for (c in columnEndTimes.indices) {
                    if (columnEndTimes[c] <= slice.startMin) {
                        chosenCol = c
                        break
                    }
                }
                if (chosenCol == -1) {
                    chosenCol = columnEndTimes.size
                    columnEndTimes.add(slice.endMin)
                } else {
                    columnEndTimes[chosenCol] = slice.endMin
                }
                assignedCols[idx] = chosenCol
            }

            val totalCols = columnEndTimes.size.coerceAtLeast(1)
            cluster.forEachIndexed { idx, slice ->
                result.add(
                    PositionedCalendarEvent(
                        event = slice.event,
                        dayDate = day,
                        startMinutesOfDay = slice.startMin,
                        endMinutesOfDay = slice.endMin,
                        columnIndex = assignedCols[idx],
                        totalColumns = totalCols,
                        isContinuationFromPreviousDay = slice.fromPrev,
                        continuesToNextDay = slice.toNext,
                    ),
                )
            }
        }

        slices.forEach { slice ->
            if (cluster.isEmpty()) {
                cluster.add(slice)
                clusterEnd = slice.endMin
            } else if (slice.startMin < clusterEnd) {
                cluster.add(slice)
                clusterEnd = max(clusterEnd, slice.endMin)
            } else {
                flushCluster()
                cluster = mutableListOf(slice)
                clusterEnd = slice.endMin
            }
        }
        flushCluster()

        return result
    }

    fun eventsInRange(
        events: List<CalendarEvent>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ): List<CalendarEvent> = events.filter { ev ->
        !ev.endDate.isBefore(rangeStart) && !ev.startDate.isAfter(rangeEnd)
    }

    fun countEventsByDate(
        events: List<CalendarEvent>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ): Map<LocalDate, Int> {
        val counts = mutableMapOf<LocalDate, Int>()
        events.forEach { ev ->
            var cursor = if (ev.startDate.isBefore(rangeStart)) rangeStart else ev.startDate
            val stop = if (ev.endDate.isAfter(rangeEnd)) rangeEnd else ev.endDate
            while (!cursor.isAfter(stop)) {
                counts[cursor] = (counts[cursor] ?: 0) + 1
                cursor = cursor.plusDays(1)
            }
        }
        return counts
    }
}
