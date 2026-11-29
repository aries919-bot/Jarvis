package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDiagnosticsAndKeysTest {

    @Test
    fun sanitizerMasksTokensHeadersEmailsAndKeys() {
        val raw = "HTTP 401 X-Finnhub-Token: finnhub_secret_value_12345 " +
            "url=https://api.example.org?api_key=AIzaSyTestSecretKey1234567890 " +
            "Authorization: Bearer bearer_token_xyz_999 user=cem.test@example.com"

        val masked = DiagnosticsSanitizer.maskReason(raw)

        assertFalse(masked.contains("finnhub_secret_value_12345"))
        assertFalse(masked.contains("AIzaSyTestSecretKey1234567890"))
        assertFalse(masked.contains("bearer_token_xyz_999"))
        assertFalse(masked.contains("cem.test@example.com"))
    }

    @Test
    fun bufferCapsErrorsAtFiftyAndPreservesLastSuccessTimestamp() {
        val buffer = DiagnosticsBuffer(maxErrors = 50)
        buffer.recordSuccess("Piyasa", "Finnhub Hisse", 200, 4, "Güncel", nowMs = 1_000L)
        buffer.recordError("Piyasa", "Finnhub Hisse", 429, "HTTP 429 token=abc123456", nowMs = 2_000L)

        val source = buffer.snapshotSources().first()
        assertEquals(1_000L, source.lastSuccessAtMs)
        assertEquals(2_000L, source.lastAttemptAtMs)
        assertEquals(429, source.httpCode)
        assertFalse(source.ok)
        assertFalse(source.message.contains("abc123456"))

        for (i in 1..60) {
            buffer.recordError("Haberler", "BBC Türkçe", 503, "Hata #$i", nowMs = 10_000L + i)
        }
        val errors = buffer.snapshotErrors()
        assertEquals(50, errors.size)
        assertTrue(errors.first().reason.contains("#60"))

        val reloaded = DiagnosticsBuffer(maxErrors = 50)
        reloaded.loadFromJson(buffer.exportSourcesJson(), buffer.exportErrorsJson())
        assertEquals(50, reloaded.snapshotErrors().size)
        assertEquals(buffer.snapshotSources().size, reloaded.snapshotSources().size)
    }
}
