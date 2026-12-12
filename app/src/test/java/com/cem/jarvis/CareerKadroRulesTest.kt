package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerKadroRulesTest {
    private val profile = ExtendedCandidateProfile(
        educationLevel = ExtendedEduLevel.HIGH_SCHOOL,
        kpssType = "P94",
        kpssScore = 63.0
    )
    private val base = ExpandedEligibilityResult(
        verdict = ExpandedVerdict.SUITABLE,
        scorePercent = 90,
        isLowMatch = false,
        criteria = listOf(ExpandedCriterionCheck("Eğitim", CriterionState.MET, "tamam")),
        detectedQualCodes = emptyList(),
        summary = "Uygun"
    )

    @Test
    fun baskaTurunPuaniKullanilmaz() {
        assertNull(CareerKadroRules.profileFor("b- 2026 KPSS P3 Puan Türünde En az 60", profile).kpssScore)
        assertEquals(63.0, CareerKadroRules.profileFor("b- 2026 KPSS P94 puan", profile).kpssScore!!, 0.0)
    }

    @Test
    fun ocrRakamliLisansSartiEngelSayilir() {
        val r = CareerKadroRules.apply("Bilgisayar Mühendisliği 1lisans\nprogramlarının birinden mezun olmak.", profile, base)
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, r.verdict)
    }

    @Test
    fun onLisansKadrosuLiseliyeEngel() {
        val r = CareerKadroRules.apply("Makine veya ilgili ön lisans programlarının birinden mezun olmak.", profile, base)
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, r.verdict)
    }

    @Test
    fun orgunOgrencilikSartiUyariVerir() {
        val r = CareerKadroRules.apply(
            "f- Yükseköğretim Kurumlarında aktif örgün eğitim öğrencisi olarak kaydı bulunmamak.", profile, base
        )
        assertEquals(ExpandedVerdict.PARTIAL, r.verdict)
        assertEquals(CriterionState.PARTIAL, r.criteria.first().state)
        assertTrue(r.criteria.first().detail.contains("örgün"))
    }

    @Test
    fun universiteIli() {
        assertEquals("Tunceli", CareerDocumentFacts.universityCity("munzur universitesi rektorlugunden:"))
        assertNull(CareerDocumentFacts.universityCity("munzur universitesi mezunu olmak"))
    }
}
