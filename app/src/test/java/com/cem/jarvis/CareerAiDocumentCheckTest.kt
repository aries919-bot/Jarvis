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

    private val longDoc = "Giriş satırı.\n" + "dolgu metni burada\n".repeat(1_500) +
        "Başvurular e-Devlet Kariyer Kapısı üzerinden yapılacaktır.\n"

    @Test
    fun secondPassStartsWhereFirstStopped() {
        assertEquals(null, CareerAiDocumentCheck.remainder(doc))
        val long = "Giriş.\n" + "KPSS puan satırı dolgu\n".repeat(1_500) + "SON SATIR"
        val rest = CareerAiDocumentCheck.remainder(long)!!
        assertTrue(rest.endsWith("SON SATIR"))
        assertTrue(rest.length < long.length - 7_000)
    }

    @Test
    fun disagreeingPassesLeaveFieldEmpty() {
        val a = CareerAiFindings(mapOf("P94" to 50), mapOf("son_basvuru" to "13.12.2026"))
        val b = CareerAiFindings(mapOf("P94" to 70, "P3" to 70), mapOf("basvuru_sekli" to "e-Devlet"))
        val both = CareerAiDocumentCheck.combine(a, b)
        assertEquals(mapOf("P3" to 70), both.kpssMinimums)
        assertEquals(setOf("son_basvuru", "basvuru_sekli"), both.fields.keys)
        assertEquals(2, both.passes)
    }

    @Test
    fun documentFactsReadPastTwentyThousandCharacters() {
        assertTrue(longDoc.length > 20_000)
        val meta = CareerDocumentFacts.apply(null, "https://example.invalid/i", "Alım", longDoc)
        assertEquals("e-Devlet / Kariyer Kapısı", meta.applicationMethod)
    }
}
