package com.cem.jarvis

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class IskurJob(
    val id: String,
    val title: String,
    val institution: String,
    val city: String,
    val url: String,
    val isPublicSector: Boolean,
    val requiresKpss: Boolean,
    val isLotteryOrNoKpss: Boolean,
    val deadlineText: String,
    val summary: String,
    val mayHaveScannedPdfDateDifference: Boolean = false
)

data class IskurNews(
    val title: String,
    val url: String,
    val dateText: String,
    val sourceLabel: String
)

data class IskurNotice(
    val title: String,
    val url: String,
    val isNew: Boolean
)

data class IupProgram(
    val id: String,
    val title: String,
    val city: String,
    val url: String,
    val quotaText: String
)

data class IskurSettings(
    val autoSyncEnabled: Boolean = true,
    val preferNoKpssFilter: Boolean = false,
    val includeIupAndCourses: Boolean = true
)

data class IskurSnapshot(
    val fetchedAtMs: Long,
    val jobs: List<IskurJob>,
    val iupPrograms: List<IupProgram>,
    val news: List<IskurNews>,
    val coursesUrl: String = IskurLiveClient.MEB_COURSES_URL,
    val eSubeOk: Boolean = false,
    val publicWorkerOk: Boolean = false,
    val statusNote: String = ""
) {
    val kpssJobsCount: Int get() = jobs.count { it.requiresKpss }
    val noKpssOrLotteryCount: Int get() = jobs.count { it.isLotteryOrNoKpss || !it.requiresKpss }
}

data class ResultNotice(
    val id: String,
    val title: String,
    val url: String,
    val isEkpss: Boolean,
    val isResult: Boolean,
    val detectedAtMs: Long,
    val seen: Boolean
)

sealed class ResultWatchPageState {
    data object Idle : ResultWatchPageState()
    data object Loading : ResultWatchPageState()
    data class Ready(
        val lastTryMs: Long,
        val lastOkMs: Long,
        val notices: List<ResultNotice>,
        val errorNote: String? = null
    ) : ResultWatchPageState()
}

object IskurLiveClient {
    const val ESUBE_OPEN_JOBS_URL = "https://esube.iskur.gov.tr/Istihdam/AcikIsIlanAra.aspx"
    const val ESUBE_JOB_DETAIL_PREFIX = "https://esube.iskur.gov.tr/Istihdam/AcikIsIlanDetay.aspx?uiID="
    const val ESUBE_IUP_URL = "https://esube.iskur.gov.tr/Istihdam/IstIupArama.aspx"
    const val PUBLIC_OUTSIDE_JOBS_URL = "https://www.iskur.gov.tr/ilanlar/kurumdisi-kamu-isci-alim-ilanlari/"
    const val ISKUR_NEWS_URL = "https://www.iskur.gov.tr/haberler/"
    const val ISKUR_CITY_NEWS_URL = "https://www.iskur.gov.tr/illerden-haberler/"
    const val MEB_COURSES_URL = "https://e-yaygin.meb.gov.tr/pageKurslar.aspx"

    private const val PREF_SNAPSHOT_JSON = "aries_iskur_snapshot_v1"
    private const val PREF_SETTINGS_JSON = "aries_iskur_settings_v1"

    fun loadSettings(prefs: SharedPreferences): IskurSettings {
        val obj = runCatching { JSONObject(prefs.getString(PREF_SETTINGS_JSON, "{}") ?: "{}") }.getOrNull()
            ?: return IskurSettings()
        return IskurSettings(
            autoSyncEnabled = obj.optBoolean("autoSyncEnabled", true),
            preferNoKpssFilter = obj.optBoolean("preferNoKpssFilter", false),
            includeIupAndCourses = obj.optBoolean("includeIupAndCourses", true)
        )
    }

    fun saveSettings(prefs: SharedPreferences, settings: IskurSettings) {
        val obj = JSONObject()
            .put("autoSyncEnabled", settings.autoSyncEnabled)
            .put("preferNoKpssFilter", settings.preferNoKpssFilter)
            .put("includeIupAndCourses", settings.includeIupAndCourses)
        prefs.edit().putString(PREF_SETTINGS_JSON, obj.toString()).apply()
    }

