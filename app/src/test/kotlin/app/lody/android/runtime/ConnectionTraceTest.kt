package app.lody.android.runtime

import org.junit.Assert.*
import org.junit.Test

class ConnectionTraceTest {
    @Test
    fun formatsRepoDiagnosticsWithSanitizedStreamKindAndErrorCode() {
        assertEquals(
            "420 repo_storage_fallback stream=meta code=quota_exceeded_error",
            ConnectionTrace.formatDiagnostic(
                stage = "repo_storage_fallback",
                stream = "meta",
                code = "quota_exceeded_error",
                elapsedMs = 420,
            ),
        )
        assertEquals(
            "500 repo_storage_backend stream=repo code=indexeddb",
            ConnectionTrace.formatDiagnostic(
                stage = "repo_storage_backend",
                stream = "repo",
                code = "indexeddb",
                elapsedMs = 500,
            ),
        )
        // Raw machine IDs are coarsened to "machine" and never echoed.
        assertEquals(
            "600 repo_room_persistence_error stream=machine code=invalid_state_error",
            ConnectionTrace.formatDiagnostic(
                stage = "repo_room_persistence_error",
                stream = "machine-secret-id-999",
                code = "invalid_state_error",
                elapsedMs = 600,
            ),
        )
        // Recovered stage without code omits code cleanly.
        assertEquals(
            "700 repo_room_recovered stream=session",
            ConnectionTrace.formatDiagnostic(
                stage = "repo_room_recovered",
                stream = "session",
                code = null,
                elapsedMs = 700,
            ),
        )
    }

    @Test
    fun dropsUnknownStagesAndUnsafeOrOversizedCodes() {
        assertNull(ConnectionTrace.formatDiagnostic(stage = "arbitrary_stage", stream = "meta", code = "ok"))

        for (unsafe in listOf(
            "Bearer secret-token",
            "https://streams.lody.ai/ds/lody/ws:meta",
            "UPPERCASE_CODE",
            "has spaces",
            "has-dash",
            "1starts_with_digit",
            "a".repeat(49),
            "{\"token\":\"secret\"}",
        )) {
            assertNull("Expected unsafe code to be rejected: $unsafe", ConnectionTrace.sanitizeCode(unsafe))
            val formatted = ConnectionTrace.formatDiagnostic(
                stage = "repo_open_failed",
                stream = "repo",
                code = unsafe,
                elapsedMs = 10,
            )
            assertEquals("10 repo_open_failed stream=repo", formatted)
        }
    }
}
