package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AriesPhasesFeatureTest {

    @Test
    fun faz1_dynamicProfileScoreReplacesFixedSixBonus() {
        val el = "Aday şartı: önlisans KPSS P93"
        val score1 = CareerEligibility.profileMatchScore(
            title = "Elektrik Teknikeri Alımı",
            snippet = "Son başvuru 20.06.2026 Malatya",
            role = "elektrik teknisyeni",
            city = "Malatya",
            eligibility = el
        )
        val score2 = CareerEligibility.profileMatchScore(
            title = "Hemşire Alımı",
            snippet = "Son başvuru 20.06.2026 Van",
            role = "elektrik teknisyeni",
            city = "Malatya",
            eligibility = el
        )
        assertNotEquals(score1, score2)
        assertTrue(score1 > score2)
    }

    @Test
    fun faz1_cancelledListingsClassifiedAndMarkedInactive() {
        val classification = CareerContentClassifier.classify(
            title = "TÜBİTAK BİLGEM Sözleşmeli Personel Alım İlanı İPTAL EDİLDİ",
            snippet = "Başvurular iptal edilmiştir.",
            url = "https://kamuilan.sbb.gov.tr/ilanDetay.aspx?kod=1234"
        )
        assertFalse(classification.isJobListing)
        val status = CareerListingParser.deadlineStatus("Personel alımı iptal edilmiştir. Son başvuru 30.12.2026")
        assertTrue(CareerListingParser.isInactiveStatus(status))
    }

    @Test
    fun faz1_stripDateRangeAndMissingCvSectionsAndBadges() {
        val cleanedPos = CareerCardFieldExtractor.stripDateRangeFromPositionTitle(
            "TÜBA 5 Sürekli İşçi Alacak (4 Aralık - 14 Aralık)"
        )
        assertFalse(cleanedPos.contains("4 Aralık"))
        assertTrue(cleanedPos.contains("Sürekli İşçi"))

        val emptyAnalysis = CareerCvMetrics.analyze("Merhaba ben Ali Yılmaz, iş arıyorum.")
        assertTrue(emptyAnalysis.missingSections.contains("KPSS / EKPSS puan bilgisi"))
        assertTrue(emptyAnalysis.missingSections.any { it.contains("İletişim") })

        assertEquals("Kaynak: Resmî", CareerVerificationLevel.OFFICIAL_DIRECT.sourceBadgeLabel)
        assertTrue(EligibilityVerdict.UNVERIFIED.summaryPrefix().startsWith("Uygunluk: Doğrulanamadı"))
    }

    @Test
    fun faz2_hashDiffAndIskurSeparatesKpssVsNoKpss() {
        val h1 = CareerLocalStore.computeContentHash("DSİ İşçi Alımı", "10 kişi Malatya", "15.05.2026")
        val h2 = CareerLocalStore.computeContentHash("DSİ İşçi Alımı", "10 kişi Malatya uzatıldı", "22.05.2026")
        assertNotEquals(h1, h2)

        val diffUpdate = CareerLocalStore.detectDiffEvent("id1", "DSİ İşçi Alımı", "https://kamuilan.sbb.gov.tr/1", h1, true, h2, true)
        assertEquals("DÜZELTME İLANI", diffUpdate?.eventType)

        val diffCancel = CareerLocalStore.detectDiffEvent("id1", "DSİ İşçi Alımı İptal Edildi", "https://kamuilan.sbb.gov.tr/1", h1, true, h2, false)
        assertEquals("İPTAL:", diffCancel?.eventType)

        val html = """
            <html><body>
              <table>
                <tr><td><a href="/ilan/1.pdf">Malatya Belediyesi KPSS şartsız sürekli işçi kura ilanı</a></td></tr>
                <tr><td><a href="/ilan/2">TEİAŞ KPSS P93 puanlı elektrik teknikeri kamu işçisi ilanı</a></td></tr>
              </table>
            </body></html>
        """.trimIndent()
        val parsed = CareerIskurTestHelper.parse(html)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].isLotteryOrNoKpss)
        assertFalse(parsed[0].requiresKpss)
        assertTrue(parsed[1].requiresKpss)
        assertTrue(parsed[0].mayHaveScannedPdfDateDifference)
    }

    @Test
    fun faz3_nativePdfLiteralExtractorReadsUncompressedText() {
        val fakePdf = """
            %PDF-1.4
            BT
            /F1 12 Tf
            (DSİ 10 Elektrik Teknikeri Alımı - Son başvuru 25.06.2026) Tj
            0 -16 Td
            (En az 70 KPSS P93 puanı şarttır.) Tj
            ET
        """.trimIndent().toByteArray(Charsets.ISO_8859_1)
        val out = CareerPdfOcrEngine.extractUncompressedPdfText(fakePdf)
        assertTrue(out.contains("Elektrik Teknikeri"))
        assertTrue(out.contains("KPSS P93"))
    }

    @Test
    fun faz4_kpssCalculatorCatalogAndExpandedEligibility() {
        // 4 yanlış 1 doğruyu götürür: 24D 4Y -> 23.0 net
        assertEquals(23.0, KpssExtendedCalculator.computeNet(24, 4, 30), 0.01)

        val plan = KpssExtendedCalculator.planTargetNets(85.0, "P93")
        assertEquals(5, plan.subjects.size)
        assertTrue(plan.requiredTotalNet > 70.0)

        val mixedJson = """
            {
              "rows": [
                ["KPSS-2025/2", "N", "TEİAŞ", "Tekniker", "Ankara", "3291", 2, 82.5, 86.0, "Merkezi", "Lisans/Ön"],
                ["KPSS-2026/1", "L", "TCDD", "Mühendis", "İstanbul", "4611", 3, 87.2, 91.1, "M", "K", "2026"],
                ["KPSS-2024/2", "O", "DSİ", "Teknisyen", "Teknisyen", "Malatya", "2023", 4, 80.1, 83.4, "M", "K", "2024", "x"]
              ]
            }
        """.trimIndent()
        val parsedRows = CareerKpssCatalog.parseFlexibleCutoffRowsJson(mixedJson)
        assertEquals(3, parsedRows.size)
        assertEquals(82.5, parsedRows[0].minScore, 0.01)
        assertEquals(87.2, parsedRows[1].minScore, 0.01)
        assertEquals(80.1, parsedRows[2].minScore, 0.01)

        val profile = ExtendedCandidateProfile(
            birthYear = 1998,
            gender = GenderOption.MALE,
            heightCm = 178,
            weightKg = 74,
            residenceCity = "Malatya",
            military = MilitaryOption.DONE,
            formalEducation = true,
            educationLevel = ExtendedEduLevel.ASSOCIATE,
            kpssYear = 2025,
            kpssType = "P93",
            kpssScore = 84.0,
            certificatesText = "B sınıfı ehliyet"
        )
        val okEval = CareerExpandedEligibility.evaluate(
            title = "Malatya Elektrik Teknikeri Alımı (3291, 6506)",
            snippet = "Önlisans KPSS en az 70 puan, B sınıfı sürücü belgesi, ikamet Malatya.",
            url = "https://kamuilan.sbb.gov.tr/ilanDetay.aspx?kod=99",
            profile = profile,
            nowYear = 2026
        )
        assertTrue(okEval.scorePercent >= 70)

        val ordered = CareerExpandedEligibility.orderLowMatchLast(listOf("low" to 45, "high1" to 88, "high2" to 72)) { it.second }
        assertEquals(listOf("high1", "high2", "low"), ordered.map { it.first })
    }

    @Test
    fun faz4_academic30301030AndEkpssCatalog() {
        val prof = AcademicProfile(
            degree = AcademicDegree.YUKSEK_LISANS,
            alesScore = 80.0,
            gpa100 = 80.0,
            foreignLangScore = 70.0,
            entranceExamScore = 80.0,
            birthYear = 1999,
            fieldKeyword = "Elektrik"
        )
        val (pre, fin) = CareerEkpssAcademicModule.calculateAcademicScore(prof)
        // pre = 80*0.6 + 70*0.4 = 76.0 ; final = 80*0.3 + 80*0.3 + 70*0.1 + 80*0.3 = 79.0
        assertEquals(76.0, pre, 0.01)
        assertEquals(79.0, fin, 0.01)

        val row = CareerEkpssAcademicModule.evaluateAcademicRow(
            prof,
            "Elektrik Mühendisliği Araştırma Görevlisi",
            "İnönü Üniversitesi",
            nowYear = 2026
        )
        assertTrue(row.passes65Threshold)
        assertEquals(true, row.age35Eligible)

        val ekpssArch = CareerEkpssAcademicModule.getEkpssArchive("", "N")
        assertTrue(ekpssArch.isNotEmpty())
        val quals = CareerEkpssAcademicModule.getEkpssQuals("3248", "N")
        assertTrue(quals.any { it.code == "3248" })
    }
}

private object CareerIskurTestHelper {
    fun parse(html: String): List<IskurJob> =
        IskurLiveClient.parseKurumDisiHtml(html, IskurLiveClient.PUBLIC_OUTSIDE_JOBS_URL)
}

private fun EligibilityVerdict.summaryPrefix(): String = when (this) {
    EligibilityVerdict.UNVERIFIED -> "Uygunluk: Doğrulanamadı"
    else -> label
}
