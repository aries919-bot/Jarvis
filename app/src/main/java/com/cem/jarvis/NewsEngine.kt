package com.cem.jarvis

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

enum class NewsTab(val index: Int, val prefKey: String, val label: String) {
    GENERAL(0, "aries_news_cache_v1_general", "Genel Haberler"),
    CAREER(1, "aries_news_cache_v1_career", "İş ve Kariyer Haberleri");

    companion object {
        fun fromIndex(index: Int): NewsTab = if (index == 1) CAREER else GENERAL
    }
}

data class NewsFeedSource(
    val id: String,
    val name: String,
    val url: String,
    val tab: NewsTab
)

data class NewsItem(
    val title: String,
    val url: String,
    val source: String,
    val publishedAtMs: Long?,
    val summary: String = ""
) {
    val publishedLabel: String
        get() = NewsDateParser.formatTr(publishedAtMs)
}

data class NewsLoadResult(
    val tab: NewsTab,
    val items: List<NewsItem>,
    val updatedAtMs: Long,
    val fromCache: Boolean,
    val isStaleOrOffline: Boolean,
    val failedSources: Int,
    val totalSources: Int,
    val errorMessage: String? = null
)

object NewsDateParser {
    private val trLocale = Locale("tr", "TR")
    private val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")

    private val rfc822Patterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss z",
        "dd MMM yyyy HH:mm:ss Z",
        "dd MMM yyyy HH:mm:ss z",
        "EEE, dd MMM yyyy HH:mm Z",
        "EEE, d MMM yyyy HH:mm:ss Z",
        "d MMM yyyy HH:mm:ss Z"
    )

    private val isoPatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        "yyyy-MM-dd'T'HH:mm:ssX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd"
    )

    fun parseToEpochMs(raw: String?): Long? {
        val clean = raw?.trim().orEmpty()
        if (clean.isBlank()) return null

        val normalizedIso = clean.replace(Regex("""([+-]\d{2})(\d{2})$"""), "$1:$2")

        for (pattern in rfc822Patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                }.parse(clean)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }

        for (pattern in isoPatterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(normalizedIso)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }

        // Direct fallback for "dd.MM.yyyy HH:mm" or "dd.MM.yyyy"
        for (pattern in listOf("dd.MM.yyyy HH:mm", "dd.MM.yyyy")) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, trLocale).apply {
                    timeZone = istanbulTz
                    isLenient = false
                }.parse(clean)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    fun formatTr(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return "--"
        return SimpleDateFormat("dd.MM.yyyy HH:mm", trLocale).apply {
            timeZone = istanbulTz
        }.format(Date(epochMs))
    }
}

object NewsFeedParser {
    private val trLocale = Locale("tr", "TR")

    fun parseFeedXml(xml: String, defaultSourceName: String): List<NewsItem> {
        val trimmed = xml.trim()
        if (trimmed.isBlank()) return emptyList()

        return runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                isExpandEntityReferences = false
            }
            val doc = factory.newDocumentBuilder().parse(InputSource(StringReader(trimmed)))
            val items = ArrayList<NewsItem>()

            val rssNodes = doc.getElementsByTagName("item")
            for (i in 0 until rssNodes.length) {
                val el = rssNodes.item(i) as? Element ?: continue
                parseRssItem(el, defaultSourceName)?.let(items::add)
            }

