package com.cem.jarvis

/** Arka planda okunacak resmî belgeleri seçer. Her belge süreç boyunca en çok bir kez denenir. */
object CareerDocumentPrefetch {
    const val MAX_PER_RUN = 10
    const val MAX_PER_SESSION = 250
    /** Aynı anda okunan belge sayısı; aynı siteye istek aralığını HostRateLimiter yine korur. */
    const val PARALLEL = 3

    private val attempted = HashSet<String>()
    private val failed = HashMap<String, String>()

    /** Seçilmiş ama henüz bitmemiş belge "okunamadı" sayılmasın diye başarısızlık ayrı tutulur. */
    @Synchronized
    fun markFailed(url: String, reason: String) {
        failed[url] = reason.trim().ifBlank { "Belgeden yazı çıkarılamadı." }
    }

    @Synchronized
    fun isFailed(url: String): Boolean = url in failed

    @Synchronized
    fun commonFailure(urls: List<String>): String? =
        urls.mapNotNull { failed[it] }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    fun isDocumentUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) &&
            (url.contains(".pdf", true) || url.contains("kamuilan.sbb.gov.tr/ilanDetay", true))

    /** Seçilenler denenmiş sayılır; metni zaten kayıtlı olan atlanır. */
    @Synchronized
    fun <T> claim(items: List<T>, url: (T) -> String, hasText: (T) -> Boolean): List<T> {
        val picked = ArrayList<T>()
        for (item in items) {
            if (picked.size >= MAX_PER_RUN || attempted.size >= MAX_PER_SESSION) break
            val u = url(item)
            if (!isDocumentUrl(u) || u in attempted || hasText(item)) continue
            attempted += u
            picked += item
        }
        return picked
    }

    /** Ekran kapanınca yarıda kalan belge sonraki açılışta yeniden denenebilsin. */
    @Synchronized
    fun release(urls: Collection<String>) {
        urls.forEach { if (it !in failed) attempted.remove(it) }
    }

    @Synchronized
    fun isAttempted(url: String): Boolean = url in attempted

    @Synchronized
    fun resetForTests() {
        attempted.clear()
        failed.clear()
    }
}
