package com.cem.jarvis

/** "Sana uygun" listesinin sıralaması ve kartta ne yazacağı. */
object CareerSuitability {
    private val genericWords = setOf(
        "teknisyen", "teknisyeni", "tekniker", "teknikeri", "montaj", "montaji", "bakim", "bakimi",
        "onarim", "uretim", "personel", "personeli", "isci", "iscisi", "eleman", "elemani", "memur",
        "memuru", "usta", "ustasi", "operator", "operatoru"
    )
    private val coreAreas = setOf("Eğitim", "KPSS", "Yaş")

    /** Aranan meslek yazısından ayırt edici sözcükler: "Elektrik teknisyeni, pano montajı" → elektrik, pano. */
    fun keywords(roleText: String): List<String> {
        val words = CareerCityFilter.normalizeCityToken(roleText).split(' ').filter { it.length >= 4 }
        return words.filterNot { it in genericWords }.ifEmpty { words }.distinct()
    }

    /** Metinde geçen ilk meslek sözcüğü; ek almış hali de sayılır ("elektrikçi"). */
    fun roleHit(text: String, roleText: String): String? {
        val words = keywords(roleText)
        if (words.isEmpty()) return null
        val haystack = " " + CareerCityFilter.normalizeCityToken(text)
        return words.firstOrNull { haystack.contains(" $it") }
    }

    /** Henüz doğrulanamayan şartların adları. */
    fun pending(criteria: List<ExpandedCriterionCheck>): List<String> = criteria
        .filter { it.state == CriterionState.PARTIAL || it.state == CriterionState.UNKNOWN }
        .map { if (it.area == "Nitelik & Özel Koşullar") "Özel koşul" else it.area }

    /** Öğrenim, KPSS ve yaş tamam; geri kalanlar teyit edilecek. */
    fun coreMet(criteria: List<ExpandedCriterionCheck>): Boolean =
        criteria.any { it.area == "Eğitim" && it.state == CriterionState.MET } &&
            criteria.none { it.area in coreAreas && it.state != CriterionState.MET }

    fun pendingText(areas: List<String>): String =
        "Teyit: " + areas.take(2).joinToString(", ") + if (areas.size > 2) " +${areas.size - 2}" else ""
}
