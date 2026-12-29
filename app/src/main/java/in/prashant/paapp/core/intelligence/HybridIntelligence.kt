package `in`.prashant.paapp.core.intelligence

import `in`.prashant.paapp.core.voice.LocalVoiceCommandParser
import `in`.prashant.paapp.core.voice.VoiceCommand
import java.time.LocalDate
import java.time.LocalTime

/**
 * Controlled allowlist of tool names permitted for any future OpenAI-backed gateway.
 * OpenAI must never execute arbitrary SQL or unrestricted Android operations.
 */
enum class AllowedAssistantTool(val schemaName: String) {
    LIST_SCHEDULE("list_schedule"),
    GET_FITNESS_SUMMARY("get_fitness_summary"),
    FIND_AVAILABLE_TIME("find_available_time"),
    DRAFT_TASK("draft_task"),
    DRAFT_REMINDER("draft_reminder"),
    DRAFT_CALENDAR_EVENT("draft_calendar_event"),
    PROPOSE_FOCUS_ALARM("propose_focus_alarm"),
}

data class AssistantToolCall(
    val toolName: String,
    val arguments: Map<String, Any?>,
)

sealed interface ToolValidationResult {
    data class Valid(
        val tool: AllowedAssistantTool,
        val sanitizedArgs: Map<String, Any?>,
    ) : ToolValidationResult

    data class Rejected(val reason: String) : ToolValidationResult
}

data class SanitizedAssistantContext(
    val localDate: LocalDate,
    val timezoneId: String,
    val todaySteps: Int,
    val upcomingEventTitlesAndTimes: List<String>,
)

data class AssistantBackendRequest(
    val prompt: String,
    val context: SanitizedAssistantContext,
    val allowedTools: List<String> = AllowedAssistantTool.entries.map { it.schemaName },
)

sealed interface AssistantBackendResult {
    data class Success(
        val replySummary: String,
        val proposedToolCalls: List<AssistantToolCall> = emptyList(),
    ) : AssistantBackendResult

    data class OfflineFallback(val reason: String) : AssistantBackendResult
    data class Timeout(val message: String = "Assistant backend timed out.") : AssistantBackendResult
    data class Error(val message: String) : AssistantBackendResult
}

interface AssistantBackendClient {
    val isConfigured: Boolean
    suspend fun sendRequest(request: AssistantBackendRequest): AssistantBackendResult
}

/**
 * Default safe offline client shipped in PA-App. Holds NO API keys and makes NO network calls.
 * Can be swapped cleanly with an authenticated backend-gateway client after explicit approval.
 */
object UnconfiguredOfflineBackendClient : AssistantBackendClient {
    override val isConfigured: Boolean = false

    override suspend fun sendRequest(request: AssistantBackendRequest): AssistantBackendResult =
        AssistantBackendResult.OfflineFallback(
            reason = "Cloud AI assistant is not enabled yet. Routine tasks, events, alarms, schedule queries, and step lookups work 100% locally offline.",
        )
}

/**
 * Validates every proposed AI tool invocation against the strict allowlist, sanitizes bounds,
 * and rejects forbidden sensitive keys (GPS coordinates, camera frames, SQL, API keys).
 */
object AssistantToolSchemaValidator {

    private val allowedToolsByName = AllowedAssistantTool.entries.associateBy { it.schemaName }

    private val forbiddenKeys = setOf(
        "sql", "query", "rawsql", "command", "exec", "shell",
        "latitude", "longitude", "gps", "routepoints", "homereference",
        "camera", "frame", "image", "photo", "apikey", "token", "secret",
    )

    fun validate(call: AssistantToolCall): ToolValidationResult {
        val tool = allowedToolsByName[call.toolName.trim()]
            ?: return ToolValidationResult.Rejected("Unauthorized tool '${call.toolName}' is not in allowlist.")

        // Block any forbidden sensitive/arbitrary arguments
        for (key in call.arguments.keys) {
            if (key.lowercase() in forbiddenKeys) {
                return ToolValidationResult.Rejected("Forbidden argument '$key' rejected for privacy/security.")
            }
        }

        val sanitized = mutableMapOf<String, Any?>()
        return when (tool) {
            AllowedAssistantTool.LIST_SCHEDULE,
            AllowedAssistantTool.GET_FITNESS_SUMMARY,
            AllowedAssistantTool.FIND_AVAILABLE_TIME,
            -> {
                val dateStr = call.arguments["date"]?.toString()
                if (dateStr != null && runCatching { LocalDate.parse(dateStr) }.isFailure) {
                    return ToolValidationResult.Rejected("Invalid ISO date '$dateStr'.")
                }
                if (dateStr != null) sanitized["date"] = dateStr
                ToolValidationResult.Valid(tool, sanitized)
            }

            AllowedAssistantTool.DRAFT_TASK,
            AllowedAssistantTool.DRAFT_REMINDER,
            -> {
                val title = call.arguments["title"]?.toString()?.trim().orEmpty()
                if (title.isEmpty() || title.length > 140) {
                    return ToolValidationResult.Rejected("Title must be 1–140 characters.")
                }
                sanitized["title"] = title
                val dateStr = call.arguments["date"]?.toString() ?: return ToolValidationResult.Rejected("Missing date.")
                if (runCatching { LocalDate.parse(dateStr) }.isFailure) {
                    return ToolValidationResult.Rejected("Invalid date '$dateStr'.")
                }
                sanitized["date"] = dateStr
                val timeStr = call.arguments["time"]?.toString()
                if (timeStr != null) {
                    if (runCatching { LocalTime.parse(timeStr) }.isFailure) {
                        return ToolValidationResult.Rejected("Invalid time '$timeStr'.")
                    }
                    sanitized["time"] = timeStr
                }
                ToolValidationResult.Valid(tool, sanitized)
            }

            AllowedAssistantTool.DRAFT_CALENDAR_EVENT -> {
                val title = call.arguments["title"]?.toString()?.trim().orEmpty()
                if (title.isEmpty() || title.length > 140) {
                    return ToolValidationResult.Rejected("Event title must be 1–140 characters.")
                }
                val startDate = call.arguments["startDate"]?.toString() ?: return ToolValidationResult.Rejected("Missing startDate.")
                val startTime = call.arguments["startTime"]?.toString() ?: return ToolValidationResult.Rejected("Missing startTime.")
                val endTime = call.arguments["endTime"]?.toString() ?: return ToolValidationResult.Rejected("Missing endTime.")
                if (runCatching { LocalDate.parse(startDate) }.isFailure ||
                    runCatching { LocalTime.parse(startTime) }.isFailure ||
                    runCatching { LocalTime.parse(endTime) }.isFailure
                ) {
                    return ToolValidationResult.Rejected("Invalid event date/time format.")
                }
                sanitized["title"] = title
                sanitized["startDate"] = startDate
                sanitized["startTime"] = startTime
                sanitized["endTime"] = endTime
                ToolValidationResult.Valid(tool, sanitized)
            }

            AllowedAssistantTool.PROPOSE_FOCUS_ALARM -> {
                val label = call.arguments["label"]?.toString()?.trim().orEmpty().ifBlank { "Focus alarm" }
                val hour = (call.arguments["hour"] as? Number)?.toInt()
                    ?: return ToolValidationResult.Rejected("Missing numeric hour.")
                val minute = (call.arguments["minute"] as? Number)?.toInt()
                    ?: return ToolValidationResult.Rejected("Missing numeric minute.")
                if (hour !in 0..23 || minute !in 0..59) {
                    return ToolValidationResult.Rejected("Alarm hour/minute out of bounds.")
                }
                sanitized["label"] = label.take(80)
                sanitized["hour"] = hour
                sanitized["minute"] = minute
                ToolValidationResult.Valid(tool, sanitized)
            }
        }
    }

