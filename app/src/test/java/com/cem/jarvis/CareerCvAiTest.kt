package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CareerCvAiTest {
    private val values = List(9) { "" }.toMutableList().apply {
        this[0] = "Deneme Kisi\ndeneme@example.com\n+90 500 000 00 00\nÖrnek Mah. 1\nMeslek lisesi mezunu"
        this[4] = "PLC"
    }

    @Test fun personalLinesAreNotSent() {
        val prompt = CareerCvAi.request(values)!!.prompt
        listOf("Deneme", "example.com", "500 000", "Örnek Mah").forEach { assertFalse(prompt.contains(it)) }
    }

    @Test fun movesOnlyAllowedLinesWithoutRewriting() {
        val request = CareerCvAi.request(values)!!
        val out = CareerCvAi.apply(request, "0=2\n4=2\n5=1\nuydurma metin")
        assertEquals("Meslek lisesi mezunu", out[2])
        assertEquals("PLC", out[1])
        assertEquals("Deneme Kisi\ndeneme@example.com\n+90 500 000 00 00\nÖrnek Mah. 1", out[0])
    }
}
