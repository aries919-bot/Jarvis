package com.cem.jarvis

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticSourceEntry(
    val group: String,
    val sourceName: String,
    val lastSuccessAtMs: Long,
    val lastAttemptAtMs: Long,
    val httpCode: Int?,
    val itemCount: Int,
    val ok: Boolean,
    val message: String,
    val disabled: Boolean = false
)

data class DiagnosticErrorEntry(
    val timestampMs: Long,
    val group: String,
    val sourceName: String,
    val reason: String
)

internal object DiagnosticsSanitizer {
    private val headerSecretPattern = Regex(
        """(?i)\b(?:x-finnhub-token|x-goog-api-key|authorization)\s*[:=]\s*\S+"""
    )
    private val genericSecretPattern = Regex(
        """(?i)(api[_ -]?key|apikey|token|secret|password|finnhub|tmdb|groq|mistral|bulut)\s*[:=]\s*[^\s,;]+"""
    )

    fun maskReason(raw: String, maxLen: Int = 180): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "Bilinmeyen hata"
        var masked = CrashTraceSanitizer.sanitizeCrashStackTrace(trimmed)
        masked = Privacy.sanitizeCloudText(masked)
        masked = headerSecretPattern.replace(masked, "[BASLIK_GIZLI]")
        masked = genericSecretPattern.replace(masked) { m ->
            "${m.groupValues[1]}=[GIZLI]"
        }
        return masked.replace(Regex("\\s+"), " ").trim().take(maxLen)
    }
}

class DiagnosticsBuffer(private val maxErrors: Int = 50) {
    private val sources = LinkedHashMap<String, DiagnosticSourceEntry>()
    private val errors = ArrayList<DiagnosticErrorEntry>()

    @Synchronized
    fun recordSuccess(
        group: String,
        sourceName: String,
        httpCode: Int?,
        itemCount: Int,
        message: String = "Güncel",
        nowMs: Long = System.currentTimeMillis()
    ) {
        val key = "${group.trim()}::${sourceName.trim()}"
        sources[key] = DiagnosticSourceEntry(
            group = group.trim(),
            sourceName = sourceName.trim(),
            lastSuccessAtMs = nowMs,
            lastAttemptAtMs = nowMs,
            httpCode = httpCode,
            itemCount = itemCount.coerceAtLeast(0),
            ok = true,
            message = DiagnosticsSanitizer.maskReason(message, 120)
        )
    }

    @Synchronized
    fun recordError(
        group: String,
        sourceName: String,
        httpCode: Int?,
        reason: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val safeReason = DiagnosticsSanitizer.maskReason(reason, 180)
        val key = "${group.trim()}::${sourceName.trim()}"
        val prev = sources[key]
        sources[key] = DiagnosticSourceEntry(
            group = group.trim(),
            sourceName = sourceName.trim(),
            lastSuccessAtMs = prev?.lastSuccessAtMs ?: 0L,
            lastAttemptAtMs = nowMs,
            httpCode = httpCode,
            itemCount = prev?.itemCount ?: 0,
            ok = false,
            message = safeReason,
            disabled = false
        )
        errors.add(
            0,
            DiagnosticErrorEntry(
                timestampMs = nowMs,
                group = group.trim(),
                sourceName = sourceName.trim(),
                reason = safeReason
            )
        )
        while (errors.size > maxErrors) {
            errors.removeAt(errors.lastIndex)
        }
    }

    @Synchronized
    fun recordDisabled(
        group: String,
        sourceName: String,
        message: String = "Devre dışı",
        nowMs: Long = System.currentTimeMillis()
    ) {
        val key = "${group.trim()}::${sourceName.trim()}"
        val prev = sources[key]
        sources[key] = DiagnosticSourceEntry(
            group = group.trim(),
            sourceName = sourceName.trim(),
            lastSuccessAtMs = prev?.lastSuccessAtMs ?: 0L,
            lastAttemptAtMs = nowMs,
            httpCode = null,
            itemCount = 0,
            ok = false,
            message = DiagnosticsSanitizer.maskReason(message.ifBlank { "Devre dışı" }, 120),
            disabled = true
        )
    }

    @Synchronized
    fun snapshotSources(): List<DiagnosticSourceEntry> = sources.values.toList()

    @Synchronized
    fun snapshotErrors(): List<DiagnosticErrorEntry> = errors.toList()

