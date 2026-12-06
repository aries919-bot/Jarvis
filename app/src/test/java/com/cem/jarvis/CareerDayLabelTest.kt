package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CareerDayLabelTest {

    @Test
    fun undatedWithoutPrefsSaysNoDate() {
        val hit = Net.Hit("Genel bir ilan başlığı burada", "https://example.gov.tr/ilan-1", "")
        assertEquals("Tarih yok", CareerDashboardEngine.dayGroupLabelForHit(null, hit))
    }

    @Test
    fun undatedLabelNeverClaimsPublishedToday() {
        val hit = Net.Hit("Genel bir ilan başlığı burada", "https://example.gov.tr/ilan-2", "")
        assertFalse(CareerDashboardEngine.dayGroupLabelForHit(null, hit).contains("Bugün"))
    }
}
