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
}
