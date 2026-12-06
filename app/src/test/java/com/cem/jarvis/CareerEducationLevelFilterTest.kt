package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerEducationLevelFilterTest {
    private fun bachelor(title: String) = CareerDashboardEngine.matchesEducationFilter(
        null, Net.Hit(title, "https://ornek.gov.tr/ilan", ""), CareerEducationFilter.BACHELOR
    )

    @Test
    fun bothLevelsCountAsBachelor() = assertTrue(bachelor("Lisans ve ön lisans mezunu alımı"))

    @Test
    fun associateOnlyIsNotBachelor() = assertFalse(bachelor("Ön lisans mezunu alımı"))
}
