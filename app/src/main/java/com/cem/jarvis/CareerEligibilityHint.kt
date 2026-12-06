package com.cem.jarvis

/** "Doğrulanamadı" yazısının yanında neyin eksik olduğunu söyler. */
object CareerEligibilityHint {
    fun text(documentRead: Boolean, birthYear: Int?, hasKpssScore: Boolean): String {
        val missing = listOfNotNull(
            "doğum yılı".takeIf { birthYear == null },
            "KPSS puanı".takeIf { !hasKpssScore }
        )
        val reason = if (documentRead) "Belgeden şart okunamadı." else "Resmî belge henüz okunmadı."
        return if (missing.isEmpty()) reason else "$reason Profilde eksik: ${missing.joinToString(", ")}."
    }
}
