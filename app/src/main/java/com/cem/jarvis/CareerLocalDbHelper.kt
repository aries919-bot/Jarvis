package com.cem.jarvis

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class LocalListingRow(
    val id: String,
    val url: String,
    val institution: String?,
    val title: String,
    val logoUrl: String?,
    val source: String,
    val snippet: String,
    val publishedDay: Int,
    val startDay: Int?,
    val endDay: Int?,
    val rangeText: String,
    val category: String,
    val subCategory: String?,
    val positionCount: Int?,
    val kind: String,
    val pdfFile: String?,
    val reqJson: String?,
    val analysis: String,
    val firstSeen: Long,
    val active: Boolean,
    val saved: Boolean,
    val seen: Boolean,
    val notified: Boolean,
    val remindedDay: Int?,
    val contentHash: String
)

data class ContentDiffEvent(
    val id: String,
    val title: String,
    val url: String,
    val eventType: String, // "DÜZELTME İLANI" or "İPTAL:"
    val detail: String
)

data class LocalDbStats(
    val totalListings: Int,
    val activeListings: Int,
    val savedListings: Int,
    val storedFullTexts: Int
)

class CareerLocalDbHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_LISTINGS (
                id TEXT PRIMARY KEY,
                url TEXT NOT NULL,
                institution TEXT,
                title TEXT NOT NULL,
                logoUrl TEXT,
                source TEXT NOT NULL DEFAULT '',
                snippet TEXT NOT NULL DEFAULT '',
                publishedDay INTEGER NOT NULL,
                startDay INTEGER,
                endDay INTEGER,
                rangeText TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT '',
                subCategory TEXT,
                positionCount INTEGER,
                kind TEXT NOT NULL DEFAULT 'KAMU',
                pdfFile TEXT,
                reqJson TEXT,
                analysis TEXT NOT NULL DEFAULT '',
                firstSeen INTEGER NOT NULL,
                active INTEGER NOT NULL DEFAULT 1,
                saved INTEGER NOT NULL DEFAULT 0,
                seen INTEGER NOT NULL DEFAULT 0,
                notified INTEGER NOT NULL DEFAULT 0,
                remindedDay INTEGER,
                contentHash TEXT NOT NULL DEFAULT '',
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_listings_pub_seen ON $TABLE_LISTINGS(publishedDay DESC, firstSeen DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_listings_url ON $TABLE_LISTINGS(url)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_LISTING_TEXT (
                id TEXT NOT NULL PRIMARY KEY,
                body TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    companion object {
        const val DB_NAME = "aries_career.db"
        const val DB_VERSION = 1
        const val TABLE_LISTINGS = "listings"
        const val TABLE_LISTING_TEXT = "listing_text"
    }
}

object CareerLocalStore {
    private const val PREF_MIGRATED_V1 = "career_sqlite_migrated_v1"
    private val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")
    private val trLocale = Locale("tr", "TR")

    @Volatile
    private var helperInstance: CareerLocalDbHelper? = null

    private fun dbHelper(context: Context): CareerLocalDbHelper {
        return helperInstance ?: synchronized(this) {
            helperInstance ?: CareerLocalDbHelper(context.applicationContext).also { helperInstance = it }
        }
    }

    fun dayKeyFromMillis(millis: Long): Int {
        val cal = Calendar.getInstance(istanbulTz, trLocale).apply { timeInMillis = millis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return y * 10_000 + m * 100 + d
    }

    fun parseDateTextToDayKey(rawDate: String?): Int? {
        val cleaned = rawDate?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned == "--") return null
        val formats = listOf("dd.MM.yyyy", "d.M.yyyy", "d MMMM yyyy", "dd MMMM yyyy", "yyyy-MM-dd")
        for (fmt in formats) {
            val parser = SimpleDateFormat(fmt, trLocale).apply {
                isLenient = false
                timeZone = istanbulTz
            }
            val parsed = runCatching { parser.parse(cleaned) }.getOrNull() ?: continue
            return dayKeyFromMillis(parsed.time)
        }
        return null
    }

    fun daysRemainingBetweenKeys(todayKey: Int, targetDayKey: Int): Long {
        fun toMillis(key: Int): Long {
            val y = key / 10_000
            val m = ((key / 100) % 100) - 1
            val d = key % 100
            val cal = Calendar.getInstance(istanbulTz, trLocale).apply {
                set(y, m, d, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        return TimeUnit.MILLISECONDS.toDays(toMillis(targetDayKey) - toMillis(todayKey))
    }

    fun computeContentHash(title: String, snippet: String, deadline: String? = null): String {
        val normTitle = CareerEligibility.normalizeForFingerprint(title.take(500))
        val normSnippet = CareerEligibility.normalizeForFingerprint(snippet.take(2_500))
        val payload = "$normTitle|$normSnippet|${deadline.orEmpty().trim()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun detectDiffEvent(
        id: String,
        title: String,
        url: String,
        previousHash: String?,
        previousActive: Boolean?,
        newHash: String,
        newActive: Boolean
    ): ContentDiffEvent? {
        if (previousHash.isNullOrBlank()) return null
        val normTitle = CareerEligibility.normalizeForFingerprint(title)
        val isCancelSignal = previousActive == true && !newActive &&
            Regex("""\biptal\b""").containsMatchIn(normTitle)
        if (isCancelSignal) {
            return ContentDiffEvent(
                id = id,
                title = title,
                url = url,
                eventType = "İPTAL:",
                detail = "İlan başlığında iptal bildirimi algılandı; resmî belgeyi inceleyin."
            )
        }
        if (previousHash != newHash) {
            return ContentDiffEvent(
                id = id,
                title = title,
                url = url,
                eventType = "DÜZELTME İLANI",
                detail = "İlan içeriğinde veya tarihlerinde değişiklik tespit edildi; resmî belgeyi inceleyin."
            )
        }
        return null
    }

    @Synchronized
    fun migrateFromPrefsIfNeeded(context: Context, prefs: SharedPreferences) {
        if (prefs.getBoolean(PREF_MIGRATED_V1, false)) return
        val db = dbHelper(context).writableDatabase
        val hits = ArrayList<Net.Hit>()

        runCatching {
            val arr = JSONArray(prefs.getString("career_listings_cache_v1", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val t = o.optString("title").trim()
                val u = o.optString("url").trim()
                if (t.isNotBlank() && u.startsWith("https://")) {
                    hits += Net.Hit(t, u, o.optString("snippet").trim())
                }
            }
        }
        runCatching {
            val arr = JSONArray(prefs.getString("career_monitor_results", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val t = o.optString("title").trim()
                val u = o.optString("url").trim()
                if (t.isNotBlank() && u.startsWith("https://")) {
                    hits += Net.Hit(t, u, o.optString("snippet").trim())
                }
            }
        }
        val savedUrls = HashSet<String>()
        runCatching {
            val arr = JSONArray(prefs.getString("career_jobs", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val t = o.optString("title").trim()
                val u = o.optString("url").trim()
                if (t.isNotBlank() && u.startsWith("https://")) {
                    savedUrls += u.lowercase(Locale.ROOT)
                    hits += Net.Hit(t, u, o.optString("snippet").trim())
                }
            }
        }

        if (hits.isNotEmpty()) {
            upsertHitsInternal(db, hits, savedUrls)
        }

        val detailJson = prefs.getString("career_listing_details_v1", null)
        if (!detailJson.isNullOrBlank()) {
            runCatching {
                val root = JSONObject(detailJson)
                db.beginTransaction()
                try {
                    val keys = root.keys()
                    while (keys.hasNext()) {
                        val url = keys.next()
                        val obj = root.optJSONObject(url) ?: continue
                        val body = obj.optString("fullCleanText").trim()
                        val title = obj.optString("title").ifBlank { url }
                        if (body.isNotBlank()) {
                            val id = CareerSearchEngine.fingerprint(title, url)
                            val cv = ContentValues().apply {
                                put("id", id)
                                put("body", body.take(120_000))
                            }
                            db.insertWithOnConflict(CareerLocalDbHelper.TABLE_LISTING_TEXT, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                        }
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
        }
        prefs.edit().putBoolean(PREF_MIGRATED_V1, true).apply()
    }

    fun upsertListings(
        context: Context,
        hits: List<Net.Hit>,
        savedUrls: Set<String> = emptySet(),
        markAsNotified: Boolean = false
    ): List<ContentDiffEvent> {
        if (hits.isEmpty()) return emptyList()
        val db = dbHelper(context).writableDatabase
        return upsertHitsInternal(db, hits, savedUrls, markAsNotified)
    }

    @Synchronized
    private fun upsertHitsInternal(
        db: SQLiteDatabase,
        hits: List<Net.Hit>,
        savedUrls: Set<String>,
        markAsNotified: Boolean = false
    ): List<ContentDiffEvent> {
        val nowMs = System.currentTimeMillis()
        val todayKey = dayKeyFromMillis(nowMs)
        val diffs = ArrayList<ContentDiffEvent>()
        val existingById = HashMap<String, Pair<String, Boolean>>()

        db.rawQuery("SELECT id, contentHash, active FROM ${CareerLocalDbHelper.TABLE_LISTINGS}", null).use { c ->
            while (c.moveToNext()) {
                existingById[c.getString(0)] = c.getString(1).orEmpty() to (c.getInt(2) != 0)
            }
        }

        db.beginTransaction()
        try {
            hits.take(300).forEach { hit ->
                val cleanTitle = CareerTextCleaner.cleanTitle(hit.title).ifBlank { hit.title.trim() }
                val cleanSnippet = CareerTextCleaner.cleanSnippet(hit.snippet, cleanTitle)
                if (cleanTitle.isBlank() || !hit.url.startsWith("https://")) return@forEach

                val id = CareerSearchEngine.fingerprint(cleanTitle, hit.url)
                val notice = CareerListingParser.noticeText(cleanTitle, cleanSnippet)
                val pubDate = CareerListingParser.publicationDate(notice)
                val pubDay = parseDateTextToDayKey(pubDate) ?: todayKey
                val (rangeStart, rangeEnd) = CareerListingParser.extractDateRange(notice, nowMs)
                val deadlineDate = CareerListingParser.deadlineDate(notice, nowMs) ?: rangeEnd
                val startDay = parseDateTextToDayKey(rangeStart)
                val endDay = parseDateTextToDayKey(deadlineDate)
                val rangeText = when {
                    rangeStart != null && deadlineDate != null -> "$rangeStart - $deadlineDate"
                    deadlineDate != null -> deadlineDate
                    else -> ""
                }
                val uiCat = CareerCategoryMapper.mapToUiCategory(cleanTitle, cleanSnippet, hit.url)
                val inst = CareerCardFieldExtractor.extractInstitutionFromTitle(cleanTitle)
                val quotaCount = CareerListingIntelligence.extractQuota(notice)
                    ?.filter { it.isDigit() }?.toIntOrNull()
                val active = !CareerDateRules.isExpired(cleanTitle, cleanSnippet, nowMs)
                val isSaved = savedUrls.contains(hit.url.trim().lowercase(Locale.ROOT))
                val kind = when {
                    CareerCategoryMapper.isPublicCategory(uiCat) -> "KAMU"
                    else -> "OZEL"
                }
                val newHash = computeContentHash(cleanTitle, cleanSnippet, deadlineDate)
                val prev = existingById[id]
                detectDiffEvent(id, cleanTitle, hit.url, prev?.first, prev?.second, newHash, active)?.let {
                    diffs += it
                }

                val cv = ContentValues().apply {
                    put("id", id)
                    put("url", hit.url)
                    put("institution", inst)
                    put("title", cleanTitle)
                    put("source", CareerSourceCatalog.sourceName(hit.url))
                    put("snippet", cleanSnippet.take(2_500))
                    put("publishedDay", pubDay)
                    if (startDay != null) put("startDay", startDay)
                    if (endDay != null) put("endDay", endDay)
                    put("rangeText", rangeText)
                    put("category", uiCat)
                    put("subCategory", CareerSourceCatalog.recruitmentGroup(cleanTitle, cleanSnippet, hit.url))
                    if (quotaCount != null) put("positionCount", quotaCount)
                    put("kind", kind)
                    put("analysis", CareerListingParser.deadlineStatus(notice, nowMs).orEmpty())
                    put("active", if (active) 1 else 0)
                    put("contentHash", newHash)
                    put("updatedAt", nowMs)
                }

                if (prev == null) {
                    cv.put("firstSeen", nowMs)
                    cv.put("saved", if (isSaved) 1 else 0)
                    cv.put("seen", 0)
                    cv.put("notified", if (markAsNotified) 1 else 0)
                    db.insertWithOnConflict(CareerLocalDbHelper.TABLE_LISTINGS, null, cv, SQLiteDatabase.CONFLICT_IGNORE)
                } else {
                    if (isSaved) cv.put("saved", 1)
                    if (markAsNotified) cv.put("notified", 1)
                    db.update(CareerLocalDbHelper.TABLE_LISTINGS, cv, "id = ?", arrayOf(id))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return diffs
    }

    fun markSaved(context: Context, url: String, title: String, saved: Boolean) {
        val db = dbHelper(context).writableDatabase
        val id = CareerSearchEngine.fingerprint(title, url)
        val cv = ContentValues().apply { put("saved", if (saved) 1 else 0) }
        val updated = db.update(CareerLocalDbHelper.TABLE_LISTINGS, cv, "id = ? OR url = ?", arrayOf(id, url))
        if (updated == 0 && saved && title.isNotBlank()) {
            upsertListings(context, listOf(Net.Hit(title, url, "")), setOf(url.lowercase(Locale.ROOT)))
        }
    }

    /** İlanın belge metni her kaydedildiğinde artar; yalnız o ilanın hazır kartı yenilenir. */
    private val bodyRevisions = java.util.concurrent.ConcurrentHashMap<String, Int>()

    fun bodyTextRevision(idOrUrl: String): Int = bodyRevisions[idOrUrl] ?: 0

    fun saveListingBodyText(context: Context, idOrUrl: String, title: String, bodyText: String) {
        val clean = bodyText.trim().take(120_000)
        if (clean.isBlank()) return
        val key = if (idOrUrl.startsWith("https://") || idOrUrl.startsWith("content://")) {
            CareerSearchEngine.fingerprint(title.ifBlank { idOrUrl }, idOrUrl)
        } else {
            idOrUrl
        }
        val db = dbHelper(context).writableDatabase
        val cv = ContentValues().apply {
            put("id", key)
            put("body", clean)
        }
        db.insertWithOnConflict(CareerLocalDbHelper.TABLE_LISTING_TEXT, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        bodyRevisions.merge(idOrUrl, 1, Int::plus)
    }

    fun getListingBodyText(context: Context, idOrUrl: String, title: String = ""): String? {
        val db = dbHelper(context).readableDatabase
        val candidates = listOfNotNull(
            idOrUrl.takeIf { it.isNotBlank() },
            if (idOrUrl.startsWith("https://") || idOrUrl.startsWith("content://")) {
                CareerSearchEngine.fingerprint(title.ifBlank { idOrUrl }, idOrUrl)
            } else null
        ).distinct()
        for (k in candidates) {
            db.rawQuery("SELECT body FROM ${CareerLocalDbHelper.TABLE_LISTING_TEXT} WHERE id = ? LIMIT 1", arrayOf(k)).use { c ->
                if (c.moveToFirst()) return c.getString(0)
            }
        }
        return null
    }

    fun getListingsOrdered(context: Context, limit: Int = 200): List<LocalListingRow> {
        val db = dbHelper(context).readableDatabase
        val out = ArrayList<LocalListingRow>()
        db.rawQuery(
            "SELECT id, url, institution, title, logoUrl, source, snippet, publishedDay, startDay, endDay, rangeText, category, subCategory, positionCount, kind, pdfFile, reqJson, analysis, firstSeen, active, saved, seen, notified, remindedDay, contentHash FROM ${CareerLocalDbHelper.TABLE_LISTINGS} ORDER BY publishedDay DESC, firstSeen DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out += LocalListingRow(
                    id = c.getString(0),
                    url = c.getString(1),
                    institution = c.getString(2),
                    title = c.getString(3),
                    logoUrl = c.getString(4),
                    source = c.getString(5),
                    snippet = c.getString(6),
                    publishedDay = c.getInt(7),
                    startDay = if (c.isNull(8)) null else c.getInt(8),
                    endDay = if (c.isNull(9)) null else c.getInt(9),
                    rangeText = c.getString(10),
                    category = c.getString(11),
                    subCategory = c.getString(12),
                    positionCount = if (c.isNull(13)) null else c.getInt(13),
                    kind = c.getString(14),
                    pdfFile = c.getString(15),
                    reqJson = c.getString(16),
                    analysis = c.getString(17),
                    firstSeen = c.getLong(18),
                    active = c.getInt(19) != 0,
                    saved = c.getInt(20) != 0,
                    seen = c.getInt(21) != 0,
                    notified = c.getInt(22) != 0,
                    remindedDay = if (c.isNull(23)) null else c.getInt(23),
                    contentHash = c.getString(24)
                )
            }
        }
        return out
    }

    fun getListingsNeedingDeadlineReminder(context: Context, nowMs: Long = System.currentTimeMillis()): List<Pair<LocalListingRow, Long>> {
        val todayKey = dayKeyFromMillis(nowMs)
        return getListingsOrdered(context, 250).mapNotNull { row ->
            val end = row.endDay ?: return@mapNotNull null
            if (!row.active) return@mapNotNull null
            if (row.remindedDay == todayKey) return@mapNotNull null
            val remaining = daysRemainingBetweenKeys(todayKey, end)
            if (remaining in 0L..1L && (row.saved || row.kind == "KAMU")) {
                row to remaining
            } else null
        }
    }

    fun markRemindedDay(context: Context, id: String, dayKey: Int) {
        val db = dbHelper(context).writableDatabase
        val cv = ContentValues().apply { put("remindedDay", dayKey) }
        db.update(CareerLocalDbHelper.TABLE_LISTINGS, cv, "id = ?", arrayOf(id))
    }

    fun getStats(context: Context): LocalDbStats {
        val db = dbHelper(context).readableDatabase
        fun scalar(sql: String): Int = db.rawQuery(sql, null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        return LocalDbStats(
            totalListings = scalar("SELECT COUNT(*) FROM ${CareerLocalDbHelper.TABLE_LISTINGS}"),
            activeListings = scalar("SELECT COUNT(*) FROM ${CareerLocalDbHelper.TABLE_LISTINGS} WHERE active = 1"),
            savedListings = scalar("SELECT COUNT(*) FROM ${CareerLocalDbHelper.TABLE_LISTINGS} WHERE saved = 1"),
            storedFullTexts = scalar("SELECT COUNT(*) FROM ${CareerLocalDbHelper.TABLE_LISTING_TEXT}")
        )
    }
}
