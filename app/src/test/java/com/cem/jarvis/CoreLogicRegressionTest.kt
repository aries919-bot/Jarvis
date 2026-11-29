package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoreLogicRegressionTest {
    @Test
    fun evalMathHandlesPowerModuloAndRejectsClockStrings() {
        assertEquals(8.0, evalMath("2 üssü 3")!!, 0.0001)
        assertEquals(2.0, evalMath("17 mod 5")!!, 0.0001)
        assertEquals(14.0, evalMath("2 + 3 * 4")!!, 0.0001)
        assertNull(evalMath("10:30"))
        assertNull(evalMath("saat 14:45"))
    }

    @Test
    fun commandsParseTimeIgnoresYearNumbersAndParsesClockPatterns() {
        assertNull(Commands.parseTime("2026 yılı hedefleri"))
        assertEquals(Pair(14, 30), Commands.parseTime("saat 14:30 alarm kur"))
        assertEquals(Pair(21, 0), Commands.parseTime("akşam 9'da alarm"))
        assertEquals(Pair(9, 30), Commands.parseTime("0930'de alarm"))
    }
}
