package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerLotteryResultTest {
    private val url = "https://www.taskomuru.gov.tr/duyuru/1"

    @Test
    fun lotteryResultIsNotAnOpenListing() {
        for (title in listOf(
            "Amasra (Bartın) İçin 4 İşçi Alımı Kura Çekim Sonuçları",
            "Zonguldak İçin 57 İşçi Alımı Kura Çekim Sonuçları"
        )) {
            assertEquals(title, CareerContentType.PROCESS_NOTICE, CareerContentClassifier.classify(title, "", url).type)
        }
    }

    @Test
    fun placePhraseIsNotAnInstitution() {
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle("Zonguldak İçin 57 İşçi Alımı"))
    }
}
