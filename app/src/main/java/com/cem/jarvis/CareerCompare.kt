package com.cem.jarvis

/** İki ilanı yan yana karşılaştırmak için ortak yardımcılar. */
object CareerCompare {
    private val splitRegex = Regex("""(?<=\.)\s+|\s*[•\-]\s+""")
    private val keywords = listOf(
        "şart", "mezun", "puan", "belge", "657", "örgün", "sertifika", "ehliyet", "kaydı bulunma"
    )

    fun dash(value: String?): String = value?.trim()?.takeIf { it.isNotEmpty() && it != "--" } ?: "—"

    /** Özel şart maddeleri: sinyaller önce, sonra metindeki anahtar kelimeli cümleler. */
    fun specialConditions(signals: List<String>, fullText: String?, limit: Int = 6): List<String> {
        val text = fullText.orEmpty().let { if (it.length > 20_000) it.take(20_000) else it }
        val clauses = text.split(splitRegex)
            .map { it.trim() }
            .filter { c -> c.length in 24..220 && keywords.any { c.contains(it, ignoreCase = true) } }
        return (signals.filter { it.isNotBlank() } + clauses)
            .distinctBy { it.lowercase() }
            .take(limit)
    }
}
