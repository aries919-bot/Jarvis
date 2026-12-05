package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerCvSectionsTest {
    @Test fun splitsAndKeepsEveryLine() {
        val parts = CareerCvSections.split("Ad Soyad\n\nPROFİL\n\nMetin\n\nEĞİTİM\nLise\nREFERANSLAR\nKisi")
        assertEquals("Ad Soyad", parts[0])
        assertEquals("Metin", parts[1])
        assertEquals("Lise\nREFERANSLAR\nKisi", parts[2])
    }

    @Test fun roundTripIsStable() {
        val once = CareerCvSections.join(CareerCvSections.split("Ad\nBeceriler:\nPLC\nKPSS\n-"))
        assertEquals(once, CareerCvSections.join(CareerCvSections.split(once)))
        assertEquals("Ad\n\nTEKNİK BECERİLER\nPLC\n\nKPSS\n-", once)
    }
}
