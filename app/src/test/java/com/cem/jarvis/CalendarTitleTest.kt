package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarTitleTest {
    @Test fun minutesAreNotLeftInTitle() {
        assertEquals("su ic", Commands.calendarTitle("takvime saat 23:36 su ic ekle"))
        assertEquals("toplantı", Commands.calendarTitle("yarın saat 15.00'te toplantı ekle"))
    }

    @Test fun otherTimeFormsStillWork() {
        assertEquals("toplantı", Commands.calendarTitle("yarın 15:00 toplantı ekle"))
        assertEquals("spor", Commands.calendarTitle("takvime saat 7 spor ekle"))
    }
}
