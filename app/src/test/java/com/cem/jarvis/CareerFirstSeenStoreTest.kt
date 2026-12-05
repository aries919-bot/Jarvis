package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerFirstSeenStoreTest {
    @Test
    fun keepsExistingValue() {
        assertEquals(100L, CareerFirstSeenStore.decide(100L, 500L, 900L))
    }

    @Test
    fun usesValidCandidate() {
        assertEquals(500L, CareerFirstSeenStore.decide(null, 500L, 900L))
    }

    @Test
    fun fallsBackToNow() {
        assertEquals(900L, CareerFirstSeenStore.decide(null, 0L, 900L))
        assertEquals(900L, CareerFirstSeenStore.decide(null, 5000L, 900L))
    }
}
