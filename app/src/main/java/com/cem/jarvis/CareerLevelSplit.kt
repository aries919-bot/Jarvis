package com.cem.jarvis

/**
 * Kadro listesi okunamayan ve tek karta inen ilanda "ortaöğretim mezunları için KPSSP94, ön lisans mezunları için
 * KPSSP93 ve lisans mezunları için KPSSP3" gibi düzeye göre puan türü yazılıysa kartı düzey başına ayırır.
 * Yalnız metinde yazanı kullanır; yazmayanı tahmin etmez.
 */
object CareerLevelSplit {
    private val spaceRegex = Regex("""\s+""")
    private val levelKpssRegex =
        Regex("""(?<![a-z])(ortaogretim|lise|on ?lisans|lisans) mezunlari icin kpss ?p ?-?(\d{1,3})""")

    /** Düzey -> puan türü ("P94"). Aynı düzeyde ilk yazılan geçerli; en az iki farklı düzey yoksa boş döner. */
    fun levelKpss(texts: List<String?>): Map<CareerPositionLevel, String> {
        val norm = CareerCategoryMapper.normalizeTurkish(texts.filterNotNull().joinToString(" ").replace(spaceRegex, " "))
        val found = LinkedHashMap<CareerPositionLevel, String>()
        levelKpssRegex.findAll(norm).forEach { m ->
            val key = m.groupValues[1]
            val level = when {
                key.startsWith("on") -> CareerPositionLevel.ASSOCIATE
                key == "lisans" -> CareerPositionLevel.BACHELOR
                else -> CareerPositionLevel.HIGH_SCHOOL
            }
            if (!found.containsKey(level)) found[level] = "P" + m.groupValues[2]
        }
        if (found.size < 2) return emptyMap()
        return found.toSortedMap(compareBy<CareerPositionLevel> { it.ordinal })
    }

    private fun levelLabel(level: CareerPositionLevel): String = when (level) {
        CareerPositionLevel.HIGH_SCHOOL -> "Ortaöğretim / Lise"
        CareerPositionLevel.ASSOCIATE -> "Ön lisans"
        CareerPositionLevel.BACHELOR -> "Lisans"
        CareerPositionLevel.UNKNOWN -> ""
    }

    /** Tek kartlı ilanda düzeye göre puan türü yazılıysa kartı düzey başına böler; aksi halde listeyi değiştirmez. */
    fun expand(texts: List<String?>, positions: List<CareerPosition>): List<CareerPosition> {
        if (positions.size != 1) return positions
        val base = positions[0]
        val byLevel = levelKpss(texts + base.extraConditions)
        if (byLevel.isEmpty()) return positions
        return byLevel.map { (level, type) ->
            val label = levelLabel(level)
            base.copy(
                name = base.name + " · " + label,
                education = label,
                level = level,
                kpssType = type,
                kpssMin = null,
                // 128 kişi üç düzeye nasıl dağılıyor bilinmiyor: toplam olarak gösterilir, her karta yazılmaz.
                quota = null,
                groupQuota = base.quota ?: base.groupQuota
            )
        }
    }
}
