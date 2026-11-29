package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RemindersParserTest {
    private fun fixedNow(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(2026, Calendar.NOVEMBER, 26, 8, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun parsesRelativeReminder() {
        val now = fixedNow()
        val parsed = Reminders.parse("10 dakika sonra x hatırlat", now)
        assertNotNull(parsed)
        val result = requireNotNull(parsed)
        assertEquals(now.timeInMillis + 10 * 60_000L, result.time)
        assertEquals("x", result.text)
    }

    @Test
    fun parsesTomorrowAtNine() {
        val parsed = Reminders.parse("yarın 9'da x hatırlat", fixedNow())
        assertNotNull(parsed)
        val result = requireNotNull(parsed)
        val actual = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = result.time
        }
        assertEquals(27, actual.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, actual.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, actual.get(Calendar.MINUTE))
        assertEquals("x", result.text)
    }

    @Test
    fun parsesClockTimeWithoutReminderKeyword() {
        val now = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 26, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val parsed = Reminders.parse("07:30 alarm", now)
        assertNotNull(parsed)
        val result = requireNotNull(parsed)
        val actual = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = result.time
        }
        assertEquals(7, actual.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, actual.get(Calendar.MINUTE))
        assertEquals("alarm", result.text)
    }

    @Test
    fun parsesNightAndMidnightHoursAccurately() {
        val base = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 26, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val midnight = Reminders.parse("gece 12'de ilacı iç", base)
        assertNotNull(midnight)
        val midnightCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = midnight!!.time
        }
        assertEquals(27, midnightCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, midnightCal.get(Calendar.HOUR_OF_DAY))

        val nightTwo = Reminders.parse("gece 2'de uyan", base)
        assertNotNull(nightTwo)
        val nightTwoCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nightTwo!!.time
        }
        assertEquals(27, nightTwoCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(2, nightTwoCal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun parsesShortDelayWithTurkishModifierAndRejectsInvalidTimes() {
        val now = fixedNow()
        val parsed = Reminders.parse("on beş dakika sonra su iç hatırlat", now)
        assertNotNull(parsed)
        val result = requireNotNull(parsed)
        assertEquals(now.timeInMillis + 15 * 60_000L, result.time)
        assertEquals("su iç", result.text)
        assertEquals("Birazdan", Reminders.describe(System.currentTimeMillis() + 25_000L))
        assertNull(Reminders.parse("yarın x hatırlat", now))
        assertNull(Reminders.parse("hatırlat bana bir şey", now))
    }
}
