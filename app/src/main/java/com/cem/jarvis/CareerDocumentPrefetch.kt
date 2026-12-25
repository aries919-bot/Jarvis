package com.cem.jarvis

/** Arka planda okunacak resmî belgeleri seçer. Her belge süreç boyunca en çok bir kez denenir. */
object CareerDocumentPrefetch {
    const val MAX_PER_RUN = 10
    const val MAX_PER_SESSION = 250
    /** Aynı anda okunan belge sayısı; istek aralığını yine HostRateLimiter belirler. */
    const val PARALLEL = 2

    private val attempted = HashSet<String>()
    private val finished = HashSet<String>()
    private val failures = HashMap<String, String>()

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

    /** null sıra = hiç okunmaz; küçük sıra önce okunur, eşitlerde liste sırası korunur. */
    fun <T> prioritize(items: List<T>, rank: (T) -> Int?): List<T> =
        items.mapNotNull { item -> rank(item)?.let { it to item } }.sortedBy { it.first }.map { it.second }

    /** [failure] null ise belge okundu. */
    @Synchronized
    fun finish(url: String, failure: String?) {
        finished += url
        if (failure != null) failures[url] = failure.trim().take(90)
    }

    /** Yarıda kalanlar (ekran kapandı) sonraki turda yeniden denenir. */
    @Synchronized
    fun releaseUnfinished(urls: List<String>) {
        urls.filter { it !in finished }.forEach { attempted -= it }
    }

    /** Sırada ya da şu an okunuyor. */
    @Synchronized
    fun isWaiting(url: String): Boolean =
        url !in finished && (url in attempted || attempted.size < MAX_PER_SESSION)

    @Synchronized
    fun failureOf(url: String): String? = failures[url]

    @Synchronized
    fun resetForTests() {
        attempted.clear()
        finished.clear()
        failures.clear()
    }
}
