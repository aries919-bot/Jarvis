package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerSourceGapsTest {
    @Test fun listsUntrackedHostsOnceAndMarksLogin() {
        val gaps = CareerSourceGaps.list(
            listOf(
                "A" to "https://www.osym.gov.tr/Duyurular/Index",
                "B" to "https://kariyerkapisi.gov.tr/isealim",
                "C" to "https://kariyerkapisi.gov.tr/",
                "D" to "https://www.resmigazete.gov.tr/"
            ),
            listOf("https://osym.gov.tr/")
        )
        assertEquals(listOf("B", "D"), gaps.map { it.name })
        assertEquals(listOf(true, false), gaps.map { it.needsLogin })
    }
}