    @Synchronized
    fun snapshotErrorsWithin(
        windowMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): List<DiagnosticErrorEntry> {
        if (windowMs <= 0L) return emptyList()
        return errors
            .filter { entry ->
                val age = nowMs - entry.timestampMs
                entry.timestampMs > 0L && age in 0L..windowMs
            }
            .sortedByDescending { it.timestampMs }
    }

    @Synchronized
    fun clear() {
        sources.clear()
        errors.clear()
    }

    private fun isRemovedGoogleNewsFeed(group: String, sourceName: String, message: String): Boolean {
        val removedNames = setOf(
            "Gündem",
            "Türkiye",
            "Kamu & İŞKUR",
            "KPSS & Memur",
            "Belediye Staj & Kura"
        )
        val normName = sourceName.trim()
        val normMsg = message.lowercase(Locale.ROOT)
        if (normName in removedNames && (group.equals("Haberler", true) || group.equals("İş ve Kariyer", true))) {
            return true
        }
        return normName.contains("Google Haber", ignoreCase = true) ||
            normName.contains("news.google", ignoreCase = true) ||
            normMsg.contains("news.google")
    }

    @Synchronized
    fun loadFromJson(sourcesJson: String?, errorsJson: String?) {
        sources.clear()
        errors.clear()
        runCatching {
            val arr = JSONArray(sourcesJson.orEmpty().ifBlank { "[]" })
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val g = o.optString("group").trim()
                val s = o.optString("sourceName").trim()
                val rawMsg = o.optString("message", "")
                if (g.isEmpty() || s.isEmpty() || isRemovedGoogleNewsFeed(g, s, rawMsg)) continue
                val code = if (o.has("httpCode") && !o.isNull("httpCode")) o.optInt("httpCode") else null
                sources["$g::$s"] = DiagnosticSourceEntry(
                    group = g,
                    sourceName = s,
                    lastSuccessAtMs = o.optLong("lastSuccessAtMs", 0L),
                    lastAttemptAtMs = o.optLong("lastAttemptAtMs", 0L),
                    httpCode = code,
                    itemCount = o.optInt("itemCount", 0),
                    ok = o.optBoolean("ok", false),
                    message = DiagnosticsSanitizer.maskReason(rawMsg, 120),
                    disabled = o.optBoolean("disabled", false)
                )
            }
        }
        runCatching {
            val arr = JSONArray(errorsJson.orEmpty().ifBlank { "[]" })
            for (i in 0 until minOf(arr.length(), maxErrors)) {
                val o = arr.optJSONObject(i) ?: continue
                val g = o.optString("group", "--")
                val s = o.optString("sourceName", "--")
                val reason = o.optString("reason", "")
                if (isRemovedGoogleNewsFeed(g, s, reason)) continue
                errors.add(
                    DiagnosticErrorEntry(
                        timestampMs = o.optLong("timestampMs", 0L),
                        group = g,
                        sourceName = s,
                        reason = DiagnosticsSanitizer.maskReason(reason, 180)
                    )
                )
            }
        }
    }

    @Synchronized
    fun exportSourcesJson(): String {
        val arr = JSONArray()
        for (entry in sources.values) {
            arr.put(
                JSONObject()
                    .put("group", entry.group)
                    .put("sourceName", entry.sourceName)
                    .put("lastSuccessAtMs", entry.lastSuccessAtMs)
                    .put("lastAttemptAtMs", entry.lastAttemptAtMs)
                    .put("httpCode", entry.httpCode ?: JSONObject.NULL)
                    .put("itemCount", entry.itemCount)
                    .put("ok", entry.ok)
                    .put("message", entry.message)
                    .put("disabled", entry.disabled)
            )
        }
        return arr.toString()
    }

    @Synchronized
    fun exportErrorsJson(): String {
        val arr = JSONArray()
        for (entry in errors) {
            arr.put(
                JSONObject()
                    .put("timestampMs", entry.timestampMs)
                    .put("group", entry.group)
                    .put("sourceName", entry.sourceName)
                    .put("reason", entry.reason)
            )
        }
        return arr.toString()
    }
}

object AppDiagnostics {
    const val PREF_SOURCES = "aries_diag_sources_v1"
    const val PREF_ERRORS = "aries_diag_errors_v1"
    const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L

