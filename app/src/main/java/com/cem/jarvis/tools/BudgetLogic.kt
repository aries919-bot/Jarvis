package com.cem.jarvis.tools

/** Tutarlar kuruş (Long) olarak tutulur; kayan nokta hatası birikmez. */
data class Tx(
    val id: String,
    val income: Boolean,
    val kurus: Long,
    val category: String,
    val note: String,
    val dateIso: String,
    val recurring: Boolean = false
)

data class CategoryRow(val category: String, val spent: Long, val limit: Long?) {
    val percent: Int? get() = limit?.takeIf { it > 0 }?.let { (spent * 100 / it).toInt() }
    val over: Boolean get() = limit != null && spent > limit
}

data class MonthSummary(
    val items: List<Tx>,
    val income: Long,
    val expense: Long,
    val categories: List<CategoryRow>
) {
    val net: Long get() = income - expense
}

object Budget {
    val EXPENSE_CATEGORIES = listOf(
        "Market", "Fatura", "Kira", "Ulaşım", "Sağlık", "Eğitim", "Eğlence", "Giyim", "Diğer"
    )
    val INCOME_CATEGORIES = listOf("Maaş", "Ek gelir", "Diğer")

    private val tr = java.util.Locale("tr", "TR")

    /** "1.250,50", "1250,5", "1250.50", "1.250" -> kuruş. Geçersiz veya sıfır/eksi ise null. */
    fun parseAmount(raw: String): Long? {
        var s = raw.trim().replace("TL", "", ignoreCase = true).replace("₺", "").replace(" ", "")
        if (s.isEmpty()) return null
        s = when {
            ',' in s -> s.replace(".", "").replace(',', '.')
            // Virgül yoksa üçlü gruplar binlik ayıracıdır.
            Regex("\\d{1,3}(\\.\\d{3})+").matches(s) -> s.replace(".", "")
            else -> s
        }
        if (!Regex("\\d{1,12}(\\.\\d{1,2})?").matches(s)) return null
        val kurus = java.math.BigDecimal(s).movePointRight(2).toLong()
        return kurus.takeIf { it > 0 }
    }

    fun format(kurus: Long): String {
        val symbols = java.text.DecimalFormatSymbols(tr)
        val number = java.text.DecimalFormat("#,##0.00", symbols)
        return number.format(java.math.BigDecimal.valueOf(kurus, 2)) + " ₺"
    }

    fun summary(all: List<Tx>, limits: Map<String, Long>, month: String): MonthSummary {
        val items = all.filter { it.dateIso.startsWith("$month-") }.sortedByDescending { it.dateIso }
        val spent = items.filter { !it.income }.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.kurus } }
        val names = spent.keys + limits.filterValues { it > 0 }.keys
        val rows = names.map { CategoryRow(it, spent[it] ?: 0L, limits[it]?.takeIf { l -> l > 0 }) }
            .sortedByDescending { it.spent }
        return MonthSummary(
            items,
            items.filter { it.income }.sumOf { it.kurus },
            items.filter { !it.income }.sumOf { it.kurus },
            rows
        )
    }

    fun shiftMonth(month: String, delta: Int): String {
        val y = month.substring(0, 4).toInt()
        val m = month.substring(5, 7).toInt()
        val total = y * 12 + (m - 1) + delta
        return "%04d-%02d".format(java.util.Locale.ROOT, total / 12, total % 12 + 1)
    }

    fun monthLabel(month: String): String {
        val names = listOf(
            "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
            "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık"
        )
        val m = month.substring(5, 7).toInt()
        return "${names[m - 1]} ${month.substring(0, 4)}"
    }

    /**
     * Geçen ayın tekrarlayan kayıtlarından [month] içinde henüz bulunmayanlar.
     * Aynı kayıt iki kez eklenmez.
     */
    fun carryOver(all: List<Tx>, month: String, newId: () -> String): List<Tx> {
        fun key(t: Tx) = listOf(t.income.toString(), t.category, t.note, t.kurus.toString()).joinToString("|")
        val existing = all.filter { it.dateIso.startsWith("$month-") }.groupingBy { key(it) }.eachCount().toMutableMap()
        val previous = shiftMonth(month, -1)
        val year = month.substring(0, 4).toInt()
        val m = month.substring(5, 7).toInt()
        return all.filter { it.recurring && it.dateIso.startsWith("$previous-") }.mapNotNull { t ->
            val k = key(t)
            val count = existing[k] ?: 0
            if (count > 0) {
                existing[k] = count - 1
                null
            } else {
                val day = minOf(t.dateIso.substring(8).toInt(), Days.daysInMonth(year, m))
                t.copy(id = newId(), dateIso = Days.of(year, m, day))
            }
        }
    }
}
