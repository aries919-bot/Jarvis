package com.cem.jarvis

/**
 * "KPSS şartsız / düşük KPSS" süzgeci. Yalnız ilan metnine bakar; tahmin yapmaz.
 * Şartsız: metinde KPSS şartı aranmadığı açıkça yazılıysa.
 * Düşük: metinde KPSS geçiyor ve taban puan 60 veya altındaysa.
 * Bilgi yoksa ilan süzgeçten geçmez.
 */
object CareerKpssFilter {
    const val LOW_SCORE_LIMIT = 60.0

    private val exemptPhrases = listOf(
        "kpss sarti aranmaz",
        "kpss sarti aranmiyor",
        "kpss'siz",
        "kpsssiz",
        "kpss sartsiz",
        "kpss puani aranmaz"
    )

    private val p94 = Regex("""\bp\s*94\b""")
    private val p93 = Regex("""\bp\s*93\b""")
    private val p3 = Regex("""\bp\s*3\b""")

    fun isExempt(text: String): Boolean {
        val n = CareerCategoryMapper.normalizeTurkish(text)
        return exemptPhrases.any { n.contains(it) } ||
            (!n.contains("kpss") && n.contains("noter kurasi ile belirlen"))
    }

    fun isLowScore(text: String): Boolean {
        val n = CareerCategoryMapper.normalizeTurkish(text)
        if (!n.contains("kpss")) return false
        val type = when {
            p94.containsMatchIn(n) -> "P94"
            p93.containsMatchIn(n) -> "P93"
            p3.containsMatchIn(n) -> "P3"
            else -> "P94"
        }
        val score = CareerExpandedEligibility.requiredKpssScore(n, type).first ?: return false
        return score <= LOW_SCORE_LIMIT
    }

    fun matches(text: String): Boolean = isExempt(text) || isLowScore(text)
}
