package com.cem.jarvis

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.Locale

/**
 * Memurlar.net ilan sayfalarıyla karşılaştırma. Yalnız robots.txt'in izin verdiği ilan sayfaları okunur
 * (sitenin arama sayfası otomatik araçlara kapalıdır). Bulunan bilgi resmî ilanın yerine geçmez.
 */
object CareerMemurlar {
    const val LIST_URL = "https://www.memurlar.net/ilan"
    private const val HOST = "www.memurlar.net"
    private const val KEY = "career_memurlar_index_v1"
    private const val FRESH_MS = 3L * 3600_000L
    private const val RETRY_MS = 15L * 60_000L
    private const val MAX_ENTRIES = 500

    data class Entry(val title: String, val url: String)
    enum class Status { SAME_COUNT, FOUND, PART_OF, OTHER_COUNT, NOT_FOUND, UNAVAILABLE }
    data class Match(val status: Status, val entry: Entry? = null, val count: String? = null)
    data class Index(val entries: List<Entry>, val fetchedAtMs: Long, val failedAtMs: Long, val error: String)

    private val detailPath = Regex("""/ilan/(\d+)/""")
    private val headEnd = Regex("""\d|\b(?:alacak|alinacak|alim|alimi|ilan|ilani|ogretim|personel|isci|memur|surekli|daimi|sozlesmeli|kpss|kpsssiz|ekpss)\b""")
    private val fillerWords = setOf("genel", "mudurlugu", "a", "s", "as", "t", "c", "tc", "turkiye", "rektorlugu", "sinavsiz", "mulakatsiz")
    private val deadlineRegex = Regex(
        """son\s+ba[sş]vuru\s+tarih[iİ]?\s*:?\s*(\d{1,2}\s+\p{L}+\s+\d{4}|\d{1,2}[./-]\d{1,2}[./-]\d{4})""",
        RegexOption.IGNORE_CASE
    )

    fun parseList(html: String): List<Entry> {
        if (html.isBlank()) return emptyList()
        val byId = LinkedHashMap<String, Entry>()
        org.jsoup.Jsoup.parse(html, LIST_URL).select("a[href]").forEach { a ->
            val url = a.absUrl("href").substringBefore('#').substringBefore('?')
            val id = detailPath.find(url)?.groupValues?.get(1) ?: return@forEach
            if (runCatching { URI(url).host }.getOrNull()?.endsWith("memurlar.net") != true) return@forEach
            val title = a.text().trim().ifBlank { a.attr("title").trim() }
            if (title.length < 15) return@forEach
            byId.putIfAbsent(id, Entry(title.take(200), url.replace("http://", "https://")))
        }
        return byId.values.toList()
    }

    /** Başlığın kurum adı kısmı, karşılaştırılabilir sözcükler halinde. */
    internal fun institutionKey(title: String): Set<String> {
        val norm = CareerCityFilter.normalizeCityToken(title.replace('İ', 'i'))
        val head = headEnd.find(norm)?.let { norm.substring(0, it.range.first) } ?: norm
        return head.split(' ').filter { it.isNotBlank() && it !in fillerWords }.toSet()
    }

