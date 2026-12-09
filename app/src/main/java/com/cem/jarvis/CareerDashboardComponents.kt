package com.cem.jarvis

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

enum class CareerDayEventKind(val label: String) {
    DEADLINE("Son gün"),
    START("Başlıyor"),
    PUBLISH("Yayımlandı")
}

data class CareerRichListing(
    val hit: Net.Hit,
    val metadata: CareerParsedListingMetadata?,
    val facts: CareerListingFacts,
    val deadlineSummary: CareerDateRules.DeadlineSummary,
    val institution: String,
    val quotaText: String?,
    val recruitmentType: String?,
    val educationText: String?,
    val kpssText: String?,
    val workLocation: String?,
    val startDateText: String?,
    val deadlineDateText: String?,
    val publishDateText: String?,
    val startDayMs: Long?,
    val deadlineDayMs: Long?,
    val publishDayMs: Long?,
    val firstSeenAtMs: Long,
    val lastSeenAtMs: Long,
    val dupCount: Int = 1,
    /** true: publishDayMs yayin tarihinden degil, ilk gorulmeden turetildi. */
    val publishFromSeen: Boolean = false
) {
    val cleanTitle: String get() = CareerTextCleaner.cleanTitle(hit.title).ifBlank { hit.title }
    val cleanSnippet: String get() = CareerTextCleaner.cleanSnippet(hit.snippet, cleanTitle)
}

data class CareerDayEvent(
    val listing: CareerRichListing,
    val kind: CareerDayEventKind,
    val dayMs: Long
) {
    /** Yayin tarihi bilinmiyorsa 'Yayimlandi' denmez. */
    val label: String
        get() = when {
            kind == CareerDayEventKind.PUBLISH && listing.publishFromSeen -> "İlk görüldü"
            kind == CareerDayEventKind.DEADLINE && listing.deadlineSummary.isExpired -> "Süresi doldu"
            else -> kind.label
        }
}

data class CareerDayBucket(
    val dayStartMs: Long,
    val shortDayLabel: String,
    val dayNumberLabel: String,
    val fullDateLabel: String,
    val hasDeadlineDot: Boolean,
    val hasStartDot: Boolean,
    val hasPublishDot: Boolean,
    val events: List<CareerDayEvent>
) {
    val totalCount: Int get() = events.size
}

data class CareerUrgentSummary(
    val todayCount: Int,
    val tomorrowCount: Int,
    val threeDayCount: Int,
    val closingSevenDaysCount: Int,
    val activeCount: Int,
    val urgentDayBuckets: List<CareerDayBucket>,
    val urgentListings: List<CareerRichListing>
)

object CareerDashboardEngine {
    private const val MAX_EXTRACT_CHARS = 20_000
    private val trLocale = Locale("tr", "TR")
    private val istanbulTz: TimeZone = TimeZone.getTimeZone("Europe/Istanbul")
    private val whitespaceRegex = Regex("\\s+")
    private val startDateLabelRegex = Regex(
        """(?:başvuru\s+başlangı[çc]|basvuru\s+baslangic|başlama\s+tarihi|baslama\s+tarihi)\s*[:\-]?\s*(\d{1,2}[./-]\d{1,2}[./-]\d{4})""",
        RegexOption.IGNORE_CASE
    )
    private val startDateRangeRegex = Regex("""(\d{1,2}[./-]\d{1,2}[./-]\d{4})\s*[-–]\s*(\d{1,2}[./-]\d{1,2}[./-]\d{4})""")

