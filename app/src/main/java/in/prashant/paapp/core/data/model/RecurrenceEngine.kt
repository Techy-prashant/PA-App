package `in`.prashant.paapp.core.data.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * Deterministic, pure-Kotlin timetable and weekly recurrence engine.
 * Expands series rules across arbitrary date windows (handling week/month/year boundaries and leap years)
 * while respecting per-occurrence completion, skip, and reschedule overrides without materializing
 * future rows into the database.
 */
object RecurrenceEngine {

    private val itemComparator = Comparator<ScheduledTaskItem> { a, b ->
        val dateCmp = a.effectiveDate.compareTo(b.effectiveDate)
        if (dateCmp != 0) return@Comparator dateCmp

        val timedCmp = (a.effectiveTime == null).compareTo(b.effectiveTime == null)
        if (timedCmp != 0) return@Comparator timedCmp

        val timeA = a.effectiveTime
        val timeB = b.effectiveTime
        if (timeA != null && timeB != null) {
            val tCmp = timeA.compareTo(timeB)
            if (tCmp != 0) return@Comparator tCmp
        }

        val idCmp = a.seriesId.compareTo(b.seriesId)
        if (idCmp != 0) return@Comparator idCmp

        a.originalDate.compareTo(b.originalDate)
    }

    fun expandSchedule(
        tasks: List<Task>,
        occurrences: List<TaskOccurrence>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ): List<ScheduledTaskItem> {
        if (rangeEnd.isBefore(rangeStart)) return emptyList()

        val occurrencesByTask = occurrences.groupBy { it.taskId }
        val result = mutableListOf<ScheduledTaskItem>()

        for (task in tasks) {
            if (!task.isRecurring) {
                if (!task.scheduledDate.isBefore(rangeStart) && !task.scheduledDate.isAfter(rangeEnd)) {
                    result += oneTimeItem(task)
                }
            } else {
                expandRecurringTask(
                    task = task,
                    taskOccurrences = occurrencesByTask[task.id].orEmpty(),
                    rangeStart = rangeStart,
                    rangeEnd = rangeEnd,
                    out = result,
                )
            }
        }

        return result.sortedWith(itemComparator)
    }

    /**
     * Expands the unified planner overview:
     * - Every uncompleted one-time task (any date) + completed one-time tasks
     * - Recurring occurrences across `[today.minusDays(14), today.plusDays(30)]`,
     *   plus any historical/rescheduled occurrence records outside the default past bound.
     */
    fun buildPlannerItems(
        tasks: List<Task>,
        occurrences: List<TaskOccurrence>,
        referenceDate: LocalDate,
        pastDaysWindow: Long = 14L,
        futureDaysWindow: Long = 30L,
    ): List<ScheduledTaskItem> {
        val windowStart = referenceDate.minusDays(pastDaysWindow)
        val windowEnd = referenceDate.plusDays(futureDaysWindow)
        val occurrencesByTask = occurrences.groupBy { it.taskId }
        val result = mutableListOf<ScheduledTaskItem>()

        for (task in tasks) {
            if (!task.isRecurring) {
                result += oneTimeItem(task)
            } else {
                val handledOriginalDates = mutableSetOf<LocalDate>()
                val seriesOccurrences = occurrencesByTask[task.id].orEmpty()
                val byOriginalDate = seriesOccurrences.associateBy { it.originalDate }

                val ruleStart = maxDate(task.recurrenceStartDate, windowStart)
                val ruleEnd = minDate(task.recurrenceEndDate, windowEnd)

                if (!ruleEnd.isBefore(ruleStart)) {
                    var cursor = ruleStart
                    while (!cursor.isAfter(ruleEnd)) {
                        if (cursor.dayOfWeek in task.recurrenceWeekdays) {
                            handledOriginalDates += cursor
                            val override = byOriginalDate[cursor]
                            val effectiveDate = override?.rescheduledDate ?: cursor
                            if (!effectiveDate.isAfter(windowEnd)) {
                                result += buildRecurringInstance(task, cursor, override)
                            }
                        }
                        cursor = cursor.plusDays(1)
                    }
                }

                // Preserve historical completed/skipped records & any rescheduled occurrences moving into view
                for (override in seriesOccurrences) {
                    if (override.originalDate in handledOriginalDates) continue
                    val effectiveDate = override.rescheduledDate ?: override.originalDate
                    val withinWindow = !effectiveDate.isAfter(windowEnd)
                    val isPreservedHistory = override.status != OccurrenceStatus.PENDING &&
                        !override.originalDate.isBefore(task.recurrenceStartDate)
                    val isRescheduledIntoFuture = override.rescheduledDate != null && withinWindow
                    if (isPreservedHistory || isRescheduledIntoFuture) {
                        result += buildRecurringInstance(task, override.originalDate, override)
                    }
                }
            }
        }

        return result.sortedWith(itemComparator)
    }

