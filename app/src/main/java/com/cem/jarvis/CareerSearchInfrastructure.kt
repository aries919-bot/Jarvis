package com.cem.jarvis

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class CareerVerificationLevel(val badgeLabel: String) {
    OFFICIAL_DIRECT("Resmî kaynak doğrulandı"),
    TRUSTED_INDEXED("Güvenilir alan adı · kaynakta doğrula"),
    SEARCH_UNVERIFIED("Arama sonucu, doğrulanmadı")
}

data class CareerSourceHealth(
    val id: String,
    val name: String,
    val url: String,
    val ok: Boolean,
    val itemCount: Int,
    val statusText: String,
    val checkedAtMs: Long,
    val verificationLevel: CareerVerificationLevel = CareerVerificationLevel.OFFICIAL_DIRECT,
    val requiresOfficialBrowserOnly: Boolean = false,
    val lastSuccessAtMs: Long = if (ok) checkedAtMs else 0L,
    val lastErrorAtMs: Long = if (!ok) checkedAtMs else 0L,
    val sourceType: String = inferSourceType(url, requiresOfficialBrowserOnly)
) {
    val openListingCount: Int get() = itemCount

    fun isStale(nowMs: Long = System.currentTimeMillis(), maxAgeMs: Long = 3L * 3600_000L): Boolean {
        val ref = if (lastSuccessAtMs > 0L) lastSuccessAtMs else checkedAtMs
        return ref <= 0L || (nowMs - ref) >= maxAgeMs
    }

    fun staleLabel(nowMs: Long = System.currentTimeMillis()): String {
        val ref = if (lastSuccessAtMs > 0L) lastSuccessAtMs else checkedAtMs
        return when {
            ref <= 0L -> "Henüz taranmadı"
            isStale(nowMs) -> "Eski veri (>3 sa)"
            else -> "Güncel"
        }
    }

    companion object {
        fun inferSourceType(url: String, authOnly: Boolean = false): String {
            val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
            return when {
                authOnly || host.contains("kariyerkapisi") || host.contains("turkiye.gov.tr") -> "Kariyer Kapısı / e-Devlet"
                host.contains("osym.gov.tr") -> "ÖSYM"
                host.contains("iskur.gov.tr") -> "İŞKUR"
                host.endsWith(".bel.tr") -> "Belediye"
                host.contains("ilan.gov.tr") || host.contains("kamuilan.sbb.gov.tr") || host.endsWith(".gov.tr") -> "Resmî Kurum"
                host.contains("memur365") || host.contains("memurlar.net") -> "Haber Keşif"
                host.contains("kariyer.net") || host.contains("eleman.net") || host.contains("secretcv") -> "İlan Platformu"
                else -> "İşveren / Portal"
            }
        }
    }
}

/**
 * Per-provider circuit breaker: stops querying providers that return CAPTCHAs,
 * security challenges, or repeated HTTP/network errors during cooldown.
 * Never attempts CAPTCHA bypass.
 */
class ProviderCircuitBreaker(
    private val clock: () -> Long = System::currentTimeMillis,
    private val transientFailureThreshold: Int = 3,
    private val transientCooldownMs: Long = 3L * 60_000L,
    private val challengeCooldownMs: Long = 15L * 60_000L
) {
    enum class State { CLOSED, OPEN, HALF_OPEN }

    private data class Record(
        var state: State = State.CLOSED,
        var consecutiveFailures: Int = 0,
        var openUntilMs: Long = 0L,
        var lastReason: String = "",
        var probeInFlight: Boolean = false
    )

    private val records = ConcurrentHashMap<String, Record>()

    @Synchronized
    fun canAttempt(providerId: String): Boolean {
        val rec = records[providerId] ?: return true
        return when (rec.state) {
            State.CLOSED -> true
            State.OPEN -> {
                if (clock() >= rec.openUntilMs) {
                    rec.state = State.HALF_OPEN
                    rec.probeInFlight = true
                    true
                } else {
                    false
                }
            }
            State.HALF_OPEN -> {
                if (!rec.probeInFlight) {
                    rec.probeInFlight = true
                    true
                } else {
                    false
                }
            }
        }
    }

    @Synchronized
    fun stateOf(providerId: String): State {
        val rec = records[providerId] ?: return State.CLOSED
        if (rec.state == State.OPEN && clock() >= rec.openUntilMs) {
            rec.state = State.HALF_OPEN
            rec.probeInFlight = false
        }
        return rec.state
    }

    @Synchronized
    fun reasonOf(providerId: String): String = records[providerId]?.lastReason.orEmpty()

    @Synchronized
    fun recordSuccess(providerId: String) {
        records[providerId] = Record(
            state = State.CLOSED,
            consecutiveFailures = 0,
            openUntilMs = 0L,
            lastReason = "",
            probeInFlight = false
        )
    }

    @Synchronized
    fun recordFailure(providerId: String, reason: String, isSecurityChallengeOrRateLimit: Boolean = false) {
        val rec = records.getOrPut(providerId) { Record() }
        rec.consecutiveFailures += 1
        rec.lastReason = reason
        rec.probeInFlight = false
        val now = clock()
        if (isSecurityChallengeOrRateLimit || rec.state == State.HALF_OPEN || rec.consecutiveFailures >= transientFailureThreshold) {
            rec.state = State.OPEN
            rec.openUntilMs = now + if (isSecurityChallengeOrRateLimit) challengeCooldownMs else transientCooldownMs
        }
    }

    @Synchronized
    fun reset() {
        records.clear()
    }
}

