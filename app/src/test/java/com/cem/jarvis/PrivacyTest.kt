package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyTest {
    @Test
    fun masksTcknOnlyWhenOfficialChecksPass() {
        assertEquals("Kimlik [TC]", Privacy.sanitizeCloudText("Kimlik 12345678950"))
        assertEquals("12345678951", Privacy.sanitizeCloudText("12345678951"))
    }

    @Test
    fun doesNotTreatAddressMarkerFragmentsInsideWordsAsAddresses() {
        assertEquals("disk 2 doldu", Privacy.sanitizeCloudText("disk 2 doldu"))
        assertEquals("piano 3 tane", Privacy.sanitizeCloudText("piano 3 tane"))
    }

    @Test
    fun masksWholeGskKeyIncludingItsPrefix() {
        val fakeKey = "gsk_" + "a1".repeat(18)
        assertEquals(40, fakeKey.length)
        val sanitized = Privacy.sanitizeCloudText(fakeKey)
        assertEquals("[ANAHTAR]", sanitized)
        assertFalse(sanitized.startsWith("gsk_"))
        assertTrue(sanitized.startsWith("[ANAHTAR]"))
    }

    @Test
    fun masksNeighborhoodAndFollowingAddressAsOneValue() {
        assertEquals(
            "[ADRES]",
            Privacy.sanitizeCloudText("Yenişehir Mah. Atatürk Cad. No: 12 Daire: 3")
        )
    }

    @Test
    fun masksEmailIbanPhoneAndSecretsInCloudPayloads() {
        val raw = "İletişim: test@example.com, Tel: 0532 111 22 33, IBAN: TR12 0001 0002 0003 0004 0005 06, " +
            "TCKN: 12345678950, api_key=my_secret_value"
        val sanitized = Privacy.sanitizeCloudText(raw)

        assertFalse(sanitized.contains("test@example.com"))
        assertFalse(sanitized.contains("0532 111 22 33"))
        assertFalse(sanitized.contains("TR12 0001"))
        assertFalse(sanitized.contains("12345678950"))
        assertFalse(sanitized.contains("my_secret_value"))
        assertTrue(sanitized.contains("[EPOSTA]"))
        assertTrue(sanitized.contains("[TELEFON]"))
        assertTrue(sanitized.contains("[IBAN]"))
        assertTrue(sanitized.contains("[TC]"))
    }
}
