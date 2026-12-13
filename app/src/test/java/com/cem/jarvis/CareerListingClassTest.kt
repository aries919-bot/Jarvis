package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerListingClassTest {
    @Test
    fun universiteSozlesmeliIlani() {
        val r = CareerListingClass.classify(
            "Malatya Turgut Özal Üniversitesi Sözleşmeli Personel Alım İlanı",
            "657 sayılı Devlet Memurları Kanunu uyarınca ortaöğretim ve ön lisans mezunları. Personel Daire Başkanlığı."
        )
        assertEquals(listOf("Sözleşmeli"), r.types)
        assertEquals(listOf("Ortaöğretim", "Ön lisans"), r.levels)
        assertEquals(listOf("Üniversite"), r.groups)
    }

    @Test
    fun belediyeIsciIlani() {
        val r = CareerListingClass.classify("Battalgazi Belediye Başkanlığı İşçi Alımı", "Lisans mezunu olmak.")
        assertEquals(listOf("İşçi"), r.types)
        assertEquals(listOf("Lisans"), r.levels)
        assertEquals(listOf("Belediye"), r.groups)
    }

    @Test
    fun bitisikYazilanLisansTanir() {
        val r = CareerListingClass.classify("Üniversite Sözleşmeli Personel", "Mühendisliği 1lisans programlarının birinden mezun olmak.")
        assertEquals(listOf("Lisans"), r.levels)
    }

    @Test
    fun onlisansLisansSayilmaz() {
        val r = CareerListingClass.classify("Üniversite Sözleşmeli Personel", "önlisans programlarından mezun olmak.")
        assertEquals(listOf("Ön lisans"), r.levels)
    }
}
