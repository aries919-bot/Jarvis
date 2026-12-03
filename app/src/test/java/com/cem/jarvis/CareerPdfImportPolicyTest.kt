package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// SENTETİK: PDF temizleme/OCR politikası için üretilmiş metin girdileri; gerçek ilan veya CV verisi değildir.
class CareerPdfImportPolicyTest {

    @Test
    fun scannedOrEmptyPagesRequestOcrButTextPagesDoNot() {
        assertTrue(CareerPdfImportPolicy.shouldUseOcr(""))
        assertTrue(CareerPdfImportPolicy.shouldUseOcr("Bir iki kısa satır"))
        assertFalse(
            CareerPdfImportPolicy.shouldUseOcr(
                "KPSS PERSONEL ALIMI SON BASVURU 22.12.2026 RESMI KURUM ELEKTRIK TEKNIKERI"
            )
        )
    }

    @Test
    fun pageTextIsNormalizedAndBoundedWithoutExceedingLimits() {
        val normalized = CareerPdfImportPolicy.cleanPageText("  Kurum\u0000   Adı\u0001\n\n\nİlan ")
        assertEquals("Kurum Adı\n\nİlan", normalized)
        assertEquals("1234", CareerPdfImportPolicy.limitPageText("123456", 4))
        assertEquals("", CareerPdfImportPolicy.limitPageText("123456", 0))
        assertEquals("CV-belgesi.pdf", CareerPdfImportPolicy.cleanFileName("\u0000\n"))
        assertEquals("my-file.pdf", CareerPdfImportPolicy.cleanFileName("my-file.pdf"))
        assertEquals(CareerPdfImportPolicy.MAX_PAGE_CHARACTERS, CareerPdfImportPolicy.limitPageText(
            "x".repeat(CareerPdfImportPolicy.MAX_PAGE_CHARACTERS + 20),
            CareerPdfImportPolicy.MAX_PAGE_CHARACTERS + 20
        ).length)
    }

    @Test
    fun importLimitsAreExplicitAndFinite() {
        assertEquals(20L * 1024L * 1024L, CareerPdfImportPolicy.MAX_FILE_BYTES)
        assertEquals(30, CareerPdfImportPolicy.MAX_PAGES)
        assertEquals(20, CareerPdfImportPolicy.MAX_OCR_PAGES)
        assertTrue(CareerPdfImportPolicy.OCR_TOTAL_LIMIT_MS > 0L)
        assertTrue(CareerPdfImportPolicy.MAX_TOTAL_CHARACTERS > 0)
    }
}
