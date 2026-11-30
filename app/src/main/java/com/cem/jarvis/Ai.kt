package com.cem.jarvis

import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class BadResponse(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class ApiError(val code: Int, msg: String) : RuntimeException(msg) {
    val temporary: Boolean
        get() = code == 429 || code == 500 || code == 502 || code == 503 || code == 504
    val badKey: Boolean
        get() = code == 401 || code == 403
}

object Net {
    const val ARIES_SOURCE_USER_AGENT = "AriesKaynakTara/1.0 (+https://github.com/aries919-bot/Jarvis)"
    const val MAX_RESPONSE_BYTES = 1024 * 1024

    internal fun readLimitedBytes(input: InputStream?, maxBytes: Int = MAX_RESPONSE_BYTES): ByteArray {
        require(maxBytes >= 0) { "Yanıt sınırı negatif olamaz." }
        if (input == null) return ByteArray(0)
        val output = ByteArrayOutputStream(minOf(maxBytes, 8192))
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val remaining = maxBytes - total
            val count = input.read(buffer, 0, minOf(buffer.size, remaining + 1))
            if (count < 0) break
            if (count == 0) continue
            if (count > remaining) throw BadResponse("Yanıt boyutu 1 MB sınırını aşıyor.")
            output.write(buffer, 0, count)
            total += count
        }
        return output.toByteArray()
    }

    internal fun readLimitedText(input: InputStream?, maxBytes: Int = MAX_RESPONSE_BYTES): String =
        String(readLimitedBytes(input, maxBytes), Charsets.UTF_8)

    fun get(url: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "GET"
            c.connectTimeout = 8000
            c.readTimeout = 15000
            for ((k, v) in headers) c.setRequestProperty(k, v)
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.use { readLimitedText(it) } ?: ""
            return Pair(code, body)
        } finally {
            c.disconnect()
        }
    }

    fun post(url: String, headers: Map<String, String>, body: JSONObject): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 8000
            c.readTimeout = 25000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            for ((k, v) in headers) c.setRequestProperty(k, v)
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.use { readLimitedText(it) } ?: ""
            return Pair(code, text)
        } finally {
            c.disconnect()
        }
    }

    fun newsTitles(topic: String): List<String> {
        val url = "https://news.google.com/rss/search?q=" + URLEncoder.encode(topic, "UTF-8") + "&hl=tr&gl=TR&ceid=TR:tr"
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.setRequestProperty("User-Agent", ARIES_SOURCE_USER_AGENT)
            c.connectTimeout = 8000
            c.readTimeout = 15000
            val code = c.responseCode
            if (code !in 200..299) {
                runCatching { c.errorStream?.close() }
                throw IOException("Haber hatası: $code")
            }
            val titles = ArrayList<String>()
            c.inputStream.use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(ByteArrayInputStream(readLimitedBytes(input)), null)
                var inItem = false
                var inTitle = false
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && titles.size < 8) {
                    if (event == XmlPullParser.START_TAG) {
                        if (parser.name == "item") inItem = true
                        if (inItem && parser.name == "title") inTitle = true
                    } else if (event == XmlPullParser.TEXT) {
                        if (inTitle) titles.add((parser.text ?: "").trim())
                    } else if (event == XmlPullParser.END_TAG) {
                        if (parser.name == "title") inTitle = false
                        if (parser.name == "item") inItem = false
                    }
                    event = parser.next()
                }
            }
            return titles.filter { it.isNotEmpty() }
        } finally {
            c.disconnect()
        }
    }


    data class NewsArticle(
        val title: String,
        val url: String,
        val source: String = "",
        val publishedAt: String = ""
    )

    fun newsArticles(topic: String, maxResults: Int = 10): List<NewsArticle> {
        val url = "https://news.google.com/rss/search?q=" +
            URLEncoder.encode(topic, "UTF-8") + "&hl=tr&gl=TR&ceid=TR:tr"
        val connection = openSafeHttpsConnection(
            initialUrl = url,
            connectTimeoutMs = 8000,
            readTimeoutMs = 15000
        )
        val raw = ArrayList<NewsArticle>()
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                runCatching { connection.errorStream?.close() }
                throw IOException("Haber RSS hatası: HTTP $code")
            }
            connection.inputStream.use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(ByteArrayInputStream(readLimitedBytes(input)), "UTF-8")
                var inItem = false
                var field = ""
                var title = ""
                var link = ""
                var source = ""
                var pubDate = ""
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && raw.size < maxResults.coerceIn(1, 20) * 2) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name.lowercase(Locale.ROOT)) {
                            "item" -> {
                                inItem = true
                                title = ""
                                link = ""
                                source = ""
                                pubDate = ""
                            }
                            "title", "link", "source", "pubdate" -> if (inItem) field = parser.name.lowercase(Locale.ROOT)
                        }
                    } else if (event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT) {
                        if (inItem) {
                            when (field) {
                                "title" -> title += parser.text.orEmpty()
                                "link" -> link += parser.text.orEmpty()
                                "source" -> source += parser.text.orEmpty()
                                "pubdate" -> pubDate += parser.text.orEmpty()
                            }
                        }
                    } else if (event == XmlPullParser.END_TAG) {
                        if (parser.name.lowercase(Locale.ROOT) in setOf("title", "link", "source", "pubdate")) field = ""
                        if (parser.name.equals("item", true)) {
                            inItem = false
                            val cleanTitle = stripTags(title)
                            val cleanLink = link.trim()
                            if (cleanTitle.isNotBlank() && cleanLink.startsWith("https://")) {
                                raw += NewsArticle(
                                    title = cleanTitle,
                                    url = cleanLink,
                                    source = stripTags(source),
                                    publishedAt = stripTags(pubDate)
                                )
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        } finally {
            connection.disconnect()
        }
        val output = ArrayList<NewsArticle>()
        val seen = HashSet<String>()
        for (article in raw) {
            if (output.size >= maxResults.coerceIn(1, 20)) break
            val resolved = if (article.url.contains("news.google.com", true)) {
                resolveGoogleNewsArticle(article.url) ?: article.url
            } else article.url
            if (resolved.startsWith("https://") && seen.add(resolved.substringBefore("#"))) {
                output += article.copy(url = resolved)
            }
        }
        return output
    }

    class Hit(val title: String, val url: String, val snippet: String)

    private fun attribute(attributes: String, name: String): String? {
        val pattern = Regex("""(?is)\b""" + Regex.escape(name) + """\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")
        val match = pattern.find(attributes) ?: return null
        return (1..3).firstNotNullOfOrNull { index -> match.groups[index]?.value }
    }

    private fun stripTags(value: String): String {
        var clean = value
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("""(?i)<br\s*/?>|</p>|</div>|</li>"""), " ")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#x27;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        clean = clean.replace(Regex("&#(\\d+);")) { match ->
            match.groupValues[1].toIntOrNull()?.takeIf { it in 1..65535 }?.toChar()?.toString() ?: match.value
        }
        clean = clean.replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
            match.groupValues[1].toIntOrNull(16)?.takeIf { it in 1..65535 }?.toChar()?.toString() ?: match.value
        }
        return clean.replace(Regex("\\s+"), " ").trim()
    }

    internal fun openSafeHttpsConnection(
        initialUrl: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        extraHeaders: Map<String, String> = emptyMap()
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var activeHeaders = extraHeaders
        for (hop in 0 until 5) {
            val parsed = URL(currentUrl)
            if (!parsed.protocol.equals("https", ignoreCase = true)) {
                throw BadResponse("Şifrelenmemiş yönlendirme engellendi.")
            }
            val connection = parsed.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = false
            connection.connectTimeout = connectTimeoutMs
            connection.readTimeout = readTimeoutMs
            connection.setRequestProperty("User-Agent", ARIES_SOURCE_USER_AGENT)
            for ((k, v) in activeHeaders) connection.setRequestProperty(k, v)
            val code = connection.responseCode
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val location = connection.getHeaderField("Location").orEmpty()
                connection.disconnect()
                if (location.isBlank()) throw IOException("Yönlendirme adresi boş.")
                val next = URL(parsed, location)
                if (!next.protocol.equals("https", ignoreCase = true)) {
                    throw BadResponse("Güvensiz HTTP yönlendirmesi engellendi.")
                }
                if (!next.host.equals(parsed.host, ignoreCase = true)) {
                    activeHeaders = activeHeaders.filterKeys { key ->
                        val lower = key.lowercase(Locale.ROOT)
                        lower != "authorization" && lower != "x-finnhub-token" && lower != "cookie"
                    }
                }
                currentUrl = next.toString()
                continue
            }
            return connection
        }
        throw IOException("Çok fazla yönlendirme.")
    }

    private fun searchConnection(url: String, provider: String): String {
        val connection = openSafeHttpsConnection(
            initialUrl = url,
            connectTimeoutMs = 7000,
            readTimeoutMs = 11000,
            extraHeaders = mapOf(
                "Accept-Language" to "tr-TR,tr;q=0.9,en;q=0.7",
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
            )
        )
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                runCatching { connection.errorStream?.close() }
                throw IOException("$provider HTTP $code")
            }
            val body = connection.inputStream.use { readLimitedText(it) }
            if (body.isBlank()) throw BadResponse("$provider boş yanıt döndürdü.")
            val lower = body.lowercase(Locale.ROOT)
            if (listOf(
                    "anomaly-modal", "captcha", "verify you are human",
                    "unusual traffic", "automated requests", "security challenge"
                ).any(lower::contains)
            ) throw BadResponse("$provider arama isteğini güvenlik kontrolüne taktı.")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun isExplicitNoResults(html: String): Boolean {
        val lower = stripTags(html).lowercase(Locale.ROOT)
        return listOf(
            "no results found", "no results for", "no results.", "sonuç bulunamadı",
            "sonuc bulunamadi", "eşleşme bulunamadı", "eslesme bulunamadi"
        ).any(lower::contains)
    }

    private fun resolveDdgUrl(raw: String): String {
        var href = raw.replace("&amp;", "&")
        val wrapped = Regex("[?&]uddg=([^&]+)").find(href)?.groupValues?.getOrNull(1)
        if (wrapped != null) {
            href = runCatching { java.net.URLDecoder.decode(wrapped, "UTF-8") }.getOrDefault(wrapped)
        }
        if (href.startsWith("//")) href = "https:$href"
        return href
    }

    /** Pure-Kotlin Base64/Base64URL decoder safe for minSdk 24 and JVM unit tests. */
    internal fun decodeBase64Url(token: String): ByteArray? {
        val clean = token.trim().replace("\r", "").replace("\n", "")
        if (clean.isEmpty()) return null
        val out = ByteArrayOutputStream((clean.length * 3) / 4 + 3)
        var buffer = 0
        var bits = 0
        for (ch in clean) {
            if (ch == '=') break
            val v = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '-', '+' -> 62
                '_', '/' -> 63
                else -> return null
            }
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    internal fun resolveBingUrl(raw: String): String {
        var href = raw.replace("&amp;", "&")
        if (href.contains("bing.com/ck/a", ignoreCase = true)) {
            val wrapped = Regex("[?&]u=([^&]+)").find(href)?.groupValues?.getOrNull(1)
            if (wrapped != null) {
                val decoded = runCatching { java.net.URLDecoder.decode(wrapped, "UTF-8") }.getOrDefault(wrapped)
                val token = decoded.removePrefix("a1")
                val target = decodeBase64Url(token)?.toString(Charsets.UTF_8) ?: decoded
                if (target.startsWith("http://") || target.startsWith("https://")) href = target
            }
        }
        if (href.startsWith("//")) href = "https:$href"
        return href
    }

    private fun extractSnippet(html: String, classMarker: String): String {
        val elements = Regex(
            """(?is)<(?:a|div|p|span)\b([^>]*)>(.*?)</(?:a|div|p|span)\s*>"""
        ).findAll(html)
        for (element in elements) {
            val classes = attribute(element.groupValues[1], "class").orEmpty()
            if (classes.contains(classMarker, ignoreCase = true)) {
                val text = stripTags(element.groupValues[2])
                if (text.isNotBlank()) return text
            }
        }
        return ""
    }

    internal fun parseDuckDuckGoHtml(html: String, maxResults: Int = 8): List<Hit> {
        val allAnchors = Regex("""(?is)<a\b([^>]*)>(.*?)</a\s*>""").findAll(html).toList()
        val resultAnchors = allAnchors.filter { anchor ->
            val classes = attribute(anchor.groupValues[1], "class").orEmpty()
            classes.split(Regex("\\s+")).any { it == "result__a" }
        }
        val output = ArrayList<Hit>()
        val seen = HashSet<String>()
        for ((index, anchor) in resultAnchors.withIndex()) {
            if (output.size >= maxResults.coerceIn(1, 15)) break
            val attrs = anchor.groupValues[1]
            val href = resolveDdgUrl(attribute(attrs, "href").orEmpty())
            val title = stripTags(anchor.groupValues[2])
            if (title.isBlank() || !(href.startsWith("https://") || href.startsWith("http://"))) continue
            val key = href.substringBefore("#")
            if (!seen.add(key)) continue
            val blockStart = anchor.range.last + 1
            val blockEnd = resultAnchors.getOrNull(index + 1)?.range?.first
                ?: (blockStart + 2200).coerceAtMost(html.length)
            val localBlock = html.substring(blockStart.coerceAtMost(html.length), blockEnd.coerceAtMost(html.length))
            output += Hit(title, href, extractSnippet(localBlock, "result__snippet"))
        }
        return output
    }

    internal fun parseBingHtml(html: String, maxResults: Int = 8): List<Hit> {
        val headings = Regex(
            """(?is)<h2\b[^>]*>\s*<a\b([^>]*)>(.*?)</a\s*>\s*</h2\s*>"""
        ).findAll(html).toList()
        val output = ArrayList<Hit>()
        val seen = HashSet<String>()
        for ((index, heading) in headings.withIndex()) {
            if (output.size >= maxResults.coerceIn(1, 15)) break
            val href = resolveBingUrl(attribute(heading.groupValues[1], "href").orEmpty())
            val title = stripTags(heading.groupValues[2])
            if (title.isBlank() || !(href.startsWith("https://") || href.startsWith("http://"))) continue
            val key = href.substringBefore("#")
            if (!seen.add(key)) continue
            val blockStart = heading.range.last + 1
            val blockEnd = headings.getOrNull(index + 1)?.range?.first
                ?: (blockStart + 2600).coerceAtMost(html.length)
            val block = html.substring(blockStart.coerceAtMost(html.length), blockEnd.coerceAtMost(html.length))
            val caption = Regex(
                """(?is)<(?:div|p)\b[^>]*class=["'][^"']*(?:b_caption|b_snippet|b_lineclamp)[^"']*["'][^>]*>(.*?)</(?:div|p)\s*>"""
            ).find(block)?.groupValues?.getOrNull(1).orEmpty()
            val snippet = stripTags(caption).ifBlank {
                Regex("""(?is)<p\b[^>]*>(.*?)</p\s*>""")
                    .find(block)?.groupValues?.getOrNull(1)?.let(::stripTags).orEmpty()
            }
            output += Hit(title, href, snippet)
        }
        return output
    }

    internal fun parseBraveHtml(html: String, maxResults: Int = 8): List<Hit> {
        val matchedAnchors = Regex("""(?is)<a\b([^>]*)>(.*?)</a\s*>""").findAll(html).filter { anchor ->
            val attrs = anchor.groupValues[1]
            val classes = attribute(attrs, "class").orEmpty()
            val testId = attribute(attrs, "data-testid").orEmpty()
            classes.contains("snippet-title", true) ||
                classes.contains("result-title", true) ||
                testId.contains("result-title", true)
        }.toList()
        val output = ArrayList<Hit>()
        val seen = HashSet<String>()
        for ((index, anchor) in matchedAnchors.withIndex()) {
            if (output.size >= maxResults.coerceIn(1, 15)) break
            val attrs = anchor.groupValues[1]
            val href = attribute(attrs, "href").orEmpty().replace("&amp;", "&")
            val title = stripTags(anchor.groupValues[2])
            if (title.isBlank() || !href.startsWith("https://")) continue
            if (!seen.add(href.substringBefore("#"))) continue
            val blockStart = anchor.range.last + 1
            val blockEnd = matchedAnchors.getOrNull(index + 1)?.range?.first
                ?: (blockStart + 2400).coerceAtMost(html.length)
            val localBlock = html.substring(blockStart.coerceAtMost(html.length), blockEnd.coerceAtMost(html.length))
            output += Hit(title, href, extractSnippet(localBlock, "snippet-description"))
        }
        return output
    }

    private fun validateParsedResults(provider: String, html: String, hits: List<Hit>) {
        if (hits.isNotEmpty() || isExplicitNoResults(html)) return
        throw BadResponse("$provider sayfası açıldı ancak sonuç bağlantıları okunamadı; arama sayfasının yapısı değişmiş veya sonuçlar engellenmiş olabilir.")
    }

    // DuckDuckGo ana arama sağlayıcısı; HTML nitelikleri sırası değişse de sonuç bağlantılarını okur.
    fun webSearch(query: String, maxResults: Int = 8): List<Hit> {
        val address = "https://html.duckduckgo.com/html/?kl=tr-tr&q=" + URLEncoder.encode(query, "UTF-8")
        val html = searchConnection(address, "DuckDuckGo")
        val results = parseDuckDuckGoHtml(html, maxResults)
        validateParsedResults("DuckDuckGo", html, results)
        return results
    }

    // Bing bağımsız ikinci sağlayıcıdır; ilk sağlayıcı engellendiğinde ya da sonuç vermediğinde kullanılır.
    fun webSearchBing(query: String, maxResults: Int = 8): List<Hit> {
        val address = "https://www.bing.com/search?setlang=tr&cc=tr&q=" + URLEncoder.encode(query, "UTF-8")
        val html = searchConnection(address, "Bing")
        val results = parseBingHtml(html, maxResults)
        validateParsedResults("Bing", html, results)
        return results
    }

    private fun resolveGoogleNewsArticle(rawUrl: String): String? {
        val connection = runCatching { openSafeHttpsConnection(rawUrl, 5000, 7000) }.getOrNull() ?: return null
        return try {
            val code = connection.responseCode
            val finalUrl = connection.url.toString()
            if (code !in 200..399) return null
            val uri = runCatching { java.net.URI(finalUrl) }.getOrNull() ?: return null
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            val host = uri.host.orEmpty().lowercase(Locale.ROOT)
            if (host == "news.google.com" || host.endsWith(".google.com")) null else finalUrl
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /** Google Haberler RSS, arama motorlarının HTML sayfaları engellendiğinde yayıncı bağlantısı keşfi için son yedektir. */
    fun webSearchGoogleNews(query: String, maxResults: Int = 4): List<Hit> {
        val address = "https://news.google.com/rss/search?q=" +
            URLEncoder.encode(query, "UTF-8") + "&hl=tr&gl=TR&ceid=TR:tr"
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 7000
        connection.readTimeout = 10000
        connection.setRequestProperty("User-Agent", ARIES_SOURCE_USER_AGENT)
        val raw = ArrayList<Hit>()
        try {
            if (connection.responseCode !in 200..299) throw IOException("Google Haberler RSS yanıt vermedi.")
            connection.inputStream.use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(ByteArrayInputStream(readLimitedBytes(input)), "UTF-8")
                var inItem = false
                var field = ""
                var title = ""
                var link = ""
                var description = ""
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT && raw.size < maxResults.coerceIn(1, 8) * 3) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name.lowercase(Locale.ROOT)) {
                            "item" -> {
                                inItem = true
                                title = ""
                                link = ""
                                description = ""
                            }
                            "title", "link", "description" -> if (inItem) field = parser.name.lowercase(Locale.ROOT)
                        }
                    } else if (event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT) {
                        if (inItem) {
                            when (field) {
                                "title" -> title += parser.text.orEmpty()
                                "link" -> link += parser.text.orEmpty()
                                "description" -> description += parser.text.orEmpty()
                            }
                        }
                    } else if (event == XmlPullParser.END_TAG) {
                        if (parser.name.equals("title", true) ||
                            parser.name.equals("link", true) ||
                            parser.name.equals("description", true)
                        ) field = ""
                        if (parser.name.equals("item", true)) {
                            inItem = false
                            if (title.isNotBlank() && link.isNotBlank()) {
                                raw += Hit(stripTags(title), link.trim(), stripTags(description))
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        } finally {
            connection.disconnect()
        }

        val output = ArrayList<Hit>()
        val seen = HashSet<String>()
        for (item in raw) {
            if (output.size >= maxResults.coerceIn(1, 8)) break
            val url = if (item.url.contains("news.google.com", true)) {
                resolveGoogleNewsArticle(item.url) ?: continue
            } else item.url
            if (!url.startsWith("https://") || !seen.add(url.substringBefore("#"))) continue
            output += Hit(item.title, url, item.snippet)
        }
        return output
    }

    // Brave üçüncü sağlayıcı olarak yalnızca ilk iki sağlayıcı yeterli sonuç üretmediğinde denenir.
    fun webSearchBrave(query: String, maxResults: Int = 6): List<Hit> {
        val address = "https://search.brave.com/search?q=" + URLEncoder.encode(query, "UTF-8") + "&source=web"
        val html = searchConnection(address, "Brave")
        val results = parseBraveHtml(html, maxResults)
        validateParsedResults("Brave", html, results)
        return results
    }

    fun quote(sym: String, token: String): String {
        // Keep provider credentials out of query strings, logs and URL histories.
        val quote = FinanceData.fetchFinnhubQuote(sym, token)
        val change = quote.changePercent?.let {
            " (%+.2f%%)".format(Locale.US, it)
        } ?: " (değişim bilgisi yok)"
        return "%s: %.2f%s".format(Locale.US, quote.symbol, quote.current, change)
    }
}

object ConditionalHttpCache {
    const val AUTO_REFRESH_STALE_MS: Long = 3L * 60L * 60_000L

    data class FetchResult(
        val code: Int,
        val body: String,
        val fromConditionalCache: Boolean,
        val fetchedAtMs: Long
    )

    fun isStaleOrMissing(updatedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean =
        updatedAtMs <= 0L || (nowMs - updatedAtMs) >= AUTO_REFRESH_STALE_MS

    fun formatUpdatedClock(updatedAtMs: Long): String {
        if (updatedAtMs <= 0L) return "--:--"
        return java.text.SimpleDateFormat("HH:mm", Locale("tr", "TR")).format(java.util.Date(updatedAtMs))
    }

    fun getWithConditionalHeaders(
        context: android.content.Context?,
        cacheKey: String,
        url: String,
        connectTimeoutMs: Int = 8000,
        readTimeoutMs: Int = 12000,
        extraHeaders: Map<String, String> = emptyMap(),
        charset: java.nio.charset.Charset = Charsets.UTF_8
    ): FetchResult {
        val prefs = context?.applicationContext?.getSharedPreferences("j", android.content.Context.MODE_PRIVATE)
        val safeKey = "http_cond_" + cacheKey.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(80)
        val prevEtag = prefs?.getString("${safeKey}_etag", "")?.trim().orEmpty()
        val prevLastModified = prefs?.getString("${safeKey}_lm", "")?.trim().orEmpty()
        val prevBody = prefs?.getString("${safeKey}_body", "").orEmpty()

        val headers = LinkedHashMap<String, String>(extraHeaders)
        if (prevBody.isNotBlank()) {
            if (prevEtag.isNotBlank()) headers.putIfAbsent("If-None-Match", prevEtag)
            if (prevLastModified.isNotBlank()) headers.putIfAbsent("If-Modified-Since", prevLastModified)
        }

        val connection = Net.openSafeHttpsConnection(
            initialUrl = url,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs,
            extraHeaders = headers
        )
        return try {
            val code = connection.responseCode
            val nowMs = System.currentTimeMillis()
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED && prevBody.isNotBlank()) {
                prefs?.edit()?.putLong("${safeKey}_ts", nowMs)?.apply()
                FetchResult(304, prevBody, fromConditionalCache = true, fetchedAtMs = nowMs)
            } else if (code in 200..299) {
                val bytes = connection.inputStream.use { Net.readLimitedBytes(it) }
                val body = String(bytes, charset)
                val newEtag = connection.getHeaderField("ETag")?.trim().orEmpty()
                val newLm = connection.getHeaderField("Last-Modified")?.trim().orEmpty()
                if (prefs != null && body.isNotBlank() && body.length <= 180_000) {
                    prefs.edit()
                        .putString("${safeKey}_etag", newEtag)
                        .putString("${safeKey}_lm", newLm)
                        .putString("${safeKey}_body", body)
                        .putLong("${safeKey}_ts", nowMs)
                        .apply()
                }
                FetchResult(code, body, fromConditionalCache = false, fetchedAtMs = nowMs)
            } else {
                runCatching { connection.errorStream?.close() }
                FetchResult(code, "", fromConditionalCache = false, fetchedAtMs = nowMs)
            }
        } finally {
            connection.disconnect()
        }
    }
}

object Ai {
    val ALL = listOf("groq", "gemini", "mistral")

    const val GEMINI_MODEL = "gemini-flash-latest"
    const val GEMINI_FALLBACK = "gemini-3.1-flash-lite"
    const val GROQ_DEFAULT = "openai/gpt-oss-120b"
    const val MISTRAL_DEFAULT = "mistral-small-latest"

    const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
    const val MISTRAL_URL = "https://api.mistral.ai/v1/chat/completions"

    class Source(val title: String, val url: String)
    class Answer(val text: String, val sources: List<Source>)

    internal fun parseResponseObject(body: String, endpoint: String): JSONObject {
        if (body.isBlank()) throw BadResponse("$endpoint boş yanıt döndürdü.")
        return try {
            JSONObject(body)
        } catch (e: Exception) {
            throw BadResponse("$endpoint geçersiz JSON yanıtı döndürdü.", e)
        }
    }

    internal fun parseResponseArray(body: String, endpoint: String): JSONArray {
        if (body.isBlank()) throw BadResponse("$endpoint boş yanıt döndürdü.")
        return try {
            JSONArray(body)
        } catch (e: Exception) {
            throw BadResponse("$endpoint geçersiz JSON listesi döndürdü.", e)
        }
    }

    internal fun requiredResponseString(json: JSONObject, key: String, endpoint: String): String {
        val value = json.opt(key)
        if (value !is String || value.isBlank()) {
            throw BadResponse("$endpoint yanıtında '$key' alanı eksik veya geçersiz.")
        }
        return value
    }

    fun defaultModel(who: String): String = when (who) {
        "groq" -> GROQ_DEFAULT
        "mistral" -> MISTRAL_DEFAULT
        "bulut" -> "bulut"
        else -> GEMINI_MODEL
    }

    fun displayName(who: String): String = when (who) {
        "groq" -> "Groq"
        "mistral" -> "Mistral"
        "bulut" -> "Aries Bulut"
        else -> "Gemini"
    }

    private fun errText(name: String, code: Int): String = when (code) {
        400 -> "$name isteği reddetti (model adı veya istek biçimi)."
        401, 403 -> "$name anahtarı geçersiz veya yetkisiz."
        404 -> "$name modeli bulunamadı."
        429 -> "$name kullanım sınırına ulaştı."
        500, 502, 503, 504 -> "$name şu an yoğun."
        else -> "$name hatası: $code"
    }

    fun <T> withRetry(block: () -> T): T {
        var last: Exception = IOException("Bağlantı hatası")
        for (attempt in 0..1) {
            try {
                return block()
            } catch (e: BadResponse) {
                throw e
            } catch (e: ApiError) {
                if (!e.temporary) throw e
                last = e
            } catch (e: IOException) {
                last = e
            }
            if (attempt < 1) Thread.sleep(1000L)
        }
        throw last
    }

    fun chat(
        order: List<String>,
        keys: Map<String, String>,
        models: Map<String, String>,
        sys: String,
        hist: List<Pair<String, String>>
    ): String {
        var last: Exception = RuntimeException("Yapay zekâya ulaşılamadı.")
        for (who in order) {
            val key = keys[who].orEmpty()
            if (key.isBlank()) continue
            val model = models[who].orEmpty().ifBlank { defaultModel(who) }
            try {
                return callProvider(who, key, model, sys, hist)
            } catch (e: Exception) {
                last = e
            }
        }
        throw last
    }

    fun oyVer(token: String, v: Int, a: String) {
        try { Net.post("https://jarvis-cloud.aydincem919.workers.dev/oy_sohbet", mapOf("Authorization" to "Bearer $token"), JSONObject().put("v", v).put("a", Privacy.sanitizeCloudText(a))) } catch (e: Exception) {}
    }

    private const val BULUT_URL = "https://jarvis-cloud.aydincem919.workers.dev/ai"

    private fun bulut(token: String, sys: String, hist: List<Pair<String, String>>): String {
        val msgs = JSONArray()
        for ((r, t) in hist) msgs.put(JSONObject().put("role", r).put("content", Privacy.sanitizeCloudText(t)))
        val body = JSONObject().put("system", sys).put("messages", msgs)
        val (code, txt) = Net.post(BULUT_URL, mapOf("Authorization" to "Bearer $token"), body)
        if (code == 200) return requiredResponseString(parseResponseObject(txt, "Aries Bulut"), "answer", "Aries Bulut")
        throw ApiError(code, errText("Aries Bulut", code))
    }

    fun film(token: String, q: String): String {
        val url = "https://jarvis-cloud.aydincem919.workers.dev/film?q=" +
            java.net.URLEncoder.encode(q, "UTF-8")
        val (code, body) = Net.get(url, mapOf("Authorization" to "Bearer " + token))
        if (code != 200) throw ApiError(code, errText("Aries Bulut", code))
        val arr = parseResponseArray(body, "Aries Bulut film")
        if (arr.length() == 0) return "Sonuç bulamadım."
        return (0 until minOf(arr.length(), 3)).joinToString(Char(10).toString() + Char(10)) {
            val item = arr.optJSONObject(it) ?: throw BadResponse("Aries Bulut film yanıtında geçersiz kayıt var.")
            item.optString("ad") + " (" + item.optString("yil") + ") puan " +
                item.optString("puan") + Char(10) + item.optString("ozet")
        }
    }
    private const val HIZLI_URL = "https://jarvis-cloud.aydincem919.workers.dev/hizli"

    fun hizli(token: String, q: String): Answer {
        val safeQuery = Privacy.sanitizeCloudText(q)
        val body = JSONObject().put("q", safeQuery)
        try {
            val hits = Net.webSearch(safeQuery)
            if (hits.size >= 3) body.put("links", JSONArray(hits.map { it.url }))
        } catch (e: Exception) { }
        val (code, txt) = Net.post(HIZLI_URL, mapOf("Authorization" to "Bearer $token"), body)
        if (code != 200) throw ApiError(code, errText("Aries Bulut", code))
        val j = parseResponseObject(txt, "Aries hızlı yanıt")
        val answer = requiredResponseString(j, "answer", "Aries hızlı yanıt")
        val sourcesValue = j.opt("sources")
        if (sourcesValue != null && sourcesValue != JSONObject.NULL && sourcesValue !is JSONArray) {
            throw BadResponse("Aries hızlı yanıt kaynak listesi geçersiz.")
        }
        val arr = sourcesValue as? JSONArray ?: JSONArray()
        val src = ArrayList<Source>()
        for (i in 0 until arr.length()) {
            val rawUrl = arr.opt(i) as? String ?: continue
            val safeUrl = UrlSafety.sanitizeHttpsUrl(rawUrl) ?: continue
            val uri = runCatching { java.net.URI(safeUrl) }.getOrNull() ?: continue
            val host = uri.host?.takeIf { it.isNotBlank() } ?: continue
            src.add(Source(host, safeUrl))
        }
        return Answer(answer, src)
    }

    private const val CAREER_SEARCH_URL = "https://jarvis-cloud.aydincem919.workers.dev/kariyer-ara"

    fun kariyerAra(
        token: String,
        role: String,
        city: String,
        category: Int,
        daily: Boolean
    ): CareerScanBatch {
        val body = JSONObject()
            .put("role", role.take(150))
            .put("city", city.take(120))
            .put("category", category.coerceIn(0, 9))
            .put("daily", daily)
        val (code, txt) = Net.post(
            CAREER_SEARCH_URL,
            mapOf("Authorization" to "Bearer $token"),
            body
        )
        if (code != 200) throw ApiError(code, errText("Aries Kariyer Arama", code))
        val json = parseResponseObject(txt, "Aries Kariyer Arama")
        val rowsValue = json.opt("results")
        if (rowsValue != null && rowsValue != JSONObject.NULL && rowsValue !is JSONArray) {
            throw BadResponse("Aries Kariyer Arama sonuç listesi geçersiz.")
        }
        val rows = rowsValue as? JSONArray ?: JSONArray()
        val hits = ArrayList<Net.Hit>()
        for (i in 0 until rows.length()) {
            val item = rows.optJSONObject(i) ?: continue
            val title = item.optString("title").trim()
            val url = item.optString("url").trim()
            val snippet = item.optString("content").trim()
            if (title.isNotBlank() && url.startsWith("https://") && snippet.isNotBlank()) {
                hits += Net.Hit(title, url, snippet)
            }
        }
        return CareerScanBatch(
            hits = hits,
            successfulQueries = json.optInt("successfulQueries", 0),
            failedQueries = json.optInt("failedQueries", 0),
            totalQueries = json.optInt("totalQueries", 0),
            errorMessages = emptyList()
        )
    }

    private fun callProvider(who: String, key: String, model: String, sys: String, hist: List<Pair<String, String>>, json: Boolean = true): String {
        if (who == "bulut") return bulut(key, sys, hist)
        return if (who == "gemini") {
            geminiAnswer(key, sys, hist, json, false, model).text
        } else {
            val url = when (who) {
                "groq" -> GROQ_URL
                else -> MISTRAL_URL
            }
            withRetry { openAi(displayName(who), url, key, model, sys, hist) }
        }
    }

    private fun openAi(name: String, url: String, key: String, model: String, sys: String, hist: List<Pair<String, String>>): String {
        val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", sys))
        for ((r, t) in hist) msgs.put(JSONObject().put("role", r).put("content", t))
        val body = JSONObject()
            .put("model", model)
            .put("messages", msgs)
            .put("temperature", 0.3)
            .put("max_tokens", 600)
        val (code, txt) = Net.post(url, mapOf("Authorization" to "Bearer $key"), body)
        if (code != 200) throw ApiError(code, errText(name, code))
        val response = parseResponseObject(txt, name)
        val choices = response.optJSONArray("choices")
            ?: throw BadResponse("$name yanıtında choices listesi eksik.")
        if (choices.length() == 0) throw BadResponse("$name boş choices listesi döndürdü.")
        val message = choices.optJSONObject(0)?.optJSONObject("message")
            ?: throw BadResponse("$name yanıtında message alanı eksik.")
        return requiredResponseString(message, "content", name)
    }

    private fun geminiBody(sys: String, hist: List<Pair<String, String>>, json: Boolean, search: Boolean): JSONObject {
        val contents = JSONArray()
        for ((r, t) in hist) {
            contents.put(
                JSONObject()
                    .put("role", if (r == "user") "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", t)))
            )
        }
        val gen = JSONObject().put("temperature", 0.3)
        if (json) gen.put("responseMimeType", "application/json")
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
            .put("contents", contents)
            .put("generationConfig", gen)
        if (search) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        return body
    }

    private fun gemini(key: String, model: String, sys: String, hist: List<Pair<String, String>>, json: Boolean, search: Boolean): JSONObject {
        val (code, txt) = Net.post(
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent",
            mapOf("x-goog-api-key" to key),
            geminiBody(sys, hist, json, search)
        )
        if (code != 200) throw ApiError(code, errText("Gemini", code))
        return parseResponseObject(txt, "Gemini")
    }

    private fun geminiAnswer(
        key: String,
        sys: String,
        hist: List<Pair<String, String>>,
        json: Boolean,
        search: Boolean,
        model: String = GEMINI_MODEL
    ): Answer {
        val primaryModel = model.ifBlank { GEMINI_MODEL }
        val o = try {
            withRetry { gemini(key, primaryModel, sys, hist, json, search) }
        } catch (e: ApiError) {
            if (!e.temporary) throw e
            withRetry { gemini(key, GEMINI_FALLBACK, sys, hist, json, search) }
        }
        val candidates = o.optJSONArray("candidates")
            ?: throw BadResponse("Gemini yanıtında candidates listesi eksik.")
        if (candidates.length() == 0) throw BadResponse("Gemini boş candidates listesi döndürdü.")
        val cand = candidates.optJSONObject(0)
            ?: throw BadResponse("Gemini yanıtında geçersiz aday kaydı var.")
        val content = cand.optJSONObject("content")
            ?: throw BadResponse("Gemini yanıtında content alanı eksik.")
        val parts = content.optJSONArray("parts")
            ?: throw BadResponse("Gemini yanıtında parts listesi eksik.")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val text = part.opt("text")
            if (text is String) sb.append(text)
        }
        if (sb.isEmpty()) throw BadResponse("Gemini yanıtında metin içeriği bulunamadı.")
        val sources = ArrayList<Source>()
        val chunks = cand.optJSONObject("groundingMetadata")?.optJSONArray("groundingChunks")
        if (chunks != null) {
            for (i in 0 until chunks.length()) {
                val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                sources.add(Source(web.optString("title", "Kaynak"), web.optString("uri")))
            }
        }
        return Answer(sb.toString(), sources)
    }

    // Gemini'nin Google Arama bağlantısı (grounding). Kaynaklar groundingMetadata'dan gelir.
    // Gemini anahtarı yoksa, kotası dolduysa ya da hata verirse çağıran taraf research() ile devam eder.
    fun googleSearch(key: String, query: String): Answer {
        val sys = "Türkçe yanıt ver. Güncel bilgi için Google aramasını kullan. En fazla 4 cümle yaz. Yıldız ve başlık kullanma; cevap sesli okunacak. Bilmiyorsan açıkça söyle."
        val a = geminiAnswer(key, sys, listOf(Pair("user", query)), false, true)
        return Answer(a.text.trim(), a.sources)
    }

    // Önce sayfaları biz çekeriz, sonra hızlı modele "bunlara bakarak yanıtla" deriz.
    fun research(
        order: List<String>,
        keys: Map<String, String>,
        models: Map<String, String>,
        query: String
    ): Answer {
        var hits: List<Net.Hit> = emptyList()
        try { hits = Net.webSearch(query) } catch (e: Exception) { }
        val context = StringBuilder()
        val sources = ArrayList<Source>()
        if (hits.isNotEmpty()) {
            for ((i, h) in hits.withIndex()) {
                context.append("[${i + 1}] ${h.title}: ${h.snippet}\n")
                sources.add(Source(h.title, h.url))
            }
        } else {
            try {
                val news = Net.newsTitles(query)
                for ((i, t) in news.withIndex()) context.append("[${i + 1}] $t\n")
            } catch (e: Exception) { }
        }
        val sys = if (context.isEmpty())
            "Türkçe yanıt ver. En fazla 4 cümle yaz. Yıldız ve başlık kullanma; cevap sesli okunacak. Bilmiyorsan açıkça söyle."
        else
            "Türkçe yanıt ver. Aşağıdaki arama sonuçlarına dayan, uydurma. En fazla 4 cümle yaz. Yıldız ve başlık kullanma; cevap sesli okunacak. Sonuçlar yetersizse bunu söyle.\n\nARAMA SONUÇLARI:\n$context"
        var last: Exception = RuntimeException("Yapay zekâya ulaşılamadı.")
        for (who in order) {
            val key = keys[who].orEmpty()
            if (key.isBlank()) continue
            val model = models[who].orEmpty().ifBlank { defaultModel(who) }
            try {
                val text = callProvider(who, key, model, sys, listOf(Pair("user", query)), false)
                return Answer(text.trim(), sources)
            } catch (e: Exception) {
                last = e
            }
        }
        throw last
    }

    fun translate(
        order: List<String>,
        keys: Map<String, String>,
        models: Map<String, String>,
        lang: String,
        text: String
    ): String {
        var last: Exception = RuntimeException("Yapay zekâya ulaşılamadı.")
        for (who in order) {
            val key = keys[who].orEmpty()
            if (key.isBlank()) continue
            val model = models[who].orEmpty().ifBlank { defaultModel(who) }
            try {
                return callProvider(who, key, model, "Yalnızca çeviriyi yaz.", listOf(Pair("user", "$lang diline çevir: $text")), false).trim()
            } catch (e: Exception) {
                last = e
            }
        }
        throw last
    }

    fun ping(who: String, key: String, model: String): String {
        val hist = listOf(Pair("user", "Sadece 'tamam' yaz."))
        return callProvider(who, key, model.ifBlank { defaultModel(who) }, "Kısa cevap ver.", hist)
    }

    fun parseReply(raw: String): Pair<String, String> {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return Pair("", raw.trim())
        return try {
            val json = JSONObject(raw.substring(start, end + 1))
            Pair(json.optString("command").trim(), json.optString("reply").trim())
        } catch (e: Exception) {
            Pair("", raw.trim())
        }
    }

    fun friendly(e: Exception): String = when {
        e is BadResponse -> e.message ?: "Sunucudan geçersiz yanıt geldi."
        e is ApiError && e.badKey -> e.message ?: "Anahtar geçersiz."
        e is ApiError -> e.message ?: "Yapay zekâ hatası."
        e is IOException -> "İnternete ulaşamadım."
        else -> e.message ?: "Bir hata oldu."
    }
}