package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerGorevYeriTest {
    private val body = "Munzur Üniversitesi Rektörlüğünden:\n657 / 4-B SÖZLEŞMELİ PERSONEL ALIM İLANI\n" +
        "MÜ-3- DESTEK PERSONELİ (Temizlik) -(Kadın) - (1 Kis)\n" +
        "a- Herhangi bir ortaöğretim kurumundan mezun olmak;\n" +
        "b- 2026 KPSS P94 Puan Türünde En az 60 Puan almış olmak.\n" +
        "e- Yükseköğretim Kurumlarında aktif örgün eğitim öğrencisi olarak kaydı bulunmamak."
    private val profile = ExtendedCandidateProfile(
        educationLevel = ExtendedEduLevel.HIGH_SCHOOL,
        kpssType = "P94",
        kpssScore = 63.23
    )

    private fun check(area: String, r: ExpandedEligibilityResult) = r.criteria.first { it.area == area }

    @Test
    fun universiteIlanindaGorevYeriRektorlukIlidir() {
        val r = CareerExpandedEligibility.evaluate(
            title = "MUNZUR ÜNİVERSİTESİ 10 SÖZLEŞMELİ PERSONEL ALACAK",
            snippet = "Ankara merkezli yayın",
            url = "https://kamuilan.sbb.gov.tr/ilanDetay.aspx",
            fullBodyText = body,
            profile = profile,
            nowYear = 2026
        )
        assertTrue(check("İkamet / Görev Yeri", r).detail.contains("Tunceli"))
    }

    @Test
    fun ogrencilikUyarisiBirKezYazilir() {
        val r = CareerExpandedEligibility.evaluate(
            title = "MUNZUR ÜNİVERSİTESİ 10 SÖZLEŞMELİ PERSONEL ALACAK",
            snippet = "",
            url = "",
            fullBodyText = body,
            profile = profile,
            nowYear = 2026
        )
        assertTrue(check("Eğitim", r).detail.contains("örgün öğrenciysen"))
        val kadro = CareerKadroRules.apply("e- Yükseköğretim Kurumlarında aktif örgün eğitim öğrencisi olarak kaydı bulunmamak.", profile, r)
        val detail = check("Eğitim", kadro).detail
        assertEquals(1, "örgün öğrenciysen".toRegex().findAll(detail).count())
        assertFalse(detail.isBlank())
    }
}
