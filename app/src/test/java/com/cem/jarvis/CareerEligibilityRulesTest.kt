package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test metinleri sentetiktir; gerçek bir ilandan alınmamıştır. */
class CareerEligibilityRulesTest {

    private fun evaluate(snippet: String, birthYear: Int = 1998) = CareerExpandedEligibility.evaluate(
        title = "Sözleşmeli Personel Alımı",
        snippet = snippet,
        url = "https://example.invalid/ilan",
        profile = ExtendedCandidateProfile(birthYear = birthYear, gender = GenderOption.MALE),
        nowYear = 2026
    )

    private fun ageState(snippet: String, birthYear: Int) =
        evaluate(snippet, birthYear).criteria.first { it.area == "Yaş" }.state

    private fun isCancelled(text: String) =
        CareerListingParser.deadlineStatus(text)?.contains("İPTAL") == true

    @Test
    fun ageLimitIsReadFromTurkishText() {
        val phrases = listOf(
            "Adayların 35 yaşını doldurmamış olması gerekir.",
            "Adayların 35 (otuz beş) yaşını doldurmamış olması gerekir.",
            "35 yaşından gün almamış olmak.",
            "Başvuru için en fazla 35 yaşında olmak."
        )
        for (p in phrases) {
            assertEquals(p, CriterionState.NOT_MET, ageState(p, 1980))
            assertEquals(p, CriterionState.MET, ageState(p, 2000))
            assertEquals(p, CriterionState.PARTIAL, ageState(p, 1991))
        }
    }

    @Test
    fun secondaryEducationCodesAreKeptInCodeContext() {
        assertEquals(listOf("2023"), evaluate("Aranan nitelik kodu: 2023 olan adaylar başvurabilir.").detectedQualCodes)
        assertEquals(listOf("2001", "2023"), evaluate("Nitelik kodları (2001, 2023) aranır.").detectedQualCodes)
        assertEquals(listOf("2023", "6506"), evaluate("Teknisyen kadrosu için özel şartlar (2023, 6506).").detectedQualCodes)
        assertEquals(listOf("2023"), evaluate("KPSS-2026/1 yerleştirmesinde 2023 nitelik kodlu kadro.").detectedQualCodes)
    }

    @Test
    fun lawNumbersYearsAndPhonesAreNotCodes() {
        val result = evaluate(
            "4857 sayılı İş Kanunu ile 5393 ve 5018 sayılı kanunlar uygulanır. 2026 yılı alımıdır. " +
                "Son başvuru 12.12.2026. Ücret 1.250 TL, kanun no: 4734. Telefon 0422 377 3000."
        )
        assertEquals(emptyList<String>(), result.detectedQualCodes)
    }

    @Test
    fun codeListBeforeLawNumberKeepsOnlyCode() {
        assertEquals(listOf("6506"), evaluate("Nitelik kodu 6506, 4857 sayılı Kanun kapsamında.").detectedQualCodes)
    }

    @Test
    fun boilerplateCancellationClausesDoNotCloseListing() {
        assertFalse(isCancelled("Gerçeğe aykırı beyanda bulunanların atamalarının iptali yoluna gidilir."))
        assertFalse(isCancelled("Yanlış belge verenlerin sınavı iptal edilmiş sayılır."))
        assertFalse(isCancelled("Şartları taşımadığı anlaşılanların sözleşmesinin iptali sağlanır."))
        assertFalse(isCancelled("Kurum gerekli görürse ilanı iptal etme hakkını saklı tutar."))
        assertFalse(isCancelled("Gerekli görülürse alım iptal edilebilir."))
    }

    @Test
    fun realCancellationNoticesStillCloseListing() {
        assertTrue(isCancelled("İPTAL İLANI Niğde Belediyesi"))
        assertTrue(isCancelled("İptal: memur alımı"))
        assertTrue(isCancelled("Sözleşmeli personel alım ilanı iptal edilmiştir."))
        assertTrue(isCancelled("Sözleşmeli Personel Alım İlanının İptali"))
        assertTrue(isCancelled("Memur Alımı İptali Hakkında Duyuru"))
        assertTrue(isCancelled("Zabıta memuru alım ilanı iptal"))
    }

    private fun lottery(city: String, birthYear: Int = 2002) = CareerExpandedEligibility.evaluate(
        title = "Örnek Kurum Sürekli İşçi Alımı",
        snippet = "Kontenjan 10",
        url = "https://example.invalid/ilan",
        fullBodyText = "Alım il/ilçe düzeyinde yapılacaktır. Adrese Dayalı Nüfus Kayıt Sistemindeki adres dikkate alınır. " +
            "Başvurular Sakarya Çalışma ve İş Kurumu İl Müdürlüğünden yapılır. İşçiler ortaöğretim (lise ve dengi) " +
            "düzeyinde noter kurası ile belirlenecektir. 30 yaşını aşmamış olmak.",
        profile = ExtendedCandidateProfile(birthYear = birthYear, gender = GenderOption.MALE, residenceCity = city),
        nowYear = 2026
    )