            if (items.isEmpty()) {
                val atomNodes = doc.getElementsByTagName("entry")
                for (i in 0 until atomNodes.length) {
                    val el = atomNodes.item(i) as? Element ?: continue
                    parseAtomEntry(el, defaultSourceName)?.let(items::add)
                }
            }
            items
        }.getOrDefault(emptyList())
    }

    private fun parseRssItem(el: Element, defaultSourceName: String): NewsItem? {
        val rawTitle = childText(el, "title")
        val rawLink = childText(el, "link")
        val sourceText = childText(el, "source").ifBlank { defaultSourceName }
        val pubDateText = childText(el, "pubDate")
            .ifBlank { childText(el, "dc:date") }
            .ifBlank { childText(el, "updated") }
        val rawDesc = childText(el, "description")
            .ifBlank { childText(el, "summary") }

        val cleanTitle = cleanHeadline(stripHtml(rawTitle), sourceText)
        val safeUrl = canonicalHttpsUrl(rawLink) ?: return null
        if (cleanTitle.isBlank()) return null

        val cleanSummary = cleanSummary(stripHtml(rawDesc), cleanTitle, sourceText)
        return NewsItem(
            title = cleanTitle,
            url = safeUrl,
            source = sourceText.ifBlank { defaultSourceName },
            publishedAtMs = NewsDateParser.parseToEpochMs(pubDateText),
            summary = cleanSummary
        )
    }

    private fun parseAtomEntry(el: Element, defaultSourceName: String): NewsItem? {
        val rawTitle = childText(el, "title")
        val linkEl = firstChildElement(el, "link")
        val rawLink = linkEl?.getAttribute("href").orEmpty().ifBlank { childText(el, "link") }
        val sourceText = childText(el, "source").ifBlank { defaultSourceName }
        val dateText = childText(el, "published").ifBlank { childText(el, "updated") }
        val rawDesc = childText(el, "summary").ifBlank { childText(el, "content") }

        val cleanTitle = cleanHeadline(stripHtml(rawTitle), sourceText)
        val safeUrl = canonicalHttpsUrl(rawLink) ?: return null
        if (cleanTitle.isBlank()) return null

        val cleanSummary = cleanSummary(stripHtml(rawDesc), cleanTitle, sourceText)
        return NewsItem(
            title = cleanTitle,
            url = safeUrl,
            source = sourceText.ifBlank { defaultSourceName },
            publishedAtMs = NewsDateParser.parseToEpochMs(dateText),
            summary = cleanSummary
        )
    }

    private fun firstChildElement(parent: Element, tagName: String): Element? {
        var n: Node? = parent.firstChild
        while (n != null) {
            if (n is Element && n.tagName.equals(tagName, ignoreCase = true)) return n
            n = n.nextSibling
        }
        return null
    }

    private fun childText(parent: Element, tagName: String): String {
        val el = firstChildElement(parent, tagName) ?: return ""
        return el.textContent.orEmpty().trim()
    }

    internal fun stripHtml(value: String): String {
        if (value.isBlank()) return ""
        var clean = value
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("""(?i)<br\s*/?>|</p>|</div>|</li>"""), " ")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        clean = clean.replace(Regex("&#(\\d+);")) { match ->
            match.groupValues[1].toIntOrNull()?.takeIf { it in 1..65535 }?.toChar()?.toString() ?: match.value
        }
        clean = clean.replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
            match.groupValues[1].toIntOrNull(16)?.takeIf { it in 1..65535 }?.toChar()?.toString() ?: match.value
        }
        return clean.replace(Regex("\\s+"), " ").trim()
    }

    private fun cleanHeadline(title: String, source: String): String {
        if (title.isBlank()) return ""
        val cleanSource = source.trim()
        if (cleanSource.isNotBlank()) {
            val suffix = " - $cleanSource"
            if (title.endsWith(suffix, ignoreCase = true) && title.length > suffix.length + 8) {
                return title.dropLast(suffix.length).trim()
            }
        }
        return title.trim()
    }

    private fun cleanSummary(summary: String, title: String, source: String): String {
        if (summary.isBlank()) return ""
        var s = summary.trim()
        if (s.equals(title, ignoreCase = true)) return ""
        if (s.equals("$title $source", ignoreCase = true)) return ""
        if (s.equals("$title - $source", ignoreCase = true)) return ""
        if (s.startsWith(title, ignoreCase = true) && s.length <= title.length + source.length + 6) {
            return ""
        }
        if (s.length > 220) {
            s = s.take(217).trimEnd() + "…"
        }
        return s
    }

    internal fun canonicalHttpsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return null
        return trimmed.substringBefore("#")
    }

    internal fun normalizedTitleKey(title: String): String {
        return title.lowercase(trLocale)
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(Regex("""\s*[-–|]\s*[a-z0-9 .]{2,32}$"""), "")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    internal fun normalizedUrlKey(url: String): String {
        val base = url.substringBefore("#")
        val qIdx = base.indexOf('?')
        if (qIdx < 0) return base.lowercase(Locale.ROOT)
        val pathPart = base.substring(0, qIdx).lowercase(Locale.ROOT)
        val query = base.substring(qIdx + 1)
            .split("&")
            .filterNot {
                val k = it.substringBefore("=").lowercase(Locale.ROOT)
                k.startsWith("utm_") || k == "fbclid" || k == "gclid" || k == "oc"
            }
            .joinToString("&")
        return if (query.isBlank()) pathPart else "$pathPart?$query"
    }

    fun sortAndDeduplicate(items: List<NewsItem>): List<NewsItem> {
        val sorted = items.sortedWith(
            compareByDescending<NewsItem> { it.publishedAtMs != null }
                .thenByDescending { it.publishedAtMs ?: Long.MIN_VALUE }
                .thenBy { it.title }
        )
        val seenUrls = HashSet<String>()
        val seenTitles = HashMap<String, Int>()
        val output = ArrayList<NewsItem>(sorted.size)

        for (item in sorted) {
            val urlKey = normalizedUrlKey(item.url)
            val titleKey = normalizedTitleKey(item.title)
            if (urlKey.isBlank() || titleKey.isBlank()) continue
            if (!seenUrls.add(urlKey)) continue

            val existingIdx = seenTitles[titleKey]
            if (existingIdx != null) {
                val existing = output[existingIdx]
                val betterSummary = existing.summary.isBlank() && item.summary.isNotBlank()
                val betterDate = existing.publishedAtMs == null && item.publishedAtMs != null
                if (betterDate || betterSummary) {
                    output[existingIdx] = existing.copy(
                        publishedAtMs = existing.publishedAtMs ?: item.publishedAtMs,
                        summary = existing.summary.ifBlank { item.summary }
                    )
                }
                continue
            }
            seenTitles[titleKey] = output.size
            output.add(item)
        }
        return output
    }
}

