package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerCvDocumentTest {
    @Test fun skipsPlaceholdersAndEmptySections() {
        val blocks = CareerCvDocument.blocks("Ad Soyad\nŞehir\n\nEĞİTİM\nLise adı: [OKUL\nADI]\nAlan: Elektrik\nGörevlerim:\n\nKPSS\n-")
        assertEquals(
            listOf("TITLE:Ad Soyad", "BODY:Şehir", "HEADING:EĞİTİM", "BODY:Alan: Elektrik", "BODY:Görevlerim:"),
            blocks.map { "${it.kind}:${it.text}" }
        )
    }

    @Test fun dropsSeparatorLeftBehindByPlaceholder() {
        assertEquals(
            listOf("Konum: Türkiye geneli"),
            CareerCvDocument.blocks("EĞİTİM\nKonum: Türkiye geneli / [ŞEHİR]").drop(1).map { it.text }
        )
    }

    @Test fun emptyCvHasNoBlocks() {
        assertEquals(0, CareerCvDocument.blocks("KPSS\n[PUAN]").size)
    }

    @Test fun wrapsWordsAndSplitsLongOnes() {
        val len = { s: String -> s.length.toFloat() }
        assertEquals(listOf("aa bb", "cc"), CareerCvDocument.wrap("aa bb cc", 5f, len))
        assertEquals(listOf("abcde", "fg h"), CareerCvDocument.wrap("abcdefg h", 5f, len))
    }
}