    private val shortDayNames = mapOf(
        Calendar.MONDAY to "Pzt",
        Calendar.TUESDAY to "Sal",
        Calendar.WEDNESDAY to "Çar",
        Calendar.THURSDAY to "Per",
        Calendar.FRIDAY to "Cum",
        Calendar.SATURDAY to "Cmt",
        Calendar.SUNDAY to "Paz"
    )

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance(istanbulTz, trLocale).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun parseTurkishDateDayMillis(raw: String?): Long? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned == "--" || cleaned.equals("Belirtilmemiş", true)) return null
        val normalized = cleaned.replace('/', '.').replace('-', '.')
        val patterns = if (normalized.any { it.isLetter() }) {
            listOf("d MMMM yyyy", "dd MMMM yyyy", "d MMM yyyy", "dd MMM yyyy")
        } else {
            listOf("dd.MM.yyyy", "d.M.yyyy")
        }
        for (p in patterns) {
            val fmt = SimpleDateFormat(p, trLocale).apply {
                isLenient = false
                timeZone = istanbulTz
            }
            val parsed = runCatching { fmt.parse(normalized) }.getOrNull() ?: continue
            return startOfDayMillis(parsed.time)
        }
        val dayMonthMatch = Regex("""^\s*(\d{1,2})\s+([\p{L}]{3,12})\b""").find(cleaned)
        if (dayMonthMatch != null) {
            val day = dayMonthMatch.groupValues[1].toIntOrNull()
            val month = dayMonthMatch.groupValues[2]
            if (day != null) {
                val inferred = CareerListingParser.parseDayMonthWithInferredYear(day, month)
                if (inferred != null) {
                    val fmt = SimpleDateFormat("dd.MM.yyyy", trLocale).apply {
                        isLenient = false
                        timeZone = istanbulTz
                    }
                    val parsed = runCatching { fmt.parse(inferred) }.getOrNull()
                    if (parsed != null) return startOfDayMillis(parsed.time)
                }
            }
        }
        return null
    }

    private val looseUrlDateRegex = Regex("""/(20\d{2})/(\d{1,2})/(\d{1,2})(?:/|$|\?)""")
    private val looseDmyRegex = Regex("""(?<!\d)(\d{1,2})[./](\d{1,2})[./](20\d{2})(?!\d)""")
    private val looseIsoRegex = Regex("""(?<!\d)(20\d{2})-(\d{2})-(\d{2})(?!\d)""")

    private fun dayMsOrNull(y: Int, m: Int, d: Int): Long? {
        if (m !in 1..12 || d !in 1..31) return null
        return runCatching {
            val cal = Calendar.getInstance(istanbulTz, trLocale)
            cal.isLenient = false
            cal.clear()
            cal.set(y, m - 1, d)
            startOfDayMillis(cal.timeInMillis)
        }.getOrNull()
    }

    /**
     * Etiketsiz yayin tarihi tahmini: URL (/2026/12/03/), sonra baslik+ozetteki gg.aa.yyyy / yyyy-aa-gg.
     * Gelecek tarih (son basvuru), 120 gunden eski tarih ve `excluded` (baslangic/son gun) elenir; kalanin en yenisi.
     */
    fun looseDateDayMillis(
        title: String,
        snippet: String,
        url: String,
        nowMillis: Long,
        excluded: Set<Long>
    ): Long? {
        val today = startOfDayMillis(nowMillis)
        val oldest = today - TimeUnit.DAYS.toMillis(120)
        val fromUrl = looseUrlDateRegex.find(url)?.let { m ->
            dayMsOrNull(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        if (fromUrl != null && fromUrl in oldest..today && fromUrl !in excluded) return fromUrl
        val text = "$title $snippet".let { if (it.length > MAX_EXTRACT_CHARS) it.take(MAX_EXTRACT_CHARS) else it }
        val found = ArrayList<Long>()
        looseDmyRegex.findAll(text).forEach { m ->
            dayMsOrNull(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())?.let { found += it }
        }
        looseIsoRegex.findAll(text).forEach { m ->
            dayMsOrNull(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let { found += it }
        }
        return found.filter { it in oldest..today && it !in excluded }.maxOrNull()
    }

    fun formatDayWithWeekday(dayStartMs: Long): String {
        val cal = Calendar.getInstance(istanbulTz, trLocale).apply { timeInMillis = dayStartMs }
        val fmt = SimpleDateFormat("d MMMM EEEE", trLocale).apply { timeZone = istanbulTz }
        return fmt.format(cal.time)
    }

    fun formatDayShort(dayStartMs: Long): String {
        val fmt = SimpleDateFormat("d MMM", trLocale).apply { timeZone = istanbulTz }
        return fmt.format(Date(dayStartMs))
    }

    fun extractStartDateText(title: String, snippet: String): String? {
        val combined = "$title $snippet".let { if (it.length > MAX_EXTRACT_CHARS) it.take(MAX_EXTRACT_CHARS) else it }
        val m = startDateLabelRegex.find(combined)
        if (m != null) return m.groupValues[1].replace('/', '.').replace('-', '.')
        val range = startDateRangeRegex.find(combined)
        if (range != null) return range.groupValues[1].replace('/', '.').replace('-', '.')
        return CareerListingParser.extractDateRange(combined).first
    }

    fun collectRichListings(
        prefs: SharedPreferences,
        searchHits: List<Net.Hit>,
        nowMillis: Long = System.currentTimeMillis(),
        recentExpiredDays: Int = 0
    ): List<CareerRichListing> {
        CareerListingDetailStore.prewarm(prefs)
        val merged = ArrayList<Triple<Net.Hit, Long, Int>>()
        val dupIdx = CareerDuplicateIndex()
        searchHits.forEach { hit ->
            val t = CareerTextCleaner.cleanTitle(hit.title).ifBlank { hit.title }
            val s = CareerTextCleaner.cleanSnippet(hit.snippet, t)
            if (t.isNotBlank() && UrlSafety.isValidHttpsUrl(hit.url)) {
                merged += Triple(Net.Hit(t, hit.url, s), 0L, 1); dupIdx.add(merged.last().first, merged.size - 1)
            }
        }
        val arr = runCatching { JSONArray(prefs.getString("career_monitor_results", "[]")) }
            .getOrDefault(JSONArray())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = CareerTextCleaner.cleanTitle(o.optString("title").orEmpty()).ifBlank { o.optString("title").orEmpty().trim() }
            val u = o.optString("url").orEmpty().trim()
            val s = CareerTextCleaner.cleanSnippet(o.optString("snippet").orEmpty(), t)
            if (t.isBlank() || !UrlSafety.isValidHttpsUrl(u)) continue
            val candidate = Net.Hit(t, u, s)
            val seenTs = o.optLong("createdAt", o.optLong("lastSeenAt", 0L))
            val lastSeen = o.optLong("lastSeenAt", seenTs)
            val dupCount = o.optInt("dupCount", 1)
            val existingIdx = dupIdx.findFirst(candidate) { merged[it].first }
            if (existingIdx < 0) {
                merged += Triple(candidate, seenTs, dupCount); dupIdx.add(candidate, merged.size - 1)
            } else {
                val old = merged[existingIdx]
                val betterHit = if (candidate.snippet.length > old.first.snippet.length + 25) candidate else old.first
                val bestSeen = listOf(old.second, seenTs, lastSeen).filter { it > 0L }.minOrNull() ?: 0L
                merged[existingIdx] = Triple(betterHit, bestSeen, maxOf(old.third, dupCount)); dupIdx.add(betterHit, existingIdx)
            }
        }

        CareerPerf.mark("merge")
        val out = ArrayList<CareerRichListing>(merged.size)
        for ((hit, seenAtRaw, dupCount) in merged) {
            if (!CareerContentClassifier.classify(hit.title, hit.snippet, hit.url).isJobListing) continue
            val meta = CareerListingDetailStore.get(prefs, hit.url)
            val notice = CareerListingParser.noticeText(hit.title, hit.snippet)
            val deadlineSummary = CareerDateRules.analyzeDeadline(
                hit.title,
                listOfNotNull(hit.snippet, meta?.deadlineDate?.let { "Son başvuru tarihi: $it" }).joinToString(" "),
                nowMillis
            )
            // S56: tek geçiş. Süresi dolanlar yalnız recentExpiredDays>0 iken gelir; diğerleri her iki durumda da gelir.
            if (deadlineSummary.isExpired && recentExpiredDays == 0) continue

            val facts = CareerListingIntelligence.analyze(hit.title, hit.snippet, hit.url, nowMillis)
            val startText = meta?.startDate?.takeIf { it.isNotBlank() }
                ?: extractStartDateText(hit.title, hit.snippet)
            val deadlineText = meta?.deadlineDate?.takeIf { it.isNotBlank() }
                ?: CareerListingParser.deadlineDate(notice)
            val publishText = meta?.publishDate?.takeIf { it.isNotBlank() }
                ?: CareerListingParser.publicationDate(notice)

            val inst = meta?.institution?.takeIf { it.isNotBlank() }
                ?: CareerCardFieldExtractor.extract(hit.title, hit.snippet, hit.url, nowMillis).let {
                    when (it) {
                        is CareerCardStructuredFields.PublicFields -> it.institution
                        is CareerCardStructuredFields.PrivateFields -> it.company
                    }
                }.takeIf { it != "--" }
                ?: CareerSourceCatalog.sourceName(hit.url).substringBefore(" – ").trim()

            val quota = meta?.quota?.takeIf { it.isNotBlank() } ?: facts.quotaText
            val recType = meta?.recruitmentType?.takeIf { it.isNotBlank() }
                ?: CareerCategoryMapper.mapToUiCategory(hit.title, hit.snippet, hit.url)
            val edu = meta?.education?.takeIf { it.isNotBlank() }
            val kpss = meta?.kpssRequirement?.takeIf { it.isNotBlank() } ?: facts.kpssScoreType
            val loc = meta?.workLocation?.takeIf { it.isNotBlank() }
                ?: CareerCityFilter.extractCityOrNull(hit.title, hit.snippet, hit.url)

            // S9: ilk gorulme gunu kalici; yenilemeyle kaymaz.
            val seenAt = CareerFirstSeenStore.pin(prefs, hit.url, seenAtRaw, nowMillis)
            val startDayMs = parseTurkishDateDayMillis(startText)
            val deadlineDayMs = parseTurkishDateDayMillis(deadlineText)
            if (deadlineSummary.isExpired && recentExpiredDays > 0 &&
                (deadlineDayMs == null ||
                    deadlineDayMs < startOfDayMillis(nowMillis) - TimeUnit.DAYS.toMillis(recentExpiredDays.toLong()))
            ) continue
            val parsedPublishDayMs = parseTurkishDateDayMillis(publishText)
                ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, nowMillis, setOfNotNull(startDayMs, deadlineDayMs))
                ?: startDayMs?.takeIf { it <= startOfDayMillis(nowMillis) }
            val publishDayMs = parsedPublishDayMs
                ?: seenAt.takeIf { it > 0L }?.let(::startOfDayMillis)
            val publishFromSeen = parsedPublishDayMs == null && publishDayMs != null

            out += CareerRichListing(
                hit = hit,
                metadata = meta,
                facts = facts,
                deadlineSummary = deadlineSummary,
                institution = inst.ifBlank { "Kamu / Kurum" },
                quotaText = quota,
                recruitmentType = recType,
                educationText = edu,
                kpssText = kpss,
                workLocation = loc,
                startDateText = startText,
                deadlineDateText = deadlineText,
                publishDateText = publishText,
                startDayMs = startDayMs,
                deadlineDayMs = deadlineDayMs,
                publishDayMs = publishDayMs,
                firstSeenAtMs = seenAt,
                lastSeenAtMs = seenAt,
                dupCount = dupCount,
                publishFromSeen = publishFromSeen
            )
        }
        CareerFirstSeenStore.flush(prefs, nowMillis)
        return out
    }

    fun buildDayBuckets(
        listings: List<CareerRichListing>,
        dayCount: Int = 7,
        nowMillis: Long = System.currentTimeMillis(),
        deadlineOnly: Boolean = false,
        daysBack: Int = 0
    ): List<CareerDayBucket> {
        val todayStart = startOfDayMillis(nowMillis)
        val out = ArrayList<CareerDayBucket>(dayCount + daysBack)
        for (offset in -daysBack until dayCount) {
            val cal = Calendar.getInstance(istanbulTz, trLocale).apply {
                timeInMillis = todayStart
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dayStart = cal.timeInMillis
            val shortName = shortDayNames[cal.get(Calendar.DAY_OF_WEEK)] ?: ""
            val dayNum = cal.get(Calendar.DAY_OF_MONTH).toString()
            val fullLabel = formatDayWithWeekday(dayStart)

            val events = ArrayList<CareerDayEvent>()
            listings.forEach { item ->
                if (item.deadlineDayMs == dayStart) {
                    events += CareerDayEvent(item, CareerDayEventKind.DEADLINE, dayStart)
                }
                if (!deadlineOnly && !item.deadlineSummary.isExpired && item.startDayMs == dayStart) {
                    events += CareerDayEvent(item, CareerDayEventKind.START, dayStart)
                }
                if (!deadlineOnly && !item.deadlineSummary.isExpired && item.publishDayMs == dayStart &&
                    item.startDayMs != dayStart
                ) {
                    events += CareerDayEvent(item, CareerDayEventKind.PUBLISH, dayStart)
                }
            }
            val sortedEvents = events.sortedWith(
                compareBy<CareerDayEvent> {
                    when (it.kind) {
                        CareerDayEventKind.DEADLINE -> 0
                        CareerDayEventKind.START -> 1
                        CareerDayEventKind.PUBLISH -> 2
                    }
                }.thenBy { it.listing.institution }
            )
            out += CareerDayBucket(
                dayStartMs = dayStart,
                shortDayLabel = shortName,
                dayNumberLabel = dayNum,
                fullDateLabel = fullLabel,
                hasDeadlineDot = sortedEvents.any { it.kind == CareerDayEventKind.DEADLINE },
                hasStartDot = sortedEvents.any { it.kind == CareerDayEventKind.START },
                hasPublishDot = sortedEvents.any { it.kind == CareerDayEventKind.PUBLISH },
                events = sortedEvents
            )
        }
        return out
    }

    fun buildUrgentSummary(
        listings: List<CareerRichListing>,
        nowMillis: Long = System.currentTimeMillis()
    ): CareerUrgentSummary {
        val todayStart = startOfDayMillis(nowMillis)
        val dayMs = TimeUnit.DAYS.toMillis(1)
        val tomorrowStart = todayStart + dayMs
        val threeDayEnd = todayStart + dayMs * 3L
        val sevenDayEnd = todayStart + dayMs * 7L

        var todayCount = 0
        var tomorrowCount = 0
        var threeDayCount = 0
        var sevenDayCount = 0
        val urgent = ArrayList<CareerRichListing>()

        listings.forEach { item ->
            val d = item.deadlineDayMs ?: return@forEach
            if (d < todayStart) return@forEach
            when {
                d == todayStart -> {
                    todayCount++
                    threeDayCount++
                    sevenDayCount++
                    urgent += item
                }
                d == tomorrowStart -> {
                    tomorrowCount++
                    threeDayCount++
                    sevenDayCount++
                    urgent += item
                }
                d <= threeDayEnd -> {
                    threeDayCount++
                    sevenDayCount++
                    urgent += item
                }
                d <= sevenDayEnd -> {
                    sevenDayCount++
                    urgent += item
                }
            }
        }
        val sortedUrgent = urgent.sortedBy { it.deadlineDayMs ?: Long.MAX_VALUE }
        val sixDayBuckets = buildDayBuckets(listings, dayCount = 6, nowMillis = nowMillis, deadlineOnly = true)
        return CareerUrgentSummary(
            todayCount = todayCount,
            tomorrowCount = tomorrowCount,
            threeDayCount = threeDayCount,
            closingSevenDaysCount = sevenDayCount,
            activeCount = listings.size,
            urgentDayBuckets = sixDayBuckets,
            urgentListings = sortedUrgent
        )
    }

    fun institutionMonogram(name: String): String {
        val words = name.trim().split(whitespaceRegex).filter { it.length >= 2 }
        return when {
            words.size >= 2 -> "${words[0].first().uppercaseChar()}${words[1].first().uppercaseChar()}"
            words.size == 1 -> words[0].take(2).uppercase(trLocale)
            else -> "İK"
        }
    }

    fun buildTodayOverview(
        prefs: SharedPreferences,
        listings: List<CareerRichListing>,
        urgentSummary: CareerUrgentSummary? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): CareerTodayOverview {
        val resolvedUrgent = urgentSummary ?: buildUrgentSummary(listings, nowMillis)
        val todayStart = startOfDayMillis(nowMillis)
        val dayMs = TimeUnit.DAYS.toMillis(1)
        val publishedToday = listings.count { it.publishDayMs == todayStart && !it.publishFromSeen }
        val storedNew = prefs.getInt("career_monitor_new_count", 0)
        val newToday = if (publishedToday > 0) publishedToday else storedNew

        val healthList = CareerSourceHealthStore.read(prefs).filterNot { it.disabled }
        val okSources = healthList.count { it.ok }
        val totalSources = healthList.size
        val readTotal = healthList.sumOf { it.itemCount }.coerceAtLeast(listings.size)
        val candidateTotal = maxOf(
            prefs.getInt("career_monitor_result_count", 0),
            readTotal,
            listings.size
        )

        val dateShortFmt = SimpleDateFormat("d/M", trLocale).apply { timeZone = istanbulTz }
        val new7Days = (6 downTo 0).map { back ->
            val cal = Calendar.getInstance(istanbulTz, trLocale).apply {
                timeInMillis = todayStart
                add(Calendar.DAY_OF_YEAR, -back)
            }
            val dStart = cal.timeInMillis
            val label = shortDayNames[cal.get(Calendar.DAY_OF_WEEK)] ?: dateShortFmt.format(Date(dStart))
            val cnt = listings.count { it.publishDayMs == dStart && !it.publishFromSeen }
            CareerChartPoint(label = label, count = cnt)
        }

        val deadline14Days = (0 until 14).map { ahead ->
            val dStart = todayStart + ahead * dayMs
            val label = dateShortFmt.format(Date(dStart))
            val cnt = listings.count { it.deadlineDayMs == dStart }
            CareerChartPoint(label = label, count = cnt)
        }

        return CareerTodayOverview(
            activeCount = listings.size,
            closing7DaysCount = resolvedUrgent.closingSevenDaysCount,
            newTodayCount = newToday,
            okSources = okSources,
            totalSources = totalSources,
            readItemsTotal = readTotal,
            totalCandidates = candidateTotal,
            new7DaysSeries = new7Days,
            deadline14DaysSeries = deadline14Days
        )
    }

    /** Yayın günü; okunamazsa null. Yalnız ilan metninden / sayfadan gelen gerçek tarih. */
    fun publishDayExplicitForHit(prefs: SharedPreferences?, hit: Net.Hit): Long? {
        val meta = CareerListingDetailStore.get(prefs, hit.url)
        val notice = CareerListingParser.noticeText(hit.title, hit.snippet)
        val publishRaw = meta?.publishDate?.takeIf { it.isNotBlank() }
            ?: CareerListingParser.publicationDate(notice)
        val startDay = parseTurkishDateDayMillis(meta?.startDate ?: extractStartDateText(hit.title, hit.snippet))
        val excluded = setOfNotNull(
            startDay,
            parseTurkishDateDayMillis(meta?.deadlineDate ?: CareerListingParser.deadlineDate(notice))
        )
        return parseTurkishDateDayMillis(publishRaw)
            ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, System.currentTimeMillis(), excluded)
            ?: startDay?.takeIf { it <= startOfDayMillis(System.currentTimeMillis()) }
    }

    /** İlk görüldüğü gün; yayın tarihi yoksa bu kullanılır ama etiketi farklıdır. */
    fun firstSeenDayForHit(prefs: SharedPreferences?, hit: Net.Hit): Long? =
        prefs?.let { CareerFirstSeenStore.peek(it, hit.url) }?.let(::startOfDayMillis)

    fun publishDayMillisForHit(prefs: SharedPreferences?, hit: Net.Hit): Long? =
        publishDayExplicitForHit(prefs, hit) ?: firstSeenDayForHit(prefs, hit)

    /** Yeniden eskiye; tarihi okunamayanlar sonda. Aynı günün kendi sırası korunur. */
    fun <T> orderNewestDayFirst(items: List<T>, dayMillis: (T) -> Long?): List<T> =
        items.sortedByDescending { dayMillis(it) ?: Long.MIN_VALUE }

    fun dayGroupLabelForDay(dayMs: Long?, nowMillis: Long): String {
        if (dayMs == null) return "Tarih yok"
        val todayStart = startOfDayMillis(nowMillis)
        return when (dayMs) {
            todayStart -> "Bugün"
            startOfDayMillis(todayStart - TimeUnit.HOURS.toMillis(12)) -> "Dün"
            else -> SimpleDateFormat("d MMMM yyyy", trLocale).apply { timeZone = istanbulTz }.format(Date(dayMs))
        }
    }

    fun dayGroupLabelForHit(
        prefs: SharedPreferences?,
        hit: Net.Hit,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        publishDayExplicitForHit(prefs, hit)?.let { return dayGroupLabelForDay(it, nowMillis) }
        // Yayın tarihi yok: ilk görülme günü gerçek yayın günü gibi gösterilmez.
        val seen = firstSeenDayForHit(prefs, hit) ?: return "Tarih yok"
        return dayGroupLabelForDay(seen, nowMillis) + " · ilk görüldü"
    }

    fun matchesEducationFilter(
        prefs: SharedPreferences?,
        hit: Net.Hit,
        filter: CareerEducationFilter,
        documentText: String? = null
    ): Boolean {
        if (filter == CareerEducationFilter.ALL) return true
        val meta = CareerListingDetailStore.get(prefs, hit.url)
        val text = CareerCategoryMapper.normalizeTurkish(
            "${hit.title} ${hit.snippet} ${meta?.institution.orEmpty()} ${meta?.education.orEmpty()} ${meta?.kpssRequirement.orEmpty()}"
        )
        return when (filter) {
            CareerEducationFilter.ALL -> true
            CareerEducationFilter.KPSS_LOW ->
                CareerKpssFilter.matches(text) || (!documentText.isNullOrBlank() && CareerKpssFilter.matches(documentText))
            CareerEducationFilter.ISCI_ISKUR -> CareerWorkerFilter.matches(text)
            CareerEducationFilter.KURUM_BAKANLIK -> CareerInstitutionFilter.matchesBakanlik(text)
            CareerEducationFilter.KURUM_UNIVERSITE -> CareerInstitutionFilter.matchesUniversite(text, hit.url)
            CareerEducationFilter.KURUM_BELEDIYE -> CareerInstitutionFilter.matchesBelediye(text, hit.url)
            CareerEducationFilter.KURUM_ADALET -> CareerInstitutionFilter.matchesAdalet(text, hit.url)
            CareerEducationFilter.KURUM_SAGLIK -> CareerInstitutionFilter.matchesSaglik(text, hit.url)
            CareerEducationFilter.HIGH_SCHOOL ->
                text.contains("lise") || text.contains("ortaogretim") || text.contains("orta ogretim") ||
                    text.contains("p94") || text.contains("2001") || text.contains("2023")
            CareerEducationFilter.ASSOCIATE ->
                text.contains("on lisans") || text.contains("onlisans") || text.contains("myo") ||
                    text.contains("p93") || text.contains("3290")
            CareerEducationFilter.BACHELOR ->
                text.replace("on lisans", " ").replace("onlisans", " ").contains("lisans") ||
                    text.contains("p3") || text.contains("fakulte")
        }
    }

    const val PREF_TARGET_MODE = "career_target_mode_v1"
    const val PREF_WIZARD_DONE = "career_profile_wizard_done_v1"
    const val PREF_PROFILE_EDUCATION = "career_profile_education"
    const val PREF_PROFILE_DEPARTMENT = "career_profile_department"
    const val PREF_PROFILE_KPSS_SCORE = "career_profile_kpss_score"

    fun loadTargetMode(prefs: SharedPreferences?): CareerTargetMode {
        val id = prefs?.getString(PREF_TARGET_MODE, CareerTargetMode.PROFILE.id).orEmpty()
        return CareerTargetMode.entries.firstOrNull { it.id == id } ?: CareerTargetMode.PROFILE
    }

    fun saveTargetMode(prefs: SharedPreferences, mode: CareerTargetMode) {
        prefs.edit().putString(PREF_TARGET_MODE, mode.id).apply()
    }

    fun matchesTargetMode(
        prefs: SharedPreferences?,
        hit: Net.Hit,
        mode: CareerTargetMode,
        cvSnapshot: String = ""
    ): Boolean {
        val meta = CareerListingDetailStore.get(prefs, hit.url)
        val normalized = CareerCategoryMapper.normalizeTurkish(
            "${hit.title} ${hit.snippet} ${meta?.education.orEmpty()} ${meta?.kpssRequirement.orEmpty()} ${meta?.recruitmentType.orEmpty()} ${hit.url}"
        )
        return when (mode) {
            CareerTargetMode.PROFILE -> {
                val cvText = cvSnapshot.ifBlank { prefs?.getString("career_cv", "").orEmpty() }
                val hasCustomProfile = cvText.isNotBlank() ||
                    !prefs?.getString(PREF_PROFILE_EDUCATION, "").isNullOrBlank() ||
                    !prefs?.getString(PREF_PROFILE_KPSS_SCORE, "").isNullOrBlank()
                if (!hasCustomProfile) return true
                val profile = CareerEligibility.profileFromCvAndPrefs(cvText, prefs)
                CareerEligibility.evaluateDetailed(hit.title, hit.snippet, hit.url, profile)
                    .verdict != EligibilityVerdict.NOT_ELIGIBLE
            }
            CareerTargetMode.KPSS -> {
                val isAcademicOnly = (normalized.contains("ogretim uyesi") ||
                    normalized.contains("profesor") ||
                    normalized.contains("docent") ||
                    normalized.contains("arastirma gorevlisi") ||
                    normalized.contains("dr. ogr")) && !normalized.contains("memur") && !normalized.contains("4/b")
                if (isAcademicOnly) return false
                normalized.contains("kpss") ||
                    normalized.contains("p3") ||
                    normalized.contains("p93") ||
                    normalized.contains("p94") ||
                    normalized.contains("memur") ||
                    normalized.contains("4/b") ||
                    normalized.contains("657") ||
                    normalized.contains("sozlesmeli") ||
                    hit.url.contains("kamuilan.sbb.gov.tr", true)
            }
            CareerTargetMode.EKPSS -> {
                normalized.contains("ekpss") || normalized.contains("engelli")
            }
            CareerTargetMode.ACADEMIC -> {
                normalized.contains("akademik") ||
                    normalized.contains("ogretim uyesi") ||
                    normalized.contains("ogretim gorevlisi") ||
                    normalized.contains("arastirma gorevlisi") ||
                    normalized.contains("profesor") ||
                    normalized.contains("docent") ||
                    normalized.contains("dr. ogr") ||
                    normalized.contains("rektorluk") ||
                    (normalized.contains("universite") && (normalized.contains("fakulte") || normalized.contains("yuksekokul") || normalized.contains("akademi")))
            }
        }
    }

    fun saveProfileWizard(
        prefs: SharedPreferences,
        educationId: String,
        department: String,
        kpssScoreText: String,
        targetMode: CareerTargetMode
    ): String {
        val cleanDept = department.trim()
        val parsedScore = kpssScoreText.trim().replace(',', '.').toDoubleOrNull()
            ?.takeIf { it in 40.0..100.0 }
        val cleanScoreStr = parsedScore?.let { String.format(Locale.US, "%.2f", it).trimEnd('0').trimEnd('.') }.orEmpty()
        val kpssType = when (educationId) {
            "lisans", "yuksek_lisans" -> "P3"
            "onlisans" -> "P93"
            else -> "P94"
        }
        val eduDisplay = when (educationId) {
            "yuksek_lisans" -> "Yüksek Lisans mezunu"
            "lisans" -> "Lisans mezunu"
            "onlisans" -> "Ön Lisans mezunu"
            else -> "Ortaöğretim / Lise mezunu"
        }
        val profileLine = buildString {
            append("Profil Hedefi: ${targetMode.label}. Öğrenim: $eduDisplay.")
            if (cleanDept.isNotBlank()) append(" Bölüm: $cleanDept.")
            if (cleanScoreStr.isNotBlank()) append(" KPSS $kpssType: $cleanScoreStr.")
        }
        val existingCv = prefs.getString("career_cv", "").orEmpty().trim()
        val filteredLines = existingCv.lines()
            .filterNot { it.trim().startsWith("Profil Hedefi:") }
            .joinToString("\n")
            .trim()
        val updatedCv = if (filteredLines.isBlank()) {
            profileLine
        } else {
            "$profileLine\n$filteredLines"
        }

        prefs.edit()
            .putString(PREF_PROFILE_EDUCATION, educationId)
            .putString(PREF_PROFILE_DEPARTMENT, cleanDept)
            .putString(PREF_PROFILE_KPSS_SCORE, cleanScoreStr)
            .putBoolean("career_associate_graduated", educationId in setOf("onlisans", "lisans", "yuksek_lisans"))
            .putString(PREF_TARGET_MODE, targetMode.id)
            .putBoolean(PREF_WIZARD_DONE, true)
            .putString("career_cv", updatedCv)
            .apply()
        return updatedCv
    }
}

