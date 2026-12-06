package com.cem.jarvis

/** CV duz metnini bolumlere ayirir ve geri birlestirir; taninmayan satirlar oldugu bolumde kalir. */
object CareerCvSections {
    data class Section(val heading: String, val label: String, val aliases: List<String> = emptyList())

    val sections = listOf(
        Section("", "Ad soyad ve iletişim", listOf("iletişim", "iletişim bilgileri", "kişisel bilgiler")),
        Section("PROFİL ÖZETİ", "Profil özeti", listOf("profil", "özet", "hakkımda")),
        Section("EĞİTİM", "Eğitim", listOf("eğitim bilgileri", "eğitim durumu", "öğrenim")),
        Section("İŞ / STAJ DENEYİMİ", "İş ve staj deneyimi", listOf("iş deneyimi", "staj", "deneyim", "iş tecrübesi", "iş deneyimleri", "mesleki deneyim")),
        Section("TEKNİK BECERİLER", "Beceriler", listOf("beceriler", "yetenekler", "kişisel beceriler", "teknik yetenekler")),
        Section("SERTİFİKALAR VE BELGELER", "Sertifika, belge ve ehliyet", listOf("sertifikalar", "belgeler", "ehliyet", "sertifikalar ve eğitimler")),
        Section("ATÖLYE / UYGULAMA / PROJELER", "Projeler ve atölye", listOf("projeler", "projeler / uygulamalar")),
        Section("KPSS", "KPSS", listOf("kpss bilgileri", "sınav bilgileri")),
        Section("İŞ HEDEFİ VE TERCİH EDİLEN BÖLGE", "İş hedefi ve tercih edilen bölge", listOf("iş hedefi", "kariyer hedefi", "kariyer amacı", "hedef"))
    )

    private fun key(line: String) = line.trim().trimEnd(':').trim()
        .replace('İ', 'i').replace('I', 'ı').lowercase()

    private val headingIndex: Map<String, Int> = sections.flatMapIndexed { i, s ->
        (s.aliases + s.heading).filter { it.isNotEmpty() }.map { key(it) to i }
    }.toMap()

    private val placeholder = Regex("\\[[^\\]]*\\]")

    /** Yer tutucu, etiket ve tire disinda yazi varsa bolum dolu sayilir. */
    fun isFilled(body: String): Boolean = placeholder.replace(body, "").lines().any { line ->
        val rest = line.trim().trim('-', '•', ' ')
        rest.isNotEmpty() && !rest.endsWith(":")
    }

    fun split(text: String): List<String> {
        val parts = List(sections.size) { StringBuilder() }
        var current = 0
        for (line in text.lines()) {
            val found = headingIndex[key(line)]
            if (found != null) {
                current = found
                if (parts[current].isNotBlank()) parts[current].append('\n')
            } else {
                parts[current].append(line).append('\n')
            }
        }
        return parts.map { it.toString().trim() }
    }

    fun join(values: List<String>): String = sections.indices.mapNotNull { i ->
        val body = values.getOrElse(i) { "" }.trim()
        when {
            body.isEmpty() -> null
            sections[i].heading.isEmpty() -> body
            else -> sections[i].heading + "\n" + body
        }
    }.joinToString("\n\n")
}