class NewsCacheStore(
    private val prefs: SharedPreferences,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    companion object {
        const val MIN_REFRESH_INTERVAL_MS = 5 * 60_000L
        private const val ETAG_PREFIX = "aries_news_etag_v1_"
        private const val LAST_MOD_PREFIX = "aries_news_lastmod_v1_"
        private const val FEED_CACHE_PREFIX = "aries_news_feed_v1_"
        private const val TAB_UPDATED_PREFIX = "aries_news_tab_ts_v1_"
    }

    fun tabLastUpdatedMs(tab: NewsTab): Long = prefs.getLong(TAB_UPDATED_PREFIX + tab.index, 0L)

    fun canSkipRefresh(tab: NewsTab, force: Boolean): Boolean {
        if (force) return false
        val updated = tabLastUpdatedMs(tab)
        if (updated <= 0L) return false
        val age = clockMs() - updated
        return age in 0 until MIN_REFRESH_INTERVAL_MS && readTabItems(tab).isNotEmpty()
    }

    fun readTabItems(tab: NewsTab): List<NewsItem> =
        deserializeItems(prefs.getString(tab.prefKey, null))

    fun saveTabItems(tab: NewsTab, items: List<NewsItem>) {
        prefs.edit()
            .putString(tab.prefKey, serializeItems(items.take(120)))
            .putLong(TAB_UPDATED_PREFIX + tab.index, clockMs())
            .apply()
    }

    fun getETag(feedId: String): String = prefs.getString(ETAG_PREFIX + feedId, null).orEmpty()
    fun getLastModified(feedId: String): String = prefs.getString(LAST_MOD_PREFIX + feedId, null).orEmpty()

    fun saveConditionalHeaders(feedId: String, eTag: String?, lastModified: String?) {
        val editor = prefs.edit()
        if (!eTag.isNullOrBlank()) editor.putString(ETAG_PREFIX + feedId, eTag.trim())
        if (!lastModified.isNullOrBlank()) editor.putString(LAST_MOD_PREFIX + feedId, lastModified.trim())
        editor.apply()
    }

    fun readFeedItems(feedId: String): List<NewsItem> =
        deserializeItems(prefs.getString(FEED_CACHE_PREFIX + feedId, null))

    fun saveFeedItems(feedId: String, items: List<NewsItem>) {
        prefs.edit()
            .putString(FEED_CACHE_PREFIX + feedId, serializeItems(items.take(50)))
            .apply()
    }

    private fun serializeItems(items: List<NewsItem>): String {
        val arr = JSONArray()
        for (item in items) {
            arr.put(
                JSONObject()
                    .put("title", item.title)
                    .put("url", item.url)
                    .put("source", item.source)
                    .put("publishedAtMs", item.publishedAtMs ?: JSONObject.NULL)
                    .put("summary", item.summary)
            )
        }
        return arr.toString()
    }

    private fun deserializeItems(raw: String?): List<NewsItem> = runCatching {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = JSONArray(raw)
        val out = ArrayList<NewsItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title").trim()
            val url = NewsFeedParser.canonicalHttpsUrl(o.optString("url")) ?: continue
            if (title.isBlank()) continue
            val ts = if (o.has("publishedAtMs") && !o.isNull("publishedAtMs")) {
                o.optLong("publishedAtMs", 0L).takeIf { it > 0L }
            } else null
            out.add(
                NewsItem(
                    title = title,
                    url = url,
                    source = o.optString("source", "--"),
                    publishedAtMs = ts,
                    summary = o.optString("summary", "")
                )
            )
        }
        out
    }.getOrDefault(emptyList())
}

