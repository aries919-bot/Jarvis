package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerInitialsTest {
    @Test
    fun takesFirstTwoMeaningfulWords() {
        assertEquals("AK", CareerInitials.of("T.C. Ankara Kalkınma Ajansı"))
        assertEquals("İK", CareerInitials.of("iş kurumu"))
        assertEquals("SB", CareerInitials.of("Strateji ve Bütçe Başkanlığı"))
        assertEquals("?", CareerInitials.of(" -- "))
    }
}
