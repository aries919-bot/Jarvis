package com.cem.jarvis

import org.junit.Assert.assertTrue
import org.junit.Test

class CareerKpssDetailTest {
    @Test
    fun tabanPuanOkunmadiysaAciklamaBunuSoyler() {
        val body = CareerSummaryTerms.merge(
            "Personel alımı genel başvuru şartları KPSS",
            "Ortaöğretim / Lise",
            "P94/P93/P3"
        )
        val result = CareerExpandedEligibility.evaluate(
            title = "Personel alımı",
            snippet = "",
            url = "https://example.test/ilan",
            fullBodyText = body,
            profile = ExtendedCandidateProfile(
                educationLevel = ExtendedEduLevel.HIGH_SCHOOL,
                kpssType = "P94",
                kpssScore = 80.0
            )
        )
        val kpss = result.criteria.first { it.area == "KPSS" }
        assertTrue(kpss.detail, kpss.detail.contains("taban puan okunamadı"))
    }
}
