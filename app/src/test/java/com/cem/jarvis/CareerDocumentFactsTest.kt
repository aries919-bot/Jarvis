package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Test metinleri sentetiktir; gerçek bir ilandan alınmamıştır. */
class CareerDocumentFactsTest {

    private val sample = """
        Genel Müdürlüğümüze bağlı Sakarya Bölge Müdürlüğümüzde daimi işçi alımı yapılacaktır.
        Adaylar, başvurularını Sakarya Çalışma ve İş Kurumu İl Müdürlüğünden veya İş Kurumu (İŞKUR)
        internet sitesi üzerinden online olarak yapacaktır.
        İşçiler ortaöğretim (lise ve dengi) düzeyinde noter kurası ile belirlenecektir.
        Adaylar diploma aslı, nüfus cüzdan fotokopisi, ikamet ve askerlik durum belgesi ile adli sicil kaydını teslim eder.
        Elektrik-Elektronik Teknolojisi Alanı;
        -Elektrik Tesisatları
        Raylı Sistemler Teknolojisi Alanının;
    """.trimIndent()

    private fun facts() = CareerDocumentFacts.apply(null, "https://example.invalid/ilan", "Örnek Alım", sample)

    @Test
    fun kariyerKapisiWithInPersonDeliveryShowsTheExtraStep() {
        val text = """
            Adaylar başvurularını e-Devlet kapısı üzerinden Kariyer Kapısı platformundan yapacaklardır.
            Başvuru sonrasında indirebilecekleri "Aday Başvuru Bilgileri" dokümanını en
            geç 25.12.2026 tarihi mesai bitimine (saat 17:00) kadar Üniversitemiz Personel Daire
            Başkanlığına şahsen teslim etmeleri gerekmektedir.
        """.trimIndent()
        val meta = CareerDocumentFacts.apply(null, "https://example.invalid/ilan", "Örnek", text)
        assertEquals("e-Devlet / Kariyer Kapısı · başvuru çıktısı şahsen teslim (en geç 25.12.2026)", meta.applicationMethod)
    }

    @Test
    fun kariyerKapisiWithoutInPersonDeliveryStaysPlain() {
        val text = "Adaylar başvurularını Kariyer Kapısı üzerinden e-Devlet ile yapacaktır."
        val meta = CareerDocumentFacts.apply(null, "https://example.invalid/ilan", "Örnek", text)
        assertEquals("e-Devlet / Kariyer Kapısı", meta.applicationMethod)
    }

    @Test
    fun documentFillsSummaryFields() {
        val meta = facts()
        assertTrue(meta.education.orEmpty().startsWith("Ortaöğretim / Lise"))
        assertTrue(meta.education.orEmpty().contains("Elektrik-Elektronik Teknolojisi"))
        assertTrue(meta.education.orEmpty().contains("Raylı Sistemler Teknolojisi"))
        assertEquals("Belgede KPSS yok · noter kurası", meta.kpssRequirement)
        assertEquals("İŞKUR (online veya il müdürlüğü)", meta.applicationMethod)
        assertEquals("Sakarya", meta.workLocation)
        assertEquals("Sürekli işçi", meta.recruitmentType)
        assertTrue(meta.requiredDocuments.contains("Adli sicil kaydı"))
        assertTrue(meta.requiredDocuments.contains("Askerlik durum belgesi"))
    }

    @Test
    fun summaryShowsMinimumPerTypeAndProvinceCount() {
        val text = "Her pozisyon için aranan puan türünden en az 70 puan alanlar başvurabilir. " +
            "ADANA ADLİ TIP GRUP BAŞKANLIĞI 3 ANKARA ADLİ TIP GRUP BAŞKANLIĞI 4 " +
            "AĞRI ADLİ TIP ŞUBE MÜDÜRLÜĞÜ 1 İSTANBUL MERKEZ TEŞKİLATI 5 KPSS P94 P93 P3"
        val meta = CareerDocumentFacts.apply(null, "https://example.invalid/ilan", "Örnek", text)
        assertEquals(
            "P94: en az 70\nP93: en az 70\nP3: en az 70",
            CareerDocumentFacts.kpssSummary(meta.kpssRequirement.orEmpty(), text)
        )
        assertEquals("4 il", CareerDocumentFacts.workLocationSummary(meta.workLocation.orEmpty(), text))
    }

    @Test
    fun summaryKeepsDifferentMinimumsApart() {
        val text = "KPSS P94 puan türünden en az 60 puan, KPSS P93 puan türünden en az 70 puan gerekir."
        assertEquals("P94: en az 60\nP93: en az 70", CareerDocumentFacts.kpssSummary("P94/P93", text))
    }

    @Test
    fun joinedKpssTypeSpellingIsRead() {
        val text = "Ortaöğretim mezunları için KPSSP94 puan türünden en az 50 puan, " +
            "ön lisans mezunları için KPSS P-93 puan türünden en az 70 puan gerekir."
        val meta = CareerDocumentFacts.apply(null, "https://example.invalid/ilan", "Örnek", text)
        assertEquals("P94/P93", meta.kpssRequirement)
        assertEquals("P94: en az 50\nP93: en az 70", CareerDocumentFacts.kpssSummary("P94/P93", text))
    }

    @Test
    fun missingFieldsKeepPreviousValues() {
        val base = CareerParsedListingMetadata(url = "https://example.invalid/ilan", title = "Örnek", quota = "10", workLocation = "Ankara")
        val meta = CareerDocumentFacts.apply(base, base.url, base.title, "Bu metinde ilgili alan yok.")
        assertEquals("10", meta.quota)
        assertEquals("Ankara", meta.workLocation)
        assertEquals(null, meta.education)
    }

    @Test
    fun otherProfessionAndCityReachSearchQueries() {
        for (category in 0..9) {
            val queries = CareerSearchEngine.queryList(category, "hemşire", "Trabzon")
            assertTrue("kategori $category", queries.isNotEmpty())
            assertFalse("kategori $category", queries.any { it.contains("elektri") || it.contains("teknisyen") })
        }
        val general = CareerSearchEngine.queryList(0, "hemşire", "Trabzon")
        assertTrue(general.any { it.contains("hemşire") && it.contains("Trabzon") })
    }

    @Test
    fun electricRoleKeepsOriginalQueries() {
        assertTrue(CareerSearchEngine.queryList(5, "elektrik teknisyeni", "Malatya").any { it.contains("elektrik teknikeri") })
    }

    @Test
    fun otherProfessionMatchesListing() {
        val report = CareerEligibility.evaluateDetailed(
            "Hemşire Alımı", "Hemşirelik bölümü mezunu olmak.", "",
            EligibilityProfile(majorKeywords = setOf("hemsirelik"))
        )
        assertEquals(CriterionState.MET, report.criteria.first { it.label.contains("Bölüm") }.state)
    }

    @Test
    fun freeTextResidenceIsNotAFalseBlock() {
        fun state(residence: String) = CareerExpandedEligibility.evaluate(
            title = "İşçi Alımı", snippet = "Kontenjan 5", url = "https://example.invalid/ilan", fullBodyText = sample + " il/ilçe düzeyinde",
            profile = ExtendedCandidateProfile(residenceCity = residence), nowYear = 2026
        ).criteria.first { it.area == "İkamet / Görev Yeri" }.state
        assertEquals(CriterionState.PARTIAL, state("Sakarya / Adapazarı"))
        assertEquals(CriterionState.PARTIAL, state("Adapazarı"))
        assertEquals(CriterionState.NOT_MET, state("Trabzon"))
    }
}
