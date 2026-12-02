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

    @Test
    fun bufferTracksDisabledSourcesSeparatelyAndPrunesRemovedGoogleNewsFeeds() {
        val buffer = DiagnosticsBuffer(maxErrors = 20)
        buffer.recordDisabled("İş ve Kariyer", "Resmî İlan Portalı (ilan.gov.tr)", "Devre dışı · 0 öğe", nowMs = 5_000L)
        buffer.recordSuccess("İş ve Kariyer", "Kamu İlan Sistemi (SBB)", 200, 52, "52 ilan okundu", nowMs = 6_000L)
        assertTrue(buffer.snapshotErrors().isEmpty())

        val legacySourcesJson = """
            [
              {"group":"Haberler","sourceName":"Gündem","httpCode":403,"itemCount":0,"ok":false,"message":"HTTP 403"},
              {"group":"İş ve Kariyer","sourceName":"KPSS & Memur","httpCode":403,"itemCount":0,"ok":false,"message":"HTTP 403"},
              {"group":"İş ve Kariyer","sourceName":"Kamu İlan Sistemi (SBB)","httpCode":200,"itemCount":52,"ok":true,"message":"Güncel"}
            ]
        """.trimIndent()
        val legacyErrorsJson = """
            [
              {"timestampMs":1000,"group":"Haberler","sourceName":"Türkiye","reason":"HTTP 403"},
              {"timestampMs":2000,"group":"İş ve Kariyer","sourceName":"ÖSYM","reason":"Zaman aşımı"}
            ]
        """.trimIndent()
        val reloaded = DiagnosticsBuffer(maxErrors = 20)
        reloaded.loadFromJson(legacySourcesJson, legacyErrorsJson)
        assertEquals(1, reloaded.snapshotSources().size)
        assertEquals("Kamu İlan Sistemi (SBB)", reloaded.snapshotSources().first().sourceName)
        assertEquals(1, reloaded.snapshotErrors().size)
        assertEquals("ÖSYM", reloaded.snapshotErrors().first().sourceName)

        val disabledReloaded = DiagnosticsBuffer(maxErrors = 20)
        disabledReloaded.loadFromJson(buffer.exportSourcesJson(), buffer.exportErrorsJson())
        val disabledEntry = disabledReloaded.snapshotSources().first { it.sourceName.contains("ilan.gov.tr") }
        assertTrue(disabledEntry.disabled)
        assertFalse(disabledEntry.ok)
    }
}
