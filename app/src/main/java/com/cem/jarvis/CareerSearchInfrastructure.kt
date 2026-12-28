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

enum class CareerVerificationLevel(val badgeLabel: String, val sourceBadgeLabel: String) {
    OFFICIAL_DIRECT("Resmî kaynak doğrulandı", "Kaynak: Resmî"),
    TRUSTED_INDEXED("Güvenilir alan adı · kaynakta doğrula", "Kaynak: Güvenilir Dizin · kaynakta doğrula"),
    SEARCH_UNVERIFIED("Arama sonucu, doğrulanmadı", "Kaynak: Arama Dizini")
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
    val sourceType: String = inferSourceType(url, requiresOfficialBrowserOnly),
    val disabled: Boolean = false
) {
    val openListingCount: Int get() = itemCount

    fun isStale(nowMs: Long = System.currentTimeMillis(), maxAgeMs: Long = 3L * 3600_000L): Boolean {
        if (disabled) return false
        val ref = if (lastSuccessAtMs > 0L) lastSuccessAtMs else checkedAtMs
        return ref <= 0L || (nowMs - ref) >= maxAgeMs
    }

    fun staleLabel(nowMs: Long = System.currentTimeMillis()): String {
        if (disabled) return "Devre dışı"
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
    private val challengeCooldownMs: Long = 5L * 60_000L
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
                    .put("disabled", item.disabled)
            )
        }
        val activeItems = merged.filterNot { it.disabled }
        prefs.edit()
            .putString(KEY_HEALTH_JSON, arr.toString())
            .putInt(KEY_OK_COUNT, activeItems.count { it.ok })
            .putInt(KEY_TOTAL_COUNT, activeItems.size)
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
            val disabled = o.optBoolean("disabled", false)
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
                lastErrorAtMs = o.optLong("lastErrorAtMs", if (!ok && !disabled) checkedAt else 0L),
                sourceType = o.optString("sourceType").ifBlank { CareerSourceHealth.inferSourceType(url, authOnly) },
                disabled = disabled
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

data class CareerBranchQuota(
    val title: String,
    val count: Int,
    val locations: String = ""
)

data class CareerParsedListingMetadata(
    val url: String,
    val title: String,
    val institution: String? = null,
    val quota: String? = null,
    val recruitmentType: String? = null,
    val education: String? = null,
    val kpssRequirement: String? = null,
    val workLocation: String? = null,
    val startDate: String? = null,
    val deadlineDate: String? = null,
    val applicationMethod: String? = null,
    val applicationLink: String? = null,
    val publishDate: String? = null,
    val publishSource: String? = null,
    val branches: List<CareerBranchQuota> = emptyList(),
    val requiredDocuments: List<String> = emptyList(),
    val fullCleanText: String? = null,
    val parsedAtMs: Long = System.currentTimeMillis(),
    val isDetailVerified: Boolean = true
) {
    fun hasMeaningfulDetail(): Boolean =
        isDetailVerified && (
            !fullCleanText.isNullOrBlank() ||
                branches.isNotEmpty() ||
                listOfNotNull(
                    education, kpssRequirement, applicationMethod,
                    deadlineDate, quota, recruitmentType, workLocation
                ).size >= 3
            )

    fun toCompactSnippetSummary(sourceLabel: String = "Kamu İlan Sistemi (SBB)"): String {
        val parts = ArrayList<String>()
        institution?.takeIf { it.isNotBlank() }?.let { parts += "Kurum: $it" }
        quota?.takeIf { it.isNotBlank() }?.let { parts += "Kontenjan: $it" }
        recruitmentType?.takeIf { it.isNotBlank() }?.let { parts += "Alım türü: $it" }
        education?.takeIf { it.isNotBlank() }?.let { parts += "Mezuniyet: $it" }
        kpssRequirement?.takeIf { it.isNotBlank() }?.let { parts += "KPSS: $it" }
        workLocation?.takeIf { it.isNotBlank() }?.let { parts += "Görev yeri: $it" }
        startDate?.takeIf { it.isNotBlank() }?.let { parts += "Başvuru başlangıç: $it" }
        deadlineDate?.takeIf { it.isNotBlank() }?.let { parts += "Son başvuru: $it" }
        applicationMethod?.takeIf { it.isNotBlank() }?.let { parts += "Başvuru şekli: $it" }
        applicationLink?.takeIf { it.isNotBlank() && it != url }?.let { parts += "Başvuru linki: $it" }
        publishDate?.takeIf { it.isNotBlank() }?.let { parts += "Yayın tarihi: $it" }
        if (parts.isEmpty()) {
            return if (!isDetailVerified) "Okunamadı, resmî ilana bak ($sourceLabel)." else "$sourceLabel resmî sayfasından doğrulandı · ayrıntı ve son başvuru tarihi ilanda kontrol edilmeli."
        }
        return parts.joinToString(" · ") + " · $sourceLabel resmî ilanı"
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("url", url)
        put("title", title)
        put("institution", institution.orEmpty())
        put("quota", quota.orEmpty())
        put("recruitmentType", recruitmentType.orEmpty())
        put("education", education.orEmpty())
        put("kpssRequirement", kpssRequirement.orEmpty())
        put("workLocation", workLocation.orEmpty())
        put("startDate", startDate.orEmpty())
        put("deadlineDate", deadlineDate.orEmpty())
        put("applicationMethod", applicationMethod.orEmpty())
        put("applicationLink", applicationLink.orEmpty())
        put("publishDate", publishDate.orEmpty())
        put("publishSource", publishSource.orEmpty())
        put("fullCleanText", fullCleanText.orEmpty().take(5000))
        put("parsedAtMs", parsedAtMs)
        put("isDetailVerified", isDetailVerified)
        val bArr = JSONArray()
        branches.forEach { b ->
            bArr.put(
                JSONObject()
                    .put("title", b.title)
                    .put("count", b.count)
                    .put("locations", b.locations)
            )
        }
        put("branches", bArr)
        val dArr = JSONArray()
        requiredDocuments.forEach { dArr.put(it) }
        put("requiredDocuments", dArr)
    }

    companion object {
        fun fromJson(obj: JSONObject): CareerParsedListingMetadata? {
            val url = obj.optString("url").trim()
            val title = obj.optString("title").trim()
            if (url.isBlank()) return null
            val bArr = obj.optJSONArray("branches") ?: JSONArray()
            val branches = (0 until bArr.length()).mapNotNull { i ->
                val b = bArr.optJSONObject(i) ?: return@mapNotNull null
                val bt = b.optString("title").trim()
                val cnt = b.optInt("count", 0)
                if (bt.isBlank() || cnt <= 0) null else CareerBranchQuota(bt, cnt, b.optString("locations").trim())
            }
            val dArr = obj.optJSONArray("requiredDocuments") ?: JSONArray()
            val docs = (0 until dArr.length()).mapNotNull { i ->
                dArr.optString(i).trim().takeIf { it.isNotBlank() }
            }
            val cleanText = obj.optString("fullCleanText").trim().takeIf { it.isNotBlank() }
            val verified = if (obj.has("isDetailVerified")) {
                obj.optBoolean("isDetailVerified", false)
            } else {
                !cleanText.isNullOrBlank()
            }
            return CareerParsedListingMetadata(
                url = url,
                title = title,
                institution = obj.optString("institution").trim().takeIf { it.isNotBlank() },
                quota = obj.optString("quota").trim().takeIf { it.isNotBlank() },
                recruitmentType = obj.optString("recruitmentType").trim().takeIf { it.isNotBlank() },
                education = obj.optString("education").trim().takeIf { it.isNotBlank() },
                kpssRequirement = obj.optString("kpssRequirement").trim().takeIf { it.isNotBlank() },
                workLocation = obj.optString("workLocation").trim().takeIf { it.isNotBlank() },
                startDate = obj.optString("startDate").trim().takeIf { it.isNotBlank() },
                deadlineDate = obj.optString("deadlineDate").trim().takeIf { it.isNotBlank() },
                applicationMethod = obj.optString("applicationMethod").trim().takeIf { it.isNotBlank() },
                applicationLink = obj.optString("applicationLink").trim().takeIf { it.isNotBlank() },
                publishDate = obj.optString("publishDate").trim().takeIf { it.isNotBlank() },
                publishSource = obj.optString("publishSource").trim().takeIf { it.isNotBlank() },
                branches = branches,
                requiredDocuments = docs,
                fullCleanText = cleanText,
                parsedAtMs = obj.optLong("parsedAtMs", 0L),
                isDetailVerified = verified
            )
        }
    }
}

