package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CareerSummaryTermsTest {
    @Test
    fun ozetSatirlariEklenir() = assertEquals(
        "x Eğitim düzeyi - Ortaöğretim / Lise. KPSS: P94/P93/P3.",
        CareerSummaryTerms.merge("x", "Ortaöğretim / Lise", "P94/P93/P3")
    )

    @Test
    fun yerTutucularEklenmez() = assertEquals(
        "x",
        CareerSummaryTerms.merge("x", "Belgede bulunamadı", "Okunamadı, resmî ilana bak")
    )

    @Test
    fun bosGovdeIleDeCalisir() = assertEquals(
        "Eğitim düzeyi - Lise.",
        CareerSummaryTerms.merge("", "Lise", "")
    )

    @Test
    fun ozetliIlandaDokuzKriterEgitimiOkur() {
        val body = CareerSummaryTerms.merge(
            "Tarım ve Orman Bakanlığı personel alım ilanı genel başvuru şartları KPSS",
            "Ortaöğretim / Lise",
            "P94/P93/P3"
        )
        val result = CareerExpandedEligibility.evaluate(
            title = "Personel alımı",
            snippet = "",
            url = "https://example.test/ilan",
            fullBodyText = body,
            profile = ExtendedCandidateProfile(educationLevel = ExtendedEduLevel.HIGH_SCHOOL)
        )
        val edu = result.criteria.first { it.area == "Eğitim" }
        assertNotEquals(CriterionState.UNKNOWN, edu.state)
        assertNotEquals(ExpandedVerdict.UNREADABLE, result.verdict)
    }
}
