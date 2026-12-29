package `in`.prashant.paapp.core.voice

import `in`.prashant.paapp.core.data.model.CalendarEventCategory
import `in`.prashant.paapp.core.data.model.CalendarEventColor
import `in`.prashant.paapp.core.permissions.RingtonePickerHelper
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Deterministic, offline-first parser supporting English, Hindi (Devanagari), and Hinglish
 * natural-language commands. Always asks for clarification rather than silently guessing
 * ambiguous AM/PM times, and flags complex multi-step planning prompts for the Hybrid AI router.
 */
object LocalVoiceCommandParser {

    private data class ParsedTime(
        val time: LocalTime?,
        val isAmbiguousAmPm: Boolean = false,
        val ambiguousHour: Int? = null,
        val ambiguousMinute: Int = 0,
    )

    private data class MatchedAlarmSound(
        val uri: String,
        val title: String,
    )

    private val weekdayPatterns: List<Pair<Regex, DayOfWeek>> = listOf(
        Regex("\\b(monday|mon|somwar|somvaar)\\b|सोमवार") to DayOfWeek.MONDAY,
        Regex("\\b(tuesday|tue|tues|mangalwar|mangalvaar)\\b|मंगलवार") to DayOfWeek.TUESDAY,
        Regex("\\b(wednesday|wed|budhwar|budhvaar)\\b|बुधवार") to DayOfWeek.WEDNESDAY,
        Regex("\\b(thursday|thu|thur|thurs|guruwar|veerwar|brihaspativar)\\b|गुरुवार") to DayOfWeek.THURSDAY,
        Regex("\\b(friday|fri|shukrawar|shukravaar)\\b|शुक्रवार") to DayOfWeek.FRIDAY,
        Regex("\\b(saturday|sat|shaniwar|shanivaar)\\b|शनिवार") to DayOfWeek.SATURDAY,
        Regex("\\b(sunday|sun|raviwar|ravivaar|itwar)\\b|रविवार") to DayOfWeek.SUNDAY,
    )

    private val complexAiIndicators = listOf(
        "help me plan",
        "revision sessions",
        "flexible work around",
        "find suitable slots",
        "prioritize",
        "prioritise",
        "summarize how i spent",
        "summarise how i spent",
        "too many things tomorrow",
        "plan my week",
        "reorganize",
        "reorganise",
        "optimize my schedule",
    )

    private val morningCueRegex = Regex("\\b(am|a\\.m\\.|morning|subah|savere|early)\\b|सुबह")
    private val afternoonCueRegex = Regex("\\b(pm|p\\.m\\.|afternoon|dopahar|dopeher|noon)\\b|दोपहर")
    private val eveningCueRegex = Regex("\\b(pm|p\\.m\\.|evening|shaam|sham|shyam)\\b|शाम")
    private val nightCueRegex = Regex("\\b(night|raat|rat)\\b|रात")

    private val rangeRegex = Regex(
        """(?:from\s+)?(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?\s*(?:to|-|–|se|till|until)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?""",
        RegexOption.IGNORE_CASE,
    )