object NewsEngine {
    val generalSources = listOf(
        NewsFeedSource(
            id = "bbc_tr",
            name = "BBC Türkçe",
            url = "https://feeds.bbci.co.uk/turkce/rss.xml",
            tab = NewsTab.GENERAL
        ),
        NewsFeedSource(
            id = "gnews_tr_top",
            name = "Google Haberler · Türkiye",
            url = "https://news.google.com/rss?hl=tr&gl=TR&ceid=TR:tr",
            tab = NewsTab.GENERAL
        ),
        NewsFeedSource(
            id = "gnews_tr_gundem",
            name = "Google Haberler · Gündem",
            url = "https://news.google.com/rss/search?q=T%C3%BCrkiye+g%C3%BCndem&hl=tr&gl=TR&ceid=TR:tr",
            tab = NewsTab.GENERAL
        )
    )

    val careerSources = listOf(
        NewsFeedSource(
            id = "gnews_kpss",
            name = "Google Haberler · KPSS & Memur",
            url = "https://news.google.com/rss/search?q=KPSS+OR+memur+al%C4%B1m%C4%B1&hl=tr&gl=TR&ceid=TR:tr",
            tab = NewsTab.CAREER
        ),
        NewsFeedSource(
            id = "gnews_kamu_iskur",
            name = "Google Haberler · Kamu & İŞKUR",
            url = "https://news.google.com/rss/search?q=kamu+personel+al%C4%B1m%C4%B1+OR+%C4%B0%C5%9EKUR&hl=tr&gl=TR&ceid=TR:tr",
            tab = NewsTab.CAREER
        ),
        NewsFeedSource(
            id = "gnews_belediye_staj_kura",
            name = "Google Haberler · Belediye, Staj & Kura",
            url = "https://news.google.com/rss/search?q=belediye+personel+al%C4%B1m%C4%B1+OR+staj+program%C4%B1+OR+kura&hl=tr&gl=TR&ceid=TR:tr",
            tab = NewsTab.CAREER
        )
    )

    private val inFlightTabs = ConcurrentHashMap<NewsTab, Boolean>()
    private val fetchExecutor = Executors.newFixedThreadPool(3)

    fun sourcesFor(tab: NewsTab): List<NewsFeedSource> = when (tab) {
        NewsTab.GENERAL -> generalSources
        NewsTab.CAREER -> careerSources
    }

