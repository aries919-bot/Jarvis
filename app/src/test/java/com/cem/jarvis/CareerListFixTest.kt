package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerListFixTest {
    private fun card(id: Int, title: String, place: String) =
        """<div class="card"><h5>$title</h5><p>$place</p><a href="/ilanDetay?ilanId=$id">Detay</a></div>"""

    @Test
    fun sarmalayiciKutuBaskaIlaninSayisiniVeIliniTasimaz() {
        val html = """<html><body><div class="ilan-listesi">
            ${card(1, "TÜRKİYE ŞEKER FABRİKALARI 9 kişi SÜREKLİ İŞÇİ ALACAK", "Mersin")}
            ${card(2, "TÜRKİYE ŞEKER FABRİKALARI 50 ESKİ HÜKÜMLÜ ALACAK", "Ankara")}
        </div></body></html>"""
        val entries = CareerSourceAdapters.extractSbbListEntries(html, "https://kamuilan.sbb.gov.tr/")
        assertEquals(2, entries.size)
        val second = entries.first { it.url.endsWith("ilanId=2") }
        assertEquals("Ankara", second.workLocation)
        assertNull(second.quota)
        assertEquals("50", CareerTitleQuota.fromTitle(second.title))
    }

    @Test
    fun ilListeSirasinaGoreSecilmez() {
        assertEquals("Kocaeli", CareerCityFilter.extractCityOrNull("GEBZE TEKNİK ÜNİVERSİTESİ 6 SÖZLEŞMELİ PERSONEL ALACAK", "Mersin ve Kocaeli", ""))
        assertNull(CareerCityFilter.extractCityOrNull("ŞEKER FABRİKALARI 200 İŞÇİ ALACAK", "Mersin Ankara Konya", ""))
        assertEquals("İzmir", CareerCityFilter.extractCityOrNull("İzmir ve Mersin için alım", "", ""))
        assertEquals("Konya", CareerCityFilter.extractCityOrNull("Personel alımı", "Görev yeri Konya", ""))
    }
}
