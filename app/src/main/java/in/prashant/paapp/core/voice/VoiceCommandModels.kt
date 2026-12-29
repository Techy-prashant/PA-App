package `in`.prashant.paapp.core.voice

import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class VoiceLanguageOption(val label: String, val languageTag: String?) {
    AUTO("Auto / Hinglish", "en-IN"),
    ENGLISH("English", "en-IN"),
    HINDI("हिन्दी", "hi-IN"),
}

data class ClarificationOption(
    val label: String,
    val resolvedTranscript: String,
)

/**
 * Strongly-typed internal command model produced by local deterministic parsing
 * (or validated hybrid AI tool drafts). Never executes arbitrary SQL or raw commands.
 */
sealed interface VoiceCommand {
    val rawTranscript: String
    val requiresExplicitConfirmation: Boolean

    data class CreateTask(
        override val rawTranscript: String,
        val title: String,
        val scheduledDate: LocalDate,
        val scheduledTime: LocalTime? = null,
        val alsoCreateReminder: Boolean = false,
        val repeatWeekdays: Set<DayOfWeek> = emptySet(),
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class CreateReminder(
        override val rawTranscript: String,
        val title: String,
        val scheduledDate: LocalDate,
        val scheduledTime: LocalTime,
        val repeatWeekdays: Set<DayOfWeek> = emptySet(),
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class CreateCalendarEvent(
        override val rawTranscript: String,
        val title: String,
        val startDate: LocalDate,
        val startTime: LocalTime,
        val endDate: LocalDate,
        val endTime: LocalTime,
        val category: CalendarEventCategory = CalendarEventCategory.PERSONAL,
        val color: CalendarEventColor = CalendarEventColor.PERIWINKLE,
        val reminderEnabled: Boolean = true,
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class CreateRecurringEvent(
        override val rawTranscript: String,
        val title: String,
        val startDate: LocalDate,
        val startTime: LocalTime,
        val durationMinutes: Int = 60,
        val repeatWeekdays: Set<DayOfWeek>,
        val asReminder: Boolean = false,
        val category: CalendarEventCategory = CalendarEventCategory.PERSONAL,
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class CreateFocusAlarm(
        override val rawTranscript: String,
        val label: String,
        val hour: Int,
        val minute: Int,
        val repeatWeekdays: Set<DayOfWeek> = emptySet(),
        val soundUri: String? = null,
        val soundTitle: String? = null,
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class UpdateTask(
        override val rawTranscript: String,
        val searchKeyword: String,
        val newDate: LocalDate? = null,
        val newTime: LocalTime? = null,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand

    data class UpdateEvent(
        override val rawTranscript: String,
        val searchKeyword: String,
        val newDate: LocalDate? = null,
        val newStartTime: LocalTime? = null,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand

    data class UpdateReminder(
        override val rawTranscript: String,
        val searchKeyword: String,
        val newDate: LocalDate? = null,
        val newTime: LocalTime? = null,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand

    data class DeleteTask(
        override val rawTranscript: String,
        val searchKeyword: String,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand

    data class DeleteEvent(
        override val rawTranscript: String,
        val searchKeyword: String,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand

    data class DeleteAlarm(
        override val rawTranscript: String,
        val searchKeyword: String,
        val targetHour: Int? = null,
        val targetMinute: Int? = null,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand

    data class QuerySchedule(
        override val rawTranscript: String,
        val targetDate: LocalDate,
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class QueryFitness(
        override val rawTranscript: String,
        val targetDate: LocalDate,
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class FindAvailableTime(
        override val rawTranscript: String,
        val targetDate: LocalDate,
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class CreateLocationReminder(
        override val rawTranscript: String,
        val title: String,
        val locationLabel: String,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand

    data class ClarificationNeeded(
        override val rawTranscript: String,
        val question: String,
        val options: List<ClarificationOption> = emptyList(),
        override val requiresExplicitConfirmation: Boolean = false,
    ) : VoiceCommand

    data class ComplexAiRequest(
        override val rawTranscript: String,
        val reason: String,
        override val requiresExplicitConfirmation: Boolean = true,
    ) : VoiceCommand
}

sealed interface VoiceExecutionResult {
    data class ActionCompleted(
        val title: String,
        val message: String,
        val wasDuplicateSkipped: Boolean = false,
    ) : VoiceExecutionResult

    data class QueryAnswered(
        val title: String,
        val summary: String,
        val detailLines: List<String> = emptyList(),
    ) : VoiceExecutionResult

    data class NeedsClarification(
        val question: String,
        val options: List<ClarificationOption> = emptyList(),
    ) : VoiceExecutionResult

    data class Notice(
        val title: String,
        val message: String,
    ) : VoiceExecutionResult

    data class Failure(
        val message: String,
    ) : VoiceExecutionResult
}
