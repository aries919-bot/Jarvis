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
import java.io.IOException
import java.net.URI
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class FootballMatch(
    val dateDdMmYyyy: String,
    val timeHhMm: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeScore: String = "",
    val awayScore: String = "",
    val sourceName: String = ""
) {
    fun opponentFor(selectedTeam: String): String {
        return when {
            FootballScheduleParser.matchesTeam(selectedTeam, homeTeam) -> awayTeam
            FootballScheduleParser.matchesTeam(selectedTeam, awayTeam) -> homeTeam
            else -> awayTeam
        }
    }

    val isPlayed: Boolean
        get() = homeScore.isNotBlank() && awayScore.isNotBlank()
}

data class FootballScheduleResult(
    val ok: Boolean,
    val matches: List<FootballMatch>,
    val sourceName: String,
    val statusMessage: String,
    val fetchedAtMs: Long
)

object FootballTeams {
    val superLigTeams = listOf(
        "Galatasaray",
        "Fenerbahçe",
        "Beşiktaş",
        "Trabzonspor",
        "Başakşehir",
        "Göztepe",
        "Samsunspor",
        "Konyaspor",
        "Alanyaspor",
        "Çaykur Rizespor",
        "Kasımpaşa",
        "Gaziantep FK",
        "Gençlerbirliği",
        "Kocaelispor",
        "Eyüpspor",
        "Amed Sportif",
        "Çorum FK",
        "Erzurumspor FK"
    )
}

object FootballPreferences {
    const val KEY_FAVORITE_TEAM = "aries_football_favorite_team"
    private const val KEY_NOTIFIED_MATCH = "aries_football_notified_match_v1"
    private const val KEY_CACHE_JSON = "aries_football_schedule_cache_v1"
    private const val KEY_CACHE_TS = "aries_football_schedule_ts_v1"
    private const val KEY_CACHE_SOURCE = "aries_football_schedule_source_v1"

    fun getFavoriteTeam(prefs: SharedPreferences): String =
        prefs.getString(KEY_FAVORITE_TEAM, "").orEmpty().trim()

    fun setFavoriteTeam(prefs: SharedPreferences, team: String) {
        val clean = team.trim()
        prefs.edit().apply {
            if (clean.isEmpty()) remove(KEY_FAVORITE_TEAM) else putString(KEY_FAVORITE_TEAM, clean)
        }.apply()
    }

    fun matchNotifyKey(team: String, match: FootballMatch): String =
        "${match.dateDdMmYyyy}|${FootballScheduleParser.normalizeTeamName(team)}|${FootballScheduleParser.normalizeTeamName(match.opponentFor(team))}"

    fun wasMatchNotified(prefs: SharedPreferences, matchKey: String): Boolean =
        prefs.getString(KEY_NOTIFIED_MATCH, "") == matchKey

    fun markMatchNotified(prefs: SharedPreferences, matchKey: String) {
        prefs.edit().putString(KEY_NOTIFIED_MATCH, matchKey).apply()
    }

    fun saveCache(prefs: SharedPreferences, result: FootballScheduleResult) {
        if (!result.ok || result.matches.isEmpty()) return
        val arr = JSONArray()
        result.matches.forEach { m ->
            arr.put(
                JSONObject()
                    .put("date", m.dateDdMmYyyy)
                    .put("time", m.timeHhMm)
                    .put("home", m.homeTeam)
                    .put("away", m.awayTeam)
                    .put("homeScore", m.homeScore)
                    .put("awayScore", m.awayScore)
                    .put("source", m.sourceName)
            )
        }
        prefs.edit()
            .putString(KEY_CACHE_JSON, arr.toString())
            .putLong(KEY_CACHE_TS, result.fetchedAtMs)
            .putString(KEY_CACHE_SOURCE, result.sourceName)
            .apply()
    }

