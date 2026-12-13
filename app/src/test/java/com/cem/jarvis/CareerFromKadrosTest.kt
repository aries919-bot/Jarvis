package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerFromKadrosTest {
    @Test
    fun kadroKompaktSatirOlur() {
        val e = KadroEntry(
            "MÜ-1", "MÜHENDİS (Bilgisayar)", 2,
            "MÜ-1 MÜHENDİS (Bilgisayar) 2 kişi\nLisans mezunu olmak.\nKPSS (P3) puan türünden en az 70 puan almış olmak.\nÖrgün öğrenci olmamak."
        )
        val p = CareerPositionParser.fromKadros(listOf(e)).single()
        assertEquals("MÜHENDİS (Bilgisayar)", p.name)
        assertEquals(CareerPositionLevel.BACHELOR, p.level)
        assertEquals(2, p.quota)
        assertEquals("P3", p.kpssType)
        assertEquals(70, p.kpssMin)
        assertTrue(p.extraConditions.any { it.contains("Örgün") })
    }
}
