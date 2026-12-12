package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerSummaryTermsTest {
    @Test
    fun ozetSatirlariEklenir() = assertEquals(
        "x Öğrenim: Ortaöğretim / Lise. KPSS: P94/P93/P3.",
        CareerSummaryTerms.merge("x", "Ortaöğretim / Lise", "P94/P93/P3")
    )

    @Test
    fun yerTutucularEklenmez() = assertEquals(
        "x",
        CareerSummaryTerms.merge("x", "Belgede bulunamadı", "Okunamadı, resmî ilana bak")
    )

    @Test
    fun bosGovdeIleDeCalisir() = assertEquals(
        "Öğrenim: Lise.",
        CareerSummaryTerms.merge("", "Lise", "")
    )
}
