@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.cem.jarvis.media

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.TreeMap

internal object StreamResolver {

    private val NON_MEDIA_PREFIXES = listOf(
        "text/html",
        "application/xhtml+xml",
        "application/json",
        "text/javascript",
        "application/javascript",
        "application/x-javascript",
        "text/css",
        "image/"
    )

    private val REJECTED_PATH_EXTS = listOf(
        ".jpg", ".jpeg", ".png", ".gif", ".webp", ".svg", ".ico",
        ".css", ".js", ".html", ".htm", ".woff", ".woff2", ".ttf"
    )

    private val AD_OR_TRACKER_HOSTS = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "facebook.net"
    )

    private val STRIPPED_HEADERS = setOf(
        "host", "content-length", "connection", "range", "accept-encoding"
    )

    fun resolveStreamMimeType(url: String, hintedMime: String? = null): String? {
        val cleanHint = hintedMime
            ?.substringBefore(";")
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeUnless { it.isBlank() || it == "application/octet-stream" || it == "binary/octet-stream" || it == "text/plain" }

        mimeFromTypeString(cleanHint)?.let { return it }

        val parsed = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        val path = parsed.path.orEmpty().lowercase(Locale.ROOT)
        mimeFromPathOrToken(path)?.let { return it }

        val queryParams = extractQueryParams(parsed.rawQuery.orEmpty())
        val formatTokens = listOf("format", "type", "mime", "ext", "output")
            .mapNotNull { queryParams[it]?.lowercase(Locale.ROOT) }
        for (token in formatTokens) {
            mimeFromTypeString(token)?.let { return it }
            mimeFromPathOrToken(token)?.let { return it }
        }
        return null
    }

    private fun mimeFromTypeString(type: String?): String? {
        if (type.isNullOrBlank()) return null
        return when {
            type.contains("mpegurl") || type.contains("m3u8") -> MimeTypes.APPLICATION_M3U8
            type.contains("dash+xml") || type == "mpd" -> MimeTypes.APPLICATION_MPD
            type.contains("video/mp4") || type == "mp4" || type == "m4v" -> MimeTypes.VIDEO_MP4
            type.contains("video/webm") || type == "webm" -> MimeTypes.VIDEO_WEBM
            type.contains("video/quicktime") || type == "mov" -> "video/quicktime"
            type.contains("matroska") || type == "mkv" -> MimeTypes.VIDEO_MATROSKA
            else -> null
        }
    }

    private fun mimeFromPathOrToken(value: String): String? = when {
        value.endsWith(".m3u8") || value.contains(".m3u8/") || value == "m3u8" -> MimeTypes.APPLICATION_M3U8
        value.endsWith(".mpd") || value.contains(".mpd/") || value == "mpd" -> MimeTypes.APPLICATION_MPD
        value.endsWith(".mp4") || value.endsWith(".m4v") || value == "mp4" || value == "m4v" -> MimeTypes.VIDEO_MP4
        value.endsWith(".webm") || value == "webm" -> MimeTypes.VIDEO_WEBM
        value.endsWith(".mov") || value == "mov" -> "video/quicktime"
        value.endsWith(".mkv") || value == "mkv" -> MimeTypes.VIDEO_MATROSKA
        else -> null
    }

    fun isNonMediaContentType(contentType: String?): Boolean {
        val base = contentType?.substringBefore(";")?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (base.isEmpty()) return false
        return NON_MEDIA_PREFIXES.any { base == it || base.startsWith(it) }
    }

    fun isSupportedMediaMime(mime: String?): Boolean {
        val base = mime?.substringBefore(";")?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (base.isEmpty()) return false
        return base.contains("mpegurl") ||
            base.contains("dash+xml") ||
            base.contains("video/mp4") ||
            base.contains("video/webm") ||
            base.contains("video/quicktime") ||
            base.contains("matroska")
    }

    fun isPlayableCandidateUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val host = uri.host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.")
        if (host.isEmpty() || AD_OR_TRACKER_HOSTS.any { host == it || host.endsWith(".$it") }) return false
        val path = uri.path.orEmpty().lowercase(Locale.ROOT)
        if (REJECTED_PATH_EXTS.any { path.endsWith(it) }) return false
        return resolveStreamMimeType(trimmed, null) != null
    }

    fun scoreCandidate(url: String, mime: String?): Int {
        val resolved = resolveStreamMimeType(url, mime) ?: return 0
        val path = runCatching { URI(url.trim()).path.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        return when (resolved) {
            MimeTypes.APPLICATION_M3U8 -> if (path.endsWith("master.m3u8")) 110 else 100
            MimeTypes.APPLICATION_MPD -> 95
            MimeTypes.VIDEO_MP4 -> 85
            MimeTypes.VIDEO_WEBM -> 80
            "video/quicktime" -> 75
            MimeTypes.VIDEO_MATROSKA -> 70
            else -> 0
        }
    }

    fun normalizeMediaRequestHeaders(
        captured: Map<String, String>,
        pageUrl: String? = null,
        userAgent: String? = null,
        cookies: String? = null
    ): Map<String, String> {
        val out = TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER)
        for ((k, v) in captured) {
            val key = k.trim()
            val value = v.trim()
            if (key.isEmpty() || value.isEmpty()) continue
            if (key.lowercase(Locale.ROOT) in STRIPPED_HEADERS) continue
            out[key] = value
        }
        val safePage = pageUrl?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
        if (safePage != null && !out.containsKey("Referer")) {
            out["Referer"] = safePage
        }
        if (!out.containsKey("Origin") && safePage != null) {
            runCatching {
                val u = URI(safePage)
                val port = if (u.port > 0) ":${u.port}" else ""
                if (!u.scheme.isNullOrBlank() && !u.host.isNullOrBlank()) {
                    out["Origin"] = "${u.scheme}://${u.host}$port"
                }
            }
        }
        val cleanUa = userAgent?.trim().orEmpty()
        if (cleanUa.isNotEmpty() && !out.containsKey("User-Agent")) {
            out["User-Agent"] = cleanUa
        }
        val cleanCookie = cookies?.trim().orEmpty()
        if (cleanCookie.isNotEmpty() && !out.containsKey("Cookie")) {
            out["Cookie"] = cleanCookie
        }
        return LinkedHashMap(out)
    }

    private fun extractQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in rawQuery.split("&")) {
            val eq = pair.indexOf('=')
            val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
            val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
            val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
                .trim().lowercase(Locale.ROOT)
            val value = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal).trim()
            if (key.isNotEmpty() && value.isNotEmpty()) map[key] = value
        }
        return map
    }
}
