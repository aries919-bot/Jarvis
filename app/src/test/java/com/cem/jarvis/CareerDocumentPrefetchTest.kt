package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CareerDocumentPrefetchTest {
    @Before
    fun reset() = CareerDocumentPrefetch.resetForTests()

    private fun claim(urls: List<String>, read: Set<String> = emptySet()) =
        CareerDocumentPrefetch.claim(urls, { it }, { it in read })

    @Test
    fun picksOnlyUnreadDocumentsOnce() {
        val urls = listOf(
            "https://a.gov.tr/ilan.pdf",
            "https://a.gov.tr/sayfa",
            "http://a.gov.tr/eski.pdf",
            "https://kamuilan.sbb.gov.tr/ilanDetay?kod=1",
            "https://a.gov.tr/okunmus.pdf"
        )
        val read = setOf("https://a.gov.tr/okunmus.pdf")
        assertEquals(listOf(urls[0], urls[3]), claim(urls, read))
        assertEquals(emptyList<String>(), claim(urls, read))
    }

    @Test
    fun respectsRunAndSessionLimits() {
        val urls = (1..200).map { "https://a.gov.tr/$it.pdf" }
        val sizes = (1..14).map { claim(urls).size }
        assertEquals(List(12) { 10 } + listOf(0, 0), sizes)
    }
}
