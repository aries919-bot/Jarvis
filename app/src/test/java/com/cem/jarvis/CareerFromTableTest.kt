package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerFromTableTest {
    @Test
    fun unvanSayiSatirlari() {
        val t = "SÖZLEŞMELİ POZİSYONLARIN DAĞILIMI\nVeteriner Hekim: 46\nZiraat Mühendisi · 18\nBüro Personeli 14\nDestek Personeli (Şoför) 5\nToplam 128\nAçıklama metni."
        val p = CareerPositionParser.fromTable(t)
        assertEquals(listOf("Veteriner Hekim", "Ziraat Mühendisi", "Büro Personeli", "Destek Personeli (Şoför)"), p.map { it.name })
        assertEquals(46, p[0].quota)
    }

    @Test
    fun sayiOnde() {
        val p = CareerPositionParser.fromTable("1 Avukat\n8 Kimyager\n3 Biyolog\nbaşka satır")
        assertEquals(3, p.size)
        assertEquals(8, p[1].quota)
    }

    @Test
    fun duzMetinBosDoner() {
        assertTrue(CareerPositionParser.fromTable("Adaylar başvuru yapacaktır.\nMadde 5\nKPSS 50").isEmpty())
    }
}