    fun readCache(prefs: SharedPreferences): FootballScheduleResult? {
        val raw = prefs.getString(KEY_CACHE_JSON, null).orEmpty()
        val ts = prefs.getLong(KEY_CACHE_TS, 0L)
        if (raw.isBlank() || ts <= 0L) return null
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return null
        val out = ArrayList<FootballMatch>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val d = o.optString("date").trim()
            val h = o.optString("home").trim()
            val a = o.optString("away").trim()
            if (d.isBlank() || h.isBlank() || a.isBlank()) continue
            out += FootballMatch(
                dateDdMmYyyy = d,
                timeHhMm = o.optString("time").trim(),
                homeTeam = h,
                awayTeam = a,
                homeScore = o.optString("homeScore").trim(),
                awayScore = o.optString("awayScore").trim(),
                sourceName = o.optString("source").trim()
            )
        }
        if (out.isEmpty()) return null
        val src = prefs.getString(KEY_CACHE_SOURCE, "TFF").orEmpty()
        return FootballScheduleResult(
            ok = true,
            matches = out,
            sourceName = src,
            statusMessage = "Önbellek ($src)",
            fetchedAtMs = ts
        )
    }
}

object FootballScheduleParser {
    private val trLocale = Locale("tr", "TR")
    private val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")
    private val dateRegex = Regex("""^\d{2}\.\d{2}\.\d{4}$""")
    private val timeRegex = Regex("""^\d{2}:\d{2}$""")

    fun normalizeTeamName(raw: String): String {
        val stripped = raw.lowercase(trLocale)
            .replace('ı', 'i')
            .replace('ş', 's')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace('â', 'a')
            .replace('î', 'i')
            .replace('û', 'u')
            .replace(Regex("""\ba\.?\s*ş\.?\b"""), " ")
            .replace(Regex("""\b(fk|sk|kulubu|kulübü|futbol|sportif|faaliyetler|istanbul|tümosan|tumosan|corendon|arca|caykur|çaykur)\b"""), " ")
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return stripped
    }

    fun matchesTeam(selectedTeam: String, candidateTeam: String): Boolean {
        val sel = normalizeTeamName(selectedTeam)
        val cand = normalizeTeamName(candidateTeam)
        if (sel.isBlank() || cand.isBlank()) return false
        if (sel == cand) return true
        val selWords = sel.split(" ").filter { it.length >= 4 }
        if (selWords.isEmpty()) return cand.contains(sel)
        return selWords.all { word -> cand.contains(word) }
    }

