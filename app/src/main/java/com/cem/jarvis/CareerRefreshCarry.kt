package com.cem.jarvis

/**
 * Yenilemede eski ilan listede kalsin mi. Ayni aramada ve ilk gorulmesi 30 gunden yeni ise kalir.
 * Arama (kategori/meslek/yer) degistiyse yalniz resmi, suresi dolmamis is ilani kalir; boylece
 * farkli aramada gelen haber agirlikli sonuc, onceki resmi ilanlari silmez.
 */
object CareerRefreshCarry {
    private const val MAX_AGE_MS = 30L * 24L * 60L * 60L * 1000L

    fun keep(previousQuery: String?, query: String, firstSeenMs: Long?, nowMs: Long, officialActive: Boolean = false): Boolean {
        if (previousQuery != null && previousQuery != query && !officialActive) return false
        return firstSeenMs == null || nowMs - firstSeenMs <= MAX_AGE_MS
    }
}
