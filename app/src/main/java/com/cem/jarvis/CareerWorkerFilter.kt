package com.cem.jarvis

/**
 * "İŞKUR & Sürekli İşçi" süzgeci. İlan metnine bakar; tahmin yapmaz.
 * Kabul: İŞKUR geçiyorsa veya işçi alımı / sürekli-geçici işçi ifadesi varsa.
 */
object CareerWorkerFilter {
    private val workerPhrases = listOf(
        "surekli isci",
        "gecici isci",
        "isci alimi",
        "isci alinacak",
        "sozlesmeli isci",
        "isci olarak"
    )

    fun matches(text: String): Boolean {
        val n = CareerCategoryMapper.normalizeTurkish(text)
        return n.contains("iskur") || workerPhrases.any { n.contains(it) }
    }
}