    fun parseTffSuperLigHtml(html: String): List<FootballMatch> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html)
        val out = ArrayList<FootballMatch>()
        val rows = doc.select("[id*=dtlHaftaninMaclari][id$=_ayrt1]")
        for (row in rows) {
            val dateText = row.selectFirst("[id$=_lblTarih]")?.text()?.trim().orEmpty()
            val timeText = row.selectFirst("[id$=_lblSaat]")?.text()?.trim().orEmpty()
            val homeText = row.selectFirst("[id$=_Label4]")?.text()?.trim().orEmpty()
            val awayText = row.selectFirst("[id$=_Label1]")?.text()?.trim().orEmpty()
            val homeScore = row.selectFirst("[id$=_Label5]")?.text()?.trim().orEmpty()
            val awayScore = row.selectFirst("[id$=_Label6]")?.text()?.trim().orEmpty()

            if (!dateRegex.matches(dateText)) continue
            if (homeText.isBlank() || awayText.isBlank()) continue
            val cleanTime = if (timeRegex.matches(timeText)) timeText else "--"

            out += FootballMatch(
                dateDdMmYyyy = dateText,
                timeHhMm = cleanTime,
                homeTeam = homeText,
                awayTeam = awayText,
                homeScore = homeScore.takeIf { it.all(Char::isDigit) } ?: "",
                awayScore = awayScore.takeIf { it.all(Char::isDigit) } ?: "",
                sourceName = "TFF Süper Lig"
            )
        }
        return out
    }

    fun parseTheSportsDbJson(json: String): List<FootballMatch> {
        if (json.isBlank()) return emptyList()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val events = root.optJSONArray("events") ?: return emptyList()
        val utcParser = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dateOutFmt = SimpleDateFormat("dd.MM.yyyy", trLocale).apply { timeZone = istanbulTz }
        val timeOutFmt = SimpleDateFormat("HH:mm", trLocale).apply { timeZone = istanbulTz }

        val out = ArrayList<FootballMatch>()
        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val home = ev.optString("strHomeTeam").trim()
            val away = ev.optString("strAwayTeam").trim()
            val dateStr = ev.optString("dateEvent").trim()
            val timeRaw = ev.optString("strTime").trim().take(5)
            if (home.isBlank() || away.isBlank() || !Regex("""^\d{4}-\d{2}-\d{2}$""").matches(dateStr)) {
                continue
            }
            var ddMmYyyy = ""
            var hhMm = "--"
            if (timeRegex.matches(timeRaw)) {
                val parsed = runCatching { utcParser.parse("$dateStr $timeRaw") }.getOrNull()
                if (parsed != null) {
                    ddMmYyyy = dateOutFmt.format(parsed)
                    hhMm = timeOutFmt.format(parsed)
                }
            }
            if (ddMmYyyy.isBlank()) {
                val parts = dateStr.split("-")
                ddMmYyyy = "${parts[2]}.${parts[1]}.${parts[0]}"
            }
            out += FootballMatch(
                dateDdMmYyyy = ddMmYyyy,
                timeHhMm = hhMm,
                homeTeam = home,
                awayTeam = away,
                homeScore = ev.optString("intHomeScore").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                awayScore = ev.optString("intAwayScore").takeIf { it.isNotBlank() && it != "null" }.orEmpty(),
                sourceName = "TheSportsDB"
            )
        }
        return out
    }

    fun formatDateDdMmYyyy(epochMs: Long): String =
        SimpleDateFormat("dd.MM.yyyy", trLocale).apply { timeZone = istanbulTz }.format(Date(epochMs))

    fun findTodaysMatchForTeam(
        team: String,
        matches: List<FootballMatch>,
        nowMs: Long = System.currentTimeMillis()
    ): FootballMatch? {
        if (team.isBlank()) return null
        val today = formatDateDdMmYyyy(nowMs)
        return matches.firstOrNull { match ->
            match.dateDdMmYyyy == today &&
                (matchesTeam(team, match.homeTeam) || matchesTeam(team, match.awayTeam))
        }
    }

    fun findNextMatchForTeam(
        team: String,
        matches: List<FootballMatch>,
        nowMs: Long = System.currentTimeMillis()
    ): FootballMatch? {
        if (team.isBlank()) return null
        val todayStart = Calendar.getInstance(istanbulTz, trLocale).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dateFmt = SimpleDateFormat("dd.MM.yyyy", trLocale).apply {
            isLenient = false
            timeZone = istanbulTz
        }
        return matches
            .filter { matchesTeam(team, it.homeTeam) || matchesTeam(team, it.awayTeam) }
            .mapNotNull { m ->
                val d = runCatching { dateFmt.parse(m.dateDdMmYyyy)?.time }.getOrNull() ?: return@mapNotNull null
                if (d >= todayStart) Pair(d, m) else null
            }
            .minByOrNull { it.first }
            ?.second
    }

    fun formatNotificationText(selectedTeam: String, match: FootballMatch): String {
        val opponent = match.opponentFor(selectedTeam)
        val timeLabel = match.timeHhMm.takeIf { it.isNotBlank() } ?: "--"
        return "Bugün maç var: $opponent, $timeLabel"
    }
}

object FootballScheduleRepository {
    const val TFF_SUPER_LIG_URL = "https://www.tff.org/default.aspx?pageID=198"
    private const val THESPORTSDB_SUPER_LIG_URL = "https://www.thesportsdb.com/api/v1/json/123/eventsnextleague.php?id=4339"
    private const val CACHE_TTL_MS = 30 * 60_000L

