package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerExpectedHiresTest {
    @Test
    fun sureDoluncaKalkar() {
        val until = CareerExpectedHires.all.first().showUntilMs
        assertEquals(1, CareerExpectedHires.active(until - 1).size)
        assertTrue(CareerExpectedHires.active(until).isEmpty())
    }

    @Test
    fun kartlarHttpsBaglantiliVeIlanDegilUyarisiVar() {
        CareerExpectedHires.all.forEach {
            assertTrue(it.newsUrl.startsWith("https://"))
            assertTrue(it.officialUrl.startsWith("https://"))
            assertTrue(it.note.contains("ilan değildir"))
        }
    }

    @Test
    fun resmiIlanCikincaKartKalkar() {
        val now = CareerExpectedHires.all.first().showUntilMs - 1
        assertEquals(1, CareerExpectedHires.active(now, listOf("Ankara Üniversitesi personel alımı")).size)
        assertTrue(CareerExpectedHires.active(now, listOf("SAĞLIK BAKANLIĞI 38.000 PERSONEL ALACAK")).isEmpty())
    }

    @Test
    fun publishedGivesMatchingOfficialTitle() {
        val now = 1_700_000_000_000L
        assertEquals(0, CareerExpectedHires.published(now, listOf("Ankara Valiliği alım ilanı")).size)
        val r = CareerExpectedHires.published(now, listOf("T.C. Sağlık Bakanlığı personel alım ilanı"))
        assertEquals(1, r.size)
        assertEquals("T.C. Sağlık Bakanlığı personel alım ilanı", r[0].second)
    }
}
