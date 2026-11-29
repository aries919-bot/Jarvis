package com.cem.jarvis

import java.net.URI
import java.util.Locale

/**
 * Tek URL doğrulama kapısı: yalnızca geçerli, boşluksuz ve sunucu adı dolu HTTPS adreslerine izin verir.
 * http:, javascript:, intent:, file:, content: ve bozuk/boş bağlantılar sessizce reddedilir.
 */
object UrlSafety {
    fun sanitizeHttpsUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "https") return null
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty()) return null
        if (!uri.rawUserInfo.isNullOrEmpty()) return null
        return trimmed
    }

    fun isValidHttpsUrl(rawUrl: String?): Boolean = sanitizeHttpsUrl(rawUrl) != null
}
