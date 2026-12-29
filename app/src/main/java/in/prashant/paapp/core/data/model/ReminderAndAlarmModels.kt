package `in`.prashant.paapp.core.data.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class ReminderSchedulingMode {
    FLEXIBLE_WORKMANAGER,
    EXACT_PREFERRED,
}

enum class ResolvedSchedulePrecision(val label: String) {
    EXACT("Exact time"),
    INEXACT_WINDOW("May shift slightly"),
    WORKMANAGER_DEFERRABLE("Flexible nudge"),
    PAST_DUE("Past due"),
    COMPLETED("Done"),
}

sealed interface ReminderScheduleAction {
    data object Cancel : ReminderScheduleAction
    data class ScheduleWorkManager(
        val initialDelayMillis: Long,
        val precision: ResolvedSchedulePrecision = ResolvedSchedulePrecision.WORKMANAGER_DEFERRABLE,
    ) : ReminderScheduleAction

    data class ScheduleAlarmManager(
        val triggerAtMillis: Long,
        val useExact: Boolean,
        val precision: ResolvedSchedulePrecision,
    ) : ReminderScheduleAction
}

data class Reminder(
    val id: Long = 0L,
    val title: String,
    val description: String? = null,
    val scheduledDate: LocalDate,
    val scheduledTime: LocalTime,
    val linkedTaskId: Long? = null,
    val isCompleted: Boolean = false,
    val schedulingMode: ReminderSchedulingMode = ReminderSchedulingMode.FLEXIBLE_WORKMANAGER,
    val createdAt: Long,
    val updatedAt: Long,
)

data class FocusAlarm(
    val id: Long = 0L,
    val label: String,
    val hour: Int,
    val minute: Int,
    val repeatWeekdays: Set<DayOfWeek> = emptySet(),
    val isEnabled: Boolean = true,
    val snoozeDurationMinutes: Int = DEFAULT_SNOOZE_MINUTES,
    val snoozedUntilEpochMillis: Long? = null,
    val ringingStartedAtMillis: Long? = null,
    val requireCameraDismiss: Boolean = true,
    val soundUri: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val localTime: LocalTime
        get() = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    val isRepeating: Boolean
        get() = repeatWeekdays.isNotEmpty()

    val isRinging: Boolean
        get() = ringingStartedAtMillis != null

    companion object {
        const val DEFAULT_SNOOZE_MINUTES = 10
        val SNOOZE_DURATION_OPTIONS = listOf(5, 10, 15, 20)
    }
}

object ReminderScheduleCalculator {

    const val PAST_DUE_GRACE_MILLIS = 60_000L

    fun triggerInstantMillis(reminder: Reminder, zoneId: ZoneId): Long =
        LocalDateTime.of(reminder.scheduledDate, reminder.scheduledTime)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()

    fun isPastDue(
        reminder: Reminder,
        nowMillis: Long,
        zoneId: ZoneId,
    ): Boolean = !reminder.isCompleted && triggerInstantMillis(reminder, zoneId) < nowMillis

    fun resolvePrecision(
        reminder: Reminder,
        exactAlarmsAllowed: Boolean,
        nowMillis: Long,
        zoneId: ZoneId,
    ): ResolvedSchedulePrecision {
        if (reminder.isCompleted) return ResolvedSchedulePrecision.COMPLETED
        val triggerMs = triggerInstantMillis(reminder, zoneId)
        if (triggerMs + PAST_DUE_GRACE_MILLIS < nowMillis) {
            return ResolvedSchedulePrecision.PAST_DUE
        }
        return when (reminder.schedulingMode) {
            ReminderSchedulingMode.FLEXIBLE_WORKMANAGER -> ResolvedSchedulePrecision.WORKMANAGER_DEFERRABLE
            ReminderSchedulingMode.EXACT_PREFERRED -> {
                if (exactAlarmsAllowed) {
                    ResolvedSchedulePrecision.EXACT
                } else {
                    ResolvedSchedulePrecision.INEXACT_WINDOW
                }
            }
        }
    }

    fun evaluateScheduleAction(
        reminder: Reminder,
        exactAlarmsAllowed: Boolean,
        nowMillis: Long,
        zoneId: ZoneId,
    ): ReminderScheduleAction {
        if (reminder.isCompleted) return ReminderScheduleAction.Cancel
        val targetMs = triggerInstantMillis(reminder, zoneId)
        if (targetMs + PAST_DUE_GRACE_MILLIS < nowMillis) {
            // Do not fire stale reminder bursts for long-overdue reminders across reboot/restore
            return ReminderScheduleAction.Cancel
        }
        val effectiveTriggerMs = maxOf(targetMs, nowMillis + 250L)
        return when (reminder.schedulingMode) {
            ReminderSchedulingMode.FLEXIBLE_WORKMANAGER -> {
                ReminderScheduleAction.ScheduleWorkManager(
                    initialDelayMillis = (targetMs - nowMillis).coerceAtLeast(0L),
                    precision = ResolvedSchedulePrecision.WORKMANAGER_DEFERRABLE,
                )
            }
            ReminderSchedulingMode.EXACT_PREFERRED -> {
                val precision = if (exactAlarmsAllowed) {
                    ResolvedSchedulePrecision.EXACT
                } else {
                    ResolvedSchedulePrecision.INEXACT_WINDOW
                }
                ReminderScheduleAction.ScheduleAlarmManager(
                    triggerAtMillis = effectiveTriggerMs,
                    useExact = exactAlarmsAllowed,
                    precision = precision,
                )
            }
        }
    }
}

