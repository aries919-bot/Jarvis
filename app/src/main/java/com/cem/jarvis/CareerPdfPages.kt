package com.cem.jarvis

/** Sayfa bazında karar: yazı katmanı olan sayfa doğrudan okunur, resim olan sayfa yazı tanımaya gider. */
object CareerPdfPages {
    private const val MIN_PAGE_TEXT = 60
    const val MAX_OCR_PAGES = 30

    fun needingOcr(pageTexts: List<String>): List<Int> =
        pageTexts.indices.filter { pageTexts[it].trim().length < MIN_PAGE_TEXT }

    fun merge(pageTexts: List<String>, ocr: Map<Int, String>): String = pageTexts.mapIndexed { index, text ->
        val recognized = ocr[index]?.trim().orEmpty()
        if (recognized.length > text.trim().length) recognized else text.trim()
    }.filter { it.isNotEmpty() }.joinToString("\n")

    fun note(scanned: Int, read: Int): String? = when {
        scanned == 0 -> null
        read == 0 -> "$scanned resimli sayfa okunamadı. Resmî ilanı tarayıcıdan inceleyin."
        read < scanned -> "$scanned resimli sayfanın $read tanesi okundu; ${scanned - read} sayfa okunamadı. Resmî ilandan kontrol edin."
        else -> "$read sayfa görüntüden okundu (OCR); sayı ve kodları resmî ilandan teyit edin."
    }
}
