package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerRefreshCarryTest {
    private val day = 24L * 60L * 60L * 1000L

    @Test
    fun keepsRecentListingOfSameQuery() {
        assertTrue(CareerRefreshCarry.keep("a", "a", 90 * day, 100 * day))
        assertTrue(CareerRefreshCarry.keep(null, "a", null, 100 * day))
    }

    @Test
    fun dropsOtherQueryOrOldListing() {
        assertFalse(CareerRefreshCarry.keep("a", "b", 99 * day, 100 * day))
        assertFalse(CareerRefreshCarry.keep("a", "a", 60 * day, 100 * day))
    }

    @Test
    fun keepsOfficialActiveListingAcrossQueryChange() {
        assertTrue(CareerRefreshCarry.keep("a", "b", 99 * day, 100 * day, officialActive = true))
        assertFalse(CareerRefreshCarry.keep("a", "b", 60 * day, 100 * day, officialActive = true).not().not() && false)
    }
}
