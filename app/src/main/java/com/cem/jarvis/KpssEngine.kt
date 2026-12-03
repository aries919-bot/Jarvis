package com.cem.jarvis

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.security.cert.CertPathValidatorException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.SSLHandshakeException

data class KpssAnnouncement(
    val id: String,
    val title: String,
    val url: String,
    val source: String,
    val publishedAtMs: Long?,
    val publishedLabel: String,
    val category: String,
    val isOfficialOsym: Boolean
)

data class KpssFetchResult(
    val items: List<KpssAnnouncement>,
    val osymOk: Boolean,
    val osymTlsBlocked: Boolean,
    val osymStatusText: String,
    val fetchedAtMs: Long
)

data class KpssNetResult(
    val gyNet: Double,
    val gkNet: Double,
    val totalNet: Double,
    val summaryText: String
)

data class KpssTopicItem(
    val id: String,
    val title: String,
    val done: Boolean
)

data class KpssQualificationGuide(
    val code: Int,
    val title: String,
    val summary: String
)

data class KpssWatchItem(
    val id: String,
    val title: String,
    val url: String,
    val eventAtMs: Long?,
    val hasReminder: Boolean
)

object KpssCalculator {
    const val MAX_SECTION_QUESTIONS = 60

    fun calculateP94Nets(
        gyCorrect: Int,
        gyWrong: Int,
        gkCorrect: Int,
        gkWrong: Int
    ): KpssNetResult {
        val cGy = gyCorrect.coerceIn(0, MAX_SECTION_QUESTIONS)
        val wGy = gyWrong.coerceIn(0, MAX_SECTION_QUESTIONS - cGy)
        val cGk = gkCorrect.coerceIn(0, MAX_SECTION_QUESTIONS)
        val wGk = gkWrong.coerceIn(0, MAX_SECTION_QUESTIONS - cGk)

        val gyNet = cGy - (wGy / 4.0)
        val gkNet = cGk - (wGk / 4.0)
        val total = gyNet + gkNet

        val summary = String.format(
            Locale("tr", "TR"),
            "Genel Yetenek: %.2f net · Genel Kültür: %.2f net · Toplam: %.2f net (4 yanlış = 1 doğruyu götürür)",
            gyNet,
            gkNet,
            total
        )
        return KpssNetResult(
            gyNet = gyNet,
            gkNet = gkNet,
            totalNet = total,
            summaryText = summary
        )
    }
}

object KpssQualificationCatalog {
    val codes = listOf(
        KpssQualificationGuide(
            code = 2001,
            title = "2001 · Ortaöğretim (Herhangi bir alan)",
            summary = "Ortaöğretim kurumlarının herhangi bir alanından mezun olmak."
        ),
        KpssQualificationGuide(
            code = 2023,
            title = "2023 · Elektrik-Elektronik Teknolojisi",
            summary = CareerCadreRadar.P94_ELECTRIC_CODE_NOTE
        ),
        KpssQualificationGuide(
            code = 2086,
            title = "2086 · Raylı Sistemler / Elektrik-Elektronik",
            summary = "Raylı sistemler mekatronik/elektrik-elektronik ortaöğretim alan-dalı şartı; kılavuz metninde dal adı kontrol edilmelidir."
        ),
        KpssQualificationGuide(
            code = 3290,
            title = "3290 · Ön Lisans Elektrik Programı",
            summary = CareerCadreRadar.P93_ELECTRIC_TEDAS_NOTE
        )
    )
}

object KpssStudyStore {
    const val PREF_KEY = "kpss_p94_topics_v1"

