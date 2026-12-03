package com.cem.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class NewsTab(val index: Int, val prefKey: String, val label: String) {
    GENERAL(0, "aries_news_cache_v1_general", "Genel Haberler"),
    CAREER(1, "aries_news_cache_v1_career", "İş ve Kariyer Haberleri"),
    SPORTS(2, "aries_news_cache_v1_sports", "Spor / Futbol");

    companion object {
        fun fromIndex(index: Int): NewsTab = when (index) {
            1 -> CAREER
            2 -> SPORTS
            else -> GENERAL
        }
    }
}

data class NewsFeedSource(
    val id: String,
    val name: String,
    val url: String,
    val tab: NewsTab,
    val disabled: Boolean = false,
    val disabledReason: String = ""
)

data class NewsItem(
    val title: String,
    val url: String,
    val source: String,
    val publishedAtMs: Long?,
    val summary: String = "",
    val category: String = ""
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
        "d MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss z"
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

    private val trMonths = mapOf(
        "ocak" to 1, "oca" to 1,
        "şubat" to 2, "subat" to 2, "şub" to 2, "sub" to 2,
        "mart" to 3, "mar" to 3,
        "nisan" to 4, "nis" to 4,
        "mayıs" to 5, "mayis" to 5, "may" to 5,
        "haziran" to 6, "haz" to 6,
        "temmuz" to 7, "tem" to 7,
        "ağustos" to 8, "agustos" to 8, "ağu" to 8, "agu" to 8,
        "eylül" to 9, "eylul" to 9, "eyl" to 9,
        "ekim" to 10, "eki" to 10,
        "kasım" to 11, "kasim" to 11, "kas" to 11,
        "aralık" to 12, "aralik" to 12, "ara" to 12
    )

    private val trDateRegex = Regex(
        """\b(\d{1,2})\s+([A-Za-zÇĞİÖŞÜçğıöşü]+)\s+(\d{4})(?:\s+(\d{1,2}):(\d{2}))?\b"""
    )

    private val numericTrDateRegex = Regex(
        """\b(\d{2})[./-](\d{2})[./-](\d{4})(?:\s+(\d{2}):(\d{2}))?\b"""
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

        for (pattern in listOf("dd.MM.yyyy HH:mm", "dd.MM.yyyy", "dd/MM/yyyy HH:mm", "dd/MM/yyyy")) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, trLocale).apply {
                    timeZone = istanbulTz
                    isLenient = false
                }.parse(clean)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }

        val trMatch = trDateRegex.find(clean)
        if (trMatch != null) {
            val day = trMatch.groupValues[1].toIntOrNull()
            val monthKey = trMatch.groupValues[2].lowercase(trLocale)
            val month = trMonths[monthKey]
            val year = trMatch.groupValues[3].toIntOrNull()
            val hour = trMatch.groupValues[4].toIntOrNull() ?: 12
            val minute = trMatch.groupValues[5].toIntOrNull() ?: 0
            if (day != null && month != null && year != null && day in 1..31 && year in 2000..2100) {
                return Calendar.getInstance(istanbulTz, trLocale).apply {
                    set(year, month - 1, day, hour.coerceIn(0, 23), minute.coerceIn(0, 59), 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
        }
        return null
    }

    fun extractEmbeddedDateMs(text: String?): Long? {
        val clean = text?.trim().orEmpty()
        if (clean.isBlank()) return null
        val numMatch = numericTrDateRegex.find(clean)
        if (numMatch != null) {
            parseToEpochMs(numMatch.value.replace('/', '.').replace('-', '.'))?.let { return it }
        }
        val trMatch = trDateRegex.find(clean)
        if (trMatch != null) {
            parseToEpochMs(trMatch.value)?.let { return it }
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

    private val garbageExact = setOf(
        "duyurudetay", "duyuru detay", "kurumsal kimlik", "tüm duyurular",
        "tum duyurular", "detay", "devamı", "devamını oku", "ana sayfa",
        "anasayfa", "iletişim", "iletisim", "hakkımızda", "hakkimizda",
        "mevzuat", "kvkk", "çerez politikası", "sss", "menü", "menu", "tümü",
        "duyurular", "sıkça sorulan sorular", "sikca sorulan sorular",
        "personel durumu", "işgücü istemi detayı", "isgucu istemi detayi",
        "kariyer ve staj"
    )

    private val staticPagePhrases = listOf(
        "personel durumu", "isgucu istemi detayi", "kariyer ve staj",
        "sikca sorulan sorular", "sikca sorulan", "hakkimizda",
        "kurumsal kimlik", "duyurudetay", "cerez politikasi",
        "gizlilik politikasi", "kullanim kosullari", "kvkk aydinlatma"
    )

    private val staticExactOrStandalone = setOf(
        "duyurular", "iletisim", "mevzuat", "hakkimizda", "sss",
        "personel durumu", "isgucu istemi detayi", "kariyer ve staj",
        "sikca sorulan sorular"
    )

    private val strictKpssRegexes: List<Regex> = listOf(
        "kpss", "osym", "dmp", "memur", "memurlar", "memuru", "memurluga",
        "kamu personeli", "kamu personel", "kamu personel alimi",
        "personel alimi", "memur alimi", "isci alimi", "surekli isci alimi",
        "sozlesmeli personel", "sozlesmeli alim", "iskur",
        "atama", "atamalar", "atamasi", "atamalari", "atama karari",
        "tercih kilavuzu", "kpss tercih", "kpss puan", "merkezi yerlestirme",
        "osym takvimi", "sinav takvimi"
    ).map { term ->
        Regex("(?<![a-z0-9])${Regex.escape(term)}(?![a-z0-9])")
    }

    private val sportsStrictRegexes: List<Regex> = listOf(
        "futbol", "super lig", "sampiyonlar ligi", "avrupa ligi", "konferans ligi",
        "ziraat turkiye kupasi", "turkiye kupasi", "galatasaray", "fenerbahce",
        "besiktas", "trabzonspor", "basaksehir", "samsunspor", "eyupspor",
        "goztepe", "konyaspor", "antalyaspor", "kayserispor", "kasimpasa",
        "teknik direktor", "hakem", "kirmizi kart", "sari kart", "penalti",
        "ofsayt", "mac sonucu", "mac ozeti", "maci kazandi", "derbi",
        "basketbol", "voleybol", "hentbol", "tenis", "formula 1",
        "olimpiyat", "milli takim", "a milli", "puan durumu", "fikstur", "spor"
    ).map { term ->
        Regex("(?<![a-z0-9])${Regex.escape(term)}(?![a-z0-9])")
    }

    private val economyRegexes: List<Regex> = listOf(
        "ekonomi", "borsa", "bist", "dolar", "euro", "sterlin", "altin",
        "tcmb", "merkez bankasi", "faiz", "enflasyon", "piyasa", "hisse", "ihracat",
        "ithalat", "butce", "vergi", "asgari ucret", "sgk", "emekli"
    ).map { term ->
        Regex("(?<![a-z0-9])${Regex.escape(term)}(?![a-z0-9])")
    }

    fun parseFeedXml(xml: String, defaultSourceName: String): List<NewsItem> {
        val trimmed = xml.trim().removePrefix("\uFEFF")
        if (trimmed.isBlank()) return emptyList()

        val pullParsed = parseWithXmlPullParser(trimmed, defaultSourceName)
        if (pullParsed != null) return pullParsed

        return parseWithJsoupFallback(trimmed, defaultSourceName)
    }

    private fun parseWithXmlPullParser(xml: String, defaultSourceName: String): List<NewsItem>? {
        return try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            val items = ArrayList<NewsItem>()
            var event = parser.eventType
            var inItem = false
            var inAtomEntry = false
            var rawTitle = ""
            var rawLink = ""
            var rawGuid = ""
            var rawSource = ""
            var rawDate = ""
            var rawDesc = ""
            var rawCategory = ""

            fun resetCurrent() {
                rawTitle = ""
                rawLink = ""
                rawGuid = ""
                rawSource = ""
                rawDate = ""
                rawDesc = ""
                rawCategory = ""
            }

            fun finalizeCurrent() {
                val chosenLink = rawLink.ifBlank { rawGuid }
                val sourceText = stripHtml(rawSource).ifBlank { defaultSourceName }
                val cleanTitle = cleanHeadline(stripHtml(rawTitle), sourceText)
                val safeUrl = canonicalHttpsUrl(chosenLink) ?: return
                if (cleanTitle.isBlank() || isGarbageHeadline(cleanTitle)) return
                val cleanSummary = cleanSummary(stripHtml(rawDesc), cleanTitle, sourceText)
                val category = inferCategory(
                    tab = NewsTab.GENERAL,
                    title = cleanTitle,
                    summary = cleanSummary,
                    rawCategory = stripHtml(rawCategory)
                )
                items.add(
                    NewsItem(
                        title = cleanTitle,
                        url = safeUrl,
                        source = sourceText.ifBlank { defaultSourceName },
                        publishedAtMs = NewsDateParser.parseToEpochMs(rawDate),
                        summary = cleanSummary,
                        category = category
                    )
                )
            }

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = localTagName(parser.name)
                        when {
                            tag == "item" -> {
                                inItem = true
                                resetCurrent()
                            }
                            tag == "entry" && !inItem -> {
                                inAtomEntry = true
                                resetCurrent()
                            }
                            inItem || inAtomEntry -> {
                                when (tag) {
                                    "title" -> rawTitle = readTagText(parser)
                                    "link" -> {
                                        val href = parser.getAttributeValue(null, "href")?.trim().orEmpty()
                                        val text = readTagText(parser)
                                        val candidate = href.ifBlank { text }
                                        if (rawLink.isBlank() && candidate.isNotBlank()) {
                                            rawLink = candidate
                                        }
                                    }
                                    "guid", "id" -> {
                                        val g = readTagText(parser)
                                        if (rawGuid.isBlank() && g.startsWith("http", ignoreCase = true)) {
                                            rawGuid = g
                                        }
                                    }
                                    "source" -> {
                                        val s = readTagText(parser)
                                        if (rawSource.isBlank() && s.isNotBlank()) rawSource = s
                                    }
                                    "pubdate", "date", "published", "updated" -> {
                                        val d = readTagText(parser)
                                        if (rawDate.isBlank() && d.isNotBlank()) rawDate = d
                                    }
                                    "description", "summary", "encoded", "content" -> {
                                        val desc = readTagText(parser)
                                        if (rawDesc.isBlank() && desc.isNotBlank()) rawDesc = desc
                                    }
                                    "category" -> {
                                        val c = parser.getAttributeValue(null, "term")?.trim().orEmpty()
                                            .ifBlank { readTagText(parser) }
                                        if (rawCategory.isBlank() && c.isNotBlank()) rawCategory = c
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = localTagName(parser.name)
                        if (tag == "item" && inItem) {
                            finalizeCurrent()
                            inItem = false
                        } else if (tag == "entry" && inAtomEntry) {
                            finalizeCurrent()
                            inAtomEntry = false
                        }
                    }
                }
                event = parser.next()
            }
            items
        } catch (_: Throwable) {
            null
        }
    }

    private fun readTagText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> sb.append(parser.text.orEmpty())
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return sb.toString().trim()
    }

    private fun localTagName(name: String?): String =
        name.orEmpty().substringAfter(':').lowercase(Locale.ROOT)

    private fun parseWithJsoupFallback(xml: String, defaultSourceName: String): List<NewsItem> {
        return runCatching {
            val doc = Jsoup.parse(xml, "", Parser.xmlParser())
            val out = ArrayList<NewsItem>()
            val rssItems = doc.select("item")
            for (el in rssItems) {
                val titleRaw = el.selectFirst("title")?.text().orEmpty()
                val linkRaw = el.selectFirst("link")?.text().orEmpty()
                    .ifBlank { el.selectFirst("guid")?.text().orEmpty() }
                val sourceRaw = el.selectFirst("source")?.text().orEmpty().ifBlank { defaultSourceName }
                val dateRaw = el.selectFirst("pubDate")?.text().orEmpty()
                    .ifBlank { el.selectFirst("dc|date, date")?.text().orEmpty() }
                    .ifBlank { el.selectFirst("updated")?.text().orEmpty() }
                val descRaw = el.selectFirst("description")?.text().orEmpty()
                    .ifBlank { el.selectFirst("summary")?.text().orEmpty() }
                val catRaw = el.selectFirst("category")?.text().orEmpty()

                val cleanTitle = cleanHeadline(stripHtml(titleRaw), sourceRaw)
                val safeUrl = canonicalHttpsUrl(linkRaw) ?: continue
                if (cleanTitle.isBlank() || isGarbageHeadline(cleanTitle)) continue
                val cleanSummary = cleanSummary(stripHtml(descRaw), cleanTitle, sourceRaw)
                out.add(
                    NewsItem(
                        title = cleanTitle,
                        url = safeUrl,
                        source = sourceRaw,
                        publishedAtMs = NewsDateParser.parseToEpochMs(dateRaw),
                        summary = cleanSummary,
                        category = inferCategory(NewsTab.GENERAL, cleanTitle, cleanSummary, catRaw)
                    )
                )
            }
            if (out.isEmpty()) {
                for (el in doc.select("entry")) {
                    val titleRaw = el.selectFirst("title")?.text().orEmpty()
                    val linkEl = el.selectFirst("link")
                    val linkRaw = linkEl?.attr("href").orEmpty().ifBlank { linkEl?.text().orEmpty() }
                    val sourceRaw = el.selectFirst("source")?.text().orEmpty().ifBlank { defaultSourceName }
                    val dateRaw = el.selectFirst("published")?.text().orEmpty()
                        .ifBlank { el.selectFirst("updated")?.text().orEmpty() }
                    val descRaw = el.selectFirst("summary")?.text().orEmpty()
                        .ifBlank { el.selectFirst("content")?.text().orEmpty() }
                    val catRaw = el.selectFirst("category")?.attr("term").orEmpty()

                    val cleanTitle = cleanHeadline(stripHtml(titleRaw), sourceRaw)
                    val safeUrl = canonicalHttpsUrl(linkRaw) ?: continue
                    if (cleanTitle.isBlank() || isGarbageHeadline(cleanTitle)) continue
                    val cleanSummary = cleanSummary(stripHtml(descRaw), cleanTitle, sourceRaw)
                    out.add(
                        NewsItem(
                            title = cleanTitle,
                            url = safeUrl,
                            source = sourceRaw,
                            publishedAtMs = NewsDateParser.parseToEpochMs(dateRaw),
                            summary = cleanSummary,
                            category = inferCategory(NewsTab.GENERAL, cleanTitle, cleanSummary, catRaw)
                        )
                    )
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    internal fun stripHtml(value: String): String {
        if (value.isBlank()) return ""
        val parsed = runCatching {
            val docText = Jsoup.parse(value).text()
            Parser.unescapeEntities(docText, false)
        }.getOrElse { value }
        return parsed
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun normalizeForMatch(value: String): String = value
        .replace('İ', 'i')
        .replace('I', 'ı')
        .lowercase(trLocale)
        .replace('ı', 'i')
        .replace('ş', 's')
        .replace('ğ', 'g')
        .replace('ü', 'u')
        .replace('ö', 'o')
        .replace('ç', 'c')
        .replace(Regex("\\s+"), " ")
        .trim()

    internal fun firstSentence(text: String): String {
        val clean = text.trim()
        if (clean.isBlank()) return ""
        return clean.split(Regex("(?<=[.!?])\\s+|\\n+"), limit = 2)
            .firstOrNull()
            .orEmpty()
            .trim()
    }

    internal fun isStaticInstitutionOrTable(title: String, summary: String = ""): Boolean {
        val cleanTitle = title.trim()
        val cleanSummary = summary.trim()
        if ('|' in cleanTitle || '|' in cleanSummary) return true
        if ("---" in cleanTitle || "---" in cleanSummary) return true

        val normTitle = normalizeForMatch(cleanTitle)
        if (normTitle in staticExactOrStandalone) return true
        val normTitleAndFirst = normalizeForMatch("$cleanTitle ${firstSentence(cleanSummary)}")
        if (staticPagePhrases.any { it in normTitleAndFirst }) return true
        if (normTitle.endsWith(" duyurular") || normTitle.endsWith(" iletisim") || normTitle.endsWith(" mevzuat")) {
            return true
        }
        return false
    }

    internal fun isGarbageHeadline(title: String): Boolean {
        val clean = title.trim()
        if (clean.length < 12) return true
        if (clean.startsWith("#") || clean.contains("###")) return true
        if ('|' in clean || "---" in clean) return true
        val lower = clean.lowercase(trLocale)
        if (lower in garbageExact) return true
        val norm = normalizeForMatch(clean)
        if (norm in staticExactOrStandalone) return true
        if (staticPagePhrases.any { it in norm }) return true
        if (lower.startsWith("duyurudetay") || lower.startsWith("kurumsal kimlik")) return true
        val alphaNumCount = clean.count { it.isLetterOrDigit() }
        val nonWsCount = clean.count { !it.isWhitespace() }
        if (nonWsCount == 0 || alphaNumCount * 2 < nonWsCount) return true
        return false
    }

    internal fun isSportsContent(title: String, summary: String = "", rawCategory: String = ""): Boolean {
        val leadNorm = normalizeForMatch("$title ${firstSentence(summary)} $rawCategory")
        if (leadNorm.isBlank()) return false
        return sportsStrictRegexes.any { it.containsMatchIn(leadNorm) }
    }

    internal fun matchesStrictKpssKamu(title: String, summary: String = ""): Boolean {
        val leadNorm = normalizeForMatch("$title ${firstSentence(summary)}")
        if (leadNorm.isBlank()) return false
        return strictKpssRegexes.any { it.containsMatchIn(leadNorm) }
    }

    internal fun inferCategory(
        tab: NewsTab,
        title: String,
        summary: String = "",
        rawCategory: String = ""
    ): String {
        if (tab == NewsTab.SPORTS || isSportsContent(title, summary, rawCategory)) {
            val hay = normalizeForMatch("$title $summary $rawCategory")
            return if ("super lig" in hay || "futbol" in hay || "gol" in hay || "mac" in hay || "derbi" in hay ||
                "galatasaray" in hay || "fenerbahce" in hay || "besiktas" in hay || "trabzonspor" in hay
            ) {
                "Futbol"
            } else {
                "Spor"
            }
        }
        if (tab == NewsTab.CAREER || matchesStrictKpssKamu(title, summary)) return "KPSS & Kamu"
        val hay = normalizeForMatch("$title ${firstSentence(summary)} $rawCategory")
        if (economyRegexes.any { it.containsMatchIn(hay) }) return "Ekonomi"
        return "Gündem"
    }

    internal fun isCareerRelevant(item: NewsItem): Boolean {
        if (isStaticInstitutionOrTable(item.title, item.summary)) return false
        if (isSportsContent(item.title, item.summary)) return false
        return matchesStrictKpssKamu(item.title, item.summary)
    }

    internal fun isWithinDays(
        publishedAtMs: Long?,
        nowMs: Long = System.currentTimeMillis(),
        maxDays: Int = 30
    ): Boolean {
        if (publishedAtMs == null || publishedAtMs <= 0L) return true
        val maxAgeMs = maxDays.toLong() * 24L * 60L * 60L * 1000L
        val age = nowMs - publishedAtMs
        return age <= maxAgeMs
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
        if (trimmed.isBlank()) return null
        val upgraded = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.substring(7)
            else -> return null
        }
        val uri = runCatching { URI(upgraded) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return null
        return upgraded.substringBefore("#")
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
            if (isGarbageHeadline(item.title)) continue
            val urlKey = normalizedUrlKey(item.url)
            val titleKey = normalizedTitleKey(item.title)
            if (urlKey.isBlank() || titleKey.isBlank()) continue
            if (!seenUrls.add(urlKey)) continue

            val existingIdx = seenTitles[titleKey]
            if (existingIdx != null) {
                val existing = output[existingIdx]
                val betterSummary = existing.summary.isBlank() && item.summary.isNotBlank()
                val betterDate = existing.publishedAtMs == null && item.publishedAtMs != null
                val betterCat = existing.category.isBlank() && item.category.isNotBlank()
                if (betterDate || betterSummary || betterCat) {
                    output[existingIdx] = existing.copy(
                        publishedAtMs = existing.publishedAtMs ?: item.publishedAtMs,
                        summary = existing.summary.ifBlank { item.summary },
                        category = existing.category.ifBlank { item.category }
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
        const val AUTO_REFRESH_INTERVAL_MS = ConditionalHttpCache.AUTO_REFRESH_STALE_MS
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
                    .put("category", item.category)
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
            val title = NewsFeedParser.stripHtml(o.optString("title"))
            val url = NewsFeedParser.canonicalHttpsUrl(o.optString("url")) ?: continue
            val ts = if (o.has("publishedAtMs") && !o.isNull("publishedAtMs")) {
                o.optLong("publishedAtMs", 0L).takeIf { it > 0L }
            } else null
            if (ts == null) continue
            val summary = NewsFeedParser.stripHtml(o.optString("summary", ""))
            if (title.isBlank() || NewsFeedParser.isGarbageHeadline(title) || NewsFeedParser.isStaticInstitutionOrTable(title, summary)) {
                continue
            }
            val source = o.optString("source", "--")
            val category = NewsFeedParser.inferCategory(NewsTab.GENERAL, title, summary)
            out.add(
                NewsItem(
                    title = title,
                    url = url,
                    source = source,
                    publishedAtMs = ts,
                    summary = summary,
                    category = category
                )
            )
        }
        out
    }.getOrDefault(emptyList())
}

object NewsEngine {
    const val CAREER_NEWS_MAX_AGE_DAYS = 30

    val generalSources = listOf(
        NewsFeedSource(
            id = "trt_gundem",
            name = "TRT Haber",
            url = "https://www.trthaber.com/sondakika.rss",
            tab = NewsTab.GENERAL
        ),
        NewsFeedSource(
            id = "ntv_turkiye",
            name = "NTV",
            url = "https://www.ntv.com.tr/turkiye.rss",
            tab = NewsTab.GENERAL
        ),
        NewsFeedSource(
            id = "bbc_tr",
            name = "BBC Türkçe",
            url = "https://feeds.bbci.co.uk/turkce/rss.xml",
            tab = NewsTab.GENERAL
        ),
        NewsFeedSource(
            id = "aa_guncel",
            name = "Anadolu Ajansı",
            url = "https://www.aa.com.tr/tr/rss/default?cat=guncel",
            tab = NewsTab.GENERAL
        )
    )

    val careerSources = listOf(
        NewsFeedSource(
            id = "trt_career",
            name = "TRT Haber · Son Dakika (Kamu)",
            url = "https://www.trthaber.com/sondakika.rss",
            tab = NewsTab.CAREER
        ),
        NewsFeedSource(
            id = "trt_egitim_career",
            name = "TRT Haber · Eğitim & Sınav",
            url = "https://www.trthaber.com/egitim_articles.rss",
            tab = NewsTab.CAREER
        ),
        NewsFeedSource(
            id = "trt_turkiye_career",
            name = "TRT Haber · Türkiye (Kamu)",
            url = "https://www.trthaber.com/turkiye_articles.rss",
            tab = NewsTab.CAREER
        ),
        NewsFeedSource(
            id = "aa_career",
            name = "AA · Kamu & KPSS",
            url = "https://www.aa.com.tr/tr/rss/default?cat=guncel",
            tab = NewsTab.CAREER
        ),
        NewsFeedSource(
            id = "ntv_career",
            name = "NTV · Türkiye & İstihdam",
            url = "https://www.ntv.com.tr/turkiye.rss",
            tab = NewsTab.CAREER,
            disabled = true,
            disabledReason = "Devre dışı · HTTP 403 / 0 öğe nedeniyle kapatıldı"
        )
    )

    val sportsSources = listOf(
        NewsFeedSource(
            id = "trt_spor",
            name = "TRT Haber · Spor",
            url = "https://www.trthaber.com/spor_articles.rss",
            tab = NewsTab.SPORTS
        ),
        NewsFeedSource(
            id = "aa_spor",
            name = "Anadolu Ajansı · Spor",
            url = "https://www.aa.com.tr/tr/rss/default?cat=spor",
            tab = NewsTab.SPORTS
        )
    )

    private val inFlightTabs = ConcurrentHashMap<NewsTab, Boolean>()
    private val fetchExecutor = Executors.newFixedThreadPool(4)

    fun sourcesFor(tab: NewsTab): List<NewsFeedSource> = when (tab) {
        NewsTab.GENERAL -> generalSources
        NewsTab.CAREER -> careerSources
        NewsTab.SPORTS -> sportsSources
    }

    fun readCached(context: Context, tab: NewsTab): NewsLoadResult {
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val cache = NewsCacheStore(prefs)
        val rawCached = cache.readTabItems(tab).filterTabItems(tab)
        val cached = mergeCareerLocalAnnouncements(prefs, tab, rawCached).filterTabItems(tab)
        val updated = cache.tabLastUpdatedMs(tab)
        return NewsLoadResult(
            tab = tab,
            items = NewsFeedParser.sortAndDeduplicate(cached),
            updatedAtMs = updated,
            fromCache = true,
            isStaleOrOffline = updated <= 0L || (System.currentTimeMillis() - updated) >= NewsCacheStore.AUTO_REFRESH_INTERVAL_MS,
            failedSources = 0,
            totalSources = sourcesFor(tab).size
        )
    }

    private fun List<NewsItem>.filterTabItems(tab: NewsTab): List<NewsItem> = when (tab) {
        NewsTab.GENERAL -> filter {
            it.publishedAtMs != null && it.publishedAtMs > 0L &&
                !NewsFeedParser.isStaticInstitutionOrTable(it.title, it.summary) &&
                !NewsFeedParser.isSportsContent(it.title, it.summary, it.category)
        }.map { it.copy(category = NewsFeedParser.inferCategory(NewsTab.GENERAL, it.title, it.summary)) }
        NewsTab.CAREER -> filter {
            it.publishedAtMs != null && it.publishedAtMs > 0L &&
                !NewsFeedParser.isStaticInstitutionOrTable(it.title, it.summary) &&
                !NewsFeedParser.isSportsContent(it.title, it.summary, it.category) &&
                NewsFeedParser.isCareerRelevant(it) &&
                !isDirectJobPosting(it)
        }.map { it.copy(category = "KPSS & Kamu") }
        NewsTab.SPORTS -> filter {
            it.publishedAtMs != null && it.publishedAtMs > 0L &&
                !NewsFeedParser.isStaticInstitutionOrTable(it.title, it.summary)
        }.map { it.copy(category = NewsFeedParser.inferCategory(NewsTab.SPORTS, it.title, it.summary)) }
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
            val allSources = sourcesFor(tab)
            val activeSources = allSources.filterNot { it.disabled }
            allSources.filter { it.disabled }.forEach { disabledSrc ->
                AppDiagnostics.recordDisabled(
                    app,
                    "Haberler",
                    disabledSrc.name,
                    disabledSrc.disabledReason.ifBlank { "Devre dışı" }
                )
            }
            val tasks = activeSources.map { source ->
                Callable<Pair<List<NewsItem>, String?>> {
                    fetchSingleSource(app, cache, source)
                }
            }
            val collected = ArrayList<NewsItem>()
            var failures = 0
            var firstError: String? = null

            val futures = if (tasks.isEmpty()) emptyList() else fetchExecutor.invokeAll(tasks, 25, TimeUnit.SECONDS)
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

            if (merged.isNotEmpty() && (tab == NewsTab.CAREER || failures < activeSources.size.coerceAtLeast(1))) {
                cache.saveTabItems(tab, merged)
                return NewsLoadResult(
                    tab = tab,
                    items = merged,
                    updatedAtMs = cache.tabLastUpdatedMs(tab),
                    fromCache = false,
                    isStaleOrOffline = failures > 0,
                    failedSources = failures,
                    totalSources = activeSources.size,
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
                    totalSources = activeSources.size,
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
                    totalSources = activeSources.size,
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
        if (source.disabled) return Pair(emptyList(), null)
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
                val now = System.currentTimeMillis()
                val datedClean = parsed.filter {
                    it.publishedAtMs != null && it.publishedAtMs > 0L &&
                        !NewsFeedParser.isStaticInstitutionOrTable(it.title, it.summary)
                }
                val filtered = when (source.tab) {
                    NewsTab.CAREER -> datedClean
                        .filterNot(::isDirectJobPosting)
                        .filter { NewsFeedParser.isCareerRelevant(it) }
                        .filter { NewsFeedParser.isWithinDays(it.publishedAtMs, now, CAREER_NEWS_MAX_AGE_DAYS) }
                        .map { it.copy(category = "KPSS & Kamu") }
                    NewsTab.SPORTS -> datedClean.map {
                        it.copy(category = NewsFeedParser.inferCategory(NewsTab.SPORTS, it.title, it.summary))
                    }
                    NewsTab.GENERAL -> datedClean
                        .filterNot { NewsFeedParser.isSportsContent(it.title, it.summary, it.category) }
                        .map {
                            it.copy(category = NewsFeedParser.inferCategory(NewsTab.GENERAL, it.title, it.summary))
                        }
                }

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

    internal fun mergeCareerLocalAnnouncements(
        prefs: SharedPreferences,
        tab: NewsTab,
        base: List<NewsItem>,
        nowMs: Long = System.currentTimeMillis()
    ): List<NewsItem> {
        if (tab != NewsTab.CAREER) return base
        val merged = ArrayList<NewsItem>(base.filter {
            it.publishedAtMs != null && it.publishedAtMs > 0L &&
                NewsFeedParser.isWithinDays(it.publishedAtMs, nowMs, CAREER_NEWS_MAX_AGE_DAYS) &&
                !NewsFeedParser.isGarbageHeadline(it.title) &&
                !NewsFeedParser.isStaticInstitutionOrTable(it.title, it.summary) &&
                NewsFeedParser.isCareerRelevant(it)
        })
        for (prefKey in listOf("career_news_items", "career_monitor_results")) {
            val raw = prefs.getString(prefKey, "[]").orEmpty()
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: continue
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = NewsFeedParser.stripHtml(obj.optString("title"))
                val url = NewsFeedParser.canonicalHttpsUrl(obj.optString("url")) ?: continue
                val snippet = NewsFeedParser.stripHtml(obj.optString("snippet"))
                if (title.isBlank() || NewsFeedParser.isGarbageHeadline(title) ||
                    NewsFeedParser.isStaticInstitutionOrTable(title, snippet)
                ) continue
                if (NewsFeedParser.isSportsContent(title, snippet)) continue
                val classification = CareerContentClassifier.classify(title, snippet, url)
                if (classification.isJobListing) continue

                val candidateItem = NewsItem(
                    title = title,
                    url = url,
                    source = obj.optString("source").ifBlank { classification.label },
                    publishedAtMs = null,
                    summary = snippet,
                    category = "KPSS & Kamu"
                )
                if (!NewsFeedParser.isCareerRelevant(candidateItem)) continue

                val embeddedTs = NewsDateParser.extractEmbeddedDateMs("$title $snippet")
                val publishedObjTs = obj.optLong("publishedAtMs", 0L).takeIf { it > 0L }
                    ?: NewsDateParser.parseToEpochMs(obj.optString("publishedAt"))
                val effectiveTs = publishedObjTs ?: embeddedTs ?: continue

                if (!NewsFeedParser.isWithinDays(effectiveTs, nowMs, CAREER_NEWS_MAX_AGE_DAYS)) continue

                merged.add(
                    candidateItem.copy(
                        publishedAtMs = effectiveTs,
                        summary = snippet.take(200)
                    )
                )
            }
        }

        // ÖSYM / KPSS önbelleğindeki tarihli resmî duyuruları da KPSS & Kamu sekmesine ekle
        val kpssRaw = prefs.getString("kpss_cache_v1", null)
        if (!kpssRaw.isNullOrBlank()) {
            val kpssArr = runCatching { JSONObject(kpssRaw).optJSONArray("items") }.getOrNull()
            if (kpssArr != null) {
                for (i in 0 until kpssArr.length()) {
                    val o = kpssArr.optJSONObject(i) ?: continue
                    val title = NewsFeedParser.stripHtml(o.optString("title"))
                    val url = NewsFeedParser.canonicalHttpsUrl(o.optString("url")) ?: continue
                    val ts = o.optLong("publishedAtMs", 0L).takeIf { it > 0L } ?: continue
                    if (title.isBlank() || NewsFeedParser.isGarbageHeadline(title)) continue
                    if (!NewsFeedParser.isWithinDays(ts, nowMs, CAREER_NEWS_MAX_AGE_DAYS)) continue
                    val src = o.optString("source").ifBlank { "ÖSYM" }
                    val cat = o.optString("category").ifBlank { "KPSS & ÖSYM" }
                    merged.add(
                        NewsItem(
                            title = title,
                            url = url,
                            source = src,
                            publishedAtMs = ts,
                            summary = "$src · $cat duyurusu",
                            category = "KPSS & Kamu"
                        )
                    )
                }
            }
        }

        // Genel haber önbelleğindeki KPSS & Kamu ile ilgili tarihli haberleri de aktar
        val newsCache = NewsCacheStore(prefs)
        val extraGeneral = newsCache.readTabItems(NewsTab.GENERAL) +
            generalSources.flatMap { newsCache.readFeedItems(it.id) }
        for (item in extraGeneral) {
            val ts = item.publishedAtMs ?: continue
            if (ts <= 0L || !NewsFeedParser.isWithinDays(ts, nowMs, CAREER_NEWS_MAX_AGE_DAYS)) continue
            if (!NewsFeedParser.isCareerRelevant(item) || isDirectJobPosting(item)) continue
            merged.add(item.copy(category = "KPSS & Kamu"))
        }
        return merged
    }
}

object NewsSyncScheduler {
    private const val UNIQUE_WORK = "aries_news_sync_6h"
    internal const val CHANNEL_ID = "aries_news_kpss_updates"
    private const val SEEN_KPSS_KEY = "aries_news_seen_kpss_v1"

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<NewsSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    internal fun notifyNewKpssNews(context: Context, items: List<NewsItem>) {
        if (items.isEmpty()) return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("j", Context.MODE_PRIVATE)
        val kpssItems = items.filter {
            val hay = "${it.title} ${it.summary}".lowercase(Locale("tr", "TR"))
            "kpss" in hay || "ösym" in hay || "osym" in hay || "tercih" in hay || "atama" in hay
        }
        if (kpssItems.isEmpty()) return

        val prev = prefs.getStringSet(SEEN_KPSS_KEY, emptySet()).orEmpty()
        val firstSeed = prev.isEmpty()
        val fresh = kpssItems.filter { it.url !in prev }
        val nextSet = (prev + kpssItems.map { it.url }).toList().takeLast(120).toSet()
        prefs.edit().putStringSet(SEEN_KPSS_KEY, nextSet).apply()

        if (firstSeed || fresh.isEmpty()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            app.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "KPSS ve Kariyer Haberleri",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val first = fresh.first()
        val pi = PendingIntent.getActivity(
            app,
            7201,
            Intent(app, NewsActivity::class.java).apply {
                putExtra(NewsActivity.EXTRA_NEWS_TAB, NewsTab.CAREER.index)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(app, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(app)
        }
        val title = if (fresh.size == 1) "Yeni KPSS / ÖSYM duyurusu" else "${fresh.size} yeni KPSS haberi"
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(first.title)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        manager.notify(7201, notification)
    }
}

class NewsSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            NewsEngine.fetchTab(applicationContext, NewsTab.GENERAL, force = true)
            val career = NewsEngine.fetchTab(applicationContext, NewsTab.CAREER, force = true)
            NewsEngine.fetchTab(applicationContext, NewsTab.SPORTS, force = true)
            NewsSyncScheduler.notifyNewKpssNews(applicationContext, career.items)
            runCatching { KpssEngine.fetchOsymLive(applicationContext) }
            Result.success()
        } catch (e: Exception) {
            AppDiagnostics.recordError(
                applicationContext,
                "Haberler",
                "NewsSyncWorker",
                null,
                e.message ?: "Arka plan haber senkronizasyon hatası"
            )
            Result.retry()
        }
    }
}
