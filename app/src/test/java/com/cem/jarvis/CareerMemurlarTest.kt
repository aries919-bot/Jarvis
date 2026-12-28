package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerMemurlarTest {
    private fun link(id: Int, title: String) = """<a href="/ilan/$id/ornek-$id.html">$title</a>"""
    private val entries = CareerMemurlar.parseList(
        "<html><body>" +
            link(1, "Sağlık Bakanlığı 8.939 İşçi Alacak") +
            link(2, "Ankara Üniversitesi 13 sözleşmeli personel alacak") +
            link(3, "Kapadokya Alan Başkanlığı 15 sürekli işçi alacak") +
            link(3, "Kapadokya Alan Başkanlığı 15 sürekli işçi alacak") +
            """<a href="/ilan">İlan ana sayfasına git lütfen</a></body></html>"""
    )

    @Test
    fun listeOkunur() {
        assertEquals(3, entries.size)
        assertEquals("https://www.memurlar.net/ilan/1/ornek-1.html", entries[0].url)
    }

    @Test
    fun sayiAyniyaDaFarkli() {
        assertEquals(CareerMemurlar.Status.SAME_COUNT, CareerMemurlar.match("SAĞLIK BAKANLIĞI 8939 SÜREKLİ İŞÇİ ALACAK", entries).status)
        val other = CareerMemurlar.match("KAPADOKYA ALAN BAŞKANLIĞI 20 SÜREKLİ İŞÇİ ALACAK", entries)
        assertEquals(CareerMemurlar.Status.OTHER_COUNT, other.status)
        assertEquals("15", other.count)
    }

    @Test
    fun benzerAdliBaskaKurumEslesmez() {
        assertEquals(CareerMemurlar.Status.NOT_FOUND, CareerMemurlar.match("ANKARA HACI BAYRAM VELİ ÜNİVERSİTESİ 13 SÖZLEŞMELİ PERSONEL", entries).status)
        assertEquals(CareerMemurlar.Status.UNAVAILABLE, CareerMemurlar.match("SAĞLIK BAKANLIĞI 3 İŞÇİ", emptyList()).status)
    }

    /** 28 Aralık 2026'da memurlar.net'te görülen gerçek başlıklar. */
    @Test
    fun gercekBasliklar() {
        val real = listOf(
            "Türkiye Şeker Fabrikaları AŞ 259 Sürekli İşçi Alacak",
            "Devlet Tiyatroları sınavsız 3 sözleşmeli personel alacak",
            "Gebze Teknik Üniversitesi 6 sözleşmeli personel alacak"
        ).mapIndexed { i, t -> CareerMemurlar.Entry(t, "https://www.memurlar.net/ilan/$i/x.html") }
        val part = CareerMemurlar.match("TÜRKİYE ŞEKER FABRİKALARI A.Ş. GENEL MÜDÜRLÜĞÜ 50 ESKİ HÜKÜMLÜ İŞÇİ ALACAK", real)
        assertEquals(CareerMemurlar.Status.PART_OF, part.status)
        assertEquals("259", part.count)
        assertEquals(CareerMemurlar.Status.SAME_COUNT, CareerMemurlar.match("DEVLET TİYATROLARI GENEL MÜDÜRLÜĞÜ 3 SÖZLEŞMELİ PERSONEL ALACAK", real).status)
        assertEquals(CareerMemurlar.Status.SAME_COUNT, CareerMemurlar.match("GEBZE TEKNİK ÜNİVERSİTESİ 6 SÖZLEŞMELİ PERSONEL ALACAK", real).status)
    }

    @Test
    fun sonBasvuruOkunur() {
        assertEquals("21 Aralık 2026", CareerMemurlar.deadline("<p>Son başvuru tarihi 21 Aralık 2026</p>"))
        assertNull(CareerMemurlar.deadline("<p>Tarih yok</p>"))
    }

    @Test
    fun meslekSozcugu() {
        val role = "Elektrik teknisyeni, pano montajı, bakım, üretim"
        assertEquals(listOf("elektrik", "pano"), CareerSuitability.keywords(role))
        assertEquals("elektrik", CareerSuitability.roleHit("5 ELEKTRİKÇİ alınacak", role))
        assertNull(CareerSuitability.roleHit("Temizlik ve bakım personeli", role))
        assertTrue(CareerSuitability.pendingText(listOf("Yaş", "KPSS", "Özel koşul")).endsWith("+1"))
    }
}