/**
 * 30-minute in-memory query cache to prevent redundant network scans and polite rate pressure.
 */
class CareerSearchCache<T>(
    private val ttlMs: Long = 30L * 60_000L,
    private val maxEntries: Int = 64,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private data class Entry<T>(val value: T, val expiresAtMs: Long)

    private val entries = LinkedHashMap<String, Entry<T>>(16, 0.75f, true)

    @Synchronized
    fun get(key: String): T? {
        val item = entries[key] ?: return null
        if (clock() >= item.expiresAtMs) {
            entries.remove(key)
            return null
        }
        return item.value
    }

    @Synchronized
    fun put(key: String, value: T) {
        val now = clock()
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val next = iterator.next()
            if (now >= next.value.expiresAtMs) iterator.remove()
        }
        entries[key] = Entry(value, now + ttlMs)
        while (entries.size > maxEntries) {
            val eldest = entries.keys.firstOrNull() ?: break
            entries.remove(eldest)
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun size(): Int = entries.size
}

/**
 * Lightweight robots.txt parser and per-host cache honoring Disallow/Allow/Crawl-delay
 * for AriesKaynakTara and wildcard (*).
 */
object RobotsTxtPolicy {
    data class Rules(
        val allowPrefixes: List<String> = emptyList(),
        val disallowPrefixes: List<String> = emptyList(),
        val crawlDelayMs: Long = 1200L
    )

    private data class CachedRules(val rules: Rules, val expiresAtMs: Long)
    private val cache = ConcurrentHashMap<String, CachedRules>()
    private const val CACHE_TTL_MS = 6L * 3600_000L

    fun parseRobotsTxt(content: String, agentToken: String = "arieskaynaktara"): Rules {
        val specificAllow = mutableListOf<String>()
        val specificDisallow = mutableListOf<String>()
        var specificDelay: Long? = null

        val wildcardAllow = mutableListOf<String>()
        val wildcardDisallow = mutableListOf<String>()
        var wildcardDelay: Long? = null

        var activeGroup = ""
        var hasSpecific = false
        content.lineSequence().forEach { rawLine ->
            val clean = rawLine.substringBefore('#').trim()
            if (clean.isEmpty()) return@forEach
            val idx = clean.indexOf(':')
            if (idx <= 0) return@forEach
            val key = clean.substring(0, idx).trim().lowercase(Locale.ROOT)
            val value = clean.substring(idx + 1).trim()
            when (key) {
                "user-agent" -> {
                    val agent = value.lowercase(Locale.ROOT)
                    activeGroup = when {
                        agent.contains(agentToken) -> {
                            hasSpecific = true
                            "specific"
                        }
                        agent == "*" -> "wildcard"
                        else -> "other"
                    }
                }
                "disallow" -> {
                    if (value.isNotBlank()) {
                        when (activeGroup) {
                            "specific" -> specificDisallow += value
                            "wildcard" -> wildcardDisallow += value
                        }
                    }
                }
                "allow" -> {
                    if (value.isNotBlank()) {
                        when (activeGroup) {
                            "specific" -> specificAllow += value
                            "wildcard" -> wildcardAllow += value
                        }
                    }
                }
                "crawl-delay" -> {
                    val sec = value.toDoubleOrNull()
                    if (sec != null && sec > 0.0) {
                        val ms = (sec * 1000.0).toLong().coerceIn(500L, 15_000L)
                        when (activeGroup) {
                            "specific" -> specificDelay = ms
                            "wildcard" -> wildcardDelay = ms
                        }
                    }
                }
            }
        }
        return if (hasSpecific) {
            Rules(specificAllow, specificDisallow, specificDelay ?: wildcardDelay ?: 1200L)
        } else {
            Rules(wildcardAllow, wildcardDisallow, wildcardDelay ?: 1200L)
        }
    }

    fun isPathAllowed(rules: Rules, pathAndQuery: String): Boolean {
        val target = if (pathAndQuery.startsWith("/")) pathAndQuery else "/$pathAndQuery"
        val bestAllow = rules.allowPrefixes.filter { target.startsWith(it) }.maxOfOrNull { it.length } ?: -1
        val bestDisallow = rules.disallowPrefixes.filter {
            it == "/" || target.startsWith(it)
        }.maxOfOrNull { it.length } ?: -1
        if (bestDisallow < 0) return true
        return bestAllow >= bestDisallow
    }

    fun rulesForHost(host: String, clock: () -> Long = System::currentTimeMillis): Rules {
        val norm = host.lowercase(Locale.ROOT).trim()
        val existing = cache[norm]
        if (existing != null && clock() < existing.expiresAtMs) return existing.rules

        val fetched = runCatching {
            val conn = Net.openSafeHttpsConnection("https://$norm/robots.txt", 4000, 5000)
            try {
                val code = conn.responseCode
                when {
                    code in 200..299 -> {
                        val text = conn.inputStream.use { Net.readLimitedText(it, 64 * 1024) }
                        parseRobotsTxt(text)
                    }
                    code == 404 || code == 410 -> Rules()
                    else -> Rules(disallowPrefixes = emptyList(), crawlDelayMs = 2000L)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(Rules(crawlDelayMs = 1500L))

        cache[norm] = CachedRules(fetched, clock() + CACHE_TTL_MS)
        return fetched
    }

    fun clearCache() {
        cache.clear()
    }
}

/**
 * Enforces a polite minimum interval between requests to the same host.
 */
object HostRateLimiter {
    private val lastRequestAt = ConcurrentHashMap<String, Long>()
    private val hostLocks = ConcurrentHashMap<String, Any>()

    fun acquire(host: String, minIntervalMs: Long = 1200L) {
        val norm = host.lowercase(Locale.ROOT).trim()
        if (norm.isBlank()) return
        val lock = hostLocks.getOrPut(norm) { Any() }
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val prev = lastRequestAt[norm] ?: 0L
            val waitMs = (prev + minIntervalMs) - now
            if (waitMs > 0L) {
                runCatching { Thread.sleep(waitMs.coerceAtMost(10_000L)) }
            }
            lastRequestAt[norm] = System.currentTimeMillis()
        }
    }
}

object CareerHitProvenance {
    private val labels = ConcurrentHashMap<String, CareerVerificationLevel>()

    fun record(title: String, url: String, level: CareerVerificationLevel) {
        val fp = CareerSearchEngine.fingerprint(title, url)
        val existing = labels[fp]
        if (existing == null || level.ordinal < existing.ordinal) {
            labels[fp] = level
        }
    }

    fun levelFor(title: String, url: String): CareerVerificationLevel {
        val fp = CareerSearchEngine.fingerprint(title, url)
        labels[fp]?.let { return it }
        return if (CareerSourceCatalog.isTrustedUrl(url) &&
            !CareerSourceCatalog.isSecondary(url) &&
            !CareerSourceCatalog.isNewsDiscoverySource(url)
        ) {
            CareerVerificationLevel.TRUSTED_INDEXED
        } else {
            CareerVerificationLevel.SEARCH_UNVERIFIED
        }
    }

    fun clear() {
        labels.clear()
    }
}

object CareerSourceHealthStore {
    const val KEY_HEALTH_JSON = "career_source_health_json"
    const val KEY_OK_COUNT = "career_last_scan_ok_sources"
    const val KEY_TOTAL_COUNT = "career_last_scan_total_sources"

    fun save(prefs: SharedPreferences, items: List<CareerSourceHealth>) {
        val previousById = read(prefs).associateBy { it.id }
        val merged = items.map { item ->
            val prev = previousById[item.id]
            val mergedSuccess = when {
                item.ok && item.lastSuccessAtMs > 0L -> item.lastSuccessAtMs
                item.ok && item.checkedAtMs > 0L -> item.checkedAtMs
                else -> maxOf(item.lastSuccessAtMs, prev?.lastSuccessAtMs ?: 0L)
            }
            val mergedError = when {
                !item.ok && item.lastErrorAtMs > 0L -> item.lastErrorAtMs
                !item.ok && item.checkedAtMs > 0L -> item.checkedAtMs
                else -> maxOf(item.lastErrorAtMs, prev?.lastErrorAtMs ?: 0L)
            }
            item.copy(
                lastSuccessAtMs = mergedSuccess,
                lastErrorAtMs = mergedError,
                sourceType = item.sourceType.ifBlank { CareerSourceHealth.inferSourceType(item.url, item.requiresOfficialBrowserOnly) }
            )
        }
        val arr = JSONArray()
        merged.forEach { item ->
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("name", item.name)
                    .put("url", item.url)
                    .put("ok", item.ok)
                    .put("itemCount", item.itemCount)
                    .put("openListingCount", item.openListingCount)
                    .put("statusText", item.statusText)
                    .put("checkedAtMs", item.checkedAtMs)
                    .put("lastSuccessAtMs", item.lastSuccessAtMs)
                    .put("lastErrorAtMs", item.lastErrorAtMs)
                    .put("sourceType", item.sourceType)
                    .put("verificationLevel", item.verificationLevel.name)
                    .put("requiresOfficialBrowserOnly", item.requiresOfficialBrowserOnly)
            )
        }
        prefs.edit()
            .putString(KEY_HEALTH_JSON, arr.toString())
            .putInt(KEY_OK_COUNT, merged.count { it.ok })
            .putInt(KEY_TOTAL_COUNT, merged.size)
            .apply()
    }

    fun read(prefs: SharedPreferences): List<CareerSourceHealth> {
        val arr = runCatching { JSONArray(prefs.getString(KEY_HEALTH_JSON, "[]")) }.getOrDefault(JSONArray())
        val out = ArrayList<CareerSourceHealth>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val level = runCatching {
                CareerVerificationLevel.valueOf(o.optString("verificationLevel", CareerVerificationLevel.OFFICIAL_DIRECT.name))
            }.getOrDefault(CareerVerificationLevel.OFFICIAL_DIRECT)
            val ok = o.optBoolean("ok", false)
            val checkedAt = o.optLong("checkedAtMs", 0L)
            val url = o.optString("url")
            val authOnly = o.optBoolean("requiresOfficialBrowserOnly", false)
            out += CareerSourceHealth(
                id = o.optString("id"),
                name = o.optString("name"),
                url = url,
                ok = ok,
                itemCount = o.optInt("itemCount", o.optInt("openListingCount", 0)),
                statusText = o.optString("statusText"),
                checkedAtMs = checkedAt,
                verificationLevel = level,
                requiresOfficialBrowserOnly = authOnly,
                lastSuccessAtMs = o.optLong("lastSuccessAtMs", if (ok) checkedAt else 0L),
                lastErrorAtMs = o.optLong("lastErrorAtMs", if (!ok) checkedAt else 0L),
                sourceType = o.optString("sourceType").ifBlank { CareerSourceHealth.inferSourceType(url, authOnly) }
            )
        }
        return out
    }

    fun formatSummary(okCount: Int, totalCount: Int, timestampMs: Long): String {
        val timeText = if (timestampMs > 0L) {
            SimpleDateFormat("HH:mm", Locale("tr", "TR")).format(Date(timestampMs))
        } else "--"
        return "Son tarama $timeText, $okCount / $totalCount kaynak okundu"
    }
}

/**
 * Direct public source adapters with robots.txt checks, polite rate limiting,
 * circuit-breaker isolation, and explicit e-Devlet/auth-only handling.
 */
object CareerSourceAdapters {
    data class AdapterSpec(
        val id: String,
        val name: String,
        val url: String,
        val authGateNotice: Boolean = false
    )

    val specs = listOf(
        AdapterSpec("osym_duyuru", "ÖSYM Duyurular", "https://www.osym.gov.tr/Duyurular/Index"),
        AdapterSpec("kamu_ilan_sbb", "Kamu İlan Sistemi (SBB)", "https://kamuilan.sbb.gov.tr/"),
        AdapterSpec("iskur_esube", "İŞKUR Açık İş / Duyurular", "https://www.iskur.gov.tr/duyurular"),
        AdapterSpec("ilan_gov", "Resmî İlan Portalı (ilan.gov.tr)", "https://www.ilan.gov.tr/"),
        AdapterSpec("kariyer_kapisi", "Kariyer Kapısı (e-Devlet)", "https://kariyerkapisi.gov.tr/isealim", authGateNotice = true)
    )

    data class AdapterOutcome(
        val hits: List<Net.Hit>,
        val health: List<CareerSourceHealth>,
        val errors: List<String>
    )

    internal fun extractPublicAnnouncements(
        html: String,
        baseUrl: String,
        sourceLabel: String,
        maxItems: Int = 10
    ): List<Net.Hit> {
        if (html.isBlank()) return emptyList()
        val doc = org.jsoup.Jsoup.parse(html, baseUrl)
        val out = ArrayList<Net.Hit>()
        val seen = HashSet<String>()
        val dateFormat = java.text.SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply {
            timeZone = java.util.TimeZone.getTimeZone("Europe/Istanbul")
        }

        for (anchor in doc.select("a[href]")) {
            if (out.size >= maxItems) break
            val hrefRaw = anchor.absUrl("href").trim().ifBlank { anchor.attr("href").trim() }
            if (hrefRaw.isBlank() || hrefRaw.startsWith("#") || hrefRaw.startsWith("javascript:", true)) continue
            val safeUrl = UrlSafety.sanitizeHttpsUrl(hrefRaw) ?: continue
            if (!CareerSourceCatalog.isTrustedUrl(safeUrl)) continue

            val title = NewsFeedParser.stripHtml(anchor.text())
            if (title.length < 10 || NewsFeedParser.isGarbageHeadline(title) ||
                NewsFeedParser.isStaticInstitutionOrTable(title, sourceLabel)
            ) continue
            if (!CareerSourceCatalog.isLikelyJobResult(title, sourceLabel)) continue

            val dedupKey = safeUrl.substringBefore("#")
            if (!seen.add(dedupKey)) continue

            val containerText = NewsFeedParser.stripHtml(anchor.parent()?.text().orEmpty())
                .ifBlank { NewsFeedParser.stripHtml(anchor.closest("tr, li, div")?.text().orEmpty()) }
            val embeddedMs = NewsDateParser.extractEmbeddedDateMs("$title $containerText")
            val dateNote = if (embeddedMs != null && embeddedMs > 0L) {
                "Tarih: ${dateFormat.format(java.util.Date(embeddedMs))} · "
            } else {
                ""
            }
            val snippet = "${dateNote}$sourceLabel resmî sayfasından doğrulandı · ayrıntı ve son başvuru tarihi ilanda kontrol edilmeli."
            out += Net.Hit(title, safeUrl, snippet)
        }
        return out
    }

    internal fun looksLikeAuthOrCaptchaWall(html: String): Boolean {
        val lower = html.lowercase(Locale.ROOT)
        return listOf(
            "giris.turkiye.gov.tr",
            "e-devlet kapısı",
            "e-devlet ile giriş",
            "captcha",
            "verify you are human",
            "security challenge",
            "bot protection"
        ).any(lower::contains)
    }

    fun collectPublicSources(
        breaker: ProviderCircuitBreaker,
        nowMs: Long = System.currentTimeMillis(),
        context: android.content.Context? = null
    ): AdapterOutcome {
        val collectedHits = ArrayList<Net.Hit>()
        val healthList = ArrayList<CareerSourceHealth>()
        val errors = ArrayList<String>()

        for (spec in specs) {
            if (!breaker.canAttempt(spec.id)) {
                val reason = breaker.reasonOf(spec.id).ifBlank { "Devre kesici bekleme süresinde" }
                healthList += CareerSourceHealth(
                    id = spec.id,
                    name = spec.name,
                    url = spec.url,
                    ok = false,
                    itemCount = 0,
                    statusText = reason,
                    checkedAtMs = nowMs,
                    requiresOfficialBrowserOnly = spec.authGateNotice
                )
                continue
            }

            if (spec.authGateNotice) {
                // Kariyer Kapısı / e-Devlet requires user sign-in; never store credentials or automate login.
                healthList += CareerSourceHealth(
                    id = spec.id,
                    name = spec.name,
                    url = spec.url,
                    ok = true,
                    itemCount = 0,
                    statusText = "e-Devlet / oturum gerekir · Resmî sayfada aç",
                    checkedAtMs = nowMs,
                    verificationLevel = CareerVerificationLevel.OFFICIAL_DIRECT,
                    requiresOfficialBrowserOnly = true
                )
                continue
            }

            val parsedUri = runCatching { URI(spec.url) }.getOrNull()
            val host = parsedUri?.host.orEmpty()
            val pathAndQuery = (parsedUri?.rawPath.orEmpty().ifBlank { "/" }) +
                (parsedUri?.rawQuery?.let { "?$it" }.orEmpty())
            val robots = RobotsTxtPolicy.rulesForHost(host)
            if (!RobotsTxtPolicy.isPathAllowed(robots, pathAndQuery)) {
                healthList += CareerSourceHealth(
                    id = spec.id,
                    name = spec.name,
                    url = spec.url,
                    ok = false,
                    itemCount = 0,
                    statusText = "robots.txt kısıtı nedeniyle atlandı · Resmî sayfada aç",
                    checkedAtMs = nowMs,
                    requiresOfficialBrowserOnly = true
                )
                continue
            }

            try {
                HostRateLimiter.acquire(host, robots.crawlDelayMs)
                val html = if (context != null) {
                    val res = ConditionalHttpCache.getWithConditionalHeaders(
                        context = context,
                        cacheKey = "career_adapter_${spec.id}",
                        url = spec.url,
                        connectTimeoutMs = 6000,
                        readTimeoutMs = 9000,
                        extraHeaders = mapOf("Accept-Language" to "tr-TR,tr;q=0.9")
                    )
                    if (res.code != 304 && res.code !in 200..299) {
                        throw IOException("HTTP ${res.code}")
                    }
                    res.body
                } else {
                    val conn = Net.openSafeHttpsConnection(
                        initialUrl = spec.url,
                        connectTimeoutMs = 6000,
                        readTimeoutMs = 9000,
                        extraHeaders = mapOf("Accept-Language" to "tr-TR,tr;q=0.9")
                    )
                    try {
                        val code = conn.responseCode
                        if (code !in 200..299) {
                            runCatching { conn.errorStream?.close() }
                            throw IOException("HTTP $code")
                        }
                        conn.inputStream.use { Net.readLimitedText(it, 512 * 1024) }
                    } finally {
                        conn.disconnect()
                    }
                }
                if (looksLikeAuthOrCaptchaWall(html)) {
                    val msg = "Güvenlik / oturum duvarı · Resmî sayfada aç"
                    breaker.recordFailure(spec.id, msg, isSecurityChallengeOrRateLimit = true)
                    healthList += CareerSourceHealth(
                        id = spec.id,
                        name = spec.name,
                        url = spec.url,
                        ok = false,
                        itemCount = 0,
                        statusText = msg,
                        checkedAtMs = nowMs,
                        requiresOfficialBrowserOnly = true
                    )
                    errors += "${spec.name}: $msg"
                } else {
                    val hits = extractPublicAnnouncements(html, spec.url, spec.name, maxItems = 8)
                    hits.forEach { CareerHitProvenance.record(it.title, it.url, CareerVerificationLevel.OFFICIAL_DIRECT) }
                    collectedHits.addAll(hits)
                    breaker.recordSuccess(spec.id)
                    val statusMsg = if (hits.isEmpty()) {
                        "Bağlandı · dinamik içerik veya yeni duyuru bulunamadı"
                    } else {
                        "${hits.size} resmî bağlantı okundu"
                    }
                    healthList += CareerSourceHealth(
                        id = spec.id,
                        name = spec.name,
                        url = spec.url,
                        ok = true,
                        itemCount = hits.size,
                        statusText = statusMsg,
                        checkedAtMs = nowMs,
                        verificationLevel = CareerVerificationLevel.OFFICIAL_DIRECT
                    )
                }
            } catch (e: Exception) {
                val msg = e.message?.take(100).orEmpty().ifBlank { e.javaClass.simpleName }
                val isChallenge = msg.contains("403") || msg.contains("429") || msg.contains("güvenlik", true)
                breaker.recordFailure(spec.id, msg, isSecurityChallengeOrRateLimit = isChallenge)
                healthList += CareerSourceHealth(
                    id = spec.id,
                    name = spec.name,
                    url = spec.url,
                    ok = false,
                    itemCount = 0,
                    statusText = "Erişilemedi ($msg)",
                    checkedAtMs = nowMs
                )
                errors += "${spec.name}: $msg"
            }
        }
        return AdapterOutcome(collectedHits, healthList, errors)
    }
}