    private val lock = Any()
    private val buffer = DiagnosticsBuffer(maxErrors = 50)
    @Volatile
    private var loaded = false
    private val _updateTick = MutableStateFlow(0L)
    val updateTick: StateFlow<Long> = _updateTick.asStateFlow()

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val rawSources = prefs.getString(PREF_SOURCES, null)
        val rawErrors = prefs.getString(PREF_ERRORS, null)
        buffer.loadFromJson(rawSources, rawErrors)
        val cleanedSources = buffer.exportSourcesJson()
        val cleanedErrors = buffer.exportErrorsJson()
        if ((rawSources != null && rawSources != cleanedSources) || (rawErrors != null && rawErrors != cleanedErrors)) {
            prefs.edit()
                .putString(PREF_SOURCES, cleanedSources)
                .putString(PREF_ERRORS, cleanedErrors)
                .apply()
        }
        loaded = true
    }

    private fun persist(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        prefs.edit()
            .putString(PREF_SOURCES, buffer.exportSourcesJson())
            .putString(PREF_ERRORS, buffer.exportErrorsJson())
            .apply()
    }

    fun recordSuccess(
        context: Context?,
        group: String,
        sourceName: String,
        httpCode: Int?,
        itemCount: Int,
        message: String = "Güncel"
    ) {
        val app = context?.applicationContext ?: return
        synchronized(lock) {
            ensureLoaded(app)
            buffer.recordSuccess(group, sourceName, httpCode, itemCount, message)
            persist(app)
        }
        _updateTick.value += 1L
    }

    fun recordError(
        context: Context?,
        group: String,
        sourceName: String,
        httpCode: Int?,
        reason: String
    ) {
        val app = context?.applicationContext ?: return
        synchronized(lock) {
            ensureLoaded(app)
            buffer.recordError(group, sourceName, httpCode, reason)
            persist(app)
        }
        _updateTick.value += 1L
    }

    fun recordDisabled(
        context: Context?,
        group: String,
        sourceName: String,
        message: String = "Devre dışı"
    ) {
        val app = context?.applicationContext ?: return
        synchronized(lock) {
            ensureLoaded(app)
            buffer.recordDisabled(group, sourceName, message)
            persist(app)
        }
        _updateTick.value += 1L
    }

    fun sources(context: Context): List<DiagnosticSourceEntry> {
        val app = context.applicationContext
        synchronized(lock) {
            ensureLoaded(app)
            return buffer.snapshotSources()
        }
    }

    fun errors(context: Context): List<DiagnosticErrorEntry> {
        val app = context.applicationContext
        synchronized(lock) {
            ensureLoaded(app)
            return buffer.snapshotErrors()
        }
    }

    fun errorsLast24Hours(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): List<DiagnosticErrorEntry> {
        val app = context.applicationContext
        synchronized(lock) {
            ensureLoaded(app)
            return buffer.snapshotErrorsWithin(TWENTY_FOUR_HOURS_MS, nowMs)
        }
    }

    fun clear(context: Context) {
        val app = context.applicationContext
        synchronized(lock) {
            ensureLoaded(app)
            buffer.clear()
            app.getSharedPreferences("j", Context.MODE_PRIVATE).edit()
                .remove(PREF_SOURCES)
                .remove(PREF_ERRORS)
                .apply()
        }
        _updateTick.value += 1L
    }

    fun formatTime(ms: Long): String {
        if (ms <= 0L) return "--"
        return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).format(Date(ms))
    }

    fun buildReport(context: Context): String {
        val srcList = sources(context)
        val errList = errors(context)
        return buildString {
            appendLine("ARIES TANILAMA RAPORU")
            appendLine("Oluşturulma: ${formatTime(System.currentTimeMillis())}")
            appendLine()
            appendLine("KAYNAK DURUMLARI")
            if (srcList.isEmpty()) {
                appendLine("- Henüz kayıtlı kaynak yok.")
            } else {
                srcList.forEach { s ->
                    val status = when {
                        s.disabled -> "DEVRE DIŞI"
                        s.ok -> "BAŞARILI"
                        else -> "HATA"
                    }
                    val code = s.httpCode?.toString() ?: "--"
                    val okTime = formatTime(s.lastSuccessAtMs)
                    val readLabel = if (s.group == "İş ve Kariyer") {
                        "${s.itemCount} ilan okundu"
                    } else {
                        "${s.itemCount} öğe okundu"
                    }
                    appendLine("- [${s.group}] ${s.sourceName}: $status · HTTP $code · $readLabel · Son başarı: $okTime · ${s.message}")
                }
            }
            appendLine()
            appendLine("SON HATALAR (${errList.size}/50)")
            if (errList.isEmpty()) {
                appendLine("- Kayıtlı hata yok.")
            } else {
                errList.forEach { e ->
                    appendLine("- ${formatTime(e.timestampMs)} [${e.group} / ${e.sourceName}] ${e.reason}")
                }
            }
        }.trim()
    }
}
