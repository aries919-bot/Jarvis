package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSafetyTest {

    @Test
    fun acceptsValidHttpsUrls() {
        assertEquals("https://www.tcmb.gov.tr/kurlar/today.xml", UrlSafety.sanitizeHttpsUrl("  https://www.tcmb.gov.tr/kurlar/today.xml  "))
        assertEquals("HTTPS://EXAMPLE.COM/path?q=1", UrlSafety.sanitizeHttpsUrl("HTTPS://EXAMPLE.COM/path?q=1"))
        assertTrue(UrlSafety.isValidHttpsUrl("https://api.themoviedb.org/3/movie/popular"))
    }

    @Test
    fun rejectsInsecureNonHttpsAndMalformedUrls() {
        val rejected = listOf(
            null,
            "",
            "   ",
            "http://example.com",
            "http://www.tcmb.gov.tr/kurlar/today.xml",
            "javascript:alert(1)",
            "intent://scan/#Intent;scheme=zxing;end",
            "file:///data/data/com.cem.jarvis/shared_prefs/j.xml",
            "content://com.android.externalstorage.documents/document/1",
            "https://",
            "https://example.com/a b",
            "https://user:pass@example.com/secret",
            "https://user@example.com",
            "not a url"
        )
        rejected.forEach { url ->
            assertNull("Expected rejected URL: $url", UrlSafety.sanitizeHttpsUrl(url))
            assertFalse("Expected isValidHttpsUrl false for: $url", UrlSafety.isValidHttpsUrl(url))
        }
    }
}