    fun readSnapshot(prefs: SharedPreferences): IskurSnapshot? {
        val raw = prefs.getString(PREF_SNAPSHOT_JSON, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val jobsArr = obj.optJSONArray("jobs") ?: JSONArray()
            val jobs = ArrayList<IskurJob>(jobsArr.length())
            for (i in 0 until jobsArr.length()) {
                val j = jobsArr.optJSONObject(i) ?: continue
                jobs += IskurJob(
                    id = j.optString("id"),
                    title = j.optString("title"),
                    institution = j.optString("institution"),
                    city = j.optString("city"),
                    url = j.optString("url"),
                    isPublicSector = j.optBoolean("isPublicSector", false),
                    requiresKpss = j.optBoolean("requiresKpss", false),
                    isLotteryOrNoKpss = j.optBoolean("isLotteryOrNoKpss", true),
                    deadlineText = j.optString("deadlineText"),
                    summary = j.optString("summary"),
                    mayHaveScannedPdfDateDifference = j.optBoolean("mayHaveScannedPdfDateDifference", false)
                )
            }
            val iupArr = obj.optJSONArray("iupPrograms") ?: JSONArray()
            val iups = ArrayList<IupProgram>(iupArr.length())
            for (i in 0 until iupArr.length()) {
                val o = iupArr.optJSONObject(i) ?: continue
                iups += IupProgram(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    city = o.optString("city"),
                    url = o.optString("url"),
                    quotaText = o.optString("quotaText")
                )
            }
            val newsArr = obj.optJSONArray("news") ?: JSONArray()
            val news = ArrayList<IskurNews>(newsArr.length())
            for (i in 0 until newsArr.length()) {
                val o = newsArr.optJSONObject(i) ?: continue
                news += IskurNews(
                    title = o.optString("title"),
                    url = o.optString("url"),
                    dateText = o.optString("dateText"),
                    sourceLabel = o.optString("sourceLabel")
                )
            }
            IskurSnapshot(
                fetchedAtMs = obj.optLong("fetchedAtMs", 0L),
                jobs = jobs,
                iupPrograms = iups,
                news = news,
                eSubeOk = obj.optBoolean("eSubeOk", false),
                publicWorkerOk = obj.optBoolean("publicWorkerOk", false),
                statusNote = obj.optString("statusNote")
            )
        }.getOrNull()
    }

