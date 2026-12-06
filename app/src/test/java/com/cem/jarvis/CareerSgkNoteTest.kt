package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerSgkNoteTest {
    private val text = "720 gün sigortalı çalışma şartı"

    @Test
    fun yeterli() = assertEquals(
        "SGK şartı: 720 gün · Sende 800 gün: yeterli görünüyor.",
        CareerSgkNote.text(CareerSgkDays.Saved(800, null, false), text)
    )

    @Test
    fun eksik() = assertEquals(
        "SGK şartı: 720 gün · Sende 700 gün: 20 gün eksik.",
        CareerSgkNote.text(CareerSgkDays.Saved(700, null, false), text)
    )

    @Test
    fun girilmemis() = assertEquals(
        "SGK şartı: 720 gün. Günün girilmedi: Profil › SGK günüm",
        CareerSgkNote.text(CareerSgkDays.Saved(null, null, false), text)
    )

    @Test
    fun sartYoksaNull() = assertNull(CareerSgkNote.text(CareerSgkDays.Saved(800, null, false), "KPSS şartı aranmaz"))
}
