package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerLooseDateTest {
    private val now = 1_765_000_000_000L // 6 Aralik 2025
    private fun day(s: String) = CareerDashboardEngine.parseTurkishDateDayMillis(s)

    @Test
    fun readsDateFromUrl() {
        val r = CareerDashboardEngine.looseDateDayMillis("Ilan", "", "https://x.gov.tr/2025/12/03/duyuru", now, emptySet())
        assertEquals(day("03.12.2025"), r)
    }

    @Test
    fun skipsFutureDeadlineKeepsPast() {
        val r = CareerDashboardEngine.looseDateDayMillis(
            "Ilan", "Duyuru 02.12.2025 son basvuru 20.12.2025", "https://x.gov.tr/a", now, emptySet()
        )
        assertEquals(day("02.12.2025"), r)
    }

    @Test
    fun excludedAndMissingGiveNull() {
        val ex = setOfNotNull(day("02.12.2025"))
        assertNull(CareerDashboardEngine.looseDateDayMillis("Ilan", "02.12.2025", "https://x.gov.tr/a", now, ex))
        assertNull(CareerDashboardEngine.looseDateDayMillis("Ilan", "tarih yok", "https://x.gov.tr/a", now, emptySet()))
    }
}
