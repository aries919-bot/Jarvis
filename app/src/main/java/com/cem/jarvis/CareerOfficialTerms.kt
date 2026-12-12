package com.cem.jarvis

import java.util.Locale

/** Resmî ilan metninden (PDF, HTML, ilan özeti) çıkarılan şartlar. Hepsi isteğe bağlı: bulunamayan alan null olur. */
data class CareerOfficialTerms(
    val education: String?,
    val kpss: String?,
    val extras: List<String>
) {
    val isEmpty: Boolean get() = education == null && kpss == null && extras.isEmpty()

    /** Ayrıntı ekranında alt alta gösterilecek satırlar. */
    fun lines(): List<String> {
        val out = ArrayList<String>()
        education?.let { out += "Öğrenim: $it" }
        kpss?.let { out += "KPSS: $it" }
        out += extras
        return out
    }
}

/**
 * S-A: belge metninden öğrenim, KPSS ve özel şartları genel kurallarla okur.
 * Anahtar:değer biçimine bağlı değildir; "60 KPSS puanıyla", "en az 60 puan",
 * tablo satırı ve düz cümle biçimlerini yakalar. Saf Kotlin, telefon gerektirmez.
 */
object CareerOfficialTermsReader {
    private val tr: Locale = Locale.forLanguageTag("tr")
    private val spaces = Regex("\\s+")

    private val primarySchool = Regex("""\b(ilkogretim|ortaokul)\b""")
    private val highSchool = Regex("""\b(lise|ortaogretim)\b""")
    private val associate = Regex("""\bon ?lisans\b""")
    private val bachelor = Regex("""(?<!on )(?<!yuksek )\blisans\b""")
    private val openEducation = Regex("""acik ?ogretim""")
    private val formalEducation = Regex("""\borgun\b""")

    private val noKpss = Regex("""kpss ?['\u2019]? ?siz|kpss (?:sarti |puani )?aranma(?:z|maktadir|ksizin)""")
    private val kpssType = Regex("""kpss\s*\(?\s*(p\s?\d{2,3})\)?""")
    private val kpssGroup = Regex("""kpss ?\(?([ab])\)? ?grubu""")
    private val scoreRegexes = listOf(
        Regex("""en az (\d{2,3})(?:[.,]\d+)? ?(?:\([^)]*\) ?)?(?:kpss )?puan"""),
        Regex("""(\d{2,3})(?:[.,]\d+)? ?kpss ?puan"""),
        Regex("""kpss[^.]{0,80}?en az (\d{2,3})"""),
        Regex("""taban puan[^0-9]{0,20}(\d{2,3})""")
    )

    private val driverClass = Regex("""\b([a-z][12]?) sinifi (?:surucu belgesi|ehliyet)""")
    private val driverAny = Regex("""surucu belgesi|ehliyet""")
    private val upperAge = Regex("""(\d{2}) yasini (?:doldurmamis|gecirmemis|bitirmemis)|(\d{2}) yasindan (?:buyuk|fazla) olmamak""")
    private val gender = Regex("""\b(erkek|bayan|kadin) (?:adaylar|aday|personel)""")

    private fun fold(text: String): String =
        text.lowercase(tr)
            .replace('ı', 'i').replace('ğ', 'g').replace('ü', 'u')
            .replace('ş', 's').replace('ö', 'o').replace('ç', 'c')
            .replace('â', 'a').replace('î', 'i').replace('û', 'u')
            .replace(spaces, " ")

    fun read(text: String): CareerOfficialTerms {
        val t = fold(text)
        if (t.isBlank()) return CareerOfficialTerms(null, null, emptyList())
        return CareerOfficialTerms(education(t), kpss(t), extras(t))
    }

    private fun education(t: String): String? {
        val levels = ArrayList<String>()
        if (primarySchool.containsMatchIn(t)) levels += "İlköğretim"
        if (highSchool.containsMatchIn(t)) levels += "Lise"
        if (associate.containsMatchIn(t)) levels += "Ön lisans"
        if (bachelor.containsMatchIn(t)) levels += "Lisans"
        return levels.takeIf { it.isNotEmpty() }?.joinToString(" / ")
    }

    private fun kpss(t: String): String? {
        if (!t.contains("kpss")) return null
        if (noKpss.containsMatchIn(t)) return "KPSS şartı yok"
        val type = kpssType.find(t)?.groupValues?.get(1)?.replace(" ", "")?.uppercase(Locale.ROOT)
            ?: kpssGroup.find(t)?.groupValues?.get(1)?.uppercase(Locale.ROOT)?.let { "$it grubu" }
        val score = scoreRegexes.asSequence()
            .mapNotNull { it.find(t)?.groupValues?.get(1)?.toIntOrNull() }
            .firstOrNull { it in 40..100 }
        val parts = ArrayList<String>()
        type?.let { parts += it }
        score?.let { parts += "en az $it puan" }
        return if (parts.isEmpty()) "şart geçiyor, puan türü ve puan okunamadı" else parts.joinToString(" · ")
    }

    private fun extras(t: String): List<String> {
        val out = ArrayList<String>()
        if (openEducation.containsMatchIn(t)) out += "Açıköğretim ifadesi geçiyor (resmî ilandan teyit et)"
        if (formalEducation.containsMatchIn(t)) out += "Örgün öğretim ifadesi geçiyor (resmî ilandan teyit et)"
        val cls = driverClass.find(t)?.groupValues?.get(1)
        if (cls != null) out += "Sürücü belgesi: ${cls.uppercase(Locale.ROOT)} sınıfı"
        else if (driverAny.containsMatchIn(t)) out += "Sürücü belgesi şartı geçiyor"
        upperAge.find(t)?.let { m ->
            val age = m.groupValues[1].ifBlank { m.groupValues[2] }
            if (age.isNotBlank()) out += "Üst yaş sınırı: $age"
        }
        gender.find(t)?.let { out += "Cinsiyet: ${it.groupValues[1]} adaylar belirtilmiş" }
        if (t.contains("askerlik")) out += "Askerlik şartı geçiyor"
        return out
    }
}
