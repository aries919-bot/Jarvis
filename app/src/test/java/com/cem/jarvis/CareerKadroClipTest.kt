package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerKadroClipTest {
    @Test
    fun kisaMaddeAynenKalir() {
        assertEquals("a- kısa madde", CareerKadroParser.clipItem("a- kısa madde"))
    }

    @Test
    fun uzunMaddeKelimeOrtasindaKesilmez() {
        val long = "a- " + "bilgisayar ".repeat(60).trim()
        val clipped = CareerKadroParser.clipItem(long, 100)
        assertTrue(clipped.endsWith("…"))
        assertTrue(clipped.length <= 101)
        assertTrue(clipped.removeSuffix("…").endsWith("bilgisayar"))
    }

    @Test
    fun uzunSartMaddesiTamGelirDigerleriKorunur() {
        val entry = KadroEntry(
            "MÜ-1", "Mühendis", 1,
            "MÜ-1 Mühendis 1 kişi\na- " + "bilgisayar ".repeat(80).trim() + "\nb- 2026 KPSS P3 puan"
        )
        val lines = CareerKadroParser.conditionLines(entry)
        assertEquals(2, lines.size)
        assertTrue(lines[0].endsWith("…"))
        assertTrue(lines[0].length <= 401)
        assertEquals("b- 2026 KPSS P3 puan", lines[1])
    }
}