    fun saveSnapshot(prefs: SharedPreferences, snap: IskurSnapshot) {
        val jobsArr = JSONArray()
        snap.jobs.take(120).forEach { j ->
            jobsArr.put(
                JSONObject()
                    .put("id", j.id)
                    .put("title", j.title)
                    .put("institution", j.institution)
                    .put("city", j.city)
                    .put("url", j.url)
                    .put("isPublicSector", j.isPublicSector)
                    .put("requiresKpss", j.requiresKpss)
                    .put("isLotteryOrNoKpss", j.isLotteryOrNoKpss)
                    .put("deadlineText", j.deadlineText)
                    .put("summary", j.summary)
                    .put("mayHaveScannedPdfDateDifference", j.mayHaveScannedPdfDateDifference)
            )
        }
        val iupArr = JSONArray()
        snap.iupPrograms.take(60).forEach { p ->
            iupArr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title)
                    .put("city", p.city)
                    .put("url", p.url)
                    .put("quotaText", p.quotaText)
            )
        }
        val newsArr = JSONArray()
        snap.news.take(50).forEach { n ->
            newsArr.put(
                JSONObject()
                    .put("title", n.title)
                    .put("url", n.url)
                    .put("dateText", n.dateText)
                    .put("sourceLabel", n.sourceLabel)
            )
        }
        val root = JSONObject()
            .put("fetchedAtMs", snap.fetchedAtMs)
            .put("jobs", jobsArr)
            .put("iupPrograms", iupArr)
            .put("news", newsArr)
            .put("eSubeOk", snap.eSubeOk)
            .put("publicWorkerOk", snap.publicWorkerOk)
            .put("statusNote", snap.statusNote)
        prefs.edit().putString(PREF_SNAPSHOT_JSON, root.toString()).apply()
    }

    fun fetchLive(context: Context): IskurSnapshot {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("j", Context.MODE_PRIVATE)
        val collectedJobs = ArrayList<IskurJob>()
        val collectedIups = ArrayList<IupProgram>()
        val collectedNews = ArrayList<IskurNews>()
        var publicOk = false
        var eSubeOk = false
        val notes = ArrayList<String>()

        fun safeFetch(url: String, key: String): String? {
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            val host = uri.host.orEmpty()
            val rules = RobotsTxtPolicy.rulesForHost(host)
            val path = (uri.rawPath ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")
            if (!RobotsTxtPolicy.isPathAllowed(rules, path)) return null
            HostRateLimiter.acquire(host, maxOf(rules.crawlDelayMs, 700L))
            val res = runCatching {
                ConditionalHttpCache.getWithConditionalHeaders(
                    context = app,
                    cacheKey = key,
                    url = url,
                    connectTimeoutMs = 8000,
                    readTimeoutMs = 15000,
                    extraHeaders = mapOf("Accept-Language" to "tr-TR,tr;q=0.9"),
                    maxBytes = 2 * 1024 * 1024
                )
            }.getOrNull() ?: return null
            return if (res.code == 304 || res.code in 200..299) res.body else null
        }

        val publicHtml = safeFetch(PUBLIC_OUTSIDE_JOBS_URL, "iskur_public_outside")
        if (!publicHtml.isNullOrBlank()) {
            publicOk = true
            val parsed = parseKurumDisiHtml(publicHtml, PUBLIC_OUTSIDE_JOBS_URL)
            collectedJobs.addAll(parsed)
        } else {
            notes += "Kurum dışı kamu işçisi sayfasına erişilemedi."
        }

        val eSubeHtml = safeFetch(ESUBE_OPEN_JOBS_URL, "iskur_esube_open")
        if (!eSubeHtml.isNullOrBlank()) {
            eSubeOk = true
            collectedJobs.addAll(parseESubeJobsHtml(eSubeHtml, ESUBE_OPEN_JOBS_URL))
        } else {
            notes += "İŞKUR e-Şube açık iş ekranı tarayıcı oturumu gerektirebilir."
        }

        val iupHtml = safeFetch(ESUBE_IUP_URL, "iskur_iup_open")
        if (!iupHtml.isNullOrBlank()) {
            collectedIups.addAll(parseIupHtml(iupHtml, ESUBE_IUP_URL))
        }

        val newsHtml = safeFetch(ISKUR_NEWS_URL, "iskur_news")
        if (!newsHtml.isNullOrBlank()) {
            collectedNews.addAll(parseIskurNewsHtml(newsHtml, ISKUR_NEWS_URL, "İŞKUR Haberler"))
        }

        val dedupJobs = collectedJobs.distinctBy { it.url.substringBefore("#") }
        if (dedupJobs.isNotEmpty()) {
            val hits = dedupJobs.map {
                Net.Hit(
                    title = it.title,
                    url = it.url,
                    snippet = buildString {
                        if (it.institution.isNotBlank()) append("Kurum: ${it.institution} · ")
                        if (it.city.isNotBlank()) append("İl: ${it.city} · ")
                        append(if (it.requiresKpss) "KPSS puanlı alım" else "KPSS şartsız / kura")
                        if (it.deadlineText.isNotBlank()) append(" · Son tarih: ${it.deadlineText}")
                    }
                )
            }
            CareerLocalStore.upsertListings(app, hits)
        }

        val statusSummary = when {
            dedupJobs.isNotEmpty() -> "İŞKUR ${dedupJobs.size} ilan (${dedupJobs.count { !it.requiresKpss }} KPSS'siz/kura) güncellendi."
            notes.isNotEmpty() -> notes.joinToString(" ")
            else -> "İŞKUR canlı yanıt verdi ancak açık ilan satırı ayıklanamadı."
        }

        return IskurSnapshot(
            fetchedAtMs = System.currentTimeMillis(),
            jobs = dedupJobs,
            iupPrograms = collectedIups.distinctBy { it.title },
            news = collectedNews.distinctBy { it.url },
            eSubeOk = eSubeOk,
            publicWorkerOk = publicOk,
            statusNote = statusSummary
        ).also { saveSnapshot(prefs, it) }
    }

    internal fun parseKurumDisiHtml(html: String, baseUrl: String): List<IskurJob> {
        val doc = Jsoup.parse(html, baseUrl)
        val out = ArrayList<IskurJob>()
        doc.select("table tr, article, .ilan-item, li a[href]").forEach { el ->
            val link = if (el.tagName() == "a") el else el.selectFirst("a[href]")
            val href = link?.absUrl("href")?.trim().orEmpty()
            val rawTitle = CareerTextCleaner.cleanTitle(el.text())
            if (rawTitle.length < 10 || href.isBlank() || !href.startsWith("https://")) return@forEach
            val lower = rawTitle.lowercase(Locale("tr", "TR"))
            if (NewsFeedParser.isStaticInstitutionOrTable(rawTitle, "")) return@forEach
            val isRelevant = lower.contains("işçi") || lower.contains("isci") ||
                lower.contains("personel") || lower.contains("belediye") ||
                lower.contains("kurum") || href.endsWith(".pdf", true)
            if (!isRelevant) return@forEach

            val norm = CareerCategoryMapper.normalizeTurkish(rawTitle)
            val noKpssPhrase = norm.contains("kpss siz") ||
                norm.contains("kpsssiz") ||
                norm.contains("kpss sarti aranmaz") ||
                norm.contains("kpss sartsiz") ||
                norm.contains("kpss aranmaz") ||
                norm.contains("kpss olmadan")
            val requiresKpss = norm.contains("kpss") && !noKpssPhrase
            val isLottery = !requiresKpss || norm.contains("kura")
            val inst = CareerCardFieldExtractor.extractInstitutionFromTitle(rawTitle) ?: "Kurum Dışı Kamu İşçisi"
            val city = CareerCityFilter.extractCityOrNull(rawTitle, "", href) ?: "Türkiye"
            val deadline = CareerListingParser.deadlineDate(rawTitle) ?: "--"
            val id = shaShort("$rawTitle|$href")
            out += IskurJob(
                id = id,
                title = rawTitle.take(180),
                institution = inst,
                city = city,
                url = href,
                isPublicSector = true,
                requiresKpss = requiresKpss,
                isLotteryOrNoKpss = isLottery,
                deadlineText = deadline,
                summary = if (href.endsWith(".pdf", true)) {
                    "Bazı kurum dışı kamu ilan belgeleri taranmış PDF olabilir; listedeki tarih ile PDF içindeki tarihi doğrulayın."
                } else {
                    "İŞKUR Kurum Dışı Kamu İşçi İlanı"
                },
                mayHaveScannedPdfDateDifference = href.endsWith(".pdf", true)
            )
        }
        return out.take(80)
    }

    internal fun parseESubeJobsHtml(html: String, baseUrl: String): List<IskurJob> {
        val doc = Jsoup.parse(html, baseUrl)
        val out = ArrayList<IskurJob>()
        doc.select("a[href*='AcikIsIlanDetay'], table tr").forEach { el ->
            val link = if (el.tagName() == "a") el else el.selectFirst("a[href]") ?: return@forEach
            val href = link.absUrl("href").trim().ifBlank { return@forEach }
            val title = CareerTextCleaner.cleanTitle(el.text())
            if (title.length < 6 || !href.startsWith("https://")) return@forEach
            val norm = CareerCategoryMapper.normalizeTurkish(title)
            val noKpssPhrase = norm.contains("kpss siz") ||
                norm.contains("kpsssiz") ||
                norm.contains("kpss sarti aranmaz") ||
                norm.contains("kpss sartsiz") ||
                norm.contains("kpss aranmaz") ||
                norm.contains("kpss olmadan")
            val kpss = norm.contains("kpss") && !noKpssPhrase
            out += IskurJob(
                id = shaShort("$title|$href"),
                title = title.take(160),
                institution = CareerCardFieldExtractor.extractInstitutionFromTitle(title) ?: "İŞKUR e-Şube",
                city = CareerCityFilter.extractCityOrNull(title, "", href) ?: "Türkiye",
                url = href,
                isPublicSector = norm.contains("kamu") || norm.contains("belediye"),
                requiresKpss = kpss,
                isLotteryOrNoKpss = !kpss,
                deadlineText = CareerListingParser.deadlineDate(title) ?: "--",
                summary = "İŞKUR e-Şube açık iş ilanı"
            )
        }
        return out.take(60)
    }

    internal fun parseIupHtml(html: String, baseUrl: String): List<IupProgram> {
        val doc = Jsoup.parse(html, baseUrl)
        val out = ArrayList<IupProgram>()
        doc.select("table tr, .card, li").forEach { el ->
            val text = CareerTextCleaner.cleanTitle(el.text())
            val norm = CareerCategoryMapper.normalizeTurkish(text)
            if (text.length in 10..220 && (norm.contains("iup") || norm.contains("isgucu uyum"))) {
                val href = el.selectFirst("a[href]")?.absUrl("href").orEmpty().ifBlank { baseUrl }
                out += IupProgram(
                    id = shaShort(text),
                    title = text,
                    city = CareerCityFilter.extractCityOrNull(text, "", href) ?: "Türkiye",
                    url = href,
                    quotaText = CareerListingIntelligence.extractQuota(text) ?: "--"
                )
            }
        }
        return out.take(30)
    }

    internal fun parseIskurNewsHtml(html: String, baseUrl: String, label: String): List<IskurNews> {
        val doc = Jsoup.parse(html, baseUrl)
        val out = ArrayList<IskurNews>()
        doc.select("article a[href], .news-item a[href], .haber a[href], h3 a[href]").forEach { a ->
            val title = CareerTextCleaner.cleanTitle(a.text())
            val href = a.absUrl("href").trim()
            if (title.length < 12 || !href.startsWith("https://")) return@forEach
            val dateText = CareerListingParser.publicationDate(title) ?: "--"
            out += IskurNews(title = title.take(160), url = href, dateText = dateText, sourceLabel = label)
        }
        return out.take(25)
    }

    private fun shaShort(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(16)
}

object OsymWatchStore {
    const val KEY_LAST_OK = "osym_watch_last_ok"
    const val KEY_LAST_TRY = "osym_watch_last_try"
    const val KEY_SEEN_IDS = "osym_watch_seen_ids"
    const val KEY_NOTICES_JSON = "osym_watch_notices_v1"
    const val KEY_LAST_ERROR = "osym_watch_last_error"
    const val RESULT_URL = "https://sonuc.osym.gov.tr/hosgeldiniz.html"

    fun readState(prefs: SharedPreferences): ResultWatchPageState.Ready {
        val arr = runCatching { JSONArray(prefs.getString(KEY_NOTICES_JSON, "[]")) }.getOrDefault(JSONArray())
        val list = ArrayList<ResultNotice>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list += ResultNotice(
                id = o.optString("id"),
                title = o.optString("title"),
                url = o.optString("url"),
                isEkpss = o.optBoolean("ekpss", false),
                isResult = o.optBoolean("result", true),
                detectedAtMs = o.optLong("detectedAtMs", 0L),
                seen = o.optBoolean("seen", false)
            )
        }
        return ResultWatchPageState.Ready(
            lastTryMs = prefs.getLong(KEY_LAST_TRY, 0L),
            lastOkMs = prefs.getLong(KEY_LAST_OK, 0L),
            notices = list,
            errorNote = prefs.getString(KEY_LAST_ERROR, null)
        )
    }

    fun markAllSeen(prefs: SharedPreferences) {
        val current = readState(prefs)
        val arr = JSONArray()
        val seenIds = prefs.getStringSet(KEY_SEEN_IDS, emptySet()).orEmpty().toMutableSet()
        current.notices.forEach { n ->
            seenIds += n.id
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("title", n.title)
                    .put("url", n.url)
                    .put("ekpss", n.isEkpss)
                    .put("result", n.isResult)
                    .put("detectedAtMs", n.detectedAtMs)
                    .put("seen", true)
            )
        }
        prefs.edit()
            .putString(KEY_NOTICES_JSON, arr.toString())
            .putStringSet(KEY_SEEN_IDS, seenIds)
            .apply()
    }

    fun checkNow(context: Context): List<ResultNotice> {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("j", Context.MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()
        prefs.edit().putLong(KEY_LAST_TRY, nowMs).apply()

        val collected = ArrayList<ResultNotice>()
        var anyOk = false
        var lastError: String? = null
        val seenSet = prefs.getStringSet(KEY_SEEN_IDS, emptySet()).orEmpty().toMutableSet()

        try {
            val res = ConditionalHttpCache.getWithConditionalHeaders(
                context = app,
                cacheKey = "osym_sonuc_home",
                url = RESULT_URL,
                connectTimeoutMs = 8000,
                readTimeoutMs = 15000,
                extraHeaders = mapOf("Accept-Language" to "tr-TR,tr;q=0.9")
            )
            if (res.code == 304 || res.code in 200..299) {
                anyOk = true
                val doc = Jsoup.parse(res.body, RESULT_URL)
                doc.select("a[href], tr td, .duyuru, li").forEach { el ->
                    val txt = CareerTextCleaner.cleanTitle(el.text())
                    val norm = CareerCategoryMapper.normalizeTurkish(txt)
                    if (txt.length in 10..200 && (norm.contains("kpss") || norm.contains("ekpss") || norm.contains("yerlestirme") || norm.contains("sonuc"))) {
                        val href = (if (el.tagName() == "a") el else el.selectFirst("a[href]"))
                            ?.absUrl("href").orEmpty().ifBlank { RESULT_URL }
                        val id = MessageDigest.getInstance("SHA-256")
                            .digest("$txt|$href".toByteArray(Charsets.UTF_8))
                            .joinToString("") { "%02x".format(it) }.take(16)
                        collected += ResultNotice(
                            id = id,
                            title = txt,
                            url = href,
                            isEkpss = norm.contains("ekpss"),
                            isResult = true,
                            detectedAtMs = nowMs,
                            seen = id in seenSet
                        )
                    }
                }
            }
        } catch (e: Exception) {
            lastError = DiagnosticsSanitizer.maskReason(e.message ?: e.javaClass.simpleName)
        }

        // Also inspect KpssEngine live result announcements
        val kpssLive = runCatching { KpssEngine.fetchOsymLive(app, forceNewsRefresh = false) }.getOrNull()
        if (kpssLive != null && kpssLive.osymOk) {
            anyOk = true
            kpssLive.items.filter {
                val n = CareerCategoryMapper.normalizeTurkish(it.title)
                n.contains("sonuc") || n.contains("tercih") || n.contains("yerlestirme") || n.contains("ekpss") || n.contains("kpss")
            }.take(20).forEach { ann ->
                val id = ann.id
                val n = CareerCategoryMapper.normalizeTurkish(ann.title)
                collected += ResultNotice(
                    id = id,
                    title = ann.title,
                    url = ann.url,
                    isEkpss = n.contains("ekpss"),
                    isResult = n.contains("sonuc") || n.contains("yerlestirme"),
                    detectedAtMs = ann.publishedAtMs ?: nowMs,
                    seen = id in seenSet
                )
            }
        }

        val unique = collected.distinctBy { it.id }.take(30)
        val arr = JSONArray()
        unique.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("title", r.title)
                    .put("url", r.url)
                    .put("ekpss", r.isEkpss)
                    .put("result", r.isResult)
                    .put("detectedAtMs", r.detectedAtMs)
                    .put("seen", r.seen)
            )
        }
        val edit = prefs.edit().putString(KEY_NOTICES_JSON, arr.toString())
        if (anyOk) {
            edit.putLong(KEY_LAST_OK, nowMs).remove(KEY_LAST_ERROR)
        } else if (lastError != null) {
            edit.putString(KEY_LAST_ERROR, lastError)
        }
        edit.apply()
        return unique.filter { !it.seen }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DISMISS_NOTIFICATION) return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId >= 0) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(notificationId)
        }
    }

    companion object {
        const val ACTION_DISMISS_NOTIFICATION = "com.cem.jarvis.action.DISMISS_NOTIFICATION"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
    }
}

class IskurDailySyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        runCatching { CareerCourses.notifyNew(applicationContext, prefs) }
        val prevCount = IskurLiveClient.readSnapshot(prefs)?.jobs?.size ?: 0
        val snap = runCatching { IskurLiveClient.fetchLive(applicationContext) }.getOrNull()
            ?: return@withContext Result.retry()
        val delta = snap.jobs.size - prevCount
        if (delta > 0 && !CareerQuietHours.isQuietHours()) {
            CareerLocalSyncScheduler.showSimpleNotification(
                context = applicationContext,
                notificationId = 8102,
                title = "$delta yeni İŞKUR kamu işçi ilanı daha",
                text = "KPSS puanlı: ${snap.kpssJobsCount} · KPSS şartsız/kura: ${snap.noKpssOrLotteryCount}",
                targetPage = CareerTabMapper.TAB_LISTINGS,
                openUrl = null
            )
        }
        Result.success()
    }
}

class OsymWatchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val unseen = runCatching { OsymWatchStore.checkNow(applicationContext) }.getOrDefault(emptyList())
        if (unseen.isNotEmpty() && !CareerQuietHours.isQuietHours()) {
            val first = unseen.first()
            CareerLocalSyncScheduler.showSimpleNotification(
                context = applicationContext,
                notificationId = 8103,
                title = "ÖSYM yeni duyuru / sonuç (${unseen.size})",
                text = first.title,
                targetPage = CareerTabMapper.TAB_KPSS,
                openUrl = first.url
            )
        }
        Result.success()
    }
}

class ExamNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        CareerLocalStore.migrateFromPrefsIfNeeded(applicationContext, prefs)
        if (CareerQuietHours.isQuietHours()) return@withContext Result.success()

        val nowMs = System.currentTimeMillis()
        val todayKey = CareerLocalStore.dayKeyFromMillis(nowMs)
        val deadlineAlerts = CareerLocalStore.getListingsNeedingDeadlineReminder(applicationContext, nowMs)
        if (deadlineAlerts.isNotEmpty()) {
            val (topRow, remainingDays) = deadlineAlerts.first()
            val prefix = if (remainingDays == 0L) "Bugün son gün" else "Yarın son gün"
            CareerLocalSyncScheduler.showSimpleNotification(
                context = applicationContext,
                notificationId = 8104 + (topRow.id.hashCode() and 0xFF),
                title = "$prefix: ${topRow.title.take(60)}",
                text = "Başvurunuzu henüz tamamlamadıysanız resmî ilanı kontrol edin.",
                targetPage = CareerTabMapper.TAB_APPLICATIONS,
                openUrl = topRow.url
            )
            deadlineAlerts.forEach { (row, _) ->
                CareerLocalStore.markRemindedDay(applicationContext, row.id, todayKey)
            }
        }

        // Tracked KPSS exams starting today / tomorrow
        val watchItems = KpssWatchlistStore.read(prefs)
        val remindedWatchKey = "aries_exam_watch_reminded_day"
        if (prefs.getInt(remindedWatchKey, 0) != todayKey) {
            val dueSoon = watchItems.filter { item ->
                val ev = item.eventAtMs ?: return@filter false
                item.hasReminder && ev >= nowMs - TimeUnit.HOURS.toMillis(12) &&
                    CareerLocalStore.daysRemainingBetweenKeys(todayKey, CareerLocalStore.dayKeyFromMillis(ev)) in 0L..1L
            }
            if (dueSoon.isNotEmpty()) {
                val top = dueSoon.first()
                val daysLeft = CareerLocalStore.daysRemainingBetweenKeys(
                    todayKey,
                    CareerLocalStore.dayKeyFromMillis(top.eventAtMs!!)
                )
                val prefix = if (daysLeft == 0L) "Bugün sınav / tarih günü" else "Yarın sınav / son gün"
                CareerLocalSyncScheduler.showSimpleNotification(
                    context = applicationContext,
                    notificationId = 8105,
                    title = "$prefix: ${top.title.take(56)}",
                    text = "Takip ettiğiniz ÖSYM / KPSS duyurusu için hatırlatma.",
                    targetPage = CareerTabMapper.TAB_KPSS,
                    openUrl = top.url
                )
                prefs.edit().putInt(remindedWatchKey, todayKey).apply()
            }
        }
        Result.success()
    }
}

