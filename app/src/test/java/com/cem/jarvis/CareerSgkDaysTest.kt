package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerSgkDaysTest {
    @Test
    fun parseDays_gecerliVeGecersiz() {
        assertEquals(1200, CareerSgkDays.parseDays(" 1200 "))
        assertEquals(0, CareerSgkDays.parseDays("0"))
        assertNull(CareerSgkDays.parseDays(""))
        assertNull(CareerSgkDays.parseDays("abc"))
        assertNull(CareerSgkDays.parseDays("-5"))
        assertNull(CareerSgkDays.parseDays("99999"))
    }

    @Test
    fun requiredDays_ilanMetnindenOkur() {
        assertEquals(720, CareerSgkDays.requiredDays("En az 720 gün sigortalı çalışmış olmak"))
        assertEquals(1080, CareerSgkDays.requiredDays("1080 (bin seksen) gün prim ödemiş olmak"))
        assertNull(CareerSgkDays.requiredDays("KPSS şartı aranmaz"))
        assertNull(CareerSgkDays.requiredDays("5 gün sigortalı"))
    }

    @Test
    fun check_ucDurum() {
        val text = "720 gün sigortalı çalışma şartı"
        assertEquals(true, CareerSgkDays.check(800, text))
        assertEquals(false, CareerSgkDays.check(100, text))
        assertNull(CareerSgkDays.check(null, text))
        assertNull(CareerSgkDays.check(800, "şart yok"))
    }
}
