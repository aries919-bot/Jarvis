package com.cem.jarvis

/** İlanın türü, öğrenim düzeyi ve kurum grubu. Metinde yazmayan alan boş kalır. */
object CareerListingClass {
    data class Result(val types: List<String>, val levels: List<String>, val groups: List<String>)

    /** Sözleşmeli ilanlarda da geçen kanun adı; memur kadrosu göstermez. */
    private val lawName = Regex("devlet memurlari kanunu\\w*")

    private val typeRules = listOf(
        "İşçi" to Regex("\\bisci(si|ler|leri)?\\b"),
        "Memur" to Regex("\\bmemur(u|lar|lari)?\\b"),
        "Sözleşmeli" to Regex("\\bsozlesmeli\\b"),
        "Akademik" to Regex("\\b(ogretim (uyesi|gorevlisi|elemani)|arastirma gorevlisi)")
    )

    private val levelRules = listOf(
        "Ortaöğretim" to Regex("\\b(ortaogretim\\w*|lise(si|den|ler)?\\b)"),
        "Ön lisans" to Regex("\\bon ?lisans"),
        "Lisans" to Regex("(?<!\\bon )(?<!yuksek )(?<![a-z])lisans(?!ustu)")
    )

    fun classify(title: String, body: String, url: String = ""): Result {
        val text = CareerCategoryMapper.normalizeTurkish("$title $body")
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .replace(lawName, " ")
        // Kurum grubu yalnız başlık ve adresten: gövdedeki "Daire Başkanlığı" kurumu göstermez.
        val groups = listOfNotNull(
            "Üniversite".takeIf { CareerInstitutionFilter.matchesUniversite(title, url) },
            "Belediye".takeIf { CareerInstitutionFilter.matchesBelediye(title, url) },
            "Bakanlık / Genel Müdürlük".takeIf { CareerInstitutionFilter.matchesBakanlik(title) },
            "Adalet / Güvenlik".takeIf { CareerInstitutionFilter.matchesAdalet(title, url) },
            "Sağlık".takeIf { CareerInstitutionFilter.matchesSaglik(title, url) }
        )
        return Result(
            types = typeRules.filter { it.second.containsMatchIn(text) }.map { it.first },
            levels = levelRules.filter { it.second.containsMatchIn(text) }.map { it.first },
            groups = groups
        )
    }
}