object CareerLocalSyncScheduler {
    const val CHANNEL_ID = "aries_career_local_sync"
    private const val WORK_ISKUR = "aries_iskur_sync_2h"
    private const val WORK_OSYM = "aries_osym_watch_2h"
    private const val WORK_EXAM = "aries_exam_reminders_2h"

    fun scheduleAll(context: Context) {
        val app = context.applicationContext
        val wm = WorkManager.getInstance(app)
        val netConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val localConstraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val iskurReq = PeriodicWorkRequestBuilder<IskurDailySyncWorker>(2, TimeUnit.HOURS)
            .setConstraints(netConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        val osymReq = PeriodicWorkRequestBuilder<OsymWatchWorker>(2, TimeUnit.HOURS)
            .setConstraints(netConstraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        val examReq = PeriodicWorkRequestBuilder<ExamNotificationWorker>(2, TimeUnit.HOURS)
            .setConstraints(localConstraints)
            .build()

        wm.enqueueUniquePeriodicWork(WORK_ISKUR, ExistingPeriodicWorkPolicy.KEEP, iskurReq)
        wm.enqueueUniquePeriodicWork(WORK_OSYM, ExistingPeriodicWorkPolicy.KEEP, osymReq)
        wm.enqueueUniquePeriodicWork(WORK_EXAM, ExistingPeriodicWorkPolicy.KEEP, examReq)
    }

    fun triggerImmediateSync(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        wm.enqueue(OneTimeWorkRequestBuilder<IskurDailySyncWorker>().setConstraints(net).build())
        wm.enqueue(OneTimeWorkRequestBuilder<OsymWatchWorker>().setConstraints(net).build())
    }

    fun notifyDiffEvents(context: Context, diffs: List<ContentDiffEvent>) {
        if (diffs.isEmpty() || CareerQuietHours.isQuietHours()) return
        val first = diffs.first()
        showSimpleNotification(
            context = context,
            notificationId = 8120 + (first.id.hashCode() and 0x3F),
            title = "${first.eventType} ${first.title.take(55)}",
            text = "${first.detail} (${diffs.size} değişiklik)",
            targetPage = CareerTabMapper.TAB_LISTINGS,
            openUrl = first.url
        )
    }

    internal fun showSimpleNotification(
        context: Context,
        notificationId: Int,
        title: String,
        text: String,
        targetPage: Int,
        openUrl: String?
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Aries İlan, ÖSYM ve İŞKUR Uyarıları",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val launchIntent = Intent(context, CareerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("legacy_tab", targetPage)
            if (!openUrl.isNullOrBlank()) putExtra("notification_url", openUrl)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentPi = PendingIntent.getActivity(context, notificationId, launchIntent, piFlags)

        val dismissIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DISMISS_NOTIFICATION
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPi = PendingIntent.getBroadcast(context, notificationId + 10_000, dismissIntent, piFlags)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .addAction(0, "Kapat", dismissPi)
        nm.notify(notificationId, builder.build())
    }
}
