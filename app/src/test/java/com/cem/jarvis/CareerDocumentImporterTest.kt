package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SENTETİK: Bu sınıftaki metinler gerçek ilan veya ÖSYM kılavuzundan alınmamıştır. */
class CareerDocumentImporterTest {
    @Test
    fun textLayerDetectionHandlesTurkishTextAndScannedPages() {
        assertTrue(CareerDocumentTextRules.hasReadableTextLayer(
            "Elektrik Teknikeri, KPSS P94, öğrenim şartı ve başvuru tarihi bilgileri."
        ))
        assertFalse(CareerDocumentTextRules.hasReadableTextLayer(""))
        assertFalse(CareerDocumentTextRules.hasReadableTextLayer("2026 3290 2001"))
    }

    @Test
    fun textLayerDetectionHonorsExactThirtyCharacterBoundary() {
        assertFalse(CareerDocumentTextRules.hasReadableTextLayer("A".repeat(29)))
        assertTrue(CareerDocumentTextRules.hasReadableTextLayer("A".repeat(30)))
    }

    @Test
    fun pageSelectionUsesExactTextLayerBoundary() {
        assertEquals(
            listOf(0),
            CareerDocumentTextRules.pagesNeedingOcr(listOf("A".repeat(29), "A".repeat(30)))
        )
    }

    @Test
    fun cvImportAllowsExactMaximumLength() {
        assertEquals("AB+C", CareerCvImportRules.append("AB", "C", "+", 4))
    }

    @Test
    fun ocrSelectionOnlyIncludesPagesWithoutReadableTextLayer() {
        val pages = listOf(
            "Kamu Personel Alımı Başvuru Şartları ve Kontenjan Bilgisi",
            "",
            "2026",
            "Bu sayfada yeterli miktarda metin içeriği bulunuyor ve aranabilir."
        )
        assertEquals(listOf(1, 2), CareerDocumentTextRules.pagesNeedingOcr(pages))
    }

    @Test
    fun boundedAppendNeverExceedsConfiguredCharacterLimit() {
        val output = StringBuilder("AB")
        assertFalse(CareerDocumentTextRules.appendBounded(output, "CDE", 4))
        assertEquals("ABCD", output.toString())
        assertTrue(CareerDocumentTextRules.appendBounded(output, "", 4))
    }

    @Test
    fun kpssGuideSearchReturnsPageEvidenceAndRejectsPartialNumberMatches() {
        val guideText = """
            --- Sayfa 2 ---
            13290 başka bir kayıt
            3290 Elektrik ön lisans programı mezunu olmak
            --- Sayfa 3 ---
            2001 Ortaöğretim kurumlarının herhangi bir alanından mezun olmak
        """.trimIndent()

        val found = KpssGuideCodeSearch.search(guideText, "3290")
        assertEquals(1, found.size)
        assertEquals(2, found.single().page)
        assertTrue(found.single().excerpt.contains("3290"))

        assertTrue(KpssGuideCodeSearch.search(guideText, "200").isEmpty())
        assertTrue(KpssGuideCodeSearch.search(guideText, "abc").isEmpty())
    }

    @Test
    fun cvImportRefusesToTruncateExistingContentWhenLimitWouldBeExceeded() {
        val existing = "Mevcut CV içeriği"
        val tooLarge = CareerCvImportRules.append(existing, "Ek belge metni", " · ", 10)
        assertEquals(null, tooLarge)
        assertEquals("Mevcut CV içeriği", existing)
    }

    @Test
    fun cvImportAppendsWithinLimitWithoutReplacingExistingText() {
        val merged = CareerCvImportRules.append("Önceki CV", "PDF metni", " + ", 40)
        assertEquals("Önceki CV + PDF metni", merged)
    }

    @Test
    fun kpssGuideSearchDoesNotMatchCodeInsideLongerNumber() {
        val found = KpssGuideCodeSearch.search(
            "--- Sayfa 1 ---\n13290 Elektrik programı",
            "3290"
        )
        assertTrue(found.isEmpty())
    }
}
