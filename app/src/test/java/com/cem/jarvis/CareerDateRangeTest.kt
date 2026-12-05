package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerDateRangeTest {
    private val now = 1_796_450_400_000L // 5 Aralik 2026 09:00 (Istanbul)

    @Test
    fun yearlessSameMonthRange() {
        val r = CareerListingParser.extractDateRange("ISTANBUL UNIVERSITESI 59 ADET SOZLESMELI PERSONEL ALACAK ( 5 Aralık - 22 Aralık)", now)
        assertEquals("05.12.2026" to "22.12.2026", r)
    }

    @Test
    fun yearlessRangeCrossingYear() {
        val r = CareerListingParser.extractDateRange("ANKARA KALKINMA AJANSI 2 SUREKLI ISCI ALACAK ( 25 Aralık - 11 Ocak)", now)
        assertEquals("25.12.2026" to "11.01.2027", r)
    }
}
