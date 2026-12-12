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
        // "MÜ-1 ...", "MÜ-1- MÜHENDİS ..." ve OCR'da tire düşmüş "MÜ5- ..." biçimleri; "MÜ-1-2" gibi aralık değil.
        """^\s*([A-ZÇĞİÖŞÜ]{1,5}\s?-\s?\d{1,3}|[A-ZÇĞİÖŞÜ]{2,5}\d{1,3})(?!\d)(?!-\d)[\s:.\-–)]*(.*)$"""
    )
    private val countRegex = Regex("""(\d{1,3})\s*(?:kişi|kiş|kis|adet|kadro)""", RegexOption.IGNORE_CASE)
    private val emptyParens = Regex("""\(\s*\)""")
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
                    .replace(Regex("""([A-ZÇĞİÖŞÜ])(\d)"""), "$1-$2") // OCR'da düşen tire: "MÜ5" -> "MÜ-5"
                val rest = m.groupValues[2].trim()
                val acc = byCode.getOrPut(code) {
                    order += code
                    Acc("", null, StringBuilder())
                }
                if (acc.count == null) acc.count = countRegex.find(rest)?.groupValues?.get(1)?.toIntOrNull()
                val cleanTitle = rest.replace(countRegex, "").replace(emptyParens, "").trim(' ', '-', '–', ',', ';', ':', '.')
                if (acc.title.isBlank() && cleanTitle.isNotBlank()) acc.title = cleanTitle.take(MAX_TITLE)
                acc.body.append(line).append('\n')
                current = acc
            } else if (isSectionHeading(line)) {
                current = null // numaralı genel bölüm başladı; son kadroya ait değil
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
                profile = CareerKadroRules.profileFor(entry.text, profile),
                nowYear = nowYear
            )
            KadroEvaluation(entry, CareerKadroRules.apply(entry.text, profile, result))
        }
    }

    private val itemStart = Regex("""^[a-zçğıöşü]\s?[-–)]\s*""", RegexOption.IGNORE_CASE)
    private val headingStart = Regex("""^\d{1,2}\s?[-–.]\s?\S""")
    private const val MAX_ITEM = 400

    /** Uzun maddeyi kelime ortasında kesmez: sığmazsa son boşlukta keser ve "…" ekler. */
    internal fun clipItem(text: String, max: Int = MAX_ITEM): String {
        if (text.length <= max) return text
        val space = text.lastIndexOf(' ', max)
        val end = if (space >= max / 2) space else max
        return text.substring(0, end).trimEnd(' ', ',', ';', '-') + "…"
    }

    /** "4-İLAN EDİLEN POZİSYONLAR İÇİN;" gibi numaralı büyük harfli bölüm başlığı (OCR küçük harf karıştırsa da). */
    private fun isSectionHeading(line: String): Boolean {
        if (!headingStart.containsMatchIn(line)) return false
        val letters = line.filter { it.isLetter() }
        return letters.length >= 8 && letters.count { it.isUpperCase() } >= letters.length * 0.8
    }

    /**
     * Kadronun kendi şart maddeleri: kod/unvan satırları atılır, "a- ..." ile başlayan her madde tek satır olur,
     * taşan satırlar önceki maddeye eklenir. Numaralı bölüm başlığında (örn. "5-DİĞER AÇIKLAMALAR") durur;
     * böylece belgenin genel bölümleri son kadroya karışmaz.
     */
    fun conditionLines(entry: KadroEntry, max: Int = 8): List<String> {
        val items = ArrayList<StringBuilder>()
        for (raw in entry.text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || codeLine.matches(line)) continue
            if (isSectionHeading(line)) break
            if (items.isEmpty() || itemStart.containsMatchIn(line)) items += StringBuilder(line)
            else items.last().append(' ').append(line)
        }
        return items.map { clipItem(it.toString()) }.filter { it.length >= 6 }.take(max)
    }

    /** Kod satırı ve altındaki kadro metinleri çıkarılınca kalan ortak (genel şartlar) metin. */
    private fun commonText(text: String, entries: List<KadroEntry>): String {
        val owned = entries.flatMap { it.text.lineSequence().toList() }.toHashSet()
        return text.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && it !in owned }
            .joinToString("\n")
    }
}
