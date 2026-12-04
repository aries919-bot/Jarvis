package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test metinleri sentetiktir. */
class CareerAiDocumentCheckTest {
    private val doc = "KPSS P3 puanı en az 70 olmak. KPSS P94 puan türünden en az 60 puan. Son başvuru 06.12.2026 günüdür."

    @Test
    fun acceptsOnlyQuotedValues() {
        val answer = """{"alanlar":[
            {"alan":"kpss","tur":"P3","deger":"70","alinti":"KPSS P3 puanı en az 70"},
            {"alan":"kpss","tur":"P94","deger":"50","alinti":"P94 için 50 puan yeterli"},
            {"alan":"son_basvuru","deger":"06.12.2026","alinti":"Son başvuru 06.12.2026"},
            {"alan":"kontenjan","deger":"99","alinti":"Son başvuru 06.12.2026"},
            {"alan":"ogrenim","deger":"Lise","alinti":"yarım"""
        val found = CareerAiDocumentCheck.parse(answer, doc)
        assertEquals(mapOf("P3" to 70), found.kpssMinimums)
        assertEquals(mapOf("son_basvuru" to "06.12.2026"), found.fields)
        // "en az 70 olmak" kural motorunca okunmaz; P3 AI'dan, P94 kuraldan gelir.
        assertEquals("P94: en az 60\nP3: en az 70 (AI)", CareerAiDocumentCheck.mergeKpss("P94/P3", doc, found))
    }

    @Test
    fun fillsOnlyEmptyFields() {
        val found = CareerAiFindings(fields = mapOf("son_basvuru" to "06.12.2026"))
        assertEquals("06.12.2026 (AI)", CareerAiDocumentCheck.fill("Belgede bulunamadı", "son_basvuru", found))
        assertEquals("7 Aralık", CareerAiDocumentCheck.fill("7 Aralık", "son_basvuru", found))
    }

    @Test
    fun otherPhrasingsAreReadByType() {
        val text = "KPSS P3 ve P93 puan türünden en az 70 (yetmiş) puan, KPSS P94 puan türünden 60 ve üzeri puan alanlar."
        val summary = CareerDocumentFacts.kpssSummary("P94/P93/P3", text)
        assertTrue(summary, summary == "P94: en az 60\nP93: en az 70\nP3: en az 70")
    }
}
