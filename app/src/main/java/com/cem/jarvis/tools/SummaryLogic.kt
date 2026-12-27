package com.cem.jarvis.tools

data class Summary(
    val bullets: List<String>,
    val dates: List<String>,
    val numbers: List<String>,
    val warning: String? = null
)

/** Cihaz içi, çıkarımlı özet: cümle uydurmaz, metindeki cümleleri seçer. */
object Summarizer {
    private val tr = java.util.Locale("tr", "TR")
    private val stopwords = setOf(
        "ve", "ile", "bir", "bu", "da", "de", "için", "gibi", "olarak", "daha", "çok", "en",
        "veya", "ya", "ki", "ama", "fakat", "ancak", "ise", "olan", "oldu", "olduğu",
        "olacaktır", "edildi", "edilmiştir", "yapıldı", "yapılacaktır", "tarafından", "göre",
        "kadar", "sonra", "önce", "hem", "her", "tüm", "bazı", "diğer"
    )
    private val signals = listOf(
        "son başvuru", "başvuru", "kpss", "p94", "p93", "puan", "şart", "mezun", "ilan",
        "tarih", "kontenjan", "ücret", "sınav", "mülakat", "belge", "sertifika", "ehliyet",
        "yaş", "askerlik", "kadro", "sözleşmeli", "işçi", "karar", "açıkladı", "duyuru"
    )
    private val abbreviations = setOf("dr", "prof", "doç", "no", "vb", "vs", "bkz", "sn", "av", "müh", "mad")
    private val numericDate = Regex("\\b\\d{1,2}[./-]\\d{1,2}[./-]\\d{4}\\b")
    private val namedDate = Regex(
        "\\b\\d{1,2}\\s+(?:Ocak|Şubat|Mart|Nisan|Mayıs|Haziran|Temmuz|Ağustos|Eylül|Ekim|Kasım|Aralık)\\s+\\d{4}\\b"
    )
    private val numberPattern = Regex(
        "(?:P94|P93|P3)\\s*(?:en az\\s*)?\\d{2}(?:[.,]\\d{1,2})?|\\b\\d{1,3}(?:[.,]\\d{1,2})?\\s*(?:%|puan|TL|₺|kadro|kişi|yıl|yaş)"
    )

    /** "1. dönem", "Dr. Ayşe", "No. 5" cümle sonu sayılmaz. */
    fun sentences(text: String): List<String> {
        val out = ArrayList<String>()
        for (line in text.split('\n', '\r')) {
            var start = 0
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                val boundary = (ch == '.' || ch == '!' || ch == '?') &&
                    (i + 1 == line.length || line[i + 1].isWhitespace())
                if (boundary && !(ch == '.' && isOrdinalOrAbbreviation(line, i))) {
                    out.add(line.substring(start, i + 1))
                    start = i + 1
                }
                i++
            }
            if (start < line.length) out.add(line.substring(start))
        }
        return out.map { it.replace(Regex("\\s+"), " ").trim() }.filter { it.isNotEmpty() }
    }

    private fun isOrdinalOrAbbreviation(line: String, dot: Int): Boolean {
        var from = dot
        while (from > 0 && !line[from - 1].isWhitespace()) from--
        val token = line.substring(from, dot).trimStart('(').lowercase(tr)
        if (token.isEmpty()) return false
        if (token in abbreviations) return true
        return token.length <= 3 && token.all { it.isDigit() }
    }

    private fun words(text: String): List<String> =
        text.lowercase(tr).split(Regex("[^a-zçğıöşü0-9]+")).filter { it.length >= 3 && it !in stopwords }

    fun summarize(raw: String, max: Int = 5): Summary {
        val text = raw.trim()
        val dates = (numericDate.findAll(text) + namedDate.findAll(text)).map { it.value }.distinct().take(8).toList()
        val numbers = numberPattern.findAll(text).map { it.value.trim() }.distinct().take(8).toList()
        if (text.length < 40) {
            return Summary(emptyList(), dates, numbers, "Özet için en az 40 karakterlik metin gerekiyor.")
        }
        val all = sentences(text).filter { it.length in 24..420 }.distinctBy { it.lowercase(tr).take(80) }
        if (all.isEmpty()) {
            return Summary(listOf(text.take(260) + if (text.length > 260) "…" else ""), dates, numbers)
        }
        val frequency = words(text).groupingBy { it }.eachCount()
        val picked = all.mapIndexed { index, sentence ->
            val tokens = words(sentence)
            var score = if (tokens.isEmpty()) 0.0
            else tokens.sumOf { (frequency[it] ?: 0).toDouble() } / Math.sqrt(tokens.size.toDouble())
            if (index == 0) score += 2.0
            if (index == 1) score += 1.0
            val low = sentence.lowercase(tr)
            score += signals.count { low.contains(it) } * 1.8
            if (numericDate.containsMatchIn(sentence) || namedDate.containsMatchIn(sentence)) score += 2.2
            Triple(index, sentence, score)
        }.sortedByDescending { it.third }.take(max.coerceIn(1, 8)).sortedBy { it.first }.map { it.second }
        return Summary(picked, dates, numbers)
    }
}
