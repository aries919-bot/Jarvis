package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerFromTableTest {
    @Test
    fun unvanSayiSatirlari() {
        val t = "SÖZLEŞMELİ POZİSYONLARIN DAĞILIMI\nVeteriner Hekim: 46\nZiraat Mühendisi · 18\nBüro Personeli 14\nDestek Personeli (Şoför) 5\nToplam 128\nAçıklama metni."
        val p = CareerPositionParser.fromTable(t)
        assertEquals(listOf("Veteriner Hekim", "Ziraat Mühendisi", "Büro Personeli", "Destek Personeli (Şoför)"), p.map { it.name })
        assertEquals(46, p[0].quota)
    }

    @Test
    fun sayiOnde() {
        val p = CareerPositionParser.fromTable("1 Avukat\n8 Kimyager\n3 Biyolog\nbaşka satır")
        assertEquals(3, p.size)
        assertEquals(8, p[1].quota)
    }

    @Test
    fun duzMetinBosDoner() {
        assertTrue(CareerPositionParser.fromTable("Adaylar başvuru yapacaktır.\nMadde 5\nKPSS 50").isEmpty())
    }

    @Test
    fun unvanBasliklari() {
        val t = "Avukat – 8 personel\nGörev yeri Kontenjan\nArtvin İl Tarım ve Orman Müdürlüğü 1\nBüro personeli – 14 personel\nGörev yeri Kontenjan\nAğrı İl Tarım ve Orman Müdürlüğü 1\nVeteriner Hekim - 46 personel"
        val p = CareerPositionParser.fromUnvanHeaders(t)
        assertEquals(listOf("Avukat", "Büro personeli", "Veteriner Hekim"), p.map { it.name })
        assertEquals(14, p[1].quota)
    }

    @Test
    fun ayriTabloAnilir() {
        assertEquals(true, CareerPositionParser.mentionsSeparateTable("ilanın sonunda bulunan Özel Nitelik Tablosu'nda belirtilen"))
        assertEquals(false, CareerPositionParser.mentionsSeparateTable("Başvurular Kariyer Kapısı üzerinden yapılır."))
    }

    @Test
    fun nitelikSatirlari() {
        val one = "Alt İlan No Alt İlan Adı Aday Sayısı Öğrenim Düzeyi\n1 Mühendis (Ziraat Mühendisi) 18 Lisans Ziraat Mühendisliği\n" +
            "6 Veteriner Hekim 46 Lisans Veteriner Fakültesi\n12 Büro Personeli 14 Ön Lisans Herhangi bir bölüm\n15 Destek Personeli (Temizlik Görevlisi) 3 Ortaöğretim"
        val a = CareerPositionParser.fromNitelikRows(one)
        assertEquals(listOf(18, 46, 14, 3), a.map { it.quota })
        assertEquals("P93", a[2].kpssType)
        val multi = "1\nMühendis (Ziraat Mühendisi)\n18\nLisans\n8\nAvukat\n8\nLisans\n13\nDestek Personeli (Şoför)\n5\nÖn Lisans"
        val b = CareerPositionParser.fromNitelikRows(multi)
        assertEquals(listOf("Mühendis (Ziraat Mühendisi)", "Avukat", "Destek Personeli (Şoför)"), b.map { it.name })
        assertEquals(emptyList<CareerPosition>(), CareerPositionParser.fromNitelikRows("1 Avukat 8 Lisans"))
    }

    @Test
    fun kariyerKapisiSayfaMetni() {
        val t = """
            Tel : (312) 287 33 60
            Özel Nitelikler Tablosunu görüntülemek için tıklayınız.
            1. Yükseköğretim kurumlarının lisans düzeyinde eğitim veren Ziraat fakültelerinin bölümlerinden mezun olmak,
            • Ziraat Mühendisliği lisans programından mezun olmak.
            • Biyosistem Mühendisliği lisans programından mezun olmak.
            2. KPSS (B) Grubu için KPSSP3 puan türünden asgari 50 ve daha yukarı puan almak kaydıyla,
            3. Görevini yapmasına engel olabilecek hastalık bulunmamak.
            İlan Bilgileri
            Unvan (ZİRAAT MÜHENDİSİ)
            Kontenjan
            ARDAHAN İL TARIM VE ORMAN MÜDÜRLÜĞÜ / POSOF İLÇE TARIM VE ORMAN MÜDÜRLÜĞÜ Kontenjan (1)
            ŞIRNAK İL TARIM VE ORMAN MÜDÜRLÜĞÜ / İDİL İLÇE TARIM VE ORMAN MÜDÜRLÜĞÜ Kontenjan (2)
            ŞIRNAK İL TARIM VE ORMAN MÜDÜRLÜĞÜ / BEYTÜŞŞEBAP İLÇE TARIM VE ORMAN MÜDÜRLÜĞÜ Kontenjan (1)
            Değerleme Puanı
            Değerleme Puanı = KPSS * ( % 100 )
            MÜHENDİS (GIDA MÜHENDİSİ)
            1. Ön lisans düzeyinde eğitim veren okullardan mezun olmak,
            2. KPSSP93 puan türünden asgari 55 puan almak,
            İlan Bilgileri
            Unvan (BÜRO PERSONELİ)
            Kontenjan
            ANKARA İL TARIM VE ORMAN MÜDÜRLÜĞÜ / ÇANKAYA İLÇE TARIM VE ORMAN MÜDÜRLÜĞÜ Kontenjan (3)
        """.trimIndent()
        val p = CareerPositionParser.fromKariyerKapisiPage(t)
        assertEquals(listOf("Ziraat Mühendisi", "Büro Personeli"), p.map { it.name })
        assertEquals(4, p[0].quota)
        assertEquals("P3", p[0].kpssType)
        assertEquals(50, p[0].kpssMin)
        assertEquals(CareerPositionLevel.BACHELOR, p[0].level)
        assertEquals(2, p[0].extraConditions.size)
        assertEquals("Ardahan, Şırnak", p[0].unit)
        assertEquals(3, p[1].quota)
        assertEquals(CareerPositionLevel.ASSOCIATE, p[1].level)
        assertEquals("P93", p[1].kpssType)
        assertEquals(55, p[1].kpssMin)
    }

    @Test
    fun kariyerKapisiListesindenIlanEslesir() {
        val list = listOf(
            "https://kariyerkapisi.gov.tr/IlanDetay?i=a" to "Aile ve Sosyal Hizmetler Bakanlığı 3000 Sözleşmeli Personel Alım İlanı",
            "https://kariyerkapisi.gov.tr/IlanDetay?i=b" to "TARIM VE ORMAN BAKANLIĞI - 128 SÖZLEŞMELİ PERSONEL ALIM İLANI ILN00003083",
            "https://kariyerkapisi.gov.tr/IlanDetay?i=c" to "Tarım ve Orman Bakanlığı 1874 Sözleşmeli Personel Alım İlanı"
        )
        assertEquals(
            "https://kariyerkapisi.gov.tr/IlanDetay?i=b",
            CareerPositionParser.matchKariyerKapisiListing("TARIM VE ORMAN BAKANLIĞI 128 SÖZLEŞMELİ PERSONEL ALACAK 14 Aralık - 20 Aralık", list)
        )
        assertEquals(null, CareerPositionParser.matchKariyerKapisiListing("Sağlık Bakanlığı 500 personel", list))
    }

    @Test
    fun kariyerKapisiKartindaSayiYoksaTarihleEslesir() {
        val list = listOf(
            "x1" to "Tarım ve Orman Bakanlığı Sözleşmeli Personel İlanları 20.10.2025 - 24.10.2025",
            "x2" to "Tarım ve Orman Bakanlığı Sözleşmeli Personel İlanları 14.12.2026 - 20.12.2026"
        )
        assertEquals(listOf("14.12", "20.12"), CareerPositionParser.dateHints("TARIM VE ORMAN BAKANLIĞI 128 SÖZLEŞMELİ PERSONEL ALACAK 14 Aralık - 20 Aralık"))
        assertEquals("x2", CareerPositionParser.matchKariyerKapisiListing("TARIM VE ORMAN BAKANLIĞI 128 SÖZLEŞMELİ PERSONEL ALACAK 14 Aralık - 20 Aralık", list))
        assertEquals(null, CareerPositionParser.matchKariyerKapisiListing("TARIM VE ORMAN BAKANLIĞI SÖZLEŞMELİ PERSONEL ALIMI", list))
    }
}