    /**
     * Strips sensitive fields before constructing any optional future cloud request.
     * Precise GPS coordinates, home reference points, camera data, and personal notes
     * are never transmitted.
     */
    fun buildMinimalContext(
        localDate: LocalDate,
        timezoneId: String,
        todaySteps: Int,
        scheduleSummaryLines: List<String>,
    ): SanitizedAssistantContext = SanitizedAssistantContext(
        localDate = localDate,
        timezoneId = timezoneId,
        todaySteps = todaySteps.coerceAtLeast(0),
        upcomingEventTitlesAndTimes = scheduleSummaryLines.take(20),
    )
}

sealed interface HybridRoutingOutcome {
    data class HandledLocally(val command: VoiceCommand) : HybridRoutingOutcome
    data class CloudResult(
        val replySummary: String,
        val validatedTools: List<ToolValidationResult.Valid>,
        val rejectedReasons: List<String>,
    ) : HybridRoutingOutcome
    data class FallbackNotice(
        val command: VoiceCommand,
        val message: String,
    ) : HybridRoutingOutcome
}

/**
 * Hybrid Local + Cloud Intelligence Router.
 * Always resolves predictable commands deterministically on-device first (fast, private, offline).
 * Routes complex multi-step natural-language prompts to the secure backend client only if configured;
 * otherwise returns an honest local fallback.
 */
class HybridIntelligenceRouter(
    private val backendClient: AssistantBackendClient = UnconfiguredOfflineBackendClient,
) {

    suspend fun route(
        transcript: String,
        today: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now(),
        contextProvider: () -> SanitizedAssistantContext = {
            SanitizedAssistantContext(
                localDate = today,
                timezoneId = "UTC",
                todaySteps = 0,
                upcomingEventTitlesAndTimes = emptyList(),
            )
        },
    ): HybridRoutingOutcome {
        val localParsed = LocalVoiceCommandParser.parse(transcript, today, nowTime)
        if (localParsed !is VoiceCommand.ComplexAiRequest) {
            return HybridRoutingOutcome.HandledLocally(localParsed)
        }

        if (!backendClient.isConfigured) {
            return HybridRoutingOutcome.FallbackNotice(
                command = localParsed,
                message = "Cloud AI planning is not connected yet. Local commands (tasks, reminders, events, alarms, schedule, free time, and steps) work offline right now.",
            )
        }

        val req = AssistantBackendRequest(
            prompt = transcript.trim(),
            context = contextProvider(),
        )
        return when (val result = backendClient.sendRequest(req)) {
            is AssistantBackendResult.Success -> {
                val valid = mutableListOf<ToolValidationResult.Valid>()
                val rejected = mutableListOf<String>()
                result.proposedToolCalls.forEach { call ->
                    when (val check = AssistantToolSchemaValidator.validate(call)) {
                        is ToolValidationResult.Valid -> valid.add(check)
                        is ToolValidationResult.Rejected -> rejected.add(check.reason)
                    }
                }
                HybridRoutingOutcome.CloudResult(
                    replySummary = result.replySummary,
                    validatedTools = valid,
                    rejectedReasons = rejected,
                )
            }
            is AssistantBackendResult.OfflineFallback ->
                HybridRoutingOutcome.FallbackNotice(localParsed, result.reason)
            is AssistantBackendResult.Timeout ->
                HybridRoutingOutcome.FallbackNotice(localParsed, "${result.message} Using offline mode.")
            is AssistantBackendResult.Error ->
                HybridRoutingOutcome.FallbackNotice(localParsed, "Assistant unavailable: ${result.message} Using offline mode.")
        }
    }
}
