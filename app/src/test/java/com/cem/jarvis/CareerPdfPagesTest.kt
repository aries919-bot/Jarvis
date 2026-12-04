package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerPdfPagesTest {
    private val text = "Bu sayfada yazı katmanı vardır ve altmış karakterden uzundur, doğrudan okunur."

    @Test
    fun onlyPagesWithoutTextNeedOcr() {
        assertEquals(listOf(1, 2), CareerPdfPages.needingOcr(listOf(text, "", "  12 ")))
    }

    @Test
    fun mergeKeepsPageOrderAndFillsScannedPages() {
        assertEquals("$text\nTaranan ikinci sayfa", CareerPdfPages.merge(listOf(text, "", ""), mapOf(1 to "Taranan ikinci sayfa")))
    }

    @Test
    fun noteNeverHidesUnreadPages() {
        assertNull(CareerPdfPages.note(0, 0))
        assertTrue(CareerPdfPages.note(3, 0)!!.contains("okunamadı"))
        assertTrue(CareerPdfPages.note(3, 2)!!.contains("1 sayfa okunamadı"))
        assertTrue(CareerPdfPages.note(3, 3)!!.contains("teyit"))
    }
}