    fun readCached(context: Context, tab: NewsTab): NewsLoadResult {
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val cache = NewsCacheStore(prefs)
        val cached = mergeCareerLocalAnnouncements(prefs, tab, cache.readTabItems(tab))
        val updated = cache.tabLastUpdatedMs(tab)
        return NewsLoadResult(
            tab = tab,
            items = NewsFeedParser.sortAndDeduplicate(cached),
            updatedAtMs = updated,
            fromCache = true,
            isStaleOrOffline = updated <= 0L || (System.currentTimeMillis() - updated) > NewsCacheStore.MIN_REFRESH_INTERVAL_MS,
            failedSources = 0,
            totalSources = sourcesFor(tab).size
        )
    }

    fun fetchTab(context: Context, tab: NewsTab, force: Boolean = false): NewsLoadResult {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("j", Context.MODE_PRIVATE)
        val cache = NewsCacheStore(prefs)

        if (cache.canSkipRefresh(tab, force)) {
            val cached = NewsFeedParser.sortAndDeduplicate(
                mergeCareerLocalAnnouncements(prefs, tab, cache.readTabItems(tab))
            )
            return NewsLoadResult(
                tab = tab,
                items = cached,
                updatedAtMs = cache.tabLastUpdatedMs(tab),
                fromCache = true,
                isStaleOrOffline = false,
                failedSources = 0,
                totalSources = sourcesFor(tab).size
            )
        }

        if (inFlightTabs.putIfAbsent(tab, true) != null && !force) {
            return readCached(app, tab)
        }

        try {
            val sources = sourcesFor(tab)
            val tasks = sources.map { source ->
                Callable<Pair<List<NewsItem>, String?>> {
                    fetchSingleSource(app, cache, source)
                }
            }
            val collected = ArrayList<NewsItem>()
            var failures = 0
            var firstError: String? = null

            val futures = fetchExecutor.invokeAll(tasks, 25, TimeUnit.SECONDS)
            for (future in futures) {
                val result = runCatching { future.get() }.getOrElse { err ->
                    Pair(emptyList(), err.message ?: "Zaman aşımı")
                }
                collected.addAll(result.first)
                if (result.second != null) {
                    failures++
                    if (firstError == null) firstError = result.second
                }
            }

            val withCareer = mergeCareerLocalAnnouncements(prefs, tab, collected)
            val merged = NewsFeedParser.sortAndDeduplicate(withCareer)

            if (merged.isNotEmpty() && failures < sources.size) {
                cache.saveTabItems(tab, merged)
                return NewsLoadResult(
                    tab = tab,
                    items = merged,
                    updatedAtMs = cache.tabLastUpdatedMs(tab),
                    fromCache = false,
                    isStaleOrOffline = failures > 0,
                    failedSources = failures,
                    totalSources = sources.size,
                    errorMessage = if (failures > 0) "$failures kaynak geçici olarak yanıt vermedi." else null
                )
            }

            val cachedFallback = NewsFeedParser.sortAndDeduplicate(
                mergeCareerLocalAnnouncements(prefs, tab, cache.readTabItems(tab))
            )
            return if (cachedFallback.isNotEmpty()) {
                NewsLoadResult(
                    tab = tab,
                    items = cachedFallback,
                    updatedAtMs = cache.tabLastUpdatedMs(tab),
                    fromCache = true,
                    isStaleOrOffline = true,
                    failedSources = failures,
                    totalSources = sources.size,
                    errorMessage = firstError ?: "Çevrimdışı önbellek gösteriliyor."
                )
            } else {
                NewsLoadResult(
                    tab = tab,
                    items = emptyList(),
                    updatedAtMs = cache.tabLastUpdatedMs(tab),
                    fromCache = false,
                    isStaleOrOffline = true,
                    failedSources = failures,
                    totalSources = sources.size,
                    errorMessage = firstError ?: "Haber akışına ulaşılamadı."
                )
            }
        } finally {
            inFlightTabs.remove(tab)
        }
    }

