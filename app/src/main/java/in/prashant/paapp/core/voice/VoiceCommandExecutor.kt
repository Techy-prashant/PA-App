package `in`.prashant.paapp.core.voice

import `in`.prashant.paapp.core.data.model.CalendarAvailabilityCalculator
import `in`.prashant.paapp.core.data.model.FitnessMetricsCalculator
import `in`.prashant.paapp.core.data.model.RecurrenceEngine
import `in`.prashant.paapp.core.data.model.ReminderSchedulingMode
import `in`.prashant.paapp.core.data.profile.UserProfileRepository
import `in`.prashant.paapp.core.data.repository.CalendarEventRepository
import `in`.prashant.paapp.core.data.repository.DailyStepRepository
import `in`.prashant.paapp.core.data.repository.FocusAlarmRepository
import `in`.prashant.paapp.core.data.repository.ReminderRepository
import `in`.prashant.paapp.core.data.repository.TaskRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Executes confirmed VoiceCommands strictly through existing PA-App repositories.
 * Enforces duplicate prevention so accidentally repeating a spoken command will not
 * insert identical tasks, events, reminders, or alarms.
 */
class VoiceCommandExecutor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val calendarEventRepository: CalendarEventRepository,
    private val focusAlarmRepository: FocusAlarmRepository,
    private val dailyStepRepository: DailyStepRepository,
    private val userProfileRepository: UserProfileRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
) {

    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val recentFingerprints = mutableMapOf<String, Long>()

    suspend fun execute(command: VoiceCommand): VoiceExecutionResult {
        val now = clock.millis()
        return runCatching {
            when (command) {
                is VoiceCommand.CreateTask -> executeCreateTask(command, now)
                is VoiceCommand.CreateReminder -> executeCreateReminder(command, now)
                is VoiceCommand.CreateCalendarEvent -> executeCreateEvent(command, now)
                is VoiceCommand.CreateRecurringEvent -> executeCreateRecurring(command, now)
                is VoiceCommand.CreateFocusAlarm -> executeCreateAlarm(command, now)
                is VoiceCommand.UpdateTask -> executeUpdateTask(command)
                is VoiceCommand.UpdateEvent -> executeUpdateEvent(command)
                is VoiceCommand.UpdateReminder -> executeUpdateReminder(command)
                is VoiceCommand.DeleteTask -> executeDeleteTask(command)
                is VoiceCommand.DeleteEvent -> executeDeleteEvent(command)
                is VoiceCommand.DeleteAlarm -> executeDeleteAlarm(command)
                is VoiceCommand.QuerySchedule -> executeQuerySchedule(command)
                is VoiceCommand.QueryFitness -> executeQueryFitness(command)
                is VoiceCommand.FindAvailableTime -> executeFindFreeTime(command)
                is VoiceCommand.CreateLocationReminder -> VoiceExecutionResult.Notice(
                    title = "Location reminders (setup needed)",
                    message = "Saved concept: \"${command.title}\" near ${command.locationLabel}. Geofenced reminders require opting into background location & Android Play Services geofencing setup.",
                )
                is VoiceCommand.ClarificationNeeded -> VoiceExecutionResult.NeedsClarification(
                    question = command.question,
                    options = command.options,
                )
                is VoiceCommand.ComplexAiRequest -> VoiceExecutionResult.Notice(
                    title = "Complex request — local mode",
                    message = "Cloud AI planning is not connected yet. Try creating specific tasks, events, alarms, or asking for your schedule/steps.",
                )
            }
        }.getOrElse { err ->
            VoiceExecutionResult.Failure(err.message ?: "Could not complete that action.")
        }
    }

    private suspend fun executeCreateTask(cmd: VoiceCommand.CreateTask, now: Long): VoiceExecutionResult {
        val fp = "TASK|${cmd.title.lowercase()}|${cmd.scheduledDate}|${cmd.scheduledTime}"
        if (isDuplicateFingerprint(fp, now)) {
            return VoiceExecutionResult.ActionCompleted("Already added", "\"${cmd.title}\" was just created.", true)
        }
        val existing = taskRepository.observeAllTasks().first().any {
            it.title.equals(cmd.title, ignoreCase = true) &&
                it.scheduledDate == cmd.scheduledDate &&
                it.scheduledTime == cmd.scheduledTime &&
                !it.isCompleted
        }
        if (existing) {
            return VoiceExecutionResult.ActionCompleted("Already scheduled", "\"${cmd.title}\" already exists on ${cmd.scheduledDate}.", true)
        }

        val taskId = if (cmd.repeatWeekdays.isNotEmpty()) {
            taskRepository.createRecurringTask(
                title = cmd.title,
                startDate = cmd.scheduledDate,
                scheduledTime = cmd.scheduledTime,
                weekdays = cmd.repeatWeekdays,
            )
        } else {
            taskRepository.createTask(
                title = cmd.title,
                scheduledDate = cmd.scheduledDate,
                scheduledTime = cmd.scheduledTime,
            )
        }

        if (cmd.alsoCreateReminder && cmd.scheduledTime != null) {
            reminderRepository.createReminder(
                title = cmd.title,
                scheduledDate = cmd.scheduledDate,
                scheduledTime = cmd.scheduledTime,
                linkedTaskId = taskId,
                schedulingMode = ReminderSchedulingMode.EXACT_PREFERRED,
            )
        }
        recordFingerprint(fp, now)
        val timeDesc = cmd.scheduledTime?.format(timeFmt) ?: "untimed"
        val remSuffix = if (cmd.alsoCreateReminder && cmd.scheduledTime != null) " with reminder" else ""
        return VoiceExecutionResult.ActionCompleted(
            title = "Task created$remSuffix",
            message = "${cmd.title} · ${cmd.scheduledDate} · $timeDesc",
        )
    }

    private suspend fun executeCreateReminder(cmd: VoiceCommand.CreateReminder, now: Long): VoiceExecutionResult {
        val fp = "REM|${cmd.title.lowercase()}|${cmd.scheduledDate}|${cmd.scheduledTime}"
        if (isDuplicateFingerprint(fp, now)) {
            return VoiceExecutionResult.ActionCompleted("Already added", "\"${cmd.title}\" reminder was just created.", true)
        }
        reminderRepository.createReminder(
            title = cmd.title,
            scheduledDate = cmd.scheduledDate,
            scheduledTime = cmd.scheduledTime,
            schedulingMode = ReminderSchedulingMode.EXACT_PREFERRED,
        )
        recordFingerprint(fp, now)
        return VoiceExecutionResult.ActionCompleted(
            title = "Reminder set",
            message = "${cmd.title} · ${cmd.scheduledDate} · ${cmd.scheduledTime.format(timeFmt)}",
        )
    }

    private suspend fun executeCreateEvent(cmd: VoiceCommand.CreateCalendarEvent, now: Long): VoiceExecutionResult {
        val fp = "EVT|${cmd.title.lowercase()}|${cmd.startDate}|${cmd.startTime}|${cmd.endTime}"
        if (isDuplicateFingerprint(fp, now)) {
            return VoiceExecutionResult.ActionCompleted("Already added", "\"${cmd.title}\" event was just created.", true)
        }
        val duplicate = calendarEventRepository.getAllEventsSnapshot().any {
            it.title.equals(cmd.title, ignoreCase = true) &&
                it.startDate == cmd.startDate &&
                it.startTime == cmd.startTime
        }
        if (duplicate) {
            return VoiceExecutionResult.ActionCompleted("Already on calendar", "\"${cmd.title}\" already exists at ${cmd.startTime.format(timeFmt)}.", true)
        }
        calendarEventRepository.createEvent(
            `in`.prashant.paapp.core.data.model.CalendarEvent(
                title = cmd.title,
                startDate = cmd.startDate,
                startTime = cmd.startTime,
                endDate = cmd.endDate,
                endTime = cmd.endTime,
                category = cmd.category,
                color = cmd.color,
                reminderEnabled = cmd.reminderEnabled,
            ),
        )
        recordFingerprint(fp, now)
        return VoiceExecutionResult.ActionCompleted(
            title = "Event scheduled",
            message = "${cmd.title} · ${cmd.startDate} · ${cmd.startTime.format(timeFmt)}–${cmd.endTime.format(timeFmt)}",
        )
    }

    private suspend fun executeCreateRecurring(cmd: VoiceCommand.CreateRecurringEvent, now: Long): VoiceExecutionResult {
        val fp = "REC|${cmd.title.lowercase()}|${cmd.startTime}|${cmd.repeatWeekdays.sorted()}"
        if (isDuplicateFingerprint(fp, now)) {
            return VoiceExecutionResult.ActionCompleted("Already added", "\"${cmd.title}\" recurring item was just created.", true)
        }
        val taskId = taskRepository.createRecurringTask(
            title = cmd.title,
            startDate = cmd.startDate,
            scheduledTime = cmd.startTime,
            weekdays = cmd.repeatWeekdays,
        )
        if (cmd.asReminder) {
            reminderRepository.createReminder(
                title = cmd.title,
                scheduledDate = cmd.startDate,
                scheduledTime = cmd.startTime,
                linkedTaskId = taskId,
                schedulingMode = ReminderSchedulingMode.EXACT_PREFERRED,
            )
        }
        recordFingerprint(fp, now)
        val days = cmd.repeatWeekdays.joinToString(", ") { it.name.take(3).lowercase().replaceFirstChar(Char::titlecase) }
        return VoiceExecutionResult.ActionCompleted(
            title = if (cmd.asReminder) "Recurring reminder set" else "Recurring schedule created",
            message = "${cmd.title} · $days · ${cmd.startTime.format(timeFmt)}",
        )
    }

    private suspend fun executeCreateAlarm(cmd: VoiceCommand.CreateFocusAlarm, now: Long): VoiceExecutionResult {
        val fp = "ALM|${cmd.label.lowercase()}|${cmd.hour}|${cmd.minute}|${cmd.repeatWeekdays.sorted()}"
        if (isDuplicateFingerprint(fp, now)) {
            return VoiceExecutionResult.ActionCompleted("Already added", "Focus alarm was just created.", true)
        }
        val duplicate = focusAlarmRepository.getAllAlarmsSnapshot().any {
            it.hour == cmd.hour && it.minute == cmd.minute && it.repeatWeekdays == cmd.repeatWeekdays && it.isEnabled
        }
        if (duplicate) {
            val t = LocalTime.of(cmd.hour, cmd.minute).format(timeFmt)
            return VoiceExecutionResult.ActionCompleted("Alarm already exists", "An enabled alarm is already set for $t.", true)
        }
        focusAlarmRepository.createAlarm(
            label = cmd.label,
            hour = cmd.hour,
            minute = cmd.minute,
            repeatWeekdays = cmd.repeatWeekdays,
            isEnabled = true,
            soundUri = cmd.soundUri,
        )
        recordFingerprint(fp, now)
        val t = LocalTime.of(cmd.hour, cmd.minute).format(timeFmt)
        val soundDesc = cmd.soundTitle?.let { " · $it" }.orEmpty()
        return VoiceExecutionResult.ActionCompleted(
            title = "Focus alarm set",
            message = "${cmd.label} · $t$soundDesc",
        )
    }

    private suspend fun executeUpdateTask(cmd: VoiceCommand.UpdateTask): VoiceExecutionResult {
        val tasks = taskRepository.observeAllTasks().first()
        val target = tasks.firstOrNull { cmd.searchKeyword.isNotBlank() && it.title.contains(cmd.searchKeyword, ignoreCase = true) }
            ?: return VoiceExecutionResult.Failure("No task found matching \"${cmd.searchKeyword}\".")
        val updated = target.copy(
            scheduledDate = cmd.newDate ?: target.scheduledDate,
            scheduledTime = cmd.newTime ?: target.scheduledTime,
        )
        taskRepository.updateTask(updated)
        return VoiceExecutionResult.ActionCompleted("Task updated", "${updated.title} moved to ${updated.scheduledDate} ${updated.scheduledTime?.format(timeFmt).orEmpty()}")
    }

    private suspend fun executeUpdateEvent(cmd: VoiceCommand.UpdateEvent): VoiceExecutionResult {
        val events = calendarEventRepository.getAllEventsSnapshot()
        val target = events.firstOrNull {
            cmd.searchKeyword.isNotBlank() && it.title.contains(cmd.searchKeyword, ignoreCase = true)
        } ?: if (cmd.searchKeyword.isBlank() && events.size == 1) events.first() else null
            ?: return VoiceExecutionResult.Failure("No calendar event found matching \"${cmd.searchKeyword.ifBlank { "your query" }}\".")

        val duration = target.durationMinutes
        val newStartDate = cmd.newDate ?: target.startDate
        val newStartTime = cmd.newStartTime ?: target.startTime
        val endDt = newStartDate.atTime(newStartTime).plusMinutes(duration)
        calendarEventRepository.updateEvent(
            target.copy(
                startDate = newStartDate,
                startTime = newStartTime,
                endDate = endDt.toLocalDate(),
                endTime = endDt.toLocalTime(),
            ),
        )
        return VoiceExecutionResult.ActionCompleted(
            title = "Event moved",
            message = "${target.title} → $newStartDate · ${newStartTime.format(timeFmt)}",
        )
    }

    private suspend fun executeUpdateReminder(cmd: VoiceCommand.UpdateReminder): VoiceExecutionResult {
        val reminders = reminderRepository.getAllRemindersSnapshot()
        val target = reminders.firstOrNull { cmd.searchKeyword.isNotBlank() && it.title.contains(cmd.searchKeyword, ignoreCase = true) }
            ?: return VoiceExecutionResult.Failure("No reminder found matching \"${cmd.searchKeyword}\".")
        val updated = target.copy(
            scheduledDate = cmd.newDate ?: target.scheduledDate,
            scheduledTime = cmd.newTime ?: target.scheduledTime,
        )
        reminderRepository.updateReminder(updated)
        return VoiceExecutionResult.ActionCompleted("Reminder moved", "${updated.title} → ${updated.scheduledDate} · ${updated.scheduledTime.format(timeFmt)}")
    }

    private suspend fun executeDeleteTask(cmd: VoiceCommand.DeleteTask): VoiceExecutionResult {
        val tasks = taskRepository.observeAllTasks().first()
        val target = tasks.firstOrNull { cmd.searchKeyword.isNotBlank() && it.title.contains(cmd.searchKeyword, ignoreCase = true) }
            ?: return VoiceExecutionResult.Failure("No task found matching \"${cmd.searchKeyword}\".")
        taskRepository.deleteTask(target.id)
        return VoiceExecutionResult.ActionCompleted("Task deleted", "Removed \"${target.title}\".")
    }

    private suspend fun executeDeleteEvent(cmd: VoiceCommand.DeleteEvent): VoiceExecutionResult {
        val events = calendarEventRepository.getAllEventsSnapshot()
        val target = events.firstOrNull { cmd.searchKeyword.isNotBlank() && it.title.contains(cmd.searchKeyword, ignoreCase = true) }
            ?: return VoiceExecutionResult.Failure("No event found matching \"${cmd.searchKeyword}\".")
        calendarEventRepository.deleteEvent(target.id)
        return VoiceExecutionResult.ActionCompleted("Event deleted", "Removed \"${target.title}\".")
    }

    private suspend fun executeDeleteAlarm(cmd: VoiceCommand.DeleteAlarm): VoiceExecutionResult {
        val alarms = focusAlarmRepository.getAllAlarmsSnapshot()
        val target = alarms.firstOrNull {
            (cmd.targetHour != null && it.hour == cmd.targetHour && (cmd.targetMinute == null || it.minute == cmd.targetMinute)) ||
                (cmd.searchKeyword.isNotBlank() && it.label.contains(cmd.searchKeyword, ignoreCase = true))
        } ?: return VoiceExecutionResult.Failure("No matching focus alarm found.")
        focusAlarmRepository.deleteAlarm(target.id)
        return VoiceExecutionResult.ActionCompleted("Alarm deleted", "Removed \"${target.label}\".")
    }

    private suspend fun executeQuerySchedule(cmd: VoiceCommand.QuerySchedule): VoiceExecutionResult {
        val events = calendarEventRepository.getAllEventsSnapshot().filter { it.occursOn(cmd.targetDate) }
            .sortedBy { it.startTime }
        val tasks = RecurrenceEngine.expandSchedule(
            tasks = taskRepository.observeAllTasks().first(),
            occurrences = taskRepository.observeAllOccurrences().first(),
            rangeStart = cmd.targetDate,
            rangeEnd = cmd.targetDate,
        ).filter { !it.isSkipped }
        val lines = buildList {
            events.forEach { add("${it.startTime.format(timeFmt)}–${it.endTime.format(timeFmt)} · ${it.title}") }
            tasks.forEach { add("${it.effectiveTime?.format(timeFmt) ?: "Anytime"} · ${it.title}${if (it.isCompleted) " (done)" else ""}") }
        }
        return VoiceExecutionResult.QueryAnswered(
            title = "Schedule · ${cmd.targetDate}",
            summary = if (lines.isEmpty()) "Your day looks clear." else "${events.size} events and ${tasks.size} tasks scheduled.",
            detailLines = lines,
        )
    }

    private suspend fun executeQueryFitness(cmd: VoiceCommand.QueryFitness): VoiceExecutionResult {
        val profile = userProfileRepository.userProfile.first()
        val agg = dailyStepRepository.getAggregateForDate(cmd.targetDate)
        val steps = agg?.totalSteps ?: 0
        val stride = FitnessMetricsCalculator.resolveStrideLengthMeters(profile.strideLengthMeters, profile.heightCm)
        val distKm = FitnessMetricsCalculator.estimateDistanceKm(steps, stride)
        val pct = if (profile.dailyStepGoal > 0) (steps * 100) / profile.dailyStepGoal else 0
        return VoiceExecutionResult.QueryAnswered(
            title = "Steps · ${cmd.targetDate}",
            summary = "%,d steps ($pct%% of %,d goal)".format(steps, profile.dailyStepGoal),
            detailLines = listOf(
                "Estimated distance: %.2f km (based on %.2f m stride)".format(distKm, stride),
                "Source: ${agg?.sourceNote ?: "No step readings recorded yet for this date"}",
            ),
        )
    }

    private suspend fun executeFindFreeTime(cmd: VoiceCommand.FindAvailableTime): VoiceExecutionResult {
        val profile = userProfileRepository.userProfile.first()
        val events = calendarEventRepository.getAllEventsSnapshot()
        val slots = CalendarAvailabilityCalculator.findFreeSlots(
            date = cmd.targetDate,
            events = events,
            dayStart = profile.wakeUpTime,
            dayEnd = profile.sleepTime,
        )
        val totalStr = CalendarAvailabilityCalculator.formatTotalFreeTime(slots)
        return VoiceExecutionResult.QueryAnswered(
            title = "Free time · ${cmd.targetDate}",
            summary = if (slots.isEmpty()) "No free gaps found between ${profile.wakeUpTime.format(timeFmt)} and ${profile.sleepTime.format(timeFmt)}." else "$totalStr free across ${slots.size} open slots.",
            detailLines = slots.map { "${it.startTime.format(timeFmt)}–${it.endTime.format(timeFmt)} (${it.durationMinutes} min)" },
        )
    }

    private fun isDuplicateFingerprint(key: String, now: Long): Boolean {
        val last = recentFingerprints[key] ?: return false
        return (now - last) < DUPLICATE_WINDOW_MS
    }

    private fun recordFingerprint(key: String, now: Long) {
        recentFingerprints.entries.removeIf { (now - it.value) > DUPLICATE_WINDOW_MS * 2 }
        recentFingerprints[key] = now
    }

    companion object {
        private const val DUPLICATE_WINDOW_MS = 10_000L
    }
}
