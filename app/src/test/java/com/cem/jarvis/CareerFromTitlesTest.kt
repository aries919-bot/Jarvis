package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerFromTitlesTest {
    @Test
    fun unvanlariVeSayilariBulur() {
        val t = "1 ZİRAAT MÜHENDİSİ 18 kişi Lisans. 2 Veteriner Hekim 46 Büro Personeli 14 aşçı"
        val p = CareerPositionParser.fromTitles(t)
        val names = p.map { it.name }
        assertTrue(names.containsAll(listOf("Ziraat Mühendisi", "Veteriner Hekim", "Büro Personeli", "Aşçı")))
        assertEquals(46, p.first { it.name == "Veteriner Hekim" }.quota)
    }

    @Test
    fun tekUnvanBosDoner() {
        assertTrue(CareerPositionParser.fromTitles("Avukat alınacaktır").isEmpty())
    }
}