object CareerListingDetailStore {
    private const val PREF_KEY = "career_listing_details_v2"
    private const val MAX_ENTRIES = 160
    private val memory = ConcurrentHashMap<String, CareerParsedListingMetadata>()
    private val loadLock = Any()
    @Volatile private var diskLoaded = false

    private fun keyOf(url: String): String {
        val clean = url.substringBefore("#").trim()
        if (clean.isBlank()) return ""
        return try {
            val uri = URI(clean)
            val scheme = (uri.scheme ?: "https").lowercase(Locale.ROOT)
            val host = (uri.host ?: "").lowercase(Locale.ROOT)
            val path = (uri.rawPath ?: "/").trimEnd('/').ifBlank { "/" }
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()
            "$scheme://$host$path$query"
        } catch (_: Exception) {
            val qIdx = clean.indexOf('?')
            if (qIdx >= 0) {
                clean.substring(0, qIdx).trimEnd('/').lowercase(Locale.ROOT) + clean.substring(qIdx)
            } else {
                clean.trimEnd('/').lowercase(Locale.ROOT)
            }
        }
    }

    private fun legacyLowerKeyOf(url: String): String =
        url.substringBefore("#").trim().trimEnd('/').lowercase(Locale.ROOT)

    fun prewarm(prefs: SharedPreferences?) {
        if (prefs == null || diskLoaded) return
        synchronized(loadLock) {
            if (diskLoaded) return
            val loaded = loadMap(prefs)
            loaded.forEach { (key, value) -> memory.putIfAbsent(key, value) }
            diskLoaded = true
        }
    }

    fun put(prefs: SharedPreferences?, meta: CareerParsedListingMetadata) {
        val k = keyOf(meta.url)
        if (k.isBlank()) return
        prewarm(prefs)
        synchronized(loadLock) {
            val existing = memory[k]
            if (!meta.hasMeaningfulDetail() && existing != null && existing.hasMeaningfulDetail()) return
            memory[k] = meta
            if (prefs != null && (meta.hasMeaningfulDetail() || existing == null)) {
                saveMap(prefs, LinkedHashMap(memory))
            }
        }
    }

    fun putAll(prefs: SharedPreferences?, items: List<CareerParsedListingMetadata>) {
        if (items.isEmpty()) return
        prewarm(prefs)
        var changed = false
        synchronized(loadLock) {
            items.forEach { meta ->
                val k = keyOf(meta.url)
                if (k.isNotBlank()) {
                    val existing = memory[k]
                    if (meta.hasMeaningfulDetail() || existing == null || !existing.hasMeaningfulDetail()) {
                        memory[k] = meta
                        changed = true
                    }
                }
            }
            if (prefs != null && changed) {
                saveMap(prefs, LinkedHashMap(memory))
            }
        }
    }

    fun get(prefs: SharedPreferences?, url: String): CareerParsedListingMetadata? {
        val k = keyOf(url)
        if (k.isBlank()) return null
        val legacyK = legacyLowerKeyOf(url)
        memory[k]?.let { return it }
        memory[legacyK]?.let { return it }
        if (prefs == null || diskLoaded) return null
        prewarm(prefs)
        return memory[k] ?: memory[legacyK]
    }

    fun clearMemoryForTests() {
        synchronized(loadLock) {
            memory.clear()
            diskLoaded = false
        }
    }

    private fun loadMap(prefs: SharedPreferences): LinkedHashMap<String, CareerParsedListingMetadata> {
        val map = LinkedHashMap<String, CareerParsedListingMetadata>()
        val arr = runCatching { JSONArray(prefs.getString(PREF_KEY, "[]")) }.getOrDefault(JSONArray())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val meta = CareerParsedListingMetadata.fromJson(o) ?: continue
            map[keyOf(meta.url)] = meta
        }
        return map
    }

    private fun saveMap(prefs: SharedPreferences, map: Map<String, CareerParsedListingMetadata>) {
        val sorted = map.values.sortedByDescending { it.parsedAtMs }.take(MAX_ENTRIES)
        val arr = JSONArray()
        sorted.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(PREF_KEY, arr.toString()).apply()
    }
}

/**
 * Direct public source adapters with robots.txt checks, polite rate limiting,
 * circuit-breaker isolation, and explicit e-Devlet/auth-only handling.
 */
object CareerSourceAdapters {
    const val SBB_LIST_FALLBACK_URL = "https://kamuilan.sbb.gov.tr/"

    data class AdapterSpec(
        val id: String,
        val name: String,
        val url: String,
        val authGateNotice: Boolean = false,
        val disabled: Boolean = false,
        val disabledReason: String = ""
    )

