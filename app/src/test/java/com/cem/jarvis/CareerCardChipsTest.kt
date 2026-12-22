package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerCardChipsTest {
    @Test
    fun sonGunCipleri() {
        assertEquals("Bugün son gün", CareerCardChips.deadline("22 Aralık 2026", 0L, false, false).text)
        val c = CareerCardChips.deadline("23 Aralık 2026", 1L, false, false)
        assertEquals("Son: 23 Aralık (1 gün)", c.text)
        assertEquals(CareerCardChips.Tone.DANGER, c.tone)
        assertEquals(CareerCardChips.Tone.NEUTRAL, CareerCardChips.deadline("30 Aralık 2026", 12L, false, false).tone)
        assertEquals("Süresi doldu", CareerCardChips.deadline("1 Aralık 2026", -3L, true, false).text)
        assertEquals("İptal edildi", CareerCardChips.deadline("--", null, false, true).text)
        assertEquals("Tarih ilanda", CareerCardChips.deadline("--", null, false, false).text)
    }

    @Test
    fun kadroCipi() {
        assertEquals("59 kişi", CareerCardChips.quota("59 kadro")!!.text)
        assertEquals("1.200 kişi", CareerCardChips.quota("1.200")!!.text)
        assertNull(CareerCardChips.quota(null))
        assertNull(CareerCardChips.quota("--"))
        assertEquals(1200, CareerCardChips.quotaNumber("1.200"))
        assertEquals("80 ilan · 1845 kadro", CareerCardChips.summary(80, 1845))
    }
}
