package com.cem.jarvis

/** Arka planda sırayla okunacak resmî belgeleri seçer. Her belge süreç boyunca en çok bir kez denenir. */
object CareerDocumentPrefetch {
    const val MAX_PER_RUN = 10
    const val MAX_PER_SESSION = 250

    private val attempted = HashSet<String>()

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

    @Synchronized
    fun isAttempted(url: String): Boolean = url in attempted

    @Synchronized
    fun resetForTests() = attempted.clear()
}
