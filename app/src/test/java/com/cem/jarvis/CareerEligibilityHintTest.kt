package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerEligibilityHintTest {
    @Test
    fun namesMissingProfileFields() = assertEquals(
        "Resmî belge henüz okunmadı. Profilde eksik: doğum yılı, KPSS puanı.",
        CareerEligibilityHint.text(documentRead = false, birthYear = null, hasKpssScore = false)
    )

    @Test
    fun completeProfileOnlyGivesReason() = assertEquals(
        "Belgeden şart okunamadı.",
        CareerEligibilityHint.text(documentRead = true, birthYear = 1990, hasKpssScore = true)
    )
}
