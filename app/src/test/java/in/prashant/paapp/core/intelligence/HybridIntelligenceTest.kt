package `in`.prashant.paapp.core.intelligence

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HybridIntelligenceTest {

    @Test
    fun toolValidator_acceptsValidDraftTaskAndRejectsUnauthorizedOrSensitive() {
        val valid = AssistantToolSchemaValidator.validate(
            AssistantToolCall(
                toolName = "draft_task",
                arguments = mapOf("title" to "Review notes", "date" to "2026-12-30", "time" to "16:00"),
            ),
        )
        assertTrue(valid is ToolValidationResult.Valid)

        val unauthorized = AssistantToolSchemaValidator.validate(
            AssistantToolCall(toolName = "drop_table", arguments = emptyMap()),
        )
        assertTrue(unauthorized is ToolValidationResult.Rejected)

        val sqlInjection = AssistantToolSchemaValidator.validate(
            AssistantToolCall(toolName = "list_schedule", arguments = mapOf("sql" to "DELETE FROM tasks")),
        )
        assertTrue(sqlInjection is ToolValidationResult.Rejected)

        val gpsLeak = AssistantToolSchemaValidator.validate(
            AssistantToolCall(toolName = "get_fitness_summary", arguments = mapOf("latitude" to 28.6)),
        )
        assertTrue(gpsLeak is ToolValidationResult.Rejected)

        val badBounds = AssistantToolSchemaValidator.validate(
            AssistantToolCall(toolName = "propose_focus_alarm", arguments = mapOf("label" to "Wake", "hour" to 27, "minute" to 0)),
        )
        assertTrue(badBounds is ToolValidationResult.Rejected)
    }

    @Test
    fun router_handlesSimpleCommandLocallyEvenWithoutBackend() = runTest {
        val router = HybridIntelligenceRouter(UnconfiguredOfflineBackendClient)
        val outcome = router.route("How many steps have I walked today?", LocalDate.of(2026, 12, 29))
        assertTrue(outcome is HybridRoutingOutcome.HandledLocally)
    }

    @Test
    fun router_fallsBackGracefullyOnUnconfiguredTimeoutAndError() = runTest {
        val unconfigured = HybridIntelligenceRouter(UnconfiguredOfflineBackendClient)
        val r1 = unconfigured.route("Help me plan revision sessions for my exam")
        assertTrue(r1 is HybridRoutingOutcome.FallbackNotice)

        val timeoutClient = object : AssistantBackendClient {
            override val isConfigured: Boolean = true
            override suspend fun sendRequest(request: AssistantBackendRequest) = AssistantBackendResult.Timeout()
        }
        val r2 = HybridIntelligenceRouter(timeoutClient).route("Help me plan revision sessions")
        assertTrue(r2 is HybridRoutingOutcome.FallbackNotice)
        assertTrue((r2 as HybridRoutingOutcome.FallbackNotice).message.contains("offline", ignoreCase = true))

        val errorClient = object : AssistantBackendClient {
            override val isConfigured: Boolean = true
            override suspend fun sendRequest(request: AssistantBackendRequest) = AssistantBackendResult.Error("503")
        }
        val r3 = HybridIntelligenceRouter(errorClient).route("I have too many things tomorrow. Help me prioritize.")
        assertTrue(r3 is HybridRoutingOutcome.FallbackNotice)
    }

    @Test
    fun router_filtersInvalidCloudToolsOut() = runTest {
        val mixedClient = object : AssistantBackendClient {
            override val isConfigured: Boolean = true
            override suspend fun sendRequest(request: AssistantBackendRequest) = AssistantBackendResult.Success(
                replySummary = "Proposed 1 valid task.",
                proposedToolCalls = listOf(
                    AssistantToolCall("draft_task", mapOf("title" to "Revise Ch 3", "date" to "2026-12-30")),
                    AssistantToolCall("exec_shell", mapOf("command" to "rm -rf")),
                ),
            )
        }
        val out = HybridIntelligenceRouter(mixedClient).route("Help me plan revision sessions")
        assertTrue(out is HybridRoutingOutcome.CloudResult)
        val cr = out as HybridRoutingOutcome.CloudResult
        assertEquals(1, cr.validatedTools.size)
        assertEquals(1, cr.rejectedReasons.size)
    }
}
