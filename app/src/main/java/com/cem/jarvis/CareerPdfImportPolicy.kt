package com.cem.jarvis

object CareerPdfImportPolicy {
    const val MAX_FILE_BYTES = 20L * 1024L * 1024L
    const val MAX_PAGES = 30
    const val MAX_OCR_PAGES = 20
    const val MIN_EMBEDDED_TEXT_CHARACTERS = 40
    const val MAX_PAGE_CHARACTERS = 8_000
    const val MAX_TOTAL_CHARACTERS = 60_000
    const val OCR_TOTAL_LIMIT_MS = 90_000L
    const val OCR_PAGE_LIMIT_MS = 8_000L
    const val RENDER_MAX_EDGE = 1_600

    private val controlCharacters = Regex("[\\p{Cc}&&[^\\r\\n\\t]]")
    private val repeatedSpaces = Regex("[ \\t]{2,}")
    private val spacesBeforeNewline = Regex("[ \\t]+\\n")
    private val spacesAfterNewline = Regex("\\n[ \\t]+")
    private val excessiveNewlines = Regex("\\n{3,}")

    fun shouldUseOcr(pageText: String): Boolean =
        pageText.count { it.isLetterOrDigit() } < MIN_EMBEDDED_TEXT_CHARACTERS

    fun cleanPageText(raw: String): String =
        raw.replace("\u0000", " ")
            .replace(controlCharacters, " ")
            .replace(repeatedSpaces, " ")
            .replace(spacesBeforeNewline, "\n")
            .replace(spacesAfterNewline, "\n")
            .replace(excessiveNewlines, "\n\n")
            .trim()

    fun limitPageText(text: String, remainingCharacters: Int): String =
        text.take(remainingCharacters.coerceIn(0, MAX_PAGE_CHARACTERS))

    fun cleanFileName(raw: String): String =
        cleanPageText(raw).replace('\n', ' ').replace('\r', ' ').take(120)
            .ifBlank { "CV-belgesi.pdf" }
}
