package com.cem.jarvis

/** Çok kadrolu ilandaki tek bir kadro: kodu, unvanı, kişi sayısı ve yalnız o kadroya ait metin. */
data class KadroEntry(
    val code: String,
    val title: String,
    val count: Int?,
    val text: String
)

/** Kadro başına 9 kriter sonucu. */
data class KadroEvaluation(
    val entry: KadroEntry,
    val result: ExpandedEligibilityResult
)

/**
 * "MÜ-1 Mühendis (Bilgisayar) 1 kişi" gibi kod ile başlayan satırlardan kadro bloklarını çıkarır.
 * Aynı kod hem özet tabloda hem ayrıntı bölümünde geçebilir; metinleri birleştirilir.
 * En az iki farklı kod yoksa ilan tek kadrolu sayılır ve liste boş döner.
 */
object CareerKadroParser {
    private val codeLine = Regex(
        """^\s*([A-ZÇĞİÖŞÜ]{1,5}\s?-\s?\d{1,3})(?![\d-])[\s:.\-–)]*(.*)$"""
    )
    private val countRegex = Regex("""(\d{1,3})\s*(?:kişi|adet|kadro)""", RegexOption.IGNORE_CASE)
    private const val MAX_TITLE = 90

    fun parse(text: String): List<KadroEntry> {
        if (text.isBlank()) return emptyList()
        data class Acc(var title: String, var count: Int?, val body: StringBuilder)

        val order = ArrayList<String>()
        val byCode = HashMap<String, Acc>()
        var current: Acc? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val m = codeLine.matchEntire(line)
            if (m != null) {
                val code = m.groupValues[1].replace(Regex("""\s+"""), "").uppercase()
                val rest = m.groupValues[2].trim()
                val acc = byCode.getOrPut(code) {
                    order += code
                    Acc("", null, StringBuilder())
                }
                if (acc.count == null) acc.count = countRegex.find(rest)?.groupValues?.get(1)?.toIntOrNull()
                val cleanTitle = rest.replace(countRegex, "").trim(' ', '-', '–', ',', ';', ':', '.')
                if (acc.title.isBlank() && cleanTitle.isNotBlank()) acc.title = cleanTitle.take(MAX_TITLE)
                acc.body.append(line).append('\n')
                current = acc
            } else {
                current?.body?.append(line)?.append('\n')
            }
        }
        if (order.size < 2) return emptyList()
        return order.map { code ->
            val acc = byCode.getValue(code)
            KadroEntry(code, acc.title.ifBlank { code }, acc.count, acc.body.toString().trim())
        }
    }

    /** Her kadro kendi metniyle, ilanın ortak metni (başlık/özet) eklenerek değerlendirilir. */
    fun evaluateAll(
        title: String,
        snippet: String,
        url: String,
        fullBodyText: String,
        profile: ExtendedCandidateProfile,
        nowYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    ): List<KadroEvaluation> {
        val entries = parse(fullBodyText)
        if (entries.isEmpty()) return emptyList()
        val shared = commonText(fullBodyText, entries)
        return entries.map { entry ->
            val result = CareerExpandedEligibility.evaluate(
                title = title,
                snippet = snippet,
                url = url,
                fullBodyText = shared + "\n" + entry.title + "\n" + entry.text,
                profile = profile,
                nowYear = nowYear
            )
            KadroEvaluation(entry, result)
        }
    }

    /** Kod satırı ve altındaki kadro metinleri çıkarılınca kalan ortak (genel şartlar) metin. */
    private fun commonText(text: String, entries: List<KadroEntry>): String {
        val owned = entries.flatMap { it.text.lineSequence().toList() }.toHashSet()
        return text.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && it !in owned }
            .joinToString("\n")
    }
}