    val specs = listOf(
        AdapterSpec("osym_duyuru", "ÖSYM Duyurular", "https://www.osym.gov.tr/Duyurular/Index"),
        AdapterSpec("kamu_ilan_sbb", "Kamu İlan Sistemi (SBB)", "https://kamuilan.sbb.gov.tr/"),
        AdapterSpec("iskur_esube", "İŞKUR Açık İş / Duyurular", "https://www.iskur.gov.tr/duyurular"),
        AdapterSpec("tpao_duyuru", "TPAO Duyurular", "https://www.tpao.gov.tr/duyurular"),
        AdapterSpec("ttk_duyuru", "Taşkömürü (TTK) Duyurular", "https://www.taskomuru.gov.tr/duyuru/duyuru-list.php"),
        AdapterSpec(
            id = "ilan_gov",
            name = "Resmî İlan Portalı (ilan.gov.tr)",
            url = "https://www.ilan.gov.tr/",
            disabled = true,
            disabledReason = "Devre dışı · JS SPA yapısı nedeniyle sunucu HTML'inde ilan dönmüyor (0 öğe)"
        ),
        AdapterSpec(
            id = "kariyer_kapisi",
            name = "Kariyer Kapısı (e-Devlet)",
            url = "https://kariyerkapisi.gov.tr/isealim",
            authGateNotice = true,
            disabled = true,
            disabledReason = "Devre dışı · e-Devlet oturumu gerektiği için otomatik tarama kapalı (0 öğe)"
        )
    )

    data class AdapterOutcome(
        val hits: List<Net.Hit>,
        val health: List<CareerSourceHealth>,
        val errors: List<String>
    )

    internal data class SbbListEntry(
        val url: String,
        val title: String,
        val institution: String? = null,
        val quota: String? = null,
        val recruitmentType: String? = null,
        val startDate: String? = null,
        val deadlineDate: String? = null,
        val workLocation: String? = null,
        val rowSnippet: String = ""
    )

    private val genericDetailLinkLabels = setOf(
        "detay", "detaylar", "ilan detayi", "ilan detayı", "incele", "goruntule",
        "görüntüle", "tiklayiniz", "tıklayınız", "oku", "devami", "devamı", "ac", "aç"
    )

    private fun normTr(value: String): String = value.lowercase(Locale("tr", "TR"))
        .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
        .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun isStaticNavPath(url: String, label: String): Boolean {
        val lowerUrl = url.lowercase(Locale.ROOT)
        val lowerLabel = normTr(label)
        if (lowerLabel in setOf("ana sayfa", "anasayfa", "iletisim", "hakkimizda", "mevzuat", "sss", "kvkk", "giris", "giris yap", "cikis", "onceki", "sonraki", "ileri", "geri")) {
            return true
        }
        return listOf("/hakkimizda", "/iletisim", "/sss", "/mevzuat", "/kvkk", "/login", "/giris", "page=", "sayfa=").any {
            lowerUrl.contains(it) && !lowerUrl.contains("detay", true)
        }
    }

    private fun cleanSbbFieldText(raw: String?): String? {
        val cleaned = CareerTextCleaner.cleanText(NewsFeedParser.stripHtml(raw.orEmpty()))
        return cleaned.takeIf { it.isNotBlank() && it != "-" && it != "--" && it.lowercase(Locale("tr", "TR")) != "yok" }
    }

    private fun extractDatePairs(text: String): Pair<String?, String?> {
        val parsed = CareerListingParser.extractDateRange(text)
        if (parsed.first != null || parsed.second != null) return parsed
        val dates = Regex("""(\d{1,2}[./-]\d{1,2}[./-]\d{4})""").findAll(text)
            .map { it.groupValues[1].replace('/', '.').replace('-', '.') }
            .distinct()
            .toList()
        return when {
            dates.size >= 2 -> dates[0] to dates[1]
            dates.size == 1 -> null to dates[0]
            else -> null to null
        }
    }

