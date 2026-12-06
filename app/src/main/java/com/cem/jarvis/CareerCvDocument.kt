package com.cem.jarvis

/** CV metnini onizleme ve PDF icin satirlara cevirir; doldurulmamis yer tutucular cikmaz. */
object CareerCvDocument {
    enum class Kind { TITLE, HEADING, BODY }
    data class Block(val kind: Kind, val text: String)

    private val placeholder = Regex("\\[[^\\]]*\\]")
    private const val MARK = "\u0001"

    private fun clean(body: String): List<String> = placeholder.replace(body, MARK).lines().mapNotNull { raw ->
        var line = raw.replace(MARK, "").trim()
        if (raw.contains(MARK)) line = line.trimEnd('/', ',', '·', '|', ' ')
        val bare = line.trim('-', '•', ' ')
        when {
            bare.isEmpty() -> null
            raw.contains(MARK) && bare.endsWith(":") -> null
            else -> line
        }
    }

    fun blocks(cv: String): List<Block> {
        val out = ArrayList<Block>()
        CareerCvSections.split(cv).forEachIndexed { i, body ->
            val lines = clean(body)
            if (lines.isEmpty()) return@forEachIndexed
            val heading = CareerCvSections.sections[i].heading
            if (heading.isEmpty()) {
                out.add(Block(Kind.TITLE, lines.first()))
                lines.drop(1).forEach { out.add(Block(Kind.BODY, it)) }
            } else {
                out.add(Block(Kind.HEADING, heading))
                lines.forEach { out.add(Block(Kind.BODY, it)) }
            }
        }
        return out
    }

    /** measure: metnin genisligi. Sigmayan tek kelime harflerden bolunur. */
    fun wrap(text: String, maxWidth: Float, measure: (String) -> Float): List<String> {
        val out = ArrayList<String>()
        var line = ""
        for (word in text.split(' ').filter { it.isNotEmpty() }) {
            val joined = if (line.isEmpty()) word else "$line $word"
            if (measure(joined) <= maxWidth) {
                line = joined
                continue
            }
            if (line.isNotEmpty()) out.add(line)
            var rest = word
            while (rest.length > 1 && measure(rest) > maxWidth) {
                var n = rest.length - 1
                while (n > 1 && measure(rest.substring(0, n)) > maxWidth) n--
                out.add(rest.substring(0, n))
                rest = rest.substring(n)
            }
            line = rest
        }
        if (line.isNotEmpty()) out.add(line)
        return out
    }
}
