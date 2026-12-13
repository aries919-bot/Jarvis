package com.cem.jarvis

/** "Genel ve özel başvuru şartları" maddelerini başlıklara ayırır. */
object CareerCondGroups {
    const val EDU = "Öğrenim"
    const val EXAM = "KPSS / Puan"
    const val DOC = "Belge"
    const val OTHER = "Diğer"

    private val ORDER = listOf(EDU, EXAM, DOC, OTHER)

    fun category(clause: String): String {
        val t = clause.lowercase(java.util.Locale("tr"))
        return when {
            listOf("belge", "sertifika", "ehliyet", "myk", "diploma", "kimlik").any { t.contains(it) } -> DOC
            listOf("kpss", "puan", "sınav", "sinav", "ales", "ydş").any { t.contains(it) } -> EXAM
            listOf("mezun", "öğrenim", "ogrenim", "lisans", "önlisans", "fakülte", "lise", "bölüm").any { t.contains(it) } -> EDU
            else -> OTHER
        }
    }

    /** Başlık sırası sabit, madde sırası korunur; boş başlık yazılmaz. */
    fun group(clauses: List<String>): List<Pair<String, List<String>>> {
        val by = clauses.groupBy { category(it) }
        return ORDER.mapNotNull { c -> by[c]?.let { c to it } }
    }
}