    private fun sameInstitution(a: Set<String>, b: Set<String>): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        if (a == b) return true
        val (small, big) = if (a.size <= b.size) a to b else b to a
        return small.size >= 3 && big.containsAll(small)
    }

    fun match(listingTitle: String, entries: List<Entry>): Match {
        if (entries.isEmpty()) return Match(Status.UNAVAILABLE)
        val key = institutionKey(listingTitle)
        val same = entries.filter { sameInstitution(key, institutionKey(it.title)) }
        if (same.isEmpty()) return Match(Status.NOT_FOUND)
        val count = CareerTitleQuota.fromTitle(listingTitle)
            ?: return Match(Status.FOUND, same.first())
        same.firstOrNull { CareerTitleQuota.fromTitle(it.title) == count }
            ?.let { return Match(Status.SAME_COUNT, it, count) }
        val other = same.firstOrNull { CareerTitleQuota.fromTitle(it.title) != null }
            ?: return Match(Status.FOUND, same.first())
        val theirs = CareerTitleQuota.fromTitle(other.title)
        // Tek toplu ilan resmî sitede bölümlere ayrılabilir: 200 + 50 + 9 = 259.
        val part = (count.toIntOrNull() ?: 0) < (theirs?.toIntOrNull() ?: 0)
        return Match(if (part) Status.PART_OF else Status.OTHER_COUNT, other, theirs)
    }

    /** İlan sayfasındaki "Son başvuru tarihi ..." yazısı. */
    fun deadline(html: String): String? =
        deadlineRegex.find(org.jsoup.Jsoup.parse(html).text())?.groupValues?.get(1)

    @Volatile private var memo: Pair<String, Index>? = null

    fun load(prefs: SharedPreferences): Index {
        val raw = prefs.getString(KEY, "").orEmpty()
        memo?.takeIf { it.first == raw }?.let { return it.second }
        val index = runCatching {
            val root = JSONObject(raw)
            val array = root.optJSONArray("entries") ?: JSONArray()
            Index(
                (0 until array.length()).mapNotNull { i ->
                    array.optJSONObject(i)?.let { Entry(it.optString("t"), it.optString("u")) }
                },
                root.optLong("at"), root.optLong("failAt"), root.optString("error")
            )
        }.getOrDefault(Index(emptyList(), 0L, 0L, ""))
        memo = raw to index
        return index
    }

    private fun save(prefs: SharedPreferences, index: Index) {
        val array = JSONArray()
        index.entries.take(MAX_ENTRIES).forEach { array.put(JSONObject().put("t", it.title).put("u", it.url)) }
        prefs.edit().putString(
            KEY,
            JSONObject().put("entries", array).put("at", index.fetchedAtMs)
                .put("failAt", index.failedAtMs).put("error", index.error).toString()
        ).apply()
    }

    fun isStale(prefs: SharedPreferences, nowMs: Long = System.currentTimeMillis()): Boolean {
        val index = load(prefs)
        return nowMs - index.fetchedAtMs > FRESH_MS && nowMs - index.failedAtMs > RETRY_MS
    }

    /** Sayfayı okur. İzin yoksa ya da site reddederse hata metniyle istisna atar. */
    fun fetch(url: String): String {
        val uri = URI(url)
        val host = uri.host.orEmpty().lowercase(Locale.ROOT)
        require(host == HOST || host == "ilan.memurlar.net") { "Beklenmeyen adres" }
        val rules = RobotsTxtPolicy.rulesForHost(host)
        check(RobotsTxtPolicy.isPathAllowed(rules, uri.rawPath.orEmpty().ifBlank { "/" })) {
            "Site bu sayfanın otomatik okunmasını istemiyor"
        }
        HostRateLimiter.acquire(host, maxOf(rules.crawlDelayMs, 1500L))
        val conn = Net.openSafeHttpsConnection(url, 6000, 9000)
        return try {
            val code = conn.responseCode
            check(code in 200..299) { "Site yanıt vermedi (HTTP $code)" }
            conn.inputStream.use { Net.readLimitedText(it, 2 * 1024 * 1024) }
        } finally {
            conn.disconnect()
        }
    }

    /** Ana ilan sayfası ve işçi / sözleşmeli / memur listeleri okunur. Ağ işi: arka planda çağrılır. */
    fun refresh(prefs: SharedPreferences, nowMs: Long = System.currentTimeMillis()) {
        val old = load(prefs)
        runCatching {
            val main = fetch(LIST_URL)
            val categories = org.jsoup.Jsoup.parse(main, LIST_URL).select("a[href*=ilankategori]")
                .map { it.absUrl("href") }
                .filter { Regex("daimi|4-?b|kpss|gecici|mahalli|genel", RegexOption.IGNORE_CASE).containsMatchIn(it) }
                .distinct().take(5)
            val found = parseList(main) + categories.flatMap { url ->
                runCatching { parseList(fetch(url)) }.getOrDefault(emptyList())
            }
            check(found.isNotEmpty()) { "Sayfada ilan bağlantısı bulunamadı" }
            // Eski kayıtlar da tutulur: ilan ana sayfadan düşse de başvurusu açık olabilir.
            save(prefs, Index((found + old.entries).distinctBy { it.url }, nowMs, 0L, ""))
        }.onFailure {
            save(prefs, old.copy(failedAtMs = nowMs, error = it.message?.take(120) ?: it.javaClass.simpleName))
        }
    }
}
