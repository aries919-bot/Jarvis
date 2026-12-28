package com.cem.jarvis

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalSearchTest {
    private val entries = GlobalSearch.pages() +
        GlobalSearch.tasks(JSONArray("""[{"t":"Işık faturasını öde","due":"5 Ocak"},{"t":"Bitmiş iş","d":true}]""")) +
        GlobalSearch.notes("Arabanın plakası 33 ABC; annemin doğum günü mayısta") +
        GlobalSearch.savedJobs("""[{"title":"TCDD 77 işçi","url":"u","snippet":"elektrik bakım"}]""")

    @Test
    fun turkceHarfFarkEtmez() {
        assertEquals("Işık faturasını öde", GlobalSearch.filter(entries, "isik fatura").first().title)
        assertEquals("İş ve Kariyer", GlobalSearch.filter(entries, "IS VE").first().title)
    }

    @Test
    fun govdedeGecenDeBulunur() {
        assertEquals("TCDD 77 işçi", GlobalSearch.filter(entries, "elektrik").single().title)
        assertTrue(GlobalSearch.filter(entries, "plakasi").single().title.startsWith("Arabanın"))
        assertTrue(GlobalSearch.filter(entries, "bitmiş").isEmpty())
    }

    @Test
    fun bosAramadaYalnizSayfalar() {
        assertTrue(GlobalSearch.filter(entries, " ").all { it.group == GlobalSearch.PAGES })
    }
}