enum class CareerTargetMode(val id: String, val label: String) {
    PROFILE("profile", "Profilime göre"),
    KPSS("kpss", "Memur adayı (KPSS)"),
    EKPSS("ekpss", "Engelli memur adayı (EKPSS)"),
    ACADEMIC("academic", "Akademik")
}

enum class CareerEducationFilter(val label: String) {
    ALL("Tüm öğrenim"),
    HIGH_SCHOOL("Lise"),
    ASSOCIATE("Ön Lisans"),
    BACHELOR("Lisans"),
    KPSS_LOW("KPSS şartsız / düşük"),
    ISCI_ISKUR("İŞKUR & işçi"),
    KURUM_BAKANLIK("Bakanlık"),
    KURUM_UNIVERSITE("Üniversite"),
    KURUM_BELEDIYE("Belediye"),
    KURUM_ADALET("Adalet & güvenlik"),
    KURUM_SAGLIK("Sağlık")
}

data class CareerChartPoint(
    val label: String,
    val count: Int
)

data class CareerTodayOverview(
    val activeCount: Int,
    val closing7DaysCount: Int,
    val newTodayCount: Int,
    val okSources: Int,
    val totalSources: Int,
    val readItemsTotal: Int,
    val totalCandidates: Int,
    val new7DaysSeries: List<CareerChartPoint>,
    val deadline14DaysSeries: List<CareerChartPoint>
)

class CareerWeeklyBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private var points: List<CareerChartPoint> = emptyList()
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val emptyBarPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var cachedDensity = -1f
    private var cachedDashEffect: DashPathEffect? = null

    fun setData(data: List<CareerChartPoint>) {
        points = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val t = ThemeManager.current
        val density = resources.displayMetrics.density
        if (density != cachedDensity || cachedDashEffect == null) {
            cachedDensity = density
            cachedDashEffect = DashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
        }
        val padH = 8f * density
        val padTop = 18f * density
        val padBottom = 20f * density
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= padH * 2f || h <= padTop + padBottom) return

        axisPaint.color = t.line
        axisPaint.strokeWidth = 1f * density
        axisPaint.pathEffect = cachedDashEffect

        val baseY = h - padBottom
        canvas.drawLine(padH, baseY, w - padH, baseY, axisPaint)

        val series = if (points.isNotEmpty()) points else listOf(
            CareerChartPoint("Pzt", 0), CareerChartPoint("Sal", 0),
            CareerChartPoint("Çar", 0), CareerChartPoint("Per", 0),
            CareerChartPoint("Cum", 0), CareerChartPoint("Cmt", 0),
            CareerChartPoint("Paz", 0)
        )
        val maxVal = (series.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
        val plotW = w - padH * 2f
        val plotH = (baseY - padTop).coerceAtLeast(12f * density)
        val slotW = plotW / series.size
        val barW = (slotW * 0.54f).coerceAtMost(20f * density)
        val corner = 4f * density

        barPaint.color = t.accent
        emptyBarPaint.color = androidx.core.graphics.ColorUtils.setAlphaComponent(t.muted, 42)

        labelPaint.color = t.muted
        labelPaint.textSize = 9.5f * density
        labelPaint.textAlign = Paint.Align.CENTER

        valuePaint.color = t.accentText
        valuePaint.textSize = 9.5f * density
        valuePaint.textAlign = Paint.Align.CENTER
        valuePaint.isFakeBoldText = true

        series.forEachIndexed { idx, pt ->
            val cx = padH + slotW * idx + slotW * 0.5f
            val left = cx - barW * 0.5f
            val right = cx + barW * 0.5f
            if (pt.count > 0) {
                val barH = ((pt.count.toFloat() / maxVal) * plotH).coerceAtLeast(6f * density)
                rect.set(left, baseY - barH, right, baseY)
                canvas.drawRoundRect(rect, corner, corner, barPaint)
                canvas.drawText(pt.count.toString(), cx, baseY - barH - 4f * density, valuePaint)
            } else {
                rect.set(left, baseY - 3f * density, right, baseY)
                canvas.drawRoundRect(rect, corner, corner, emptyBarPaint)
            }
            canvas.drawText(pt.label, cx, h - 5f * density, labelPaint)
        }
    }
}

class CareerDeadlineLineChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private var points: List<CareerChartPoint> = emptyList()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePath = Path()
    private val fillPath = Path()
    private var cachedDensity = -1f
    private var cachedDashEffect: DashPathEffect? = null
    private var cachedGradTop = Float.NaN
    private var cachedGradBottom = Float.NaN
    private var cachedGradTone = 0
    private var cachedFillShader: LinearGradient? = null

    fun setData(data: List<CareerChartPoint>) {
        points = data
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val t = ThemeManager.current
        val density = resources.displayMetrics.density
        if (density != cachedDensity || cachedDashEffect == null) {
            cachedDensity = density
            cachedDashEffect = DashPathEffect(floatArrayOf(4f * density, 4f * density), 0f)
        }
        val padH = 10f * density
        val padTop = 18f * density
        val padBottom = 20f * density
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= padH * 2f || h <= padTop + padBottom) return

        val baseY = h - padBottom
        axisPaint.color = t.line
        axisPaint.strokeWidth = 1f * density
        axisPaint.pathEffect = cachedDashEffect
        canvas.drawLine(padH, baseY, w - padH, baseY, axisPaint)

        val series = if (points.size >= 2) points else listOf(
            CareerChartPoint("Bugün", 0),
            CareerChartPoint("+7g", 0),
            CareerChartPoint("+14g", 0)
        )
        val maxVal = (series.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
        val plotW = w - padH * 2f
        val plotH = (baseY - padTop).coerceAtLeast(12f * density)

        linePath.reset()
        fillPath.reset()

        val coords = ArrayList<Pair<Float, Float>>(series.size)
        series.forEachIndexed { idx, pt ->
            val x = padH + (plotW * idx) / (series.size - 1).coerceAtLeast(1)
            val y = baseY - (pt.count.toFloat() / maxVal) * plotH
            coords += x to y
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, baseY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        coords.lastOrNull()?.let { (lx, _) ->
            fillPath.lineTo(lx, baseY)
            fillPath.close()
        }

        val strokeTone = t.red
        if (cachedFillShader == null ||
            cachedGradTop != padTop ||
            cachedGradBottom != baseY ||
            cachedGradTone != strokeTone
        ) {
            cachedGradTop = padTop
            cachedGradBottom = baseY
            cachedGradTone = strokeTone
            cachedFillShader = LinearGradient(
                0f, padTop, 0f, baseY,
                androidx.core.graphics.ColorUtils.setAlphaComponent(strokeTone, 64),
                androidx.core.graphics.ColorUtils.setAlphaComponent(strokeTone, 4),
                Shader.TileMode.CLAMP
            )
        }
        fillPaint.style = Paint.Style.FILL
        fillPaint.shader = cachedFillShader
        canvas.drawPath(fillPath, fillPaint)

        linePaint.style = Paint.Style.STROKE
        linePaint.strokeWidth = 2.2f * density
        linePaint.strokeCap = Paint.Cap.ROUND
        linePaint.strokeJoin = Paint.Join.ROUND
        linePaint.color = strokeTone
        canvas.drawPath(linePath, linePaint)

        dotPaint.style = Paint.Style.FILL
        dotPaint.color = strokeTone
        valuePaint.color = strokeTone
        valuePaint.textSize = 9.5f * density
        valuePaint.textAlign = Paint.Align.CENTER
        valuePaint.isFakeBoldText = true

        val peakIdx = series.indices.maxByOrNull { series[it].count } ?: -1
        coords.forEachIndexed { idx, (x, y) ->
            val cnt = series[idx].count
            if (cnt > 0) {
                canvas.drawCircle(x, y, 3.2f * density, dotPaint)
                if (idx == peakIdx) {
                    canvas.drawText(cnt.toString(), x, y - 5f * density, valuePaint)
                }
            }
        }

        labelPaint.color = t.muted
        labelPaint.textSize = 9.5f * density
        val indicesToLabel = listOf(0, series.size / 2, series.lastIndex).distinct()
        indicesToLabel.forEach { idx ->
            val (x, _) = coords[idx]
            labelPaint.textAlign = when (idx) {
                0 -> Paint.Align.LEFT
                series.lastIndex -> Paint.Align.RIGHT
                else -> Paint.Align.CENTER
            }
            canvas.drawText(series[idx].label, x, h - 5f * density, labelPaint)
        }
    }
}

