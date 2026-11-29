package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashTraceSanitizerTest {
    @Test
    fun preservesCrashSymbolsAndRedactsTheGeminiApiKey() {
        val apiKey = "AIzaSyA1b2C3d4E5f6G7h8I9j0K1l2M3n4O5p6"
        val trace = "java.lang.NullPointerException at performLaunchActivity: $apiKey"

        val sanitized = CrashTraceSanitizer.sanitizeCrashStackTrace(trace)

        assertTrue(sanitized.contains("java.lang.NullPointerException"))
        assertTrue(sanitized.contains("performLaunchActivity"))
        assertFalse(sanitized.contains(apiKey))
        assertTrue(sanitized.contains("[REDACTED_KEY]"))
    }

    @Test
    fun masksKnownKeyPrefixesEvenWhenTheKeyHasNoDigits() {
        val keys = listOf(
            "AIzaabcdefghijklmnop",
            "sk-abcdefghijklmnop",
            "gsk_abcdefghijklmnop"
        )

        val sanitized = CrashTraceSanitizer.sanitizeCrashStackTrace(keys.joinToString(" "))

        keys.forEach { assertFalse("Expected key to be masked: $it", sanitized.contains(it)) }
        assertEquals(3, sanitized.split("[REDACTED_KEY]").size - 1)
    }

    @Test
    fun masksBearerTokensUrlSecretParamsAndValidTckn() {
        val raw = "Authorization: Bearer super_secret_token_9911 " +
            "GET https://example.com/api?apikey=abc12345&token=tok999&access_token=acc888&secret=sec777 " +
            "TC=12345678950 Ref=12345678951"

        val sanitized = CrashTraceSanitizer.sanitizeCrashStackTrace(raw)

        assertFalse(sanitized.contains("super_secret_token_9911"))
        assertFalse(sanitized.contains("abc12345"))
        assertFalse(sanitized.contains("tok999"))
        assertFalse(sanitized.contains("acc888"))
        assertFalse(sanitized.contains("sec777"))
        assertFalse(sanitized.contains("12345678950"))
        assertTrue(sanitized.contains("12345678951"))
        assertTrue(sanitized.contains("[REDACTED_ID]"))
    }
}
