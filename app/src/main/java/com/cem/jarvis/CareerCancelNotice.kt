package com.cem.jarvis

import java.util.Locale

/** Ilan basliginda iptal bildirimi var mi. Yalniz baslik kaniti; tahmin yok. */
object CareerCancelNotice {
    private val cancelRegex = Regex("""(^|[^\p{L}])iptal""")

    fun isCancelled(title: String?): Boolean {
        if (title.isNullOrBlank()) return false
        return cancelRegex.containsMatchIn(title.lowercase(Locale("tr", "TR"))) ||
            cancelRegex.containsMatchIn(title.lowercase(Locale.ROOT))
    }
}
