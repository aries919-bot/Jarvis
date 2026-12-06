package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerKpssFilterTest {

    @Test
    fun exemptWhenKpssNotRequired() {
        assertTrue(CareerKpssFilter.matches("Destek personeli alımı. KPSS şartı aranmaz."))
        assertTrue(CareerKpssFilter.isExempt("KPSS'siz kamu ilanı"))
    }

    @Test
    fun lowScoreTabanIsIncluded() {
        assertTrue(CareerKpssFilter.matches("Hizmetli alımı, KPSS P94 en az 55 puan"))
        assertTrue(CareerKpssFilter.matches("Şoför alımı, KPSS P3 en az 60 puan"))
    }

    @Test
    fun highScoreTabanIsExcluded() {
        assertFalse(CareerKpssFilter.matches("Uzman yardımcılığı, KPSS P94 en az 80 puan"))
    }

    @Test
    fun noKpssMentionIsExcluded() {
        assertFalse(CareerKpssFilter.matches("Bilgisayar mühendisi alımı, lisans mezunu"))
    }

    @Test
    fun exemptWordingFromDocumentSummary() {
        org.junit.Assert.assertTrue(CareerKpssFilter.matches("KPSS şartı aranmıyor"))
    }
}
