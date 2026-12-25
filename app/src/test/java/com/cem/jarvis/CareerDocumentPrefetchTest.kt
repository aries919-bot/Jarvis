package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun prioritizeSkipsNullRankAndKeepsOrderWithinRank() {
        val ranks = mapOf("kapali" to null, "elenen" to 2, "a" to 1, "uygun" to 0, "b" to 1)
        assertEquals(
            listOf("uygun", "a", "b", "elenen"),
            CareerDocumentPrefetch.prioritize(ranks.keys.toList()) { ranks[it] }
        )
    }

    @Test
    fun documentStaysWaitingUntilFinished() {
        val url = "https://a.gov.tr/1.pdf"
        claim(listOf(url))
        assertTrue(CareerDocumentPrefetch.isWaiting(url))
        assertNull(CareerDocumentPrefetch.failureOf(url))
        CareerDocumentPrefetch.finish(url, "PDF indirilemedi (HTTP 404).")
        assertFalse(CareerDocumentPrefetch.isWaiting(url))
        assertEquals("PDF indirilemedi (HTTP 404).", CareerDocumentPrefetch.failureOf(url))
    }

    @Test
    fun unfinishedClaimsAreRetried() {
        val urls = listOf("https://a.gov.tr/1.pdf", "https://a.gov.tr/2.pdf")
        claim(urls)
        CareerDocumentPrefetch.finish(urls[0], null)
        CareerDocumentPrefetch.releaseUnfinished(urls)
        assertEquals(listOf(urls[1]), claim(urls))
    }
}