    fun isItemOverdue(
        item: ScheduledTaskItem,
        referenceDate: LocalDate,
        referenceTime: LocalTime,
    ): Boolean {
        if (item.status != OccurrenceStatus.PENDING) return false
        if (item.effectiveDate.isBefore(referenceDate)) return true
        val time = item.effectiveTime ?: return false
        return item.effectiveDate == referenceDate && time.isBefore(referenceTime)
    }

    fun formatWeekdaysSummary(days: Set<DayOfWeek>): String {
        if (days.isEmpty()) return "Never"
        if (days.size == 7) return "Every day"
        val weekdays = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        )
        val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        if (days == weekdays) return "Weekdays"
        if (days == weekend) return "Weekends"
        return DayOfWeek.entries
            .filter { it in days }
            .joinToString(" · ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    }

    private fun oneTimeItem(task: Task): ScheduledTaskItem = ScheduledTaskItem(
        seriesId = task.id,
        originalDate = task.scheduledDate,
        effectiveDate = task.scheduledDate,
        effectiveTime = task.scheduledTime,
        title = task.title,
        description = task.description,
        status = if (task.isCompleted) OccurrenceStatus.COMPLETED else OccurrenceStatus.PENDING,
        isRecurring = false,
        isRescheduled = false,
        recurrenceWeekdays = emptySet(),
        recurrenceStartDate = task.scheduledDate,
        recurrenceEndDate = null,
        updatedAt = task.updatedAt,
        sourceTask = task,
    )

    private fun expandRecurringTask(
        task: Task,
        taskOccurrences: List<TaskOccurrence>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
        out: MutableList<ScheduledTaskItem>,
    ) {
        val byOriginalDate = taskOccurrences.associateBy { it.originalDate }
        val handledOriginalDates = mutableSetOf<LocalDate>()

        val effectiveStart = maxDate(task.recurrenceStartDate, rangeStart)
        val effectiveEnd = minDate(task.recurrenceEndDate, rangeEnd)

        if (!effectiveEnd.isBefore(effectiveStart)) {
            var cursor = effectiveStart
            while (!cursor.isAfter(effectiveEnd)) {
                if (cursor.dayOfWeek in task.recurrenceWeekdays) {
                    handledOriginalDates += cursor
                    val override = byOriginalDate[cursor]
                    val targetDate = override?.rescheduledDate ?: cursor
                    if (!targetDate.isBefore(rangeStart) && !targetDate.isAfter(rangeEnd)) {
                        out += buildRecurringInstance(task, cursor, override)
                    }
                }
                cursor = cursor.plusDays(1)
            }
        }

        // Handle occurrences whose originalDate lies outside [effectiveStart, effectiveEnd]
        // (e.g., rescheduled into [rangeStart, rangeEnd] or preserved completed/skipped history after endDate update)
        for (override in taskOccurrences) {
            if (override.originalDate in handledOriginalDates) continue
            val targetDate = override.rescheduledDate ?: override.originalDate
            if (!targetDate.isBefore(rangeStart) && !targetDate.isAfter(rangeEnd)) {
                val validRuleOrigin = override.originalDate.dayOfWeek in task.recurrenceWeekdays &&
                    !override.originalDate.isBefore(task.recurrenceStartDate)
                val isPreserved = override.status != OccurrenceStatus.PENDING || override.rescheduledDate != null
                if (validRuleOrigin && isPreserved) {
                    out += buildRecurringInstance(task, override.originalDate, override)
                }
            }
        }
    }

    private fun buildRecurringInstance(
        task: Task,
        originalDate: LocalDate,
        override: TaskOccurrence?,
    ): ScheduledTaskItem = ScheduledTaskItem(
        seriesId = task.id,
        originalDate = originalDate,
        effectiveDate = override?.rescheduledDate ?: originalDate,
        effectiveTime = override?.rescheduledTime ?: task.scheduledTime,
        title = task.title,
        description = task.description,
        status = override?.status ?: OccurrenceStatus.PENDING,
        isRecurring = true,
        isRescheduled = override?.rescheduledDate != null || override?.rescheduledTime != null,
        recurrenceWeekdays = task.recurrenceWeekdays,
        recurrenceStartDate = task.recurrenceStartDate,
        recurrenceEndDate = task.recurrenceEndDate,
        updatedAt = maxOf(task.updatedAt, override?.updatedAt ?: 0L),
        sourceTask = task,
    )

    private fun maxDate(a: LocalDate, b: LocalDate): LocalDate = if (a.isAfter(b)) a else b

    private fun minDate(nullableBound: LocalDate?, b: LocalDate): LocalDate =
        if (nullableBound != null && nullableBound.isBefore(b)) nullableBound else b
}