    private val defaultTopics = listOf(
        KpssTopicItem("tr", "Türkçe (Paragraf, Dil Bilgisi, Sözel Mantık)", false),
        KpssTopicItem("mat", "Matematik (Temel Kavramlar, Problemler, Sayısal Mantık)", false),
        KpssTopicItem("tar", "Tarih (Osmanlı, İnkılap Tarihi, Çağdaş Türk ve Dünya)", false),
        KpssTopicItem("cog", "Coğrafya (Türkiye Fiziki, Beşeri ve Ekonomik Coğrafyası)", false),
        KpssTopicItem("vat", "Vatandaşlık (Anayasa, İdare Hukuku, Temel Hukuk)", false),
        KpssTopicItem("gun", "Güncel Bilgiler (Resmî Duyurular ve Kurum Haberleri)", false)
    )

    fun read(prefs: SharedPreferences): List<KpssTopicItem> {
        val raw = prefs.getString(PREF_KEY, null).orEmpty()
        if (raw.isBlank()) return defaultTopics
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return defaultTopics
        val parsed = ArrayList<KpssTopicItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            val title = o.optString("title").trim()
            if (id.isBlank() || title.isBlank()) continue
            parsed += KpssTopicItem(id = id, title = title, done = o.optBoolean("done", false))
        }
        return if (parsed.isEmpty()) defaultTopics else parsed
    }

    fun write(prefs: SharedPreferences, items: List<KpssTopicItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("done", item.done)
            )
        }
        prefs.edit().putString(PREF_KEY, arr.toString()).apply()
    }

    fun toggle(prefs: SharedPreferences, id: String): List<KpssTopicItem> {
        val next = read(prefs).map { if (it.id == id) it.copy(done = !it.done) else it }
        write(prefs, next)
        return next
    }
}

object KpssWatchlistStore {
    const val PREF_KEY = "kpss_watchlist_v1"

    fun read(prefs: SharedPreferences): List<KpssWatchItem> {
        val raw = prefs.getString(PREF_KEY, "[]").orEmpty()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<KpssWatchItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            val title = o.optString("title").trim()
            val url = o.optString("url").trim()
            if (id.isBlank() || title.isBlank() || url.isBlank()) continue
            val eventMs = if (o.has("eventAtMs") && !o.isNull("eventAtMs")) {
                o.optLong("eventAtMs").takeIf { it > 0L }
            } else {
                null
            }
            out += KpssWatchItem(
                id = id,
                title = title,
                url = url,
                eventAtMs = eventMs,
                hasReminder = o.optBoolean("hasReminder", false)
            )
        }
        return out
    }

    fun write(prefs: SharedPreferences, items: List<KpssWatchItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
                .put("id", item.id)
                .put("title", item.title)
                .put("url", item.url)
                .put("hasReminder", item.hasReminder)
            if (item.eventAtMs != null && item.eventAtMs > 0L) {
                obj.put("eventAtMs", item.eventAtMs)
            }
            arr.put(obj)
        }
        prefs.edit().putString(PREF_KEY, arr.toString()).apply()
    }

    fun addOrUpdate(prefs: SharedPreferences, item: KpssWatchItem): List<KpssWatchItem> {
        val current = read(prefs).toMutableList()
        val idx = current.indexOfFirst { it.id == item.id || it.url == item.url }
        if (idx >= 0) current[idx] = item else current.add(0, item)
        val bounded = current.take(40)
        write(prefs, bounded)
        return bounded
    }

    fun remove(prefs: SharedPreferences, id: String): List<KpssWatchItem> {
        val next = read(prefs).filterNot { it.id == id }
        write(prefs, next)
        return next
    }

    /**
     * Sadece geçerli ve gelecekte bir tarih (eventAtMs > nowMs) varsa hatırlatıcıyı etkinleştirir.
     * Tarih bulunamayan veya geçmiş kayıtlar için sahte/tahmini hatırlatıcı açılmaz.
     */
    fun toggleReminder(
        prefs: SharedPreferences,
        id: String,
        nowMs: Long = System.currentTimeMillis(),
        context: Context? = null
    ): Boolean {
        val current = read(prefs)
        val target = current.firstOrNull { it.id == id } ?: return false
        val nextState = if (target.hasReminder) {
            false
        } else {
            val eventMs = target.eventAtMs
            if (eventMs == null || eventMs <= nowMs) return false
            true
        }
        val updated = current.map { if (it.id == id) it.copy(hasReminder = nextState) else it }
        write(prefs, updated)
        if (context != null && nextState && target.eventAtMs != null && target.eventAtMs > nowMs) {
            CareerMonitorScheduler.scheduleProcessReminders(
                context,
                CareerProcessEvent(
                    id = target.id,
                    title = target.title,
                    url = target.url,
                    snippet = "KPSS takip listesi hatırlatıcısı",
                    stage = "KPSS TAKİP",
                    detectedAt = nowMs,
                    eventAt = target.eventAtMs,
                    hasExplicitTime = false
                )
            )
        }
        return true
    }
}