    private fun fetchSingleSource(
        context: Context,
        cache: NewsCacheStore,
        source: NewsFeedSource
    ): Pair<List<NewsItem>, String?> {
        val cachedForFeed = cache.readFeedItems(source.id)
        return try {
            val uri = URI(source.url)
            val host = uri.host.orEmpty()
            val pathAndQuery = (uri.rawPath ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")
            val rules = RobotsTxtPolicy.rulesForHost(host)
            if (!RobotsTxtPolicy.isPathAllowed(rules, pathAndQuery)) {
                val msg = "robots.txt bu akış yoluna izin vermiyor."
                AppDiagnostics.recordError(context, "Haberler", source.name, 403, msg)
                return Pair(cachedForFeed, msg)
            }
            HostRateLimiter.acquire(host, maxOf(rules.crawlDelayMs, 600L))

            val headers = LinkedHashMap<String, String>()
            headers["Accept"] = "application/rss+xml, application/atom+xml, application/xml, text/xml"
            val etag = cache.getETag(source.id)
            if (etag.isNotBlank()) headers["If-None-Match"] = etag
            val lastMod = cache.getLastModified(source.id)
            if (lastMod.isNotBlank()) headers["If-Modified-Since"] = lastMod

            val conn = Net.openSafeHttpsConnection(
                initialUrl = source.url,
                connectTimeoutMs = 8000,
                readTimeoutMs = 15000,
                extraHeaders = headers
            )
            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_MODIFIED) {
                    AppDiagnostics.recordSuccess(
                        context,
                        "Haberler",
                        source.name,
                        code,
                        cachedForFeed.size,
                        "Önbellek doğrulandı (304)"
                    )
                    return Pair(cachedForFeed, null)
                }
                if (code !in 200..299) {
                    runCatching { conn.errorStream?.close() }
                    val msg = "HTTP $code yanıtı alındı."
                    AppDiagnostics.recordError(context, "Haberler", source.name, code, msg)
                    return Pair(cachedForFeed, msg)
                }
                val body = conn.inputStream.use { Net.readLimitedText(it) }
                val parsed = NewsFeedParser.parseFeedXml(body, source.name)
                val filtered = if (source.tab == NewsTab.CAREER) {
                    parsed.filterNot(::isDirectJobPosting)
                } else parsed

                cache.saveConditionalHeaders(
                    source.id,
                    conn.getHeaderField("ETag"),
                    conn.getHeaderField("Last-Modified")
                )
                cache.saveFeedItems(source.id, filtered)
                AppDiagnostics.recordSuccess(
                    context,
                    "Haberler",
                    source.name,
                    code,
                    filtered.size,
                    "RSS akışı güncellendi"
                )
                Pair(filtered, null)
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            val reason = DiagnosticsSanitizer.maskReason(e.message ?: e.javaClass.simpleName)
            AppDiagnostics.recordError(context, "Haberler", source.name, null, reason)
            Pair(cachedForFeed, reason)
        }
    }

    internal fun isDirectJobPosting(item: NewsItem): Boolean {
        val uri = runCatching { URI(item.url) }.getOrNull() ?: return false
        val host = uri.host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.")
        if (host.contains("news.google.") || CareerSourceCatalog.isNewsDiscoverySource(item.url)) {
            return false
        }
        return CareerContentClassifier.classify(item.title, item.summary, item.url).isJobListing
    }

    private fun mergeCareerLocalAnnouncements(
        prefs: SharedPreferences,
        tab: NewsTab,
        base: List<NewsItem>
    ): List<NewsItem> {
        if (tab != NewsTab.CAREER) return base
        val merged = ArrayList(base)
        for (prefKey in listOf("career_news_items", "career_monitor_results")) {
            val raw = prefs.getString(prefKey, "[]").orEmpty()
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title").trim()
                val url = NewsFeedParser.canonicalHttpsUrl(obj.optString("url")) ?: continue
                val snippet = obj.optString("snippet").trim()
                if (title.isBlank()) continue
                val classification = CareerContentClassifier.classify(title, snippet, url)
                if (classification.isJobListing) continue
                val ts = obj.optLong("lastSeenAt", 0L)
                    .takeIf { it > 0L }
                    ?: obj.optLong("createdAt", 0L).takeIf { it > 0L }
                merged.add(
                    NewsItem(
                        title = title,
                        url = url,
                        source = obj.optString("source").ifBlank { classification.label },
                        publishedAtMs = ts,
                        summary = snippet.take(200)
                    )
                )
            }
        }
        return merged
    }
}