    internal fun extractSbbListEntries(html: String, baseUrl: String): List<SbbListEntry> {
        if (html.isBlank()) return emptyList()
        val doc = org.jsoup.Jsoup.parse(html, baseUrl)
        val out = ArrayList<SbbListEntry>()
        val seenUrls = HashSet<String>()

        // Birden çok ilanı saran kutunun yazısı tek ilana mal edilmez.
        fun wrapsSeveral(box: org.jsoup.nodes.Element): Boolean = box.select("a[href]")
            .map { it.attr("href").lowercase(Locale.ROOT).substringBefore("#") }
            .filter { it.contains("detay") || it.contains("ilanid=") }
            .distinct().size > 1

        fun considerAnchor(anchor: org.jsoup.nodes.Element, box: org.jsoup.nodes.Element?) {
            val container = box?.takeUnless(::wrapsSeveral)
            val hrefRaw = anchor.absUrl("href").trim().ifBlank { anchor.attr("href").trim() }
            if (hrefRaw.isBlank() || hrefRaw.startsWith("#") || hrefRaw.startsWith("javascript:", true)) return
            val safeUrl = UrlSafety.sanitizeHttpsUrl(hrefRaw) ?: return
            val host = runCatching { URI(safeUrl).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
            if (!host.contains("sbb.gov.tr") && !CareerSourceCatalog.isTrustedUrl(safeUrl)) return

            val anchorText = cleanSbbFieldText(anchor.text()).orEmpty()
            if (isStaticNavPath(safeUrl, anchorText)) return
            val lowerUrl = safeUrl.lowercase(Locale.ROOT)
            val looksLikeDetailUrl = listOf("ilandetay", "ilan-detay", "/ilan/", "detay", "ilanid=", "id=").any(lowerUrl::contains)
            val isGenericAnchor = normTr(anchorText) in genericDetailLinkLabels || anchorText.length < 10
            if (isGenericAnchor && !looksLikeDetailUrl) return

            val containerText = cleanSbbFieldText(container?.text()).orEmpty()
            if (containerText.isBlank() && isGenericAnchor) return

            val tds = container?.select("td")?.mapNotNull { cleanSbbFieldText(it.text()) }.orEmpty()
            val headings = container?.select("h1, h2, h3, h4, h5, .card-title, .ilan-baslik, .baslik, .kurum, strong")
                ?.mapNotNull { cleanSbbFieldText(it.text()) }
                ?.filter { normTr(it) !in genericDetailLinkLabels && it.length >= 4 }
                .orEmpty()

            val candidateCells = (headings + tds).filter { cell ->
                normTr(cell) !in genericDetailLinkLabels &&
                    !Regex("""^\d{1,2}[./-]\d{1,2}[./-]\d{4}(?:\s*[-–]\s*\d{1,2}[./-]\d{1,2}[./-]\d{4})?$""").matches(cell) &&
                    !Regex("""^\d+\s*(?:kişi|kisi|kadro)?$""", RegexOption.IGNORE_CASE).matches(cell)
            }.distinct()

            var institution: String? = null
            var title = if (!isGenericAnchor) anchorText else ""
            if (title.isBlank()) {
                title = candidateCells.firstOrNull { it.length >= 10 }
                    ?: candidateCells.joinToString(" — ").takeIf { it.length >= 8 }
                    ?: containerText.take(140)
            }
            if (candidateCells.size >= 2) {
                val first = candidateCells[0]
                val second = candidateCells[1]
                if (!first.equals(title, ignoreCase = true) && first.length in 4..100) {
                    institution = first
                } else if (!second.equals(title, ignoreCase = true) && second.length in 4..100 && title == first) {
                    institution = first
                    title = "$first — $second"
                }
            }
            if (institution.isNullOrBlank()) {
                institution = CareerCardFieldExtractor.extractInstitutionFromTitle(title)
            }

            if (title.length < 8 || NewsFeedParser.isGarbageHeadline(title) ||
                NewsFeedParser.isStaticInstitutionOrTable(title, containerText)
            ) return

            val canonicalUrl = safeUrl.substringBefore("#")
            if (!seenUrls.add(canonicalUrl)) return

            val (startDate, endDate) = extractDatePairs(containerText)
            val quota = CareerListingIntelligence.extractQuota(containerText)
            val city = CareerCityFilter.extractCityOrNull(title, containerText, canonicalUrl)
            val recType = detectRecruitmentType("$title $containerText")

            out += SbbListEntry(
                url = canonicalUrl,
                title = title,
                institution = institution,
                quota = quota,
                recruitmentType = recType,
                startDate = startDate,
                deadlineDate = endDate,
                workLocation = city,
                rowSnippet = containerText.take(280)
            )
        }

        doc.select("table tbody tr, table tr, .card, .ilan-card, .ilan-item, .list-group-item, article, div[class*=ilan], div[class*=listing]")
            .forEach { block ->
                if (wrapsSeveral(block)) return@forEach
                val anchors = block.select("a[href]")
                val bestAnchor = anchors.firstOrNull { a ->
                    val href = a.attr("href").lowercase(Locale.ROOT)
                    href.contains("detay") || href.contains("ilan") || href.contains("id=")
                } ?: anchors.firstOrNull() ?: return@forEach
                considerAnchor(bestAnchor, block)
            }

        if (out.size < 15) {
            doc.select("a[href]").forEach { a ->
                considerAnchor(a, a.closest("tr, li, .card, div"))
            }
        }
        return out
    }

    internal fun extractSbbPaginationUrls(html: String, currentUrl: String): List<String> {
        if (html.isBlank()) return emptyList()
        val doc = org.jsoup.Jsoup.parse(html, currentUrl)
        val currentHost = runCatching { URI(currentUrl).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        val found = LinkedHashMap<Int, String>()
        val extraUrls = LinkedHashSet<String>()

        val selector = ".pagination a[href], ul.pagination a[href], .pager a[href], nav a[href], a[rel=next], a[href*=page=], a[href*=sayfa=], a[href*=Page=], a[href*=Sayfa=]"
        doc.select(selector).forEach { a ->
            val href = a.absUrl("href").trim().ifBlank { a.attr("href").trim() }
            if (href.isBlank() || href.startsWith("#") || href.startsWith("javascript:", true)) return@forEach
            val safe = UrlSafety.sanitizeHttpsUrl(href)?.substringBefore("#") ?: return@forEach
            val host = runCatching { URI(safe).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
            if (currentHost.isNotBlank() && host != currentHost) return@forEach
            if (safe == currentUrl.substringBefore("#")) return@forEach
            val numMatch = Regex("""(?:page|sayfa|p)=(\d+)""", RegexOption.IGNORE_CASE).find(safe)
                ?: Regex("""^\d+$""").find(a.text().trim())
            val pageNo = numMatch?.groupValues?.lastOrNull()?.toIntOrNull()
            if (pageNo != null && pageNo in 2..20) {
                found.putIfAbsent(pageNo, safe)
            } else {
                val txt = normTr(a.text())
                if (txt.contains("sonraki") || txt.contains("ileri") || txt == "next" || txt == "»" || txt == "›") {
                    extraUrls += safe
                }
            }
        }
        return found.entries.sortedBy { it.key }.map { it.value } + extraUrls.filterNot { it in found.values }
    }

    private fun detectRecruitmentType(text: String): String? {
        val norm = normTr(text)
        return when {
            norm.contains("4/b") || norm.contains("4 b") || norm.contains("sozlesmeli personel") || norm.contains("sozlesmeli") -> "4/B Sözleşmeli"
            norm.contains("4/d") || norm.contains("surekli isci") || norm.contains("daimi isci") -> "4/D Sürekli İşçi"
            norm.contains("akademik") || norm.contains("ogretim uyesi") || norm.contains("ogretim gorevlisi") || norm.contains("arastirma gorevlisi") -> "Akademik Personel"
            norm.contains("kadrolu memur") || norm.contains("memur alimi") -> "Kadrolu Memur"
            norm.contains("gecici isci") -> "Geçici İşçi"
            norm.contains("isci alimi") -> "Kamu İşçisi"
            else -> null
        }
    }

    private fun detectEducationRequirement(text: String): String? {
        val norm = normTr(text)
        val levels = ArrayList<String>()
        if (norm.contains("doktora")) levels += "Doktora"
        if (norm.contains("yuksek lisans")) levels += "Yüksek Lisans"
        if (Regex("""\blisans\b""").containsMatchIn(norm) && !norm.contains("on lisans") && !norm.contains("onlisans")) {
            levels += "Lisans"
        } else if (norm.contains("lisans mezunu") || norm.contains("lisans program") || norm.contains("fakulte mezunu")) {
            levels += "Lisans"
        }
        if (norm.contains("on lisans") || norm.contains("onlisans") || norm.contains("myo")) levels += "Ön Lisans"
        if (norm.contains("ortaogretim") || norm.contains("orta ogretim") || norm.contains("lise mezunu") || norm.contains("lise ve dengi")) {
            levels += "Ortaöğretim / Lise"
        }
        return levels.distinct().takeIf { it.isNotEmpty() }?.joinToString(", ")
    }

    private fun detectKpssRequirement(text: String): String? {
        val norm = normTr(text).replace(Regex("""['’\-]"""), " ").replace(Regex("\\s+"), " ")
        if (listOf("kpss siz", "kpsssiz", "kpss sarti aranmaz", "kpss puani aranmaz", "kpss istenmez", "kpss sarti olmadan").any(norm::contains)) {
            return "KPSS'siz"
        }
        val types = ArrayList<String>()
        if (Regex("""\bp\s*94\b""").containsMatchIn(norm)) types += "P94"
        if (Regex("""\bp\s*93\b""").containsMatchIn(norm)) types += "P93"
        if (Regex("""\bp\s*3\b""").containsMatchIn(norm)) types += "P3"
        if (Regex("""\bp\s*121\b""").containsMatchIn(norm)) types += "P121"
        val minScore = Regex("""(?:en az|asgari|taban|en dusuk|min(?:imum)?)\s*(?:kpss\s*)?(?:p\s*(?:94|93|3|121)\s*)?(?:puan(?:i)?\s*)?(\d{2}(?:[.,]\d+)?)\s*puan?""")
            .find(norm)?.groupValues?.getOrNull(1)?.replace(',', '.')
        return when {
            types.isNotEmpty() && minScore != null -> "${types.joinToString("/")} · En az $minScore puan"
            types.isNotEmpty() -> types.joinToString("/")
            minScore != null -> "KPSS En az $minScore puan"
            norm.contains("kpss") -> "KPSS puanı (ayrıntı ilanda)"
            else -> null
        }
    }

    private fun detectApplicationMethod(text: String): String? {
        val norm = normTr(text)
        return when {
            norm.contains("kariyer kapisi") || norm.contains("isealimkariyerkapisi") || norm.contains("cbiko") ->
                "e-Devlet / Kariyer Kapısı"
            norm.contains("e devlet") || norm.contains("edevlet") || norm.contains("turkiye.gov.tr") ->
                "e-Devlet"
            norm.contains("iskur") ->
                "İŞKUR"
            norm.contains("sahsen") && norm.contains("posta") ->
                "Şahsen veya Posta"
            norm.contains("sahsen") ->
                "Şahsen"
            norm.contains("elektronik ortamda") || norm.contains("cevrimici") || norm.contains("online basvuru") ->
                "Çevrimiçi (Online)"
            else -> null
        }
    }

    private fun looksLikeSbbNotFound(httpCode: Int, html: String): Boolean {
        if (httpCode == 404 || httpCode == 410) return true
        if (html.isBlank()) return false
        val norm = normTr(NewsFeedParser.stripHtml(html).take(1500))
        return norm.contains("404 not found") ||
            norm.contains("aradiginiz sayfa bulunamadi") ||
            norm.contains("sayfa bulunamadi") ||
            norm.contains("ilan bulunamadi")
    }

    internal fun parseSbbDetailHtml(
        html: String,
        detailUrl: String,
        fallbackTitle: String = "",
        listEntry: SbbListEntry? = null,
        detailHttpCode: Int = 200
    ): CareerParsedListingMetadata {
        val rawTitle = fallbackTitle.ifBlank { listEntry?.title.orEmpty() }
        val notFound = looksLikeSbbNotFound(detailHttpCode, html)
        if (html.isBlank() || notFound || looksLikeAuthOrCaptchaWall(html)) {
            val resolvedInst = listEntry?.institution ?: CareerCardFieldExtractor.extractInstitutionFromTitle(rawTitle)
            val (rStart, rEnd) = extractDatePairs(rawTitle)
            val resolvedDeadline = listEntry?.deadlineDate ?: CareerListingParser.deadlineDate(rawTitle) ?: rEnd
            return CareerParsedListingMetadata(
                url = detailUrl,
                title = rawTitle,
                institution = resolvedInst,
                quota = listEntry?.quota ?: CareerListingIntelligence.extractQuota(rawTitle),
                recruitmentType = listEntry?.recruitmentType ?: detectRecruitmentType(rawTitle),
                workLocation = listEntry?.workLocation ?: CareerCityFilter.extractCityOrNull(rawTitle, "", detailUrl),
                startDate = listEntry?.startDate ?: rStart,
                deadlineDate = resolvedDeadline,
                applicationLink = if (notFound) SBB_LIST_FALLBACK_URL else detailUrl,
                publishSource = "Kamu İlan Sistemi (SBB)",
                parsedAtMs = 0L,
                isDetailVerified = false
            )
        }
        val doc = org.jsoup.Jsoup.parse(html, detailUrl)
        val kv = LinkedHashMap<String, String>()

        fun putKv(rawKey: String?, rawVal: String?) {
            val k = normTr(rawKey.orEmpty()).trimEnd(':', ' ')
            val v = cleanSbbFieldText(rawVal) ?: return
            if (k.length in 2..60 && v.length <= 320 && !kv.containsKey(k)) {
                kv[k] = v
            }
        }

        doc.select("table tr").forEach { tr ->
            val ths = tr.select("th")
            val tds = tr.select("td")
            if (ths.isNotEmpty() && tds.isNotEmpty()) {
                putKv(ths.first()?.text(), tds.first()?.text())
            } else if (tds.size >= 2) {
                putKv(tds[0].text(), tds[1].text())
            }
        }
        doc.select("dl").forEach { dl ->
            val dts = dl.select("dt")
            val dds = dl.select("dd")
            for (i in 0 until minOf(dts.size, dds.size)) {
                putKv(dts[i].text(), dds[i].text())
            }
        }
        doc.select("div.row, .detail-row, .info-row, li, p").forEach { el ->
            val strong = el.selectFirst("strong, b, .label, .field-label")
            if (strong != null) {
                val key = strong.text()
                val full = el.text()
                val remainder = full.removePrefix(key).trimStart(':', '-', ' ')
                if (remainder.isNotBlank() && remainder.length < 240) {
                    putKv(key, remainder)
                }
            } else {
                val txt = el.text().trim()
                val colon = txt.indexOf(':')
                if (colon in 2..42) {
                    putKv(txt.substring(0, colon), txt.substring(colon + 1))
                }
            }
        }

        fun findKv(vararg prefixes: String): String? =
            kv.entries.firstOrNull { (k, _) -> prefixes.any { k == it || (it.length > 2 && k.contains(it)) } }?.value

        val headingTitle = doc.selectFirst("h1, h2, .ilan-baslik, .page-title, .card-title")?.text()
            ?.let(::cleanSbbFieldText)
            ?.let(CareerTextCleaner::cleanTitle)
            ?.takeIf { it.length >= 8 }
        val resolvedTitle = CareerTextCleaner.cleanTitle(headingTitle ?: fallbackTitle.ifBlank { listEntry?.title.orEmpty() })

        val contentRoot = doc.selectFirst("main, article, .ilan-detay, .ilan-icerik, #content, .content, .card-body")
            ?: doc.body()
        contentRoot?.select("script, style, nav, header, footer")?.remove()
        val fullCleanText = cleanSbbFieldText(contentRoot?.text())
            ?.take(4500)
            .orEmpty()

        val combined = "$resolvedTitle $fullCleanText ${listEntry?.rowSnippet.orEmpty()}"

        val kurum = findKv("kurum adi", "ilan veren kurum", "kurum", "idare", "bakanlik", "universite", "belediye")
            ?: CareerCardFieldExtractor.extractInstitutionFromTitle(resolvedTitle)
            ?: listEntry?.institution
        val rawKontenjan = findKv("toplam kontenjan", "kontenjan", "kadro sayisi", "alim sayisi", "personel sayisi", "kisi sayisi")
        val kontenjan = rawKontenjan?.let { raw ->
            Regex("""(\d[\d.]*)""").find(raw)?.groupValues?.getOrNull(1)
        } ?: CareerListingIntelligence.extractQuota(combined) ?: listEntry?.quota

        val alimTuru = findKv("alim turu", "istihdam sekli", "statu", "kadro turu", "personel turu")
            ?: detectRecruitmentType(combined) ?: listEntry?.recruitmentType
        val mezuniyet = findKv("mezuniyet", "ogrenim duzeyi", "ogrenim sarti", "egitim duzeyi", "egitim durumu")
            ?: detectEducationRequirement(combined)
        val kpss = findKv("kpss puan", "kpss", "puan turu", "taban puan")
            ?.let { found -> detectKpssRequirement(found) ?: found }
            ?: detectKpssRequirement(combined)
        val gorevYeri = findKv("gorev yeri", "calisma yeri", "il / ilce", "iller", "atama yeri", "lokasyon", "il")
            ?: CareerCityFilter.extractCityOrNull(resolvedTitle, combined, detailUrl)
            ?: listEntry?.workLocation

        val startKv = findKv("basvuru baslangic", "baslangic tarihi", "ilan baslangic")
        val endKv = findKv("son basvuru", "basvuru bitis", "bitis tarihi", "muracaat son")
        val (rangeStart, rangeEnd) = extractDatePairs(combined)
        val basvuruBaslangic = startKv?.let { Regex("""\d{1,2}[./-]\d{1,2}[./-]\d{4}""").find(it)?.value ?: it }
            ?: rangeStart ?: listEntry?.startDate
        val basvuruBitis = endKv?.let { Regex("""\d{1,2}[./-]\d{1,2}[./-]\d{4}""").find(it)?.value ?: it }
            ?: CareerListingParser.deadlineDate(combined)
            ?: rangeEnd
            ?: listEntry?.deadlineDate

        val basvuruSekli = findKv("basvuru sekli", "basvuru yontemi", "muracaat sekli", "basvuru yeri")
            ?: detectApplicationMethod(combined)

        val externalAppLink = doc.select("a[href]").asSequence().mapNotNull { a ->
            val href = a.absUrl("href").trim().ifBlank { a.attr("href").trim() }
            val safe = UrlSafety.sanitizeHttpsUrl(href) ?: return@mapNotNull null
            val lowerHref = safe.lowercase(Locale.ROOT)
            val lowerText = normTr(a.text())
            val isOfficialApply = lowerHref.contains("turkiye.gov.tr") ||
                lowerHref.contains("kariyerkapisi") ||
                lowerHref.contains("cbiko.gov.tr") ||
                lowerHref.contains("iskur.gov.tr") ||
                lowerText.contains("basvuru yap") ||
                lowerText.contains("basvuru link") ||
                lowerText.contains("e-devlet") ||
                lowerText.contains("resmi ilan")
            safe.takeIf { isOfficialApply }
        }.firstOrNull() ?: Regex("""(?:https?://|www\.)[^\s"'<>()]+""", RegexOption.IGNORE_CASE)
            .findAll(fullCleanText)
            .mapNotNull { m ->
                val candidate = if (m.value.startsWith("www.", true)) "https://${m.value}" else m.value
                val clean = candidate.trimEnd('.', ',', ';', ')')
                val lower = clean.lowercase(Locale.ROOT)
                val isApplyDomain = lower.contains("turkiye.gov.tr") ||
                    lower.contains("kariyerkapisi") ||
                    lower.contains("cbiko.gov.tr") ||
                    lower.contains("iskur.gov.tr")
                if (isApplyDomain) UrlSafety.sanitizeHttpsUrl(clean) else null
            }
            .firstOrNull()
        val kvLink = findKv("basvuru linki", "basvuru adresi")?.let { raw ->
            val normalized = if (raw.trim().startsWith("www.", true)) "https://${raw.trim()}" else raw.trim()
            UrlSafety.sanitizeHttpsUrl(normalized)
        }
        val basvuruLinki = externalAppLink ?: kvLink ?: detailUrl

        val publishDate = findKv("yayim tarihi", "yayin tarihi", "ilan tarihi")
            ?: CareerListingParser.publicationDate(combined)

        val branches = ArrayList<CareerBranchQuota>()
        doc.select("table").forEach { table ->
            val headers = table.select("thead th, tr:first-child th").map { normTr(it.text()) }
            val hasQuotaHeader = headers.any { it.contains("kontenjan") || it.contains("adet") || it.contains("kisi") || it.contains("sayisi") }
            val hasRoleHeader = headers.any { it.contains("unvan") || it.contains("kadro") || it.contains("brans") || it.contains("pozisyon") }
            if (hasQuotaHeader && hasRoleHeader) {
                val roleIdx = headers.indexOfFirst { it.contains("unvan") || it.contains("kadro") || it.contains("brans") || it.contains("pozisyon") }
                val cntIdx = headers.indexOfFirst { it.contains("kontenjan") || it.contains("adet") || it.contains("kisi") || it.contains("sayisi") }
                val locIdx = headers.indexOfFirst { it.contains("il") || it.contains("yer") || it.contains("birim") }
                table.select("tbody tr, tr").drop(if (table.select("thead").isEmpty()) 1 else 0).forEach { row ->
                    val cols = row.select("td")
                    if (cols.size > maxOf(roleIdx, cntIdx)) {
                        val bTitle = cleanSbbFieldText(cols[roleIdx].text())
                        val bCount = cols[cntIdx].text().filter(Char::isDigit).toIntOrNull() ?: 0
                        val bLoc = if (locIdx in cols.indices) cleanSbbFieldText(cols[locIdx].text()).orEmpty() else ""
                        if (!bTitle.isNullOrBlank() && bCount > 0) {
                            branches += CareerBranchQuota(bTitle, bCount, bLoc)
                        }
                    }
                }
            }
        }

        val reqDocs = ArrayList<String>()
        Regex("""(?i)(?:istenen belgeler|gerekli belgeler|basvuru belgeleri)\s*[:\-]?\s*([^\n.]{10,240})""")
            .find(fullCleanText)?.groupValues?.getOrNull(1)?.split(",", ";", "•")
            ?.mapNotNull { cleanSbbFieldText(it) }
            ?.take(8)
            ?.let { reqDocs.addAll(it) }

        val hasVerifiedBody = fullCleanText.isNotBlank() ||
            branches.isNotEmpty() ||
            listOfNotNull(mezuniyet, kpss, basvuruSekli, basvuruBitis, kontenjan, alimTuru).size >= 3
        return CareerParsedListingMetadata(
            url = detailUrl,
            title = resolvedTitle,
            institution = kurum,
            quota = kontenjan,
            recruitmentType = alimTuru,
            education = mezuniyet,
            kpssRequirement = kpss,
            workLocation = gorevYeri,
            startDate = basvuruBaslangic,
            deadlineDate = basvuruBitis,
            applicationMethod = basvuruSekli,
            applicationLink = basvuruLinki,
            publishDate = publishDate,
            publishSource = "Kamu İlan Sistemi (SBB)",
            branches = branches.take(20),
            requiredDocuments = reqDocs,
            fullCleanText = fullCleanText.takeIf { it.isNotBlank() },
            parsedAtMs = if (hasVerifiedBody) System.currentTimeMillis() else 0L,
            isDetailVerified = hasVerifiedBody
        )
    }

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

            val title = CareerTextCleaner.cleanTitle(NewsFeedParser.stripHtml(anchor.text()))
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

    private fun sha256Short(raw: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun fetchUrlStatusAndBody(
        url: String,
        cacheKey: String,
        context: android.content.Context?,
        maxBytes: Int = 512 * 1024,
        connectTimeoutMs: Int = 6000,
        readTimeoutMs: Int = 9000
    ): Pair<Int, String> {
        return if (context != null) {
            val res = ConditionalHttpCache.getWithConditionalHeaders(
                context = context,
                cacheKey = cacheKey,
                url = url,
                connectTimeoutMs = connectTimeoutMs,
                readTimeoutMs = readTimeoutMs,
                extraHeaders = sbbAwareHeaders(url),
                maxBytes = maxBytes
            )
            sbbFix(res.code, res.body)
        } else {
            val conn = Net.openSafeHttpsConnection(
                initialUrl = url,
                connectTimeoutMs = connectTimeoutMs,
                readTimeoutMs = readTimeoutMs,
                extraHeaders = sbbAwareHeaders(url)
            )
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    runCatching { conn.errorStream?.close() }
                    code to ""
                } else {
                    sbbFix(code, conn.inputStream.use { Net.readLimitedText(it, maxBytes) })
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Checks an SBB detail URL with a short timeout and falls back to SBB list page
     * when the detail page responds 404/410 or not-found.
     */
    fun resolveSbbUrlWith404Fallback(
        context: android.content.Context?,
        targetUrl: String
    ): Pair<String, Boolean> {
        val safe = UrlSafety.sanitizeHttpsUrl(targetUrl) ?: return SBB_LIST_FALLBACK_URL to true
        if (!safe.contains("kamuilan.sbb.gov.tr/ilanDetay", ignoreCase = true)) {
            return safe to false
        }
        val result = runCatching {
            fetchUrlStatusAndBody(
                url = safe,
                cacheKey = "career_sbb_chk_${sha256Short(safe)}",
                context = context,
                maxBytes = 128 * 1024,
                connectTimeoutMs = 2500,
                readTimeoutMs = 3000
            )
        }.getOrNull() ?: return safe to false
        return if (looksLikeSbbNotFound(result.first, result.second)) {
            SBB_LIST_FALLBACK_URL to true
        } else {
            safe to false
        }
    }

    private fun sbbAwareHeaders(url: String): Map<String, String> = if (url.contains("kamuilan.sbb.gov.tr")) mapOf("Accept-Language" to "tr-TR,tr;q=0.9", "Referer" to "https://kamuilan.sbb.gov.tr/") else mapOf("Accept-Language" to "tr-TR,tr;q=0.9")
    private fun sbbFix(code: Int, body: String): Pair<Int, String> = if (body.length < 5000 && body.contains("Aradığınız sayfa bulunamadı")) 404 to "" else code to body
    private fun fetchUrlBody(
        url: String,
        cacheKey: String,
        context: android.content.Context?,
        maxBytes: Int = 512 * 1024
    ): String {
        val (code, body) = fetchUrlStatusAndBody(url, cacheKey, context, maxBytes)
        if (code != 304 && code !in 200..299) {
            throw IOException("HTTP $code")
        }
        return body
    }

    private fun collectSbbKamuIlan(
        spec: AdapterSpec,
        breaker: ProviderCircuitBreaker,
        nowMs: Long,
        context: android.content.Context?,
        robots: RobotsTxtPolicy.Rules
    ): Pair<List<Net.Hit>, CareerSourceHealth> {
        val prefs = context?.applicationContext?.getSharedPreferences("j", android.content.Context.MODE_PRIVATE)
        val parsedUri = runCatching { URI(spec.url) }.getOrNull()
        val host = parsedUri?.host.orEmpty()
        val listDelayMs = robots.crawlDelayMs.coerceIn(300L, 1200L)

        HostRateLimiter.acquire(host, listDelayMs)
        val firstHtml = fetchUrlBody(spec.url, "career_adapter_${spec.id}_p1", context)
        if (looksLikeAuthOrCaptchaWall(firstHtml)) {
            val msg = "Güvenlik / oturum duvarı · Resmî sayfada aç"
            breaker.recordFailure(spec.id, msg, isSecurityChallengeOrRateLimit = true)
            return emptyList<Net.Hit>() to CareerSourceHealth(
                id = spec.id,
                name = spec.name,
                url = spec.url,
                ok = false,
                itemCount = 0,
                statusText = msg,
                checkedAtMs = nowMs,
                requiresOfficialBrowserOnly = true
            )
        }

        val entries = LinkedHashMap<String, SbbListEntry>()
        extractSbbListEntries(firstHtml, spec.url).forEach { e ->
            entries.putIfAbsent(e.url, e)
        }

        val discoveredPages = extractSbbPaginationUrls(firstHtml, spec.url)
        val pageQueue = ArrayDeque<String>()
        discoveredPages.take(7).forEach { pageQueue.addLast(it) }
        val visitedPages = HashSet<String>().apply { add(spec.url.substringBefore("#")) }

        val targetListings = 90
        val maxPages = 8
        var fetchedPages = 1

        while (pageQueue.isNotEmpty() && fetchedPages < maxPages && entries.size < targetListings) {
            val pageUrl = pageQueue.removeFirst()
            if (!visitedPages.add(pageUrl)) continue
            val pageUri = runCatching { URI(pageUrl) }.getOrNull() ?: continue
            val pathAndQuery = (pageUri.rawPath.orEmpty().ifBlank { "/" }) +
                (pageUri.rawQuery?.let { "?$it" }.orEmpty())
            if (!RobotsTxtPolicy.isPathAllowed(robots, pathAndQuery)) continue

            val pageHtml = runCatching {
                HostRateLimiter.acquire(host, listDelayMs)
                fetchUrlBody(pageUrl, "career_adapter_${spec.id}_p${fetchedPages + 1}", context)
            }.getOrNull() ?: continue
            fetchedPages++
            if (looksLikeAuthOrCaptchaWall(pageHtml)) break
            val pageEntries = extractSbbListEntries(pageHtml, pageUrl)
            var addedOnPage = 0
            pageEntries.forEach { e ->
                if (!entries.containsKey(e.url)) {
                    entries[e.url] = e
                    addedOnPage++
                }
            }
            if (addedOnPage == 0) break
            extractSbbPaginationUrls(pageHtml, pageUrl).forEach { nextUrl ->
                if (nextUrl !in visitedPages && nextUrl !in pageQueue && pageQueue.size < 10) {
                    pageQueue.addLast(nextUrl)
                }
            }
        }

        // Fallback numbered pagination if page 1 returned listings without explicit pagination links
        if (entries.size in 5 until 50 && discoveredPages.isEmpty() && fetchedPages < maxPages) {
            for (pageNo in 2..maxPages) {
                if (entries.size >= targetListings) break
                val probeUrl = "https://kamuilan.sbb.gov.tr/?page=$pageNo"
                if (probeUrl in visitedPages) continue
                if (!RobotsTxtPolicy.isPathAllowed(robots, "/?page=$pageNo")) break
                visitedPages.add(probeUrl)
                val probeHtml = runCatching {
                    HostRateLimiter.acquire(host, listDelayMs)
                    fetchUrlBody(probeUrl, "career_adapter_${spec.id}_qp$pageNo", context)
                }.getOrNull() ?: break
                if (looksLikeAuthOrCaptchaWall(probeHtml)) break
                val probeEntries = extractSbbListEntries(probeHtml, probeUrl)
                var added = 0
                probeEntries.forEach { e ->
                    if (!entries.containsKey(e.url)) {
                        entries[e.url] = e
                        added++
                    }
                }
                if (added == 0) break
            }
        }

        val detailMetadataList = ArrayList<CareerParsedListingMetadata>()
        val hits = ArrayList<Net.Hit>()
        var freshDetailFetches = 0
        val maxFreshDetailFetches = targetListings
        val detailCacheFreshMs = 6L * 3600_000L

        for (entry in entries.values.take(targetListings)) {
            val cachedMeta = CareerListingDetailStore.get(prefs, entry.url)
            val useCached = cachedMeta != null &&
                cachedMeta.hasMeaningfulDetail() &&
                cachedMeta.parsedAtMs > 0L &&
                (nowMs - cachedMeta.parsedAtMs) < detailCacheFreshMs
            val meta = if (cachedMeta != null && useCached) {
                cachedMeta
            } else if (freshDetailFetches < maxFreshDetailFetches) {
                val entryUri = runCatching { URI(entry.url) }.getOrNull()
                val entryPath = (entryUri?.rawPath.orEmpty().ifBlank { "/" }) +
                    (entryUri?.rawQuery?.let { "?$it" }.orEmpty())
                if (entryUri != null && RobotsTxtPolicy.isPathAllowed(robots, entryPath)) {
                    freshDetailFetches++
                    val fetchedPair = runCatching {
                        HostRateLimiter.acquire(host, 300L)
                        fetchUrlStatusAndBody(entry.url, "career_sbb_det_${sha256Short(entry.url)}", context)
                    }.getOrDefault(0 to "")
                    parseSbbDetailHtml(fetchedPair.second, entry.url, entry.title, entry, detailHttpCode = fetchedPair.first)
                } else {
                    parseSbbDetailHtml("", entry.url, entry.title, entry)
                }
            } else {
                parseSbbDetailHtml("", entry.url, entry.title, entry)
            }
            if (meta.hasMeaningfulDetail() || meta.applicationLink == SBB_LIST_FALLBACK_URL) {
                detailMetadataList += meta
            }
            val snippet = meta.toCompactSnippetSummary(spec.name)
            val hitTitle = meta.title.ifBlank { entry.title }
            CareerHitProvenance.record(hitTitle, entry.url, CareerVerificationLevel.OFFICIAL_DIRECT)
            hits += Net.Hit(hitTitle, entry.url, snippet)
        }

        CareerListingDetailStore.putAll(prefs, detailMetadataList)
        breaker.recordSuccess(spec.id)
        val statusMsg = if (hits.isEmpty()) {
            "Bağlandı · dinamik içerik veya yeni duyuru bulunamadı"
        } else {
            "${hits.size} resmî ilan okundu ($fetchedPages sayfa)"
        }
        return hits to CareerSourceHealth(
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

    fun collectPublicSources(
        breaker: ProviderCircuitBreaker,
        nowMs: Long = System.currentTimeMillis(),
        context: android.content.Context? = null
    ): AdapterOutcome {
        val collectedHits = ArrayList<Net.Hit>()
        val healthList = ArrayList<CareerSourceHealth>()
        val errors = ArrayList<String>()

        for (spec in specs) {
            if (spec.disabled) {
                healthList += CareerSourceHealth(
                    id = spec.id,
                    name = spec.name,
                    url = spec.url,
                    ok = false,
                    itemCount = 0,
                    statusText = spec.disabledReason.ifBlank { "Devre dışı · 0 öğe" },
                    checkedAtMs = nowMs,
                    verificationLevel = CareerVerificationLevel.OFFICIAL_DIRECT,
                    requiresOfficialBrowserOnly = spec.authGateNotice,
                    lastErrorAtMs = 0L,
                    disabled = true
                )
                continue
            }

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
                if (spec.id == "kamu_ilan_sbb") {
                    val (sbbHits, sbbHealth) = collectSbbKamuIlan(spec, breaker, nowMs, context, robots)
                    collectedHits.addAll(sbbHits)
                    healthList += sbbHealth
                    if (!sbbHealth.ok) errors += "${spec.name}: ${sbbHealth.statusText}"
                    continue
                }

                HostRateLimiter.acquire(host, robots.crawlDelayMs)
                val html = fetchUrlBody(spec.url, "career_adapter_${spec.id}", context, maxBytes = 2 * 1024 * 1024)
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
                    val hits = extractPublicAnnouncements(html, spec.url, spec.name, maxItems = 25)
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
