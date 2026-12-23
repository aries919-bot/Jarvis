package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerExternalSearchTest {
    @Test
    fun memurlarAramasiSiteSinirlidir() {
        assertEquals(
            "https://www.google.com/search?q=site%3Ailan.memurlar.net+elektrik+teknisyeni",
            CareerExternalSearch.memurlarUrl("  elektrik teknisyeni ")
        )
    }

    @Test
    fun turkceHarflerKodlanir() {
        assertTrue(CareerExternalSearch.publicJobsUrl("şoför").startsWith("https://www.google.com/search?q=%C5%9Fof%C3%B6r+"))
    }
}
