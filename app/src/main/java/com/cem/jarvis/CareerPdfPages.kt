package com.cem.jarvis

/** Sayfa bazında karar: yazı katmanı olan sayfa doğrudan okunur, resim olan sayfa yazı tanımaya gider. */
object CareerPdfPages {
    private const val MIN_PAGE_TEXT = 60
    const val MAX_OCR_PAGES = 30

    private val digitRun = Regex("""\d+""")
    private val spaceRun = Regex("""\s+""")

    /** Satırın kalıbı: sayılar '#' olur, böylece "sayfa 1" ile "sayfa 2" aynı kalıp sayılır. */
    private fun shape(line: String): String = line.trim().replace(digitRun, "#").replace(spaceRun, " ")

    /**
     * Gazete başlığı, tarih damgası gibi çok sayfada aynı kalıpla yinelenen satırlar asıl metin değildir.
     * En az 3 sayfa ve sayfaların yarısında (en az 3'ünde) görülen kalıplar yinelenen sayılır.
     */
    private fun repeatedShapes(pageTexts: List<String>): Set<String> {
        if (pageTexts.size < 3) return emptySet()
        val counts = HashMap<String, Int>()
        for (page in pageTexts) {
            page.lines().map(::shape).filter { it.isNotEmpty() }.toSet().forEach { counts.merge(it, 1, Int::plus) }
        }
        val need = maxOf(3, (pageTexts.size + 1) / 2)
        return counts.filterValues { it >= need }.keys
    }

    /** Yinelenen ve harfsiz (sayfa no, kayıt no) satırlar çıkarıldıktan sonra kalan metin uzunluğu. */
    private fun bodyLength(page: String, repeated: Set<String>): Int =
        page.lines().map { it.trim() }
            .filter { it.isNotEmpty() && shape(it) !in repeated && it.any(Char::isLetter) }
            .sumOf { it.length }

    fun needingOcr(pageTexts: List<String>): List<Int> {
        val repeated = repeatedShapes(pageTexts)
        return pageTexts.indices.filter { bodyLength(pageTexts[it], repeated) < MIN_PAGE_TEXT }
    }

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
