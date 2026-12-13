package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerCompareTest {
    @Test
    fun dashBosVeCizgiyiTireYapar() {
        assertEquals("—", CareerCompare.dash(null))
        assertEquals("—", CareerCompare.dash("  "))
        assertEquals("—", CareerCompare.dash("--"))
        assertEquals("Tunceli", CareerCompare.dash(" Tunceli "))
    }

    @Test
    fun ozelSartlardaOrgunVeBelgeYakalanir() {
        val text = "a- Herhangi bir ortaöğretim kurumundan mezun olmak. " +
            "b- Yükseköğretim Kurumlarında aktif örgün eğitim öğrencisi olarak kaydı bulunmamak. " +
            "c- Kısa."
        val r = CareerCompare.specialConditions(listOf("KPSS P94 en az 60"), text)
        assertEquals("KPSS P94 en az 60", r.first())
        assertTrue(r.any { it.contains("örgün") })
        assertTrue(r.none { it == "c- Kısa." })
    }

    @Test
    fun ayniMaddeTekrarlanmaz() {
        val r = CareerCompare.specialConditions(listOf("Belge şartı var"), "Belge şartı var")
        assertEquals(1, r.size)
    }
}
