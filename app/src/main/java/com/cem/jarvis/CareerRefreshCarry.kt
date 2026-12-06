package com.cem.jarvis

/** Yenilemede eski ilan listede kalsin mi. Yalniz ayni aramada ve ilk gorulmesi 30 gunden yeni ise. */
object CareerRefreshCarry {
    private const val MAX_AGE_MS = 30L * 24L * 60L * 60L * 1000L

    fun keep(previousQuery: String?, query: String, firstSeenMs: Long?, nowMs: Long): Boolean {
        if (previousQuery != null && previousQuery != query) return false
        return firstSeenMs == null || nowMs - firstSeenMs <= MAX_AGE_MS
    }
}
