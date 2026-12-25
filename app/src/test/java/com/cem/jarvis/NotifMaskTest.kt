package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class NotifMaskTest {
    @Test
    fun masksVerificationCodes() {
        assertEquals("Doğrulama kodunuz [KOD].", NotifMask.mask("Doğrulama kodunuz 123456."))
        assertEquals("ŞİFRENİZ: [KOD]", NotifMask.mask("ŞİFRENİZ: 4821"))
        assertEquals("G-[KOD]", NotifMask.mask("G-654321", "Google doğrulama G-654321"))
        assertEquals("OTP [KOD]", NotifMask.mask("OTP 123 456"))
    }

    @Test
    fun keepsOrdinaryNumbers() {
        assertEquals("Toplantı 1430 numaralı odada", NotifMask.mask("Toplantı 1430 numaralı odada"))
        assertEquals("Kod ile 1500 TL indirim", NotifMask.mask("Kod ile 1500 TL indirim"))
        assertEquals("Barkod 12345678", NotifMask.mask("Barkod 12345678"))
    }
}
