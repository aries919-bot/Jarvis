package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerPdfPagesTest {
    private val text = "Bu sayfada yazı katmanı vardır ve altmış karakterden uzundur, doğrudan okunur."

    private fun stamped(n: Int) = "09.12.2026 “ÇARŞAMBA”AYŞEGÜL\n12618\n“FİLM”\n“ÇEŞİTLİ İLANLAR”\n$n"

    @Test
    fun onlyPagesWithoutTextNeedOcr() {
        assertEquals(listOf(1, 2), CareerPdfPages.needingOcr(listOf(text, "", "  12 ")))
    }

    @Test
    fun repeatedPageStampsDoNotCountAsText() {
        // Munzur ilanı: 6 sayfa, her sayfada yalnız gazete başlığı var, gövde resim.
        assertEquals((0..5).toList(), CareerPdfPages.needingOcr((1..6).map(::stamped)))
    }

    @Test
    fun stampedPageWithRealBodyIsNotSentToOcr() {
        val pages = (1..4).map(::stamped).toMutableList()
        pages[2] = pages[2] + "\n" + text
        assertEquals(listOf(0, 1, 3), CareerPdfPages.needingOcr(pages))
    }

    @Test
    fun twoPageDocumentKeepsItsText() {
        assertEquals(emptyList<Int>(), CareerPdfPages.needingOcr(listOf(text, text)))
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