    fun fetchSchedule(context: Context, force: Boolean = false): FootballScheduleResult {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("j", Context.MODE_PRIVATE)
        if (!force) {
            val cached = FootballPreferences.readCache(prefs)
            if (cached != null && (System.currentTimeMillis() - cached.fetchedAtMs) in 0 until CACHE_TTL_MS) {
                return cached
            }
        }

        val tffOutcome = fetchFromTff(app)
        if (tffOutcome != null && tffOutcome.matches.isNotEmpty()) {
            FootballPreferences.saveCache(prefs, tffOutcome)
            return tffOutcome
        }

        val sportsDbOutcome = fetchFromTheSportsDb(app)
        if (sportsDbOutcome != null && sportsDbOutcome.matches.isNotEmpty()) {
            FootballPreferences.saveCache(prefs, sportsDbOutcome)
            return sportsDbOutcome
        }

        return FootballScheduleResult(
            ok = false,
            matches = emptyList(),
            sourceName = "",
            statusMessage = "Maç bilgisi alınamadı",
            fetchedAtMs = System.currentTimeMillis()
        )
    }

    private fun fetchFromTff(context: Context): FootballScheduleResult? {
        return try {
            val uri = URI(TFF_SUPER_LIG_URL)
            val host = uri.host.orEmpty()
            val path = (uri.rawPath ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")
            val rules = RobotsTxtPolicy.rulesForHost(host)
            if (!RobotsTxtPolicy.isPathAllowed(rules, path)) {
                AppDiagnostics.recordError(context, "Futbol", "TFF Süper Lig", 403, "robots.txt kısıtı")
                return null
            }
            HostRateLimiter.acquire(host, maxOf(rules.crawlDelayMs, 800L))
            val conn = Net.openSafeHttpsConnection(
                initialUrl = TFF_SUPER_LIG_URL,
                connectTimeoutMs = 8000,
                readTimeoutMs = 15000,
                extraHeaders = mapOf("Accept-Language" to "tr-TR,tr;q=0.9")
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    runCatching { conn.errorStream?.close() }
                    AppDiagnostics.recordError(context, "Futbol", "TFF Süper Lig", code, "HTTP $code")
                    return null
                }
                val bytes = conn.inputStream.use { Net.readLimitedBytes(it, 1024 * 1024) }
                val charset = resolveTffCharset(conn.contentType)
                val html = String(bytes, charset)
                val matches = FootballScheduleParser.parseTffSuperLigHtml(html)
                if (matches.isEmpty()) {
                    AppDiagnostics.recordError(context, "Futbol", "TFF Süper Lig", code, "Fikstür satırı çözümlenemedi")
                    return null
                }
                AppDiagnostics.recordSuccess(context, "Futbol", "TFF Süper Lig", code, matches.size, "Resmî fikstür güncellendi")
                FootballScheduleResult(
                    ok = true,
                    matches = matches,
                    sourceName = "TFF Süper Lig",
                    statusMessage = "${matches.size} maç okundu (TFF)",
                    fetchedAtMs = System.currentTimeMillis()
                )
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            AppDiagnostics.recordError(context, "Futbol", "TFF Süper Lig", null, DiagnosticsSanitizer.maskReason(e.message ?: "Hata"))
            null
        }
    }

    private fun fetchFromTheSportsDb(context: Context): FootballScheduleResult? {
        return try {
            val uri = URI(THESPORTSDB_SUPER_LIG_URL)
            val host = uri.host.orEmpty()
            val path = (uri.rawPath ?: "/") + (uri.rawQuery?.let { "?$it" } ?: "")
            val rules = RobotsTxtPolicy.rulesForHost(host)
            if (!RobotsTxtPolicy.isPathAllowed(rules, path)) {
                AppDiagnostics.recordError(context, "Futbol", "TheSportsDB", 403, "robots.txt kısıtı")
                return null
            }
            HostRateLimiter.acquire(host, maxOf(rules.crawlDelayMs, 800L))
            val conn = Net.openSafeHttpsConnection(
                initialUrl = THESPORTSDB_SUPER_LIG_URL,
                connectTimeoutMs = 8000,
                readTimeoutMs = 15000
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    runCatching { conn.errorStream?.close() }
                    AppDiagnostics.recordError(context, "Futbol", "TheSportsDB", code, "HTTP $code")
                    return null
                }
                val json = conn.inputStream.use { Net.readLimitedText(it, 512 * 1024) }
                val matches = FootballScheduleParser.parseTheSportsDbJson(json)
                if (matches.isEmpty()) {
                    AppDiagnostics.recordError(context, "Futbol", "TheSportsDB", code, "Maç kaydı bulunamadı")
                    return null
                }
                AppDiagnostics.recordSuccess(context, "Futbol", "TheSportsDB", code, matches.size, "Süper Lig fikstürü alındı")
                FootballScheduleResult(
                    ok = true,
                    matches = matches,
                    sourceName = "TheSportsDB",
                    statusMessage = "${matches.size} maç okundu (TheSportsDB)",
                    fetchedAtMs = System.currentTimeMillis()
                )
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            AppDiagnostics.recordError(context, "Futbol", "TheSportsDB", null, DiagnosticsSanitizer.maskReason(e.message ?: "Hata"))
            null
        }
    }

    private fun resolveTffCharset(contentType: String?): Charset {
        val raw = contentType.orEmpty().lowercase(Locale.ROOT)
        val fromHeader = Regex("""charset=([a-z0-9\-_]+)""").find(raw)?.groupValues?.getOrNull(1)
        if (!fromHeader.isNullOrBlank()) {
            runCatching { return Charset.forName(fromHeader) }
        }
        return runCatching { Charset.forName("windows-1254") }.getOrDefault(Charsets.UTF_8)
    }
}

object FootballMatchScheduler {
    private const val UNIQUE_WORK = "aries_football_match_check_8h"
    internal const val CHANNEL_ID = "aries_football_match_day"
    private const val NOTIF_ID = 7301

