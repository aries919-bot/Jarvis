package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerOfficialTermsTest {
    @Test
    fun ogrenimVeKpssPuanTuru() {
        val t = CareerOfficialTermsReader.read(
            "KPSS P94 puan türünden en az 60 puan almış olmak. Ön lisans veya lisans mezunu olmak."
        )
        assertEquals("Ön lisans / Lisans", t.education)
        assertEquals("P94 · en az 60 puan", t.kpss)
    }

    @Test
    fun puanYalnizCumlePuanindaYazar() {
        val t = CareerOfficialTermsReader.read("Adaylar 60 KPSS puanıyla alınacaktır.")
        assertEquals("en az 60 puan", t.kpss)
        assertNull(t.education)
    }

    @Test
    fun kpssSartiYok() {
        val t = CareerOfficialTermsReader.read("KPSS şartı aranmaz.")
        assertEquals("KPSS şartı yok", t.kpss)
    }

    @Test
    fun ozelSartlar() {
        val t = CareerOfficialTermsReader.read(
            "B sınıfı sürücü belgesine sahip olmak. 35 yaşını doldurmamış olmak. " +
                "Erkek adaylar için askerlik hizmetini yapmış olmak."
        )
        assertEquals(
            listOf(
                "Sürücü belgesi: B sınıfı",
                "Üst yaş sınırı: 35",
                "Cinsiyet: erkek adaylar belirtilmiş",
                "Askerlik şartı geçiyor"
            ),
            t.extras
        )
    }

    @Test
    fun acikogretimVeOrgunIfadesi() {
        val t = CareerOfficialTermsReader.read("Açıköğretim mezunları başvuru yapamaz. Örgün öğretim şartı aranır.")
        assertTrue(t.extras.contains("Açıköğretim ifadesi geçiyor (resmî ilandan teyit et)"))
        assertTrue(t.extras.contains("Örgün öğretim ifadesi geçiyor (resmî ilandan teyit et)"))
    }

    @Test
    fun bosMetinBosSonuc() {
        assertTrue(CareerOfficialTermsReader.read("   ").isEmpty)
    }
}
