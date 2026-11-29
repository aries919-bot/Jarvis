package com.cem.jarvis

import android.content.Context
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
    val message: String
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
            message = safeReason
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
    fun snapshotSources(): List<DiagnosticSourceEntry> = sources.values.toList()

    @Synchronized
    fun snapshotErrors(): List<DiagnosticErrorEntry> = errors.toList()

    @Synchronized
    fun clear() {
        sources.clear()
        errors.clear()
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
                if (g.isEmpty() || s.isEmpty()) continue
                val code = if (o.has("httpCode") && !o.isNull("httpCode")) o.optInt("httpCode") else null
                sources["$g::$s"] = DiagnosticSourceEntry(
                    group = g,
                    sourceName = s,
                    lastSuccessAtMs = o.optLong("lastSuccessAtMs", 0L),
                    lastAttemptAtMs = o.optLong("lastAttemptAtMs", 0L),
                    httpCode = code,
                    itemCount = o.optInt("itemCount", 0),
                    ok = o.optBoolean("ok", false),
                    message = DiagnosticsSanitizer.maskReason(o.optString("message", ""), 120)
                )
            }
        }
        runCatching {
            val arr = JSONArray(errorsJson.orEmpty().ifBlank { "[]" })
            for (i in 0 until minOf(arr.length(), maxErrors)) {
                val o = arr.optJSONObject(i) ?: continue
                errors.add(
                    DiagnosticErrorEntry(
                        timestampMs = o.optLong("timestampMs", 0L),
                        group = o.optString("group", "--"),
                        sourceName = o.optString("sourceName", "--"),
                        reason = DiagnosticsSanitizer.maskReason(o.optString("reason", ""), 180)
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

    private val lock = Any()
    private val buffer = DiagnosticsBuffer(maxErrors = 50)
    @Volatile
    private var loaded = false

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        buffer.loadFromJson(prefs.getString(PREF_SOURCES, null), prefs.getString(PREF_ERRORS, null))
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
                    val status = if (s.ok) "BAŞARILI" else "HATA"
                    val code = s.httpCode?.toString() ?: "--"
                    val okTime = formatTime(s.lastSuccessAtMs)
                    appendLine("- [${s.group}] ${s.sourceName}: $status · HTTP $code · ${s.itemCount} öğe · Son başarı: $okTime · ${s.message}")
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
