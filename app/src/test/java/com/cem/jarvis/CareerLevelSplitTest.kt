package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerLevelSplitTest {
    private val base = CareerPosition(
        name = "Tarım ve Orman Bakanlığı 128 Sözleşmeli Personel", unit = "Çanakkale", education = "Ortaöğretim / Lise",
        level = CareerPositionLevel.HIGH_SCHOOL, anyField = false, kpssType = null, kpssMin = null,
        extraConditions = emptyList(), quota = 128, groupQuota = null
    )
    private val ilan = "5) Yerleştirme işlemlerinde, ortaöğretim mezunları için KPSSP94, ön lisans mezunları için " +
        "KPSSP93 ve lisans mezunları için KPSSP3 puanı kullanılacaktır."

    @Test
    fun duzeyBasinaPuanTuruYazanIlanUcKartaAyrilir() {
        val out = CareerLevelSplit.expand(listOf(null, ilan), listOf(base))
        assertEquals(3, out.size)
        assertEquals(listOf("P94", "P93", "P3"), out.map { it.kpssType })
        assertEquals(
            listOf(CareerPositionLevel.HIGH_SCHOOL, CareerPositionLevel.ASSOCIATE, CareerPositionLevel.BACHELOR),
            out.map { it.level }
        )
        assertEquals(listOf("Ortaöğretim / Lise", "Ön lisans", "Lisans"), out.map { it.education })
        assertTrue(out.all { it.quota == null && it.groupQuota == 128 })
        assertEquals("KPSS P94 · taban puan okunamadı", CareerPositionParser.kpssLabel(out[0]))
    }

    @Test
    fun metinEkSartlardanDaOkunur() {
        val out = CareerLevelSplit.expand(emptyList(), listOf(base.copy(extraConditions = listOf(ilan))))
        assertEquals(3, out.size)
    }

    @Test
    fun tekDuzeyYazanIlanDegismez() {
        val one = "lisans mezunları için KPSSP3 puanı kullanılacaktır."
        assertEquals(listOf(base), CareerLevelSplit.expand(listOf(one), listOf(base)))
    }

    @Test
    fun birdenCokKadroVarsaDokunmaz() {
        val two = listOf(base, base.copy(name = "Ziraat Mühendisi"))
        assertEquals(two, CareerLevelSplit.expand(listOf(ilan), two))
    }

    @Test
    fun puanTuruVarTabanPuanYoksaOkunamadiDemez() {
        assertEquals("KPSS P3 en az 70", CareerPositionParser.kpssLabel(base.copy(kpssType = "P3", kpssMin = 70)))
        assertEquals("KPSS okunamadı", CareerPositionParser.kpssLabel(base))
    }
}
