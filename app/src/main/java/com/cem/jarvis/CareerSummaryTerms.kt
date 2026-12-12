package com.cem.jarvis

import java.util.Locale

/**
 * 9 kriter değerlendirmesi yalnız ilan metnini okuyor; ilan özeti öğrenim ve KPSS'yi
 * belgeden bulmuşsa kriter de bilsin diye o iki satırı okunacak metne ekler.
 * "Belgede bulunamadı" gibi yer tutucular eklenmez.
 *
 * Öğrenim satırı "Eğitim düzeyi - ..." biçiminde yazılır: CareerExpandedEligibility
 * (secondaryLevelRegex) "egitim duzeyi - ortaogretim" kalıbını tanır, "Öğrenim: ..." kalıbını tanımaz.
 */
object CareerSummaryTerms {
    private val placeholders = listOf("bulunamad", "okunamad", "belirtilmemi", "teyit", "--")
    private val tr: Locale = Locale.forLanguageTag("tr")

    private fun usable(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        val low = trimmed.lowercase(tr)
        return placeholders.none { low.contains(it) }
    }

    fun merge(body: String, education: String, kpss: String): String {
        val extra = ArrayList<String>()
        if (usable(education)) extra += "Eğitim düzeyi - ${education.trim()}"
        if (usable(kpss)) extra += "KPSS: ${kpss.trim()}"
        if (extra.isEmpty()) return body
        return (body + " " + extra.joinToString(". ") + ".").trim()
    }
}
