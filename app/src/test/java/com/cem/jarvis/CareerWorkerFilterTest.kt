package com.cem.jarvis

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerWorkerFilterTest {

    @Test
    fun iskurListingIsIncluded() {
        assertTrue(CareerWorkerFilter.matches("İŞKUR aracılığıyla 10 işçi alımı"))
    }

    @Test
    fun surekliIsciIsIncluded() {
        assertTrue(CareerWorkerFilter.matches("Belediyede sürekli işçi alımı yapılacaktır"))
    }

    @Test
    fun civilServantIsExcluded() {
        assertFalse(CareerWorkerFilter.matches("Sözleşmeli personel alımı, memur kadrosu"))
    }
}
