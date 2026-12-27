package com.cem.jarvis.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolsLogicTest {
    @Test
    fun monthlyRecurrenceKeepsAnchorDay() {
        val feb = Recurrence.MONTHLY.next("2027-01-31", 31)!!
        assertEquals("2027-02-28", feb)
        assertEquals("2027-03-31", Recurrence.MONTHLY.next(feb, 31))
    }

    @Test
    fun weekdaysSkipWeekendAndYearRolls() {
        // 2027-01-01 Cuma
        assertEquals("2027-01-04", Recurrence.WEEKDAYS.next("2027-01-01"))
        assertEquals("2027-01-01", Recurrence.DAILY.next("2026-12-31"))
        assertNull(Recurrence.NONE.next("2027-01-01"))
    }

    @Test
    fun parsesDates() {
        assertEquals("2027-03-05", Days.parse("5.3.2027"))
        assertNull(Days.parse("31.02.2027"))
        assertNull(Days.parse("yarın"))
    }

    @Test
    fun habitStreakSurvivesUntilTodayIsChecked() {
        val s = Habits.stats(listOf("2026-12-25", "2026-12-26"), "2026-12-27")
        assertFalse(s.doneToday)
        assertEquals(2, s.current)
        assertEquals(2, s.longest)
        assertEquals(7, s.last7.size)
    }

    @Test
    fun monthGridStartsMonday() {
        val cells = MonthGrid.cells(2027, 1)
        assertEquals("2026-12-28", cells.first().dateIso)
        assertEquals(0, cells.size % 7)
        assertEquals(31, cells.count { it.inMonth })
    }

    @Test
    fun parsesTurkishAmounts() {
        assertEquals(125050L, Budget.parseAmount("1.250,50"))
        assertEquals(125000L, Budget.parseAmount("1.250"))
        assertEquals(125050L, Budget.parseAmount("1250.50"))
        assertNull(Budget.parseAmount("0"))
        assertNull(Budget.parseAmount("-5"))
        assertNull(Budget.parseAmount("abc"))
        assertEquals("1.250,50 ₺", Budget.format(125050L))
    }

    @Test
    fun summaryAndCarryOverDoNotDuplicate() {
        val rent = Tx("1", false, 500000, "Kira", "ev", "2027-01-31", true)
        val pay = Tx("2", true, 2000000, "Maaş", "", "2027-01-05", false)
        val s = Budget.summary(listOf(rent, pay), mapOf("Kira" to 400000L), "2027-01")
        assertEquals(1500000L, s.net)
        assertTrue(s.categories.single().over)
        val copies = Budget.carryOver(listOf(rent, pay), "2027-02") { "n" }
        assertEquals("2027-02-28", copies.single().dateIso)
        assertTrue(Budget.carryOver(listOf(rent, pay) + copies, "2027-02") { "m" }.isEmpty())
        assertEquals("2026-12", Budget.shiftMonth("2027-01", -1))
    }

    @Test
    fun ordinalsDoNotSplitSentences() {
        val s = Summarizer.sentences("Başvurular 1. dönem için Dr. Kaya tarafından alınır. Son gün 2027. Sonra liste açıklanır.")
        assertEquals(3, s.size)
    }

    @Test
    fun letterDoesNotInventFacts() {
        val input = LetterInput("Ali", "", "", "", "", "", emptyList(), "DSİ", "Tekniker", "", "27.12.2026")
        for (tone in LetterTone.values()) {
            val text = CoverLetter.generate(input, tone)
            assertFalse(text.contains("mezun"))
            assertFalse(text.contains("Belge"))
            assertTrue(text.contains("Ali"))
        }
        assertEquals(13, Interview.questions.size)
    }

    @Test
    fun provincesAreComplete() {
        assertEquals(81, Provinces.all.size)
        assertEquals(62, Provinces.byName("tunceli")?.code)
        assertEquals(34, Provinces.byName("İstanbul")?.code)
    }
}