object FocusAlarmScheduleCalculator {

    private const val SNOOZE_GRACE_MILLIS = 3 * 60_000L
    private val time12Formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val time24Formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    fun nextTriggerDateTime(
        alarm: FocusAlarm,
        from: ZonedDateTime,
    ): ZonedDateTime? {
        if (!alarm.isEnabled) return null

        val snoozeMs = alarm.snoozedUntilEpochMillis
        if (snoozeMs != null) {
            val nowMs = from.toInstant().toEpochMilli()
            if (snoozeMs > nowMs) {
                return Instant.ofEpochMilli(snoozeMs).atZone(from.zone)
            }
            if (nowMs - snoozeMs <= SNOOZE_GRACE_MILLIS) {
                return from.plusSeconds(1)
            }
        }

        val targetTime = alarm.localTime
        val baseDate = from.toLocalDate()
        if (alarm.repeatWeekdays.isEmpty()) {
            val todayCandidate = ZonedDateTime.of(baseDate, targetTime, from.zone)
            return if (todayCandidate.isAfter(from)) {
                todayCandidate
            } else {
                ZonedDateTime.of(baseDate.plusDays(1), targetTime, from.zone)
            }
        }

        for (dayOffset in 0L..7L) {
            val date = baseDate.plusDays(dayOffset)
            if (date.dayOfWeek in alarm.repeatWeekdays) {
                val candidate = ZonedDateTime.of(date, targetTime, from.zone)
                if (candidate.isAfter(from)) {
                    return candidate
                }
            }
        }
        return null
    }

    fun calculateSnoozeUntilMillis(
        nowMillis: Long,
        snoozeDurationMinutes: Int,
    ): Long {
        val safeMinutes = snoozeDurationMinutes.coerceIn(1, 60)
        return nowMillis + safeMinutes * 60_000L
    }

    fun formatAlarmTime(
        hour: Int,
        minute: Int,
        is24Hour: Boolean = false,
    ): String {
        val formatter = if (is24Hour) time24Formatter else time12Formatter
        return LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)).format(formatter)
    }

    fun formatNextOccurrence(
        alarm: FocusAlarm,
        now: ZonedDateTime,
        is24Hour: Boolean = false,
    ): String {
        if (!alarm.isEnabled) return "Paused"
        if (alarm.isRinging) return "Ringing now"
        val next = nextTriggerDateTime(alarm, now) ?: return "Paused"
        val formatter = if (is24Hour) time24Formatter else time12Formatter
        val timeLabel = next.toLocalTime().format(formatter)
        val prefix = if (alarm.snoozedUntilEpochMillis != null &&
            alarm.snoozedUntilEpochMillis > now.toInstant().toEpochMilli()
        ) {
            "Snoozed until"
        } else {
            val date = next.toLocalDate()
            when (date) {
                now.toLocalDate() -> "Today"
                now.toLocalDate().plusDays(1) -> "Tomorrow"
                else -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            }
        }
        return "$prefix · $timeLabel"
    }
}

object PendingIntentIds {
    fun reminderTriggerRequestCode(reminderId: Long): Int =
        0x1000_0000 + (reminderId.coerceAtLeast(0L) % 0x0FFF_FFFFL).toInt()

    fun reminderActionRequestCode(reminderId: Long, actionOffset: Int): Int =
        0x3000_0000 + ((reminderId.coerceAtLeast(0L) * 4 + actionOffset) % 0x0FFF_FFFFL).toInt()

    fun alarmTriggerRequestCode(alarmId: Long): Int =
        0x2000_0000 + (alarmId.coerceAtLeast(0L) % 0x0FFF_FFFFL).toInt()

    fun alarmActionRequestCode(alarmId: Long, actionOffset: Int): Int =
        0x4000_0000 + ((alarmId.coerceAtLeast(0L) * 4 + actionOffset) % 0x0FFF_FFFFL).toInt()

    fun reminderNotificationId(reminderId: Long): Int =
        10_000 + (reminderId.coerceAtLeast(0L) % 100_000L).toInt()

    fun alarmNotificationId(alarmId: Long): Int =
        200_000 + (alarmId.coerceAtLeast(0L) % 100_000L).toInt()

    fun calendarEventTriggerRequestCode(eventId: Long): Int =
        0x6000_0000 + (eventId.coerceAtLeast(0L) % 0x0FFF_FFFFL).toInt()

    fun calendarEventNotificationId(eventId: Long): Int =
        400_000 + (eventId.coerceAtLeast(0L) % 100_000L).toInt()
}
