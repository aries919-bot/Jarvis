package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerKadroParserTest {
    private val body = """
        Genel şartlar: Türk vatandaşı olmak.
        MÜ-1 Mühendis (Bilgisayar) 1 kişi
        MÜ-2 Destek Personeli (Şoför, erkek) 1 kişi
        MÜ-4 Destek Personeli (Temizlik, erkek) 4 kişi
        MÜ-1 Mühendis (Bilgisayar)
        a- Üniversitelerin ilgili lisans programlarının birinden mezun olmak.
        b- 2026 KPSS P3 Puan Türünde En az 60 Puan almış olmak.
        MÜ-2 Destek Personeli (Şoför, erkek)
        a- Herhangi bir ortaöğretim kurumundan mezun olmak.
        b- 2026 KPSS P94 Puan Türünde En az 60 Puan almış olmak.
        MÜ-4 Destek Personeli (Temizlik, erkek)
        a- Herhangi bir ortaöğretim kurumundan mezun olmak.
        b- 2026 KPSS P94 Puan Türünde En az 60 Puan almış olmak.
    """.trimIndent()

    @Test
    fun kadrolariBirlestirerekAyirir() {
        val list = CareerKadroParser.parse(body)
        assertEquals(listOf("MÜ-1", "MÜ-2", "MÜ-4"), list.map { it.code })
        assertEquals(listOf(1, 1, 4), list.map { it.count })
        assertTrue(list[0].title.startsWith("Mühendis"))
        assertTrue(list[1].text.contains("P94"))
    }

    @Test
    fun tekKadroluIlandaBosDoner() {
        assertTrue(CareerKadroParser.parse("MÜ-1 Mühendis 1 kişi\nlisans mezunu olmak").isEmpty())
        assertTrue(CareerKadroParser.parse("Düz ilan metni, kadro kodu yok.").isEmpty())
    }

    @Test
    fun liseliAdayIcinKadroBasinaSonucVerir() {
        val lise = ExtendedCandidateProfile(
            educationLevel = ExtendedEduLevel.HIGH_SCHOOL,
            kpssYear = 2026,
            kpssType = "P94",
            kpssScore = 80.0
        )
        val all = CareerKadroParser.evaluateAll(
            "MUNZUR ÜNİVERSİTESİ 10 SÖZLEŞMELİ PERSONEL ALACAK", "", "https://example.test/m", body, lise, 2026
        )
        assertEquals(3, all.size)
        val driver = all.first { it.entry.code == "MÜ-2" }
        val engineer = all.first { it.entry.code == "MÜ-1" }
        assertNotEquals(ExpandedVerdict.UNREADABLE, driver.result.verdict)
        assertNotEquals(ExpandedVerdict.NOT_ELIGIBLE, driver.result.verdict)
        assertNotEquals(driver.result.verdict, engineer.result.verdict)
    }
}
