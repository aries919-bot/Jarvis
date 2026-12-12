package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerKadroCertTest {
    private val lise = ExtendedCandidateProfile(educationLevel = ExtendedEduLevel.HIGH_SCHOOL)

    private fun base() = ExpandedEligibilityResult(
        verdict = ExpandedVerdict.SUITABLE,
        scorePercent = 100,
        isLowMatch = false,
        criteria = listOf(
            ExpandedCriterionCheck("Eğitim", CriterionState.MET, "Eğitim uygun."),
            ExpandedCriterionCheck("Sertifika / Belge", CriterionState.MET, "Belge şartı öne çıkmadı.")
        ),
        detectedQualCodes = emptyList(),
        summary = "Uygun"
    )

    @Test
    fun kepceVeEhliyetIstenirseProfildeYoksaUyarir() {
        val text = "MÜ-5 Destek Personeli (Operatör)\na- B sınıfı sürücü belgesi sahibi olmak.\nb- Kepçe operatörlüğü belgesine sahip olmak."
        val missing = CareerKadroRules.missingCertificates(text, lise)
        assertTrue(missing.any { it.startsWith("surucu") })
        assertTrue(missing.any { it.startsWith("kepce") })
        val out = CareerKadroRules.apply(text, lise, base())
        assertEquals(ExpandedVerdict.PARTIAL, out.verdict)
        assertTrue(out.criteria.first { it.area == "Eğitim" }.detail.contains("belge/sertifika istiyor"))
        assertEquals(CriterionState.PARTIAL, out.criteria.first { it.area == "Sertifika / Belge" }.state)
    }

    @Test
    fun profildeEhliyetVarsaUyarmaz() {
        val withLicense = lise.copy(certificatesText = "B sınıfı ehliyet")
        val text = "MÜ-2 Şoför\na- B sınıfı ehliyet sahibi olmak."
        assertTrue(CareerKadroRules.missingCertificates(text, withLicense).isEmpty())
    }

    @Test
    fun belgeSartiOlmayanKadroDegismez() {
        val text = "MÜ-4 Temizlik\na- Herhangi bir ortaöğretim kurumundan mezun olmak."
        val b = base()
        assertEquals(b, CareerKadroRules.apply(text, lise, b))
    }
}
