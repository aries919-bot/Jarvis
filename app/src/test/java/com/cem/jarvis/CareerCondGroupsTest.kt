package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerCondGroupsTest {
    @Test
    fun siniflandirir() {
        assertEquals(CareerCondGroups.DOC, CareerCondGroups.category("B sınıfı ehliyet sahibi olmak"))
        assertEquals(CareerCondGroups.EXAM, CareerCondGroups.category("KPSS P93 puanından en az 60 almış olmak"))
        assertEquals(CareerCondGroups.EDU, CareerCondGroups.category("Lisans programlarının birinden mezun olmak"))
        assertEquals(CareerCondGroups.OTHER, CareerCondGroups.category("657 sayılı Kanunun 48. maddesindeki şartları taşımak"))
    }

    @Test
    fun siraSabitBosBaslikYok() {
        val g = CareerCondGroups.group(listOf("ehliyet olmak", "lise mezunu olmak", "yaş sınırı yok"))
        assertEquals(listOf(CareerCondGroups.EDU, CareerCondGroups.DOC, CareerCondGroups.OTHER), g.map { it.first })
    }
}