    @Test
    fun otherProvinceResidenceIsAHardBlock() {
        val result = lottery("Malatya")
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, result.verdict)
        assertEquals(CriterionState.NOT_MET, result.criteria.first { it.area == "İkamet / Görev Yeri" }.state)
    }

    @Test
    fun requiredProvinceStillNeedsDistrictCheck() {
        val result = lottery("Sakarya")
        assertFalse(result.verdict == ExpandedVerdict.NOT_ELIGIBLE)
        assertEquals(CriterionState.PARTIAL, result.criteria.first { it.area == "İkamet / Görev Yeri" }.state)
        assertEquals(CriterionState.PARTIAL, result.criteria.first { it.area == "Eğitim" }.state)
        assertEquals(CriterionState.MET, result.criteria.first { it.area == "KPSS" }.state)
    }

    @Test
    fun exceededAgeIsNeverReportedAsNoBlocker() {
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, lottery("Sakarya", birthYear = 1980).verdict)
    }

    @Test
    fun residenceDocumentAloneIsNotABlocker() {
        val result = CareerExpandedEligibility.evaluate(
            title = "Ankara Personel Alımı",
            snippet = "Teslim edilecek belgeler: ikamet ve askerlik durum belgesi.",
            url = "https://example.invalid/ilan",
            profile = ExtendedCandidateProfile(residenceCity = "Malatya"),
            nowYear = 2026
        )
        assertEquals(CriterionState.PARTIAL, result.criteria.first { it.area == "İkamet / Görev Yeri" }.state)
    }

    private val branchDocument = "İşçiler ortaöğretim (lise ve dengi) düzeyinde alınacaktır.\n" +
        "Elektrik-Elektronik Teknolojisi Alanı;\n-Elektrik Tesisatları ve Pano Montörlüğü\n-Endüstriyel Bakım Onarım"

    private fun branchResult(cv: String, residence: String = "") = CareerExpandedEligibility.evaluate(
        title = "Sürekli İşçi Alımı",
        snippet = "",
        url = "https://example.invalid/ilan",
        fullBodyText = branchDocument + if (residence.isBlank()) "" else "\nSakarya ilinde ikamet etmek şarttır.",
        profile = ExtendedCandidateProfile(
            birthYear = 2002, educationLevel = ExtendedEduLevel.HIGH_SCHOOL,
            residenceCity = residence, cvText = cv
        ),
        nowYear = 2026
    )

    @Test
    fun branchListedInDocumentAndCvIsMet() {
        val cv = "Elektrik Tesisatları ve Pano Montörlüğü dalı mezunuyum."
        assertEquals(CriterionState.MET, branchResult(cv).criteria.first { it.area == "Eğitim" }.state)
        val other = branchResult("Aşçılık dalı mezunuyum.").criteria.first { it.area == "Eğitim" }.state
        assertEquals(CriterionState.PARTIAL, other)
    }

    @Test
    fun blockedResultShowsNoPercentAndRanksLast() {
        val result = branchResult("", residence = "Malatya")
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, result.verdict)
        assertEquals("", result.percentText)
        assertEquals(0, result.rankScore)
    }

    private fun documentResult(text: String) = CareerExpandedEligibility.evaluate(
        title = "Sözleşmeli Eğitim Personeli Alımı",
        snippet = "",
        url = "https://example.invalid/ilan",
        fullBodyText = text,
        profile = ExtendedCandidateProfile(birthYear = 2002, educationLevel = ExtendedEduLevel.HIGH_SCHOOL),
        nowYear = 2026
    )

    @Test
    fun academicTitleOrServingStaffRequirementBlocks() {
        val phrases = listOf(
            "Öğretim üyesi kadrolarında görev yapıyor olmak kaydıyla başvurulur.",
            "Doktora veya üzeri akademik ünvana sahip olmak,",
            "Uzman öğretmen veya başöğretmen\nünvanına sahip olmak"
        )
        for (p in phrases) assertEquals(p, ExpandedVerdict.NOT_ELIGIBLE, documentResult(p).verdict)
    }

    @Test
    fun unreadEducationIsNotReportedAsEligible() {
        val result = documentResult("Başvurular elektronik ortamda alınacaktır. Doktora yapmış olanlara ek puan verilir.")
        assertEquals(ExpandedVerdict.UNREADABLE, result.verdict)
        assertEquals("", result.percentText)
    }

    @Test
    fun repeatedWatermarkIsRemoved() {
        val mark = "67908030689189798529"
        val cleaned = CareerPdfOcrEngine.stripWatermark("Başlık\n$mark - $mark -\n$mark\n2. ÖZEL ŞARTLAR 05321234567")
        assertFalse(cleaned.contains(mark))
        assertTrue(cleaned.contains("ÖZEL ŞARTLAR 05321234567"))
    }

    @Test
    fun secondaryPositionsInDocumentAreRead() {
        fun education(text: String, cv: String = "") = CareerExpandedEligibility.evaluate(
            title = "Sözleşmeli personel alımı",
            snippet = "Sözleşmeli personel alınacaktır.",
            url = "https://example.org/ilan",
            fullBodyText = text,
            profile = ExtendedCandidateProfile(educationLevel = ExtendedEduLevel.HIGH_SCHOOL, cvText = cv)
        ).criteria.first { it.area == "Eğitim" }
        val any = education("Ortaöğretim (lise) kurumlarının herhangi bir\nalanından mezun olmak.")
        assertEquals(CriterionState.MET, any.state)
        val named = education(
            "Ortaöğretim kurumlarının Elektrik-Elektronik Teknolojisi Alanı ve Dallarından mezun olmak.",
            cv = "Elektrik-Elektronik Teknolojisi alanı mezunuyum."
        )
        assertEquals(CriterionState.MET, named.state)
    }
}