    private val singleTimeRegex = Regex(
        """(?:at\s+|@)?(\d{1,2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.|baje|बजे)?\b""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(
        rawTranscript: String,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now(),
    ): VoiceCommand {
        val trimmed = rawTranscript.trim()
        if (trimmed.isEmpty()) {
            return VoiceCommand.ClarificationNeeded(
                rawTranscript = rawTranscript,
                question = "I didn't hear anything. Try saying a task, event, alarm, or question.",
            )
        }

        val lower = normalizeDigitsAndSpaces(trimmed.lowercase(Locale.getDefault()))

        // 1. Complex planning/summarization -> route to hybrid AI layer
        if (complexAiIndicators.any { lower.contains(it) }) {
            return VoiceCommand.ComplexAiRequest(
                rawTranscript = trimmed,
                reason = "This sounds like a multi-step planning or summary request.",
            )
        }

        val targetDate = resolveDate(lower, today)
        val weekdays = extractWeekdays(lower)
        val isRecurring = weekdays.isNotEmpty() &&
            Regex("\\b(every|each|har|roz|daily|weekly)\\b|हर|रोज").containsMatchIn(lower)
        val isDailyRecurring = !isRecurring &&
            Regex("\\b(every day|everyday|daily|har roz|roz)\\b|रोज").containsMatchIn(lower)
        val effectiveWeekdays = when {
            isDailyRecurring -> DayOfWeek.entries.toSet()
            isRecurring -> weekdays
            else -> emptySet()
        }

        // 2. Fitness queries
        if (Regex("\\b(how many steps|steps today|steps have i|walked today|my steps|kitne kadam|kitne steps|step count)\\b|कदम|स्टेप्स").containsMatchIn(lower)) {
            return VoiceCommand.QueryFitness(rawTranscript = trimmed, targetDate = targetDate)
        }

        // 3. Free time / availability queries
        if (Regex("\\b(free time|available time|open slots|free slots|kitna free time|khali time)\\b|खाली समय").containsMatchIn(lower)) {
            return VoiceCommand.FindAvailableTime(rawTranscript = trimmed, targetDate = targetDate)
        }

        // 4. Schedule queries
        if (Regex("\\b(what's my schedule|what is my schedule|my schedule|schedule for|kya schedule|aaj ka schedule|kal ka schedule|what do i have)\\b|शेड्यूल").containsMatchIn(lower)) {
            return VoiceCommand.QuerySchedule(rawTranscript = trimmed, targetDate = targetDate)
        }

        // 5. Location-based reminders ("when I reach the market")
        val locationMatch = Regex("""(?:when i reach|when i arrive at|at the|jab main .* pahunch|pahunchne par)\s+([a-z0-9\s]{2,40})""", RegexOption.IGNORE_CASE)
            .find(lower)
        if (locationMatch != null && (lower.contains("remind") || lower.contains("reminder") || lower.contains("yaad"))) {
            val locationLabel = locationMatch.groupValues[1].trim().replaceFirstChar { it.titlecase() }
            val title = extractCleanTitle(trimmed, locationHint = locationMatch.value)
            return VoiceCommand.CreateLocationReminder(
                rawTranscript = trimmed,
                title = title.ifBlank { "Location reminder" },
                locationLabel = locationLabel,
            )
        }

        // 6. Delete commands (always explicit confirmation!)
        if (Regex("\\b(delete|remove|cancel|hata do|hatao)\\b|हटा").containsMatchIn(lower)) {
            return parseDeleteCommand(trimmed, lower)
        }

        // 7. Update / reschedule commands
        if (Regex("\\b(move|reschedule|shift|postpone|change time|badal do)\\b|बदल").containsMatchIn(lower)) {
            return parseUpdateCommand(trimmed, lower, targetDate, nowTime)
        }

        // 8. Alarm creation ("Wake me up...", "Set alarm...", "Kal subah 6 baje uthana")
        if (Regex("\\b(wake me up|wake up|alarm|uthana|utha do|utha dena|jaga do|jagna)\\b|अलार्म|उठाना|उठा").containsMatchIn(lower)) {
            return parseAlarmCommand(trimmed, lower, targetDate, effectiveWeekdays)
        }

        // 9. Explicit recurring event or recurring reminder
        if (effectiveWeekdays.isNotEmpty()) {
            val wantsReminder = lower.contains("remind") || lower.contains("reminder") || lower.contains("याद") || lower.contains("रिमाइंडर")
            val parsedTime = parseSingleTime(lower, nowTime, requireAmPmCheck = true)
            if (parsedTime.isAmbiguousAmPm && parsedTime.ambiguousHour != null) {
                return buildAmPmClarification(trimmed, parsedTime.ambiguousHour, parsedTime.ambiguousMinute)
            }
            val startTime = parsedTime.time
            if (startTime == null) {
                return VoiceCommand.ClarificationNeeded(
                    rawTranscript = trimmed,
                    question = "What time should this repeating schedule happen?",
                    options = listOf(
                        ClarificationOption("7:00 AM", "$trimmed at 7 AM"),
                        ClarificationOption("9:00 AM", "$trimmed at 9 AM"),
                        ClarificationOption("6:00 PM", "$trimmed at 6 PM"),
                        ClarificationOption("7:00 PM", "$trimmed at 7 PM"),
                    ),
                )
            }
            val title = extractCleanTitle(trimmed)
            return VoiceCommand.CreateRecurringEvent(
                rawTranscript = trimmed,
                title = title.ifBlank { if (wantsReminder) "Recurring reminder" else "Recurring block" },
                startDate = nextMatchingDate(today, effectiveWeekdays),
                startTime = startTime,
                durationMinutes = 60,
                repeatWeekdays = effectiveWeekdays,
                asReminder = wantsReminder,
                category = inferCategory(lower),
            )
        }

        // 10. Time range -> Calendar event ("Tomorrow, study mathematics from 7 to 9 AM")
        val rangeMatch = rangeRegex.find(lower)
        if (rangeMatch != null) {
            val sHourRaw = rangeMatch.groupValues[1].toIntOrNull()
            val sMin = rangeMatch.groupValues[2].toIntOrNull() ?: 0
            val sMeridiem = rangeMatch.groupValues[3].ifBlank { null }
            val eHourRaw = rangeMatch.groupValues[4].toIntOrNull()
            val eMin = rangeMatch.groupValues[5].toIntOrNull() ?: 0
            val eMeridiem = rangeMatch.groupValues[6].ifBlank { null }
            if (sHourRaw != null && eHourRaw != null && sHourRaw in 0..23 && eHourRaw in 0..23 && sMin in 0..59 && eMin in 0..59) {
                val inferredMeridiem = sMeridiem ?: eMeridiem ?: contextMeridiem(lower)
                if (inferredMeridiem == null && sHourRaw in 1..12 && eHourRaw in 1..12) {
                    return ClarificationFromRange(trimmed, sHourRaw, sMin, eHourRaw, eMin)
                }
                val startHour = applyMeridiem(sHourRaw, sMeridiem ?: inferredMeridiem)
                val endHour = applyMeridiem(eHourRaw, eMeridiem ?: inferredMeridiem)
                val startTime = LocalTime.of(startHour.coerceIn(0, 23), sMin)
                val endTime = LocalTime.of(endHour.coerceIn(0, 23), eMin)
                val endDate = if (!endTime.isAfter(startTime)) targetDate.plusDays(1) else targetDate
                val title = extractCleanTitle(trimmed, rangeHint = rangeMatch.value)
                val category = inferCategory(lower)
                return VoiceCommand.CreateCalendarEvent(
                    rawTranscript = trimmed,
                    title = title.ifBlank { "Scheduled block" },
                    startDate = targetDate,
                    startTime = startTime,
                    endDate = endDate,
                    endTime = endTime,
                    category = category,
                    color = colorForCategory(category),
                    reminderEnabled = true,
                )
            }
        }

        // 11. Time block / schedule / event keywords -> CalendarEvent
        val isEventIntent = Regex("\\b(time block|block|schedule|event|meeting|study|class|session|workout|padhne|padhna)\\b|क्लास|मीटिंग")
            .containsMatchIn(lower) &&
            !Regex("\\b(remind me|reminder laga|yaad dila)\\b|रिमाइंडर").containsMatchIn(lower)

        if (isEventIntent) {
            val parsedTime = parseSingleTime(lower, nowTime, requireAmPmCheck = true)
            if (parsedTime.isAmbiguousAmPm && parsedTime.ambiguousHour != null) {
                return buildAmPmClarification(trimmed, parsedTime.ambiguousHour, parsedTime.ambiguousMinute)
            }
            if (parsedTime.time != null) {
                val startTime = parsedTime.time
                val endDateTime = targetDate.atTime(startTime).plusHours(1)
                val title = extractCleanTitle(trimmed)
                val category = inferCategory(lower)
                return VoiceCommand.CreateCalendarEvent(
                    rawTranscript = trimmed,
                    title = title.ifBlank { "Calendar event" },
                    startDate = targetDate,
                    startTime = startTime,
                    endDate = endDateTime.toLocalDate(),
                    endTime = endDateTime.toLocalTime(),
                    category = category,
                    color = colorForCategory(category),
                    reminderEnabled = true,
                )
            }
        }

        // 12. Reminder creation ("Remind me to call Rahul tomorrow at 4 PM" / "Kal 4 baje Rahul ko call karne ka reminder laga do")
        if (Regex("\\b(remind|reminder|yaad|laga do)\\b|रिमाइंडर|याद").containsMatchIn(lower)) {
            val parsedTime = parseSingleTime(lower, nowTime, requireAmPmCheck = true)
            if (parsedTime.isAmbiguousAmPm && parsedTime.ambiguousHour != null) {
                return buildAmPmClarification(trimmed, parsedTime.ambiguousHour, parsedTime.ambiguousMinute)
            }
            val title = extractCleanTitle(trimmed).ifBlank { "Reminder" }
            return if (parsedTime.time != null) {
                VoiceCommand.CreateTask(
                    rawTranscript = trimmed,
                    title = title,
                    scheduledDate = targetDate,
                    scheduledTime = parsedTime.time,
                    alsoCreateReminder = true,
                )
            } else {
                VoiceCommand.ClarificationNeeded(
                    rawTranscript = trimmed,
                    question = "What time should I remind you about \"$title\"?",
                    options = listOf(
                        ClarificationOption("9:00 AM", "$trimmed at 9 AM"),
                        ClarificationOption("4:00 PM", "$trimmed at 4 PM"),
                        ClarificationOption("7:00 PM", "$trimmed at 7 PM"),
                    ),
                )
            }
        }

        // 13. Task fallback
        val parsedTime = parseSingleTime(lower, nowTime, requireAmPmCheck = true)
        if (parsedTime.isAmbiguousAmPm && parsedTime.ambiguousHour != null) {
            return buildAmPmClarification(trimmed, parsedTime.ambiguousHour, parsedTime.ambiguousMinute)
        }
        val cleanTaskTitle = extractCleanTitle(trimmed)
        if (cleanTaskTitle.length >= 2) {
            return VoiceCommand.CreateTask(
                rawTranscript = trimmed,
                title = cleanTaskTitle,
                scheduledDate = targetDate,
                scheduledTime = parsedTime.time,
                alsoCreateReminder = parsedTime.time != null,
            )
        }

        return VoiceCommand.ClarificationNeeded(
            rawTranscript = trimmed,
            question = "Could you rephrase what you'd like to create or check?",
        )
    }

    private fun parseAlarmCommand(
        raw: String,
        lower: String,
        targetDate: LocalDate,
        repeatWeekdays: Set<DayOfWeek>,
    ): VoiceCommand {
        val parsedTime = parseSingleTime(lower, LocalTime.of(6, 30), requireAmPmCheck = true)
        if (parsedTime.isAmbiguousAmPm && parsedTime.ambiguousHour != null) {
            return buildAmPmClarification(raw, parsedTime.ambiguousHour, parsedTime.ambiguousMinute)
        }
        val time = parsedTime.time ?: return VoiceCommand.ClarificationNeeded(
            rawTranscript = raw,
            question = "What time should I set the alarm?",
            options = listOf(
                ClarificationOption("6:00 AM", "$raw at 6 AM"),
                ClarificationOption("6:30 AM", "$raw at 6:30 AM"),
                ClarificationOption("7:00 AM", "$raw at 7 AM"),
            ),
        )
        val matchedSound = matchAlarmSound(lower)
        val label = extractAlarmLabel(raw).ifBlank { "Focus alarm" }
        return VoiceCommand.CreateFocusAlarm(
            rawTranscript = raw,
            label = label,
            hour = time.hour,
            minute = time.minute,
            repeatWeekdays = repeatWeekdays,
            soundUri = matchedSound?.uri,
            soundTitle = matchedSound?.title,
        )
    }

    private fun parseUpdateCommand(
        raw: String,
        lower: String,
        targetDate: LocalDate,
        nowTime: LocalTime,
    ): VoiceCommand {
        val parsedTime = parseSingleTime(lower, nowTime, requireAmPmCheck = true)
        if (parsedTime.isAmbiguousAmPm && parsedTime.ambiguousHour != null) {
            return buildAmPmClarification(raw, parsedTime.ambiguousHour, parsedTime.ambiguousMinute)
        }
        val keyword = extractSearchKeyword(lower)
        return when {
            lower.contains("task") -> VoiceCommand.UpdateTask(
                rawTranscript = raw,
                searchKeyword = keyword,
                newDate = targetDate,
                newTime = parsedTime.time,
            )
            lower.contains("reminder") -> VoiceCommand.UpdateReminder(
                rawTranscript = raw,
                searchKeyword = keyword,
                newDate = targetDate,
                newTime = parsedTime.time,
            )
            else -> VoiceCommand.UpdateEvent(
                rawTranscript = raw,
                searchKeyword = keyword,
                newDate = if (lower.contains("today") || lower.contains("tomorrow") || lower.contains("kal")) targetDate else null,
                newStartTime = parsedTime.time,
            )
        }
    }

    private fun parseDeleteCommand(raw: String, lower: String): VoiceCommand {
        val keyword = extractSearchKeyword(lower)
        val parsedTime = parseSingleTime(lower, LocalTime.of(0, 0), requireAmPmCheck = false)
        return when {
            lower.contains("alarm") -> VoiceCommand.DeleteAlarm(
                rawTranscript = raw,
                searchKeyword = keyword,
                targetHour = parsedTime.time?.hour,
                targetMinute = parsedTime.time?.minute,
            )
            lower.contains("task") -> VoiceCommand.DeleteTask(rawTranscript = raw, searchKeyword = keyword)
            else -> VoiceCommand.DeleteEvent(rawTranscript = raw, searchKeyword = keyword)
        }
    }

    private fun matchAlarmSound(lower: String): MatchedAlarmSound? {
        val tones = RingtonePickerHelper.builtInTones
        val matched = when {
            lower.contains("dhol") -> tones.find { it.id == "pa_alarm_dhol_beat" }
            lower.contains("phonk") -> tones.find { it.id == "pa_alarm_phonk_pulse" }
            lower.contains("raga") -> tones.find { it.id == "pa_alarm_raga_wake" }
            lower.contains("urgent") || lower.contains("beep") -> tones.find { it.id == "pa_alarm_urgent_beep" }
            lower.contains("classic") || lower.contains("bell") || lower.contains("loud") -> tones.find { it.id == "pa_alarm_classic_loud" }
            lower.contains("calm") || lower.contains("chime") -> tones.find { it.id == "pa_chime_calm" }
            else -> null
        } ?: return null
        return MatchedAlarmSound(uri = matched.uriString, title = matched.title)
    }

    private fun resolveDate(lower: String, today: LocalDate): LocalDate {
        if (Regex("\\b(day after tomorrow|parso|parson)\\b|परसों").containsMatchIn(lower)) {
            return today.plusDays(2)
        }
        if (Regex("\\b(tomorrow|tmrw|kal)\\b|कल").containsMatchIn(lower)) {
            return today.plusDays(1)
        }
        if (Regex("\\b(today|tonight|aaj)\\b|आज").containsMatchIn(lower)) {
            return today
        }
        val mentionedDays = extractWeekdays(lower)
        if (mentionedDays.size == 1) {
            return today.with(TemporalAdjusters.nextOrSame(mentionedDays.first()))
        }
        return today
    }

    private fun extractWeekdays(lower: String): Set<DayOfWeek> =
        weekdayPatterns.mapNotNull { (regex, day) ->
            if (regex.containsMatchIn(lower)) day else null
        }.toSet()

    private fun nextMatchingDate(today: LocalDate, weekdays: Set<DayOfWeek>): LocalDate {
        for (i in 0L..7L) {
            val d = today.plusDays(i)
            if (d.dayOfWeek in weekdays) return d
        }
        return today
    }

    private fun parseSingleTime(
        lower: String,
        fallback: LocalTime,
        requireAmPmCheck: Boolean,
    ): ParsedTime {
        // Avoid parsing numbers inside "every" or date-only phrases
        val candidateMatches = singleTimeRegex.findAll(lower).toList()
        val match = candidateMatches.firstOrNull { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return@firstOrNull false
            val hasExplicitTag = m.groupValues[3].isNotBlank() || m.groupValues[2].isNotBlank() ||
                m.value.trimStart().startsWith("at ") || m.value.trimStart().startsWith("@")
            h in 0..23 && hasExplicitTag
        } ?: return ParsedTime(null)

        val hourRaw = match.groupValues[1].toIntOrNull() ?: return ParsedTime(null)
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        if (minute !in 0..59) return ParsedTime(null)

        val suffix = match.groupValues[3].lowercase(Locale.getDefault())
            .replace(".", "")
        val cue = contextMeridiem(lower)

        val resolvedMeridiem = when {
            suffix == "am" -> "am"
            suffix == "pm" -> "pm"
            cue != null -> cue
            else -> null
        }

        if (hourRaw > 12) {
            return ParsedTime(LocalTime.of(hourRaw.coerceIn(0, 23), minute))
        }
        if (resolvedMeridiem == null && requireAmPmCheck && hourRaw in 1..12) {
            return ParsedTime(
                time = null,
                isAmbiguousAmPm = true,
                ambiguousHour = hourRaw,
                ambiguousMinute = minute,
            )
        }
        val finalHour = applyMeridiem(hourRaw, resolvedMeridiem ?: if (fallback.hour >= 12) "pm" else "am")
        return ParsedTime(LocalTime.of(finalHour.coerceIn(0, 23), minute))
    }

    private fun contextMeridiem(lower: String): String? = when {
        morningCueRegex.containsMatchIn(lower) -> "am"
        afternoonCueRegex.containsMatchIn(lower) -> "pm"
        eveningCueRegex.containsMatchIn(lower) -> "pm"
        nightCueRegex.containsMatchIn(lower) -> "pm"
        else -> null
    }

    private fun applyMeridiem(hour: Int, meridiem: String?): Int {
        if (hour > 12 || meridiem == null) return hour.coerceIn(0, 23)
        return when (meridiem) {
            "am" -> if (hour == 12) 0 else hour
            "pm" -> if (hour == 12) 12 else hour + 12
            else -> hour
        }
    }

    private fun buildAmPmClarification(
        raw: String,
        hour: Int,
        minute: Int,
    ): VoiceCommand.ClarificationNeeded {
        val labelBase = if (minute == 0) "$hour" else "$hour:%02d".format(minute)
        return VoiceCommand.ClarificationNeeded(
            rawTranscript = raw,
            question = "Did you mean $labelBase AM or $labelBase PM?",
            options = listOf(
                ClarificationOption("$labelBase:00 AM".replace(":00 AM", if (minute == 0) ":00 AM" else " AM"), "$raw AM"),
                ClarificationOption("$labelBase:00 PM".replace(":00 PM", if (minute == 0) ":00 PM" else " PM"), "$raw PM"),
            ),
        )
    }

    private fun ClarificationFromRange(
        raw: String,
        sHour: Int,
        sMin: Int,
        eHour: Int,
        eMin: Int,
    ): VoiceCommand.ClarificationNeeded {
        val sText = if (sMin == 0) "$sHour" else "$sHour:%02d".format(sMin)
        val eText = if (eMin == 0) "$eHour" else "$eHour:%02d".format(eMin)
        return VoiceCommand.ClarificationNeeded(
            rawTranscript = raw,
            question = "Should $sText to $eText be AM or PM?",
            options = listOf(
                ClarificationOption("$sText–$eText AM", "$raw AM"),
                ClarificationOption("$sText–$eText PM", "$raw PM"),
            ),
        )
    }

    private fun inferCategory(lower: String): CalendarEventCategory = when {
        Regex("\\b(study|math|mathematics|physics|chemistry|exam|revision|read|homework|padhne|padhna)\\b").containsMatchIn(lower) -> CalendarEventCategory.STUDY
        Regex("\\b(walk|run|gym|exercise|workout|yoga|jog)\\b").containsMatchIn(lower) -> CalendarEventCategory.FITNESS
        Regex("\\b(meeting|standup|sync|call|client|interview)\\b").containsMatchIn(lower) -> CalendarEventCategory.MEETING
        Regex("\\b(work|coding|project|office|task)\\b").containsMatchIn(lower) -> CalendarEventCategory.WORK
        Regex("\\b(dinner|lunch|party|friends|family|movie)\\b").containsMatchIn(lower) -> CalendarEventCategory.SOCIAL
        else -> CalendarEventCategory.PERSONAL
    }

    private fun colorForCategory(category: CalendarEventCategory): CalendarEventColor = when (category) {
        CalendarEventCategory.STUDY -> CalendarEventColor.PERIWINKLE
        CalendarEventCategory.FITNESS -> CalendarEventColor.TEAL
        CalendarEventCategory.MEETING -> CalendarEventColor.TANGERINE
        CalendarEventCategory.WORK -> CalendarEventColor.SLATE
        CalendarEventCategory.SOCIAL -> CalendarEventColor.CORAL
        CalendarEventCategory.PERSONAL -> CalendarEventColor.PERIWINKLE
        CalendarEventCategory.OTHER -> CalendarEventColor.SLATE
    }

    private fun extractCleanTitle(
        raw: String,
        rangeHint: String? = null,
        locationHint: String? = null,
    ): String {
        var text = raw.trim()
        rangeHint?.let { text = text.replace(it, " ", ignoreCase = true) }
        locationHint?.let { text = text.replace(it, " ", ignoreCase = true) }
        val removals = listOf(
            Regex("""^(hey|ok|okay|please|pa-app|pa app)\s+""", RegexOption.IGNORE_CASE),
            Regex("""\b(remind me to|remind me|set a reminder to|set reminder to|reminder laga do|ka reminder laga do|ke liye time block kar do|time block kar do|ka schedule bana do|schedule bana do|schedule kar do|add task|create task|create event|add event)\b""", RegexOption.IGNORE_CASE),
            Regex("""\b(every|each|har)\s+(monday|tuesday|wednesday|thursday|friday|saturday|sunday|day|mon|tue|wed|thu|fri|sat|sun|,|\s|and)+""", RegexOption.IGNORE_CASE),
            Regex("""\b(day after tomorrow|tomorrow|today|tonight|parso|kal|aaj|subah|shaam|sham|dopahar|raat|morning|afternoon|evening|night|ko|ke liye|ka|ki|at|on|from|karne|baje|बजे|कल|आज|सुबह|शाम|रिमाइंडर|लगा दो)\b""", RegexOption.IGNORE_CASE),
            Regex("""\b\d{1,2}(:\d{2})?\s*(am|pm|a\.m\.|p\.m\.)?\b""", RegexOption.IGNORE_CASE),
            Regex("""[,.;:]+"""),
        )
        removals.forEach { rx -> text = text.replace(rx, " ") }
        text = text.replace(Regex("""\s+"""), " ").trim()
        return text.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    private fun extractAlarmLabel(raw: String): String {
        var text = raw.trim()
        val removals = listOf(
            Regex("""\b(wake me up|wake up|set an alarm|set alarm|alarm|uthana|utha do|utha dena|with the loud|with the|with|sound|tone|dhol|phonk|raga|classic|urgent|beep|loud|calm|tomorrow|today|kal|aaj|subah|shaam|morning|evening|night|at|for|baje|सुबह|अलार्म|उठाना)\b""", RegexOption.IGNORE_CASE),
            Regex("""\b\d{1,2}(:\d{2})?\s*(am|pm|a\.m\.|p\.m\.)?\b""", RegexOption.IGNORE_CASE),
            Regex("""[,.;:]+"""),
        )
        removals.forEach { rx -> text = text.replace(rx, " ") }
        return text.replace(Regex("""\s+"""), " ").trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    private fun extractSearchKeyword(lower: String): String {
        var text = lower
        val removals = listOf(
            Regex("""\b(move|reschedule|shift|postpone|change|delete|remove|cancel|hata do|hatao|badal do|my|the|event|meeting|task|reminder|alarm|to|at|for|tomorrow|today|kal|aaj|subah|shaam|morning|evening|am|pm|baje)\b"""),
            Regex("""\b\d{1,2}(:\d{2})?\b"""),
            Regex("""[,.;:]+"""),
        )
        removals.forEach { rx -> text = text.replace(rx, " ") }
        val cleaned = text.replace(Regex("""\s+"""), " ").trim()
        return if (cleaned.isNotBlank()) cleaned else if (lower.contains("meeting")) "meeting" else ""
    }

    private fun normalizeDigitsAndSpaces(input: String): String {
        // Convert Devanagari numerals (०-९) to ASCII digits cleanly
        val mapped = input.map { ch ->
            when (ch) {
                in '०'..'९' -> ('0' + (ch - '०'))
                else -> ch
            }
        }.joinToString("")
        return mapped.replace(Regex("""\s+"""), " ").trim()
    }
}