object KpssEngine {
    private val trLocale = Locale("tr", "TR")
    private val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")

    private val kpssKeywords = listOf(
        "kpss", "ösym", "osym", "tercih", "atama", "kontenjan",
        "merkezi yerleştirme", "kılavuz", "kilavuz", "p94", "p93", "p3",
        "sınav takvimi", "sinav takvimi", "ortaöğretim", "ön lisans", "onlisans"
    )

    private fun sha256Short(raw: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun parseOsymHtml(
        html: String,
        baseUrl: String,
        sourceLabel: String = "ÖSYM Resmî",
        maxItems: Int = 25
    ): List<KpssAnnouncement> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)
        val out = ArrayList<KpssAnnouncement>()
        val seen = HashSet<String>()

        for (anchor in doc.select("a[href]")) {
            if (out.size >= maxItems) break
            val href = anchor.absUrl("href").trim().ifBlank { anchor.attr("href").trim() }
            val safeUrl = UrlSafety.sanitizeHttpsUrl(href) ?: continue
            val host = runCatching { URI(safeUrl).host?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
            if (host != "osym.gov.tr" && !host.endsWith(".osym.gov.tr")) continue

            val rawTitle = NewsFeedParser.stripHtml(anchor.text())
            if (rawTitle.isBlank() || NewsFeedParser.isGarbageHeadline(rawTitle)) continue

            val containerText = NewsFeedParser.stripHtml(anchor.parent()?.text().orEmpty())
                .ifBlank { NewsFeedParser.stripHtml(anchor.closest("tr, li, div")?.text().orEmpty()) }
            val publishedAtMs = NewsDateParser.extractEmbeddedDateMs("$rawTitle $containerText")
            val publishedLabel = if (publishedAtMs != null && publishedAtMs > 0L) {
                SimpleDateFormat("dd.MM.yyyy", trLocale).apply { timeZone = istanbulTz }.format(Date(publishedAtMs))
            } else {
                CareerCadreRadar.FALLBACK_DATE_MESSAGE
            }

            val norm = CareerCategoryMapper.normalizeTurkish("$rawTitle $containerText")
            val category = when {
                norm.contains("tercih") || norm.contains("kilavuz") || norm.contains("yerlestirme") -> "Tercih / Kılavuz"
                norm.contains("sonuc") -> "Sonuç"
                norm.contains("takvim") -> "Sınav Takvimi"
                norm.contains("atama") || norm.contains("kontenjan") -> "Atama / Kontenjan"
                else -> "ÖSYM Duyuru"
            }

            val dedupKey = safeUrl.substringBefore("#")
            if (!seen.add(dedupKey)) continue

            out += KpssAnnouncement(
                id = sha256Short(dedupKey),
                title = rawTitle,
                url = safeUrl,
                source = sourceLabel,
                publishedAtMs = publishedAtMs,
                publishedLabel = publishedLabel,
                category = category,
                isOfficialOsym = true
            )
        }

        // ÖSYM Sınav Takvimi sayfası çoğu satırı <table> içinde bağlantısız ya da aynı URL ile sunar;
        // ilgili bölümü ayrıştırıp sınav takvimi öğelerini ekle.
        if (baseUrl.contains("SinavTakvimi", ignoreCase = true) || out.isEmpty()) {
            val rowSeen = out.map { it.title.lowercase(trLocale) }.toMutableSet()
            for (tr in doc.select("table tr")) {
                if (out.size >= maxItems) break
                val cells = tr.select("td").map { NewsFeedParser.stripHtml(it.text()) }.filter { it.isNotBlank() }
                if (cells.size < 2) continue
                val examTitle = cells.firstOrNull { c ->
                    c.length >= 4 && !Regex("""^\d{1,2}[./-]\d{1,2}[./-]\d{4}""").containsMatchIn(c)
                } ?: continue
                if (NewsFeedParser.isGarbageHeadline(examTitle) || NewsFeedParser.isStaticInstitutionOrTable(examTitle)) continue
                val rowText = cells.joinToString(" · ")
                val examDateMs = NewsDateParser.extractEmbeddedDateMs(rowText)
                val rowLink = tr.selectFirst("a[href]")?.absUrl("href")
                    ?.let { UrlSafety.sanitizeHttpsUrl(it) }
                    ?.takeIf { it.contains("osym.gov.tr", ignoreCase = true) }
                    ?: baseUrl
                val key = examTitle.lowercase(trLocale)
                if (!rowSeen.add(key)) continue
                val label = if (examDateMs != null && examDateMs > 0L) {
                    SimpleDateFormat("dd.MM.yyyy", trLocale).apply { timeZone = istanbulTz }.format(Date(examDateMs))
                } else {
                    CareerCadreRadar.FALLBACK_DATE_MESSAGE
                }
                val itemUrl = if (rowLink == baseUrl) "$baseUrl#takvim-${sha256Short(key)}" else rowLink
                out += KpssAnnouncement(
                    id = sha256Short(itemUrl),
                    title = if (rowText.length > examTitle.length && cells.size > 1) "$examTitle (${cells.drop(1).take(2).joinToString(" · ")})" else examTitle,
                    url = rowLink,
                    source = sourceLabel,
                    publishedAtMs = examDateMs,
                    publishedLabel = label,
                    category = "Sınav Takvimi",
                    isOfficialOsym = true
                )
            }
        }
        return out
    }

