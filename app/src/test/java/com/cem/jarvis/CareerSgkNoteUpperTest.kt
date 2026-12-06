package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerSgkNoteUpperTest {
    @Test
    fun buyukHarfliYazimYakalanir() = assertEquals(
        "SGK şartı: 720 gün · Sende 800 gün: yeterli görünüyor.",
        CareerSgkNote.text(CareerSgkDays.Saved(800, null, false), "EN AZ 720 GÜN SİGORTALI ÇALIŞMIŞ OLMAK")
    )
}
