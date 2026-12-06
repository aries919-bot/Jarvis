package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerTitleQuotaTest {
    private fun q(s: String) = CareerTitleQuota.fromTitle(s)

    @Test fun counts() {
        assertEquals("20", q("KÜLTÜR VE TURİZM BAKANLIĞI 20 UZMAN YARDIMCISI ALACAK 9 Aralık"))
        assertEquals("35", q("SAĞLIK BAKANLIĞI 35 MÜFETTİŞ YARDIMCISI ALACAK"))
        assertEquals("13", q("ETİ MADEN 7 ENGELLİ VE 6 ESKİ HÜKÜMLÜ İŞÇİ ALACAK"))
        assertEquals("1170", q("İÇİŞLERİ BAKANLIĞI 1.170 SÖZLEŞMELİ PERSONEL ALACAK"))
        assertEquals("100", q("100 personel (60 memur, 40 işçi) alımı"))
    }

    @Test fun ignoresOtherNumbers() {
        assertNull(q("2026 yılı personel alımı"))
        assertNull(q("657 sayılı Kanunun 4/B personel alacak"))
        assertNull(q("Düzeltme ilanı (4 Aralık - 18 Aralık)"))
        assertNull(q("5 sürekli işçi kura sonucu"))
    }
}
