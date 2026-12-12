package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CareerMultiLevelNoticeTest {
    // Munzur Üniversitesi tipi: tek ilanda lisans (P3), ön lisans (P93) ve ortaöğretim (P94) kadroları.
    private val body = """
        MÜ-1 Mühendis (Bilgisayar) 1 kişi
        a- Üniversitelerin ilgili lisans programlarının birinden mezun olmak.
        b- 2026 KPSS P3 Puan Türünde En az 60 Puan almış olmak.
        MÜ-2 Destek Personeli (Şoför, erkek) 1 kişi
        a- Herhangi bir ortaöğretim kurumundan mezun olmak.
        b- 2026 KPSS P94 Puan Türünde En az 60 Puan almış olmak.
        MÜ-7 Teknisyen (Makine, erkek) 1 kişi
        a- Makine teknikerliği veya ilgili ön lisans programlarının birinden mezun olmak.
        b- 2026 KPSS P93 Puan Türünde En az 60 Puan almış olmak.
    """.trimIndent()

    private val lise = ExtendedCandidateProfile(
        educationLevel = ExtendedEduLevel.HIGH_SCHOOL,
        kpssYear = 2026,
        kpssType = "P94",
        kpssScore = 80.0
    )

    @Test
    fun cokDuzeyliIlandaLiseEgitimiOkunur() {
        val result = CareerExpandedEligibility.evaluate(
            title = "MUNZUR ÜNİVERSİTESİ 10 SÖZLEŞMELİ PERSONEL ALACAK",
            snippet = "",
            url = "https://example.test/munzur",
            fullBodyText = body,
            profile = lise,
            nowYear = 2026
        )
        val edu = result.criteria.first { it.area == "Eğitim" }
        assertNotEquals(CriterionState.UNKNOWN, edu.state)
        assertNotEquals(ExpandedVerdict.UNREADABLE, result.verdict)
    }

    @Test
    fun cokDuzeyliIlandaKpssTabanPuanOkunur() {
        val result = CareerExpandedEligibility.evaluate(
            title = "MUNZUR ÜNİVERSİTESİ 10 SÖZLEŞMELİ PERSONEL ALACAK",
            snippet = "",
            url = "https://example.test/munzur",
            fullBodyText = body,
            profile = lise,
            nowYear = 2026
        )
        val kpss = result.criteria.first { it.area == "KPSS" }
        assertEquals(kpss.detail, CriterionState.MET, kpss.state)
        assertEquals(true, kpss.detail.contains("60"))
    }
}
