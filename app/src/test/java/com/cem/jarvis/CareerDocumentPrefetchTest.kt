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
        val urls = (1..300).map { "https://a.gov.tr/$it.pdf" }
        val sizes = (1..27).map { claim(urls).size }
        assertEquals(List(25) { 10 } + listOf(0, 0), sizes)
    }

    @Test
    fun releasedDocumentCanBeClaimedAgainButFailedCannot() {
        val urls = listOf("https://a.gov.tr/1.pdf", "https://a.gov.tr/2.pdf")
        claim(urls)
        CareerDocumentPrefetch.markFailed(urls[1], "HTTP 500")
        CareerDocumentPrefetch.release(urls)
        assertEquals(listOf(urls[0]), claim(urls))
    }

    @Test
    fun claimedButUnfinishedDocumentIsNotFailed() {
        val urls = listOf("https://a.gov.tr/1.pdf", "https://a.gov.tr/2.pdf", "https://a.gov.tr/3.pdf")
        claim(urls)
        assertEquals(false, CareerDocumentPrefetch.isFailed(urls[0]))
        CareerDocumentPrefetch.markFailed(urls[0], "HTTP 500")
        CareerDocumentPrefetch.markFailed(urls[1], "HTTP 500")
        CareerDocumentPrefetch.markFailed(urls[2], "")
        assertEquals(true, CareerDocumentPrefetch.isFailed(urls[0]))
        assertEquals("HTTP 500", CareerDocumentPrefetch.commonFailure(urls))
        assertEquals(null, CareerDocumentPrefetch.commonFailure(emptyList()))
    }
}
