package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerApplyRouteTest {
    private val official = "https://kamuilan.sbb.gov.tr/ilanDetay/123"

    @Test
    fun edevletWordingGoesToKariyerKapisi() {
        val r = CareerApplyRoute.from("Başvurular e-Devlet üzerinden Kariyer Kapısı ile yapılacaktır.", official)
        assertEquals(CareerApplyRoute.Kind.EDEVLET, r.kind)
        assertEquals(CareerApplyRoute.EDEVLET_URL, r.url)
    }

    @Test
    fun uppercaseEdevletAlsoMatches() {
        val r = CareerApplyRoute.from("BAŞVURULAR E-DEVLET ÜZERİNDEN ALINACAKTIR", official)
        assertEquals(CareerApplyRoute.Kind.EDEVLET, r.kind)
    }

    @Test
    fun iskurWordingGoesToIskur() {
        val r = CareerApplyRoute.from("Adaylar İŞKUR kayıtlı olmalıdır, başvuru İŞKUR üzerinden yapılır.", official)
        assertEquals(CareerApplyRoute.Kind.ISKUR, r.kind)
        assertEquals(CareerApplyRoute.ISKUR_URL, r.url)
    }

    @Test
    fun keepsSpecificOfficialUrlOnSameSite() {
        val kk = "https://kariyerkapisi.gov.tr/isealim/ilan/55"
        assertEquals(kk, CareerApplyRoute.from("e-Devlet ile başvuru", kk).url)
        val iskur = "https://esube.iskur.gov.tr/ilan/9"
        assertEquals(iskur, CareerApplyRoute.from("İŞKUR başvurusu", iskur).url)
    }

    @Test
    fun bothOrNeitherFallsBackToOfficialListing() {
        val both = CareerApplyRoute.from("e-Devlet şifresiyle İŞKUR e-Şube", official)
        assertEquals(CareerApplyRoute.Kind.OFFICIAL, both.kind)
        assertEquals(official, both.url)
        val none = CareerApplyRoute.from("Başvurular kurumın adresine elden yapılır.", official)
        assertEquals(CareerApplyRoute.Kind.OFFICIAL, none.kind)
        assertEquals(official, none.url)
    }

    @Test
    fun wordEndingInEBeforeDevletIsNotEdevlet() {
        val r = CareerApplyRoute.from("Belediye ile devlet memurları aynı şartlara tabidir.", official)
        assertEquals(CareerApplyRoute.Kind.OFFICIAL, r.kind)
    }

    @Test
    fun missingOfficialUrlGivesNullUrl() {
        assertNull(CareerApplyRoute.from("Başvuru ayrıntısı yok", null).url)
        assertNull(CareerApplyRoute.from("Başvuru ayrıntısı yok", "  ").url)
    }

    @Test
    fun lookalikeHostsDoNotKeepOfficialUrl() {
        val fake = "https://evilkariyerkapisi.gov.tr.example.com/x"
        assertEquals(CareerApplyRoute.EDEVLET_URL, CareerApplyRoute.from("e-Devlet ile başvuru", fake).url)
    }

    @Test
    fun mebakbisWinsOverItsEdevletLogin() {
        val r = CareerApplyRoute.from("MEBAKBİS (mebakbis.meb.gov.tr/basvuru) · e-Devlet girişi", official)
        assertEquals(CareerApplyRoute.Kind.MEBAKBIS, r.kind)
        assertEquals(CareerApplyRoute.MEBAKBIS_URL, r.url)
    }

    @Test
    fun buttonUsesRouteOrListingLink() {
        assertEquals("İlanı aç" to official, CareerApplyRoute.button("Personel alımı", "", official))
        assertEquals(
            "e-Devlet ile başvur" to CareerApplyRoute.EDEVLET_URL,
            CareerApplyRoute.button("Personel alımı", "e-Devlet / Kariyer Kapısı", official)
        )
        val turkiye = "https://www.turkiye.gov.tr/hizmet"
        assertEquals("e-Devlet ile başvur" to turkiye, CareerApplyRoute.button("x", "e-Devlet", turkiye))
    }
}