    private const val KEY_CACHE_JSON = "kpss_cache_v1"
    private const val KEY_CACHE_TS = "kpss_cache_ts_v1"

    fun isCacheStaleForAutoRefresh(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        return ConditionalHttpCache.isStaleOrMissing(prefs.getLong(KEY_CACHE_TS, 0L))
    }

    fun readCached(context: Context): KpssFetchResult? {
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CACHE_JSON, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("items") ?: JSONArray()
            val list = ArrayList<KpssAnnouncement>(arr.length())
            for (i in 0 until arr.length()) {
                val it = arr.optJSONObject(i) ?: continue
                val title = NewsFeedParser.stripHtml(it.optString("title"))
                val url = UrlSafety.sanitizeHttpsUrl(it.optString("url")) ?: continue
                if (title.isBlank() || NewsFeedParser.isGarbageHeadline(title) ||
                    NewsFeedParser.isStaticInstitutionOrTable(title)
                ) continue
                val publishedAt = if (it.has("publishedAtMs") && !it.isNull("publishedAtMs")) {
                    it.optLong("publishedAtMs", 0L).takeIf { ts -> ts > 0L }
                } else null
                list += KpssAnnouncement(
                    id = it.optString("id", sha256Short(url)),
                    title = title,
                    url = url,
                    source = it.optString("source", "ÖSYM / KPSS"),
                    publishedAtMs = publishedAt,
                    publishedLabel = it.optString("publishedLabel", CareerCadreRadar.FALLBACK_DATE_MESSAGE),
                    category = it.optString("category", "KPSS Haber"),
                    isOfficialOsym = it.optBoolean("isOfficialOsym", false)
                )
            }
            val fetchedAtMs = obj.optLong("fetchedAtMs", prefs.getLong(KEY_CACHE_TS, 0L))
            KpssFetchResult(
                items = list,
                osymOk = obj.optBoolean("osymOk", false),
                osymTlsBlocked = obj.optBoolean("osymTlsBlocked", false),
                osymStatusText = obj.optString("osymStatusText", "Önbellek yüklendi."),
                fetchedAtMs = fetchedAtMs
            )
        }.getOrNull()
    }

    private fun saveCache(context: Context, result: KpssFetchResult) {
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val arr = JSONArray()
        result.items.take(40).forEach { ann ->
            arr.put(
                JSONObject()
                    .put("id", ann.id)
                    .put("title", ann.title)
                    .put("url", ann.url)
                    .put("source", ann.source)
                    .put("publishedAtMs", ann.publishedAtMs ?: JSONObject.NULL)
                    .put("publishedLabel", ann.publishedLabel)
                    .put("category", ann.category)
                    .put("isOfficialOsym", ann.isOfficialOsym)
            )
        }
        val root = JSONObject()
            .put("items", arr)
            .put("osymOk", result.osymOk)
            .put("osymTlsBlocked", result.osymTlsBlocked)
            .put("osymStatusText", result.osymStatusText)
            .put("fetchedAtMs", result.fetchedAtMs)
        prefs.edit()
            .putString(KEY_CACHE_JSON, root.toString())
            .putLong(KEY_CACHE_TS, result.fetchedAtMs)
            .apply()
    }

    fun fetchOsymLive(context: Context, forceNewsRefresh: Boolean = false): KpssFetchResult {
        val app = context.applicationContext
        val collected = ArrayList<KpssAnnouncement>()
        var osymOk = false
        var osymTlsBlocked = false
        val statusNotes = ArrayList<String>()

        val osymPages = listOf(
            CareerCadreRadar.OFFICIAL_ANNOUNCEMENTS_URL to "ÖSYM Duyurular",
            CareerCadreRadar.OFFICIAL_CALENDAR_URL to "ÖSYM Sınav Takvimi"
        )

        for ((pageUrl, label) in osymPages) {
            try {
                val uri = URI(pageUrl)
                val host = uri.host.orEmpty()
                val path = (uri.rawPath ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")
                val rules = RobotsTxtPolicy.rulesForHost(host)
                if (!RobotsTxtPolicy.isPathAllowed(rules, path)) {
                    AppDiagnostics.recordError(app, "KPSS", label, 403, "robots.txt kısıtı")
                    statusNotes += "$label: robots.txt kısıtı"
                    continue
                }
                HostRateLimiter.acquire(host, maxOf(rules.crawlDelayMs, 700L))
                val cond = ConditionalHttpCache.getWithConditionalHeaders(
                    context = app,
                    cacheKey = "osym_" + sha256Short(label),
                    url = pageUrl,
                    connectTimeoutMs = 8000,
                    readTimeoutMs = 15000,
                    extraHeaders = mapOf("Accept-Language" to "tr-TR,tr;q=0.9"),
                    maxBytes = 4 * 1024 * 1024
                )
                val code = cond.code
                if (code != 304 && code !in 200..299) {
                    AppDiagnostics.recordError(app, "KPSS", label, code, "HTTP $code")
                    statusNotes += "$label: HTTP $code"
                    continue
                }
                val maxParse = if (pageUrl.contains("SinavTakvimi", ignoreCase = true)) 60 else 25
                val parsed = parseOsymHtml(cond.body, pageUrl, label, maxItems = maxParse)
                collected.addAll(parsed)
                if (parsed.isNotEmpty() || cond.fromConditionalCache) osymOk = true
                AppDiagnostics.recordSuccess(
                    app,
                    "KPSS",
                    label,
                    code,
                    parsed.size,
                    if (cond.fromConditionalCache) "Önbellek doğrulandı (304)" else "Resmî ÖSYM sayfası okundu"
                )
            } catch (e: Exception) {
                val tlsIssue = isTlsCertificateException(e)
                if (tlsIssue) osymTlsBlocked = true
                val reason = if (tlsIssue) {
                    "ÖSYM güvenlik sertifikası cihaz tarafından doğrulanamadı; tarayıcıda resmî sayfayı açabilirsin."
                } else {
                    DiagnosticsSanitizer.maskReason(e.message ?: e.javaClass.simpleName)
                }
                AppDiagnostics.recordError(app, "KPSS", label, null, reason)
                statusNotes += "$label: $reason"
            }
        }

        // Haberler (KPSS & Kariyer) kaynağındaki doğrulanmış KPSS/ÖSYM öğelerini de birleştir
        val careerFeed = if (forceNewsRefresh) {
            NewsEngine.fetchTab(app, NewsTab.CAREER, force = false)
        } else {
            val cached = NewsEngine.readCached(app, NewsTab.CAREER)
            if (cached.items.isNotEmpty()) cached else NewsEngine.fetchTab(app, NewsTab.CAREER, force = false)
        }

        val seenUrls = collected.map { it.url.substringBefore("#") }.toMutableSet()
        for (item in careerFeed.items) {
            val hay = "${item.title} ${item.summary}".lowercase(trLocale)
            if (!kpssKeywords.any { it in hay }) continue
            val cleanUrl = item.url.substringBefore("#")
            if (!seenUrls.add(cleanUrl)) continue
            val label = if (item.publishedAtMs != null && item.publishedAtMs > 0L) {
                item.publishedLabel
            } else {
                CareerCadreRadar.FALLBACK_DATE_MESSAGE
            }
            collected += KpssAnnouncement(
                id = sha256Short(cleanUrl),
                title = item.title,
                url = item.url,
                source = item.source,
                publishedAtMs = item.publishedAtMs,
                publishedLabel = label,
                category = "KPSS Haber",
                isOfficialOsym = cleanUrl.contains("osym.gov.tr", ignoreCase = true)
            )
        }

        val sorted = collected.sortedWith(
            compareByDescending<KpssAnnouncement> { it.isOfficialOsym }
                .thenByDescending { it.publishedAtMs ?: Long.MIN_VALUE }
        )

        val statusText = when {
            osymOk -> "ÖSYM resmî duyuruları güncellendi (${sorted.size} kayıt)."
            osymTlsBlocked -> "ÖSYM güvenlik sertifikası cihaz tarafından doğrulanamadı; tarayıcıda resmî sayfayı açabilirsin."
            sorted.isNotEmpty() -> "ÖSYM doğrudan açılamadı; doğrulanmış KPSS haberleri gösteriliyor (${sorted.size} kayıt)."
            else -> statusNotes.firstOrNull() ?: "KPSS / ÖSYM duyurusu alınamadı."
        }

        val result = KpssFetchResult(
            items = sorted,
            osymOk = osymOk,
            osymTlsBlocked = osymTlsBlocked,
            osymStatusText = statusText,
            fetchedAtMs = System.currentTimeMillis()
        )
        if (sorted.isNotEmpty() || osymOk) {
            saveCache(app, result)
            if (result.osymOk) {
                app.getSharedPreferences("j", Context.MODE_PRIVATE)
                    .edit()
                    .putLong(OsymWatchStore.KEY_LAST_OK, result.fetchedAtMs)
                    .apply()
            }
        }
        return result
    }

    internal fun isTlsCertificateException(error: Throwable?): Boolean {
        var cur: Throwable? = error
        var depth = 0
        while (cur != null && depth < 12) {
            if (cur is SSLHandshakeException || cur is CertPathValidatorException) return true
            val msg = cur.message.orEmpty().lowercase(Locale.ROOT)
            if ("trust anchor" in msg || "certpath" in msg || "certificate" in msg && "path" in msg) {
                return true
            }
            cur = cur.cause
            depth++
        }
        return false
    }
}
