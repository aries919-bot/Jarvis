package com.cem.jarvis.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyLogicTest {
    @Test
    fun netVeSinir() {
        val m = Mock("1", "2026-12-29", 40, 8, 30, 6)
        assertEquals(38.0, m.gyNet, 0.001)
        assertEquals(66.5, m.totalNet, 0.001)
        assertEquals("66,5", StudyLogic.format(m.totalNet))
        assertEquals(0.0, StudyLogic.net(1, 12), 0.001)
        assertFalse(StudyLogic.mockValid(50, 11))
        assertTrue(StudyLogic.mockValid(50, 10))
    }

    @Test
    fun haftaVeSeri() {
        val s = StudyLogic.stats(
            listOf(
                Study("1", "2026-12-29", "Tarih", 30, 10, 2),
                Study("2", "2026-12-28", "Mat", 60, 0, 0),
                Study("3", "2026-12-20", "Eski", 99, 0, 0)
            ),
            "2026-12-29"
        )
        assertEquals(30, s.todayMinutes)
        assertEquals(90, s.weekMinutes)
        assertEquals(12, s.weekQuestions)
        assertEquals(2, s.streak)
    }

    @Test
    fun kayitGidipGelir() {
        assertEquals(StudyLogic.DEFAULT_DOCS, StudyLogic.readDocs(null))
        val docs = StudyLogic.DEFAULT_DOCS.map { it.copy(ready = true) }
        assertEquals(docs, StudyLogic.readDocs(StudyLogic.writeDocs(docs)))
        assertTrue(StudyLogic.readDocs("[]").isEmpty())
        assertEquals("Planlandı", StudyLogic.nextStatus("Tamamlandı"))
    }
}