    fun scheduleIfSelected(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("j", Context.MODE_PRIVATE)
        val team = FootballPreferences.getFavoriteTeam(prefs)
        val wm = WorkManager.getInstance(app)
        if (team.isBlank()) {
            wm.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<FootballMatchWorker>(8, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setInitialDelay(initialMorningDelayMs(), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    internal fun initialMorningDelayMs(nowMs: Long = System.currentTimeMillis()): Long {
        val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")
        val nowCal = Calendar.getInstance(istanbulTz).apply { timeInMillis = nowMs }
        val hour = nowCal.get(Calendar.HOUR_OF_DAY)
        // Zaten sabah-gün penceresindeyse (07:30-19:00), ilk kontrol kısa süre içinde çalışsın; yoksa sonraki 08:30'u bekle.
        if (hour in 7..18) return 0L
        val next = Calendar.getInstance(istanbulTz).apply {
            timeInMillis = nowMs
            if (hour >= 19) add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (next.timeInMillis - nowMs).coerceAtLeast(0L)
    }

    internal fun notifyIfMatchToday(
        context: Context,
        team: String,
        matches: List<FootballMatch>,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (team.isBlank() || matches.isEmpty()) return false
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("j", Context.MODE_PRIVATE)
        val match = FootballScheduleParser.findTodaysMatchForTeam(team, matches, nowMs) ?: return false
        val key = FootballPreferences.matchNotifyKey(team, match)
        if (FootballPreferences.wasMatchNotified(prefs, key)) return false

        val hour = Calendar.getInstance(TimeZone.getTimeZone("Europe/Istanbul")).apply {
            timeInMillis = nowMs
        }.get(Calendar.HOUR_OF_DAY)
        if (hour < 6 || hour >= 23) return false

        if (Build.VERSION.SDK_INT >= 33 &&
            app.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Tutulan Takım Maç Bildirimleri",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val pi = PendingIntent.getActivity(
            app,
            NOTIF_ID,
            Intent(app, NewsActivity::class.java).apply {
                putExtra(NewsActivity.EXTRA_NEWS_TAB, NewsTab.SPORTS.index)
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
        val body = FootballScheduleParser.formatNotificationText(team, match)
        val notification = builder
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(team)
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        manager.notify(NOTIF_ID, notification)
        FootballPreferences.markMatchNotified(prefs, key)
        return true
    }
}

class FootballMatchWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val team = FootballPreferences.getFavoriteTeam(prefs)
        if (team.isBlank()) return Result.success()

        val result = FootballScheduleRepository.fetchSchedule(applicationContext, force = true)
        if (result.ok && result.matches.isNotEmpty()) {
            FootballMatchScheduler.notifyIfMatchToday(applicationContext, team, result.matches)
        }
        return Result.success()
    }
}
