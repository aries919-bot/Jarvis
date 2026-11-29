package com.cem.jarvis

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.StringReader
import java.net.URLEncoder
import java.nio.charset.Charset
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class FinancePricePoint(
    val id: String,
    val title: String,
    val bid: Double,
    val ask: Double,
    val source: String,
    val updatedAt: String,
    val stale: Boolean
)

data class TurkishMarketSnapshot(
    val date: String,
    val updatedAt: String,
    val stale: Boolean,
    val sources: List<String>,
    val prices: List<FinancePricePoint>
)

data class FinanceSymbolCandidate(
    val symbol: String,
    val description: String,
    val displaySymbol: String,
    val type: String
)

data class FinanceQuote(
    val symbol: String,
    val current: Double,
    val change: Double?,
    val changePercent: Double?,
    val previousClose: Double?,
    val timestampSeconds: Long,
    val stale: Boolean = false
)

object FinanceData {
    const val TCMB_TODAY_XML_URL = "https://www.tcmb.gov.tr/kurlar/today.xml"
    const val TURKEY_MARKET_URL =
        "https://cdn.jsdelivr.net/gh/MehmetAkgul/currency-api-tr@main/v1/currencies/try-full.json"

    private const val FINNHUB_BASE = "https://finnhub.io/api/v1"
    private const val MAX_RETRY_ATTEMPTS = 2

    private val goldAssets = listOf(
        Triple("xau_gram", "Gram altın", "TRY"),
        Triple("xau_ceyrek", "Çeyrek altın", "TRY"),
        Triple("xau_yarim", "Yarım altın", "TRY"),
        Triple("xau_tam", "Tam altın", "TRY"),
        Triple("xau_cumhuriyet", "Cumhuriyet altını", "TRY")
    )

    private val currencyAssets = listOf(
        Triple("usd", "ABD doları", "TRY"),
        Triple("eur", "Euro", "TRY"),
        Triple("gbp", "İngiliz sterlini", "TRY")
    )

    private val fixedTurkishHolidayMonthDays = setOf(
        "01-01", // Yılbaşı
        "04-23", // Ulusal Egemenlik ve Çocuk Bayramı
        "05-01", // Emek ve Dayanışma Günü
        "05-19", // Atatürk'ü Anma, Gençlik ve Spor Bayramı
        "07-15", // Demokrasi ve Millî Birlik Günü
        "08-30", // Zafer Bayramı
        "10-29"  // Cumhuriyet Bayramı
    )

    fun fetchTurkishMarket(): TurkishMarketSnapshot {
        val tcmbResult = runCatching {
            val (bytes, contentType) = requestBytes(TCMB_TODAY_XML_URL, accept = "application/xml,text/xml")
            val xml = decodeXmlBytes(bytes, contentType)
            parseTcmbXml(xml)
        }
        val fallbackResult = runCatching {
            val json = request(TURKEY_MARKET_URL)
            parseTurkishMarket(json)
        }
        val tcmb = tcmbResult.getOrNull()
        val fallback = fallbackResult.getOrNull()
        if (tcmb == null && fallback == null) {
            throw IOException(
                tcmbResult.exceptionOrNull()?.message
                    ?: fallbackResult.exceptionOrNull()?.message
                    ?: "Piyasa verisi alınamadı."
            )
        }
        return mergeMarketSnapshots(tcmb, fallback)
    }

    fun fetchTurkishMarketPayload(): String = serializeSnapshotToCacheJson(fetchTurkishMarket())

    internal fun asOfflineSnapshot(snapshot: TurkishMarketSnapshot): TurkishMarketSnapshot =
        snapshot.copy(stale = true, prices = snapshot.prices.map { it.copy(stale = true) })

    internal fun mergeMarketSnapshots(
        tcmb: TurkishMarketSnapshot?,
        fallbackJson: TurkishMarketSnapshot?
    ): TurkishMarketSnapshot {
        val tcmbById = tcmb?.prices?.associateBy { it.id }.orEmpty()
        val fallbackById = fallbackJson?.prices?.associateBy { it.id }.orEmpty()
        val mergedPrices = ArrayList<FinancePricePoint>()

        for ((id, _, _) in goldAssets) {
            fallbackById[id]?.let { mergedPrices.add(it) }
        }
        for ((id, _, _) in currencyAssets) {
            val preferred = tcmbById[id] ?: fallbackById[id]
            if (preferred != null) mergedPrices.add(preferred)
        }
        if (mergedPrices.isEmpty()) throw IOException("Altın ve döviz fiyatı bulunamadı.")

        val sources = linkedSetOf<String>()
        mergedPrices.forEach { if (it.source.isNotBlank()) sources.add(it.source) }
        fallbackJson?.sources?.forEach { if (it.isNotBlank() && it !in sources) sources.add(it) }

        val date = tcmb?.date?.takeIf { it.isNotBlank() }
            ?: fallbackJson?.date.orEmpty()
        val updatedAt = tcmb?.updatedAt?.takeIf { it.isNotBlank() }
            ?: fallbackJson?.updatedAt.orEmpty()

        return TurkishMarketSnapshot(
            date = date,
            updatedAt = updatedAt,
            stale = mergedPrices.any { it.stale },
            sources = sources.toList(),
            prices = mergedPrices
        )
    }

    internal fun serializeSnapshotToCacheJson(snapshot: TurkishMarketSnapshot): String {
        val tryObj = JSONObject()
        for (p in snapshot.prices) {
            tryObj.put(
                p.id,
                JSONObject()
                    .put("bid", p.bid)
                    .put("ask", p.ask)
                    .put("source", p.source)
                    .put("updated_at", p.updatedAt)
                    .put("stale", p.stale)
            )
        }
        val sourcesArr = JSONArray()
        snapshot.sources.forEach { sourcesArr.put(it) }
        return JSONObject()
            .put("date", snapshot.date)
            .put("updated_at", snapshot.updatedAt)
            .put("is_stale", snapshot.prices.any { it.id.startsWith("xau_") && it.stale })
            .put("sources", sourcesArr)
            .put("try", tryObj)
            .toString()
    }

    internal fun parseTcmbXml(xml: String, nowMillis: Long = System.currentTimeMillis()): TurkishMarketSnapshot {
        val trimmed = xml.trim()
        if (trimmed.isEmpty()) throw IOException("TCMB XML yanıtı boş.")

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
            isXIncludeAware = false
            isExpandEntityReferences = false
        }

        val doc = try {
            factory.newDocumentBuilder().parse(InputSource(StringReader(trimmed)))
        } catch (e: Exception) {
            throw IOException("TCMB XML verisi okunamadı.", e)
        }

        val root = doc.documentElement ?: throw IOException("TCMB XML kök düğümü eksik.")
        val rawTarih = root.getAttribute("Tarih").trim()
        val rawDate = root.getAttribute("Date").trim()
        val isoDate = normalizeTcmbDate(rawTarih, rawDate)
        val updatedAt = if (isoDate.isNotBlank()) "${isoDate}T15:30:00+03:00" else ""
        val fxStale = isTcmbFxStale(isoDate, nowMillis)

        val wanted = mapOf(
            "USD" to ("usd" to "ABD doları"),
            "EUR" to ("eur" to "Euro"),
            "GBP" to ("gbp" to "İngiliz sterlini")
        )

        val nodes = root.getElementsByTagName("Currency")
        val byId = LinkedHashMap<String, FinancePricePoint>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val code = el.getAttribute("CurrencyCode").ifBlank { el.getAttribute("Kod") }
                .trim().uppercase(Locale.ROOT)
            val target = wanted[code] ?: continue

            val unitText = childText(el, "Unit")
            val unit = if (unitText.isNullOrBlank()) 1.0 else parsePositiveDecimal(unitText) ?: continue
            val buyingRaw = parsePositiveDecimal(childText(el, "ForexBuying")) ?: continue
            val sellingRaw = parsePositiveDecimal(childText(el, "ForexSelling")) ?: continue
            val bid = buyingRaw / unit
            val ask = sellingRaw / unit
            if (!bid.isFinite() || !ask.isFinite() || bid <= 0.0 || ask <= 0.0) continue

            byId[target.first] = FinancePricePoint(
                id = target.first,
                title = target.second,
                bid = bid,
                ask = ask,
                source = "tcmb",
                updatedAt = updatedAt,
                stale = fxStale
            )
        }

        val prices = currencyAssets.mapNotNull { (id, _, _) -> byId[id] }
        if (prices.isEmpty()) throw IOException("TCMB XML içinde geçerli USD/EUR/GBP kuru bulunamadı.")

        return TurkishMarketSnapshot(
            date = isoDate,
            updatedAt = updatedAt,
            stale = fxStale,
            sources = listOf("tcmb"),
            prices = prices
        )
    }

    private fun childText(parent: Element, tagName: String): String? {
        val list = parent.getElementsByTagName(tagName)
        if (list.length == 0) return null
        return list.item(0)?.textContent?.trim()
    }

    internal fun parsePositiveDecimal(raw: String?): Double? {
        val clean = raw?.trim()?.replace(" ", "")?.replace(",", ".") ?: return null
        if (clean.isEmpty()) return null
        val value = clean.toDoubleOrNull() ?: return null
        return if (value.isFinite() && value > 0.0) value else null
    }

    internal fun normalizeTcmbDate(rawTarih: String?, rawDate: String?): String {
        val tr = rawTarih?.trim().orEmpty()
        val trMatch = Regex("""^(\d{2})\.(\d{2})\.(\d{4})$""").matchEntire(tr)
        if (trMatch != null) {
            return "${trMatch.groupValues[3]}-${trMatch.groupValues[2]}-${trMatch.groupValues[1]}"
        }
        val us = rawDate?.trim().orEmpty()
        val usMatch = Regex("""^(\d{2})/(\d{2})/(\d{4})$""").matchEntire(us)
        if (usMatch != null) {
            return "${usMatch.groupValues[3]}-${usMatch.groupValues[1]}-${usMatch.groupValues[2]}"
        }
        if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(tr)) return tr
        if (Regex("""^\d{4}-\d{2}-\d{2}$""").matches(us)) return us
        return ""
    }

    internal fun decodeXmlBytes(bytes: ByteArray, contentTypeHeader: String? = null): String {
        val headerCharset = contentTypeHeader?.let { header ->
            Regex("""charset\s*=\s*["']?([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE)
                .find(header)?.groupValues?.getOrNull(1)
        }
        val asciiPrefix = String(bytes, 0, minOf(bytes.size, 256), Charsets.ISO_8859_1)
        val xmlEncoding = Regex("""encoding\s*=\s*["']([A-Za-z0-9._-]+)["']""", RegexOption.IGNORE_CASE)
            .find(asciiPrefix)?.groupValues?.getOrNull(1)
        val chosen = listOfNotNull(headerCharset, xmlEncoding).firstNotNullOfOrNull { name ->
            runCatching { Charset.forName(name.trim()) }.getOrNull()
        } ?: Charsets.UTF_8
        return String(bytes, chosen)
    }

    internal fun isTcmbFxStale(
        publishedIsoDate: String?,
        nowMillis: Long = System.currentTimeMillis(),
        extraHolidays: Set<String> = emptySet()
    ): Boolean {
        val published = publishedIsoDate?.trim().orEmpty()
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(published) ?: return true
        val pubKey = match.groupValues[1].toInt() * 10000 +
            match.groupValues[2].toInt() * 100 +
            match.groupValues[3].toInt()

        val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")
        val cal = Calendar.getInstance(istanbulTz, Locale.US).apply { timeInMillis = nowMillis }

        fun isHoliday(c: Calendar): Boolean {
            val y = c.get(Calendar.YEAR)
            val m = c.get(Calendar.MONTH) + 1
            val d = c.get(Calendar.DAY_OF_MONTH)
            val mmdd = "%02d-%02d".format(Locale.US, m, d)
            val yyyymmdd = "%04d-%02d-%02d".format(Locale.US, y, m, d)
            return mmdd in fixedTurkishHolidayMonthDays || yyyymmdd in extraHolidays
        }

        fun isBusinessDay(c: Calendar): Boolean {
            val dow = c.get(Calendar.DAY_OF_WEEK)
            return dow != Calendar.SATURDAY && dow != Calendar.SUNDAY && !isHoliday(c)
        }

        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val afterTcmbPublish = hour > 15 || (hour == 15 && minute >= 35)
        if (!isBusinessDay(cal) || !afterTcmbPublish) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        var guard = 0
        while (!isBusinessDay(cal) && guard < 14) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
            guard++
        }
        val expectedKey = cal.get(Calendar.YEAR) * 10000 +
            (cal.get(Calendar.MONTH) + 1) * 100 +
            cal.get(Calendar.DAY_OF_MONTH)

        return pubKey < expectedKey
    }

    internal fun parseTurkishMarket(json: String): TurkishMarketSnapshot {
        val root = JSONObject(json)
        val tryRates = root.optJSONObject("try")
            ?: throw IOException("Piyasa verisi beklenen biçimde değil.")

        val rootUpdatedAt = root.optString("updated_at")
        // The provider-level is_stale flag documents cached gold data; do not apply it to FX rows.
        val providerGoldStale = root.optBoolean("is_stale", false)
        val prices = (goldAssets + currencyAssets).mapNotNull { (id, title, _) ->
            val item = tryRates.optJSONObject(id) ?: return@mapNotNull null
            val bid = item.optDouble("bid", Double.NaN)
            val ask = item.optDouble("ask", Double.NaN)
            if (!bid.isFinite() || !ask.isFinite() || bid <= 0.0 || ask <= 0.0) {
                return@mapNotNull null
            }
            val updatedAt = item.optString("updated_at", rootUpdatedAt)
            val source = item.optString("source", "belirtilmedi")
            val rowStale = item.optBoolean("stale", false) ||
                (id.startsWith("xau_") && providerGoldStale) ||
                timestampIsStale(updatedAt)
            FinancePricePoint(
                id = id,
                title = title,
                bid = bid,
                ask = ask,
                source = source,
                updatedAt = updatedAt,
                stale = rowStale
            )
        }

        if (prices.isEmpty()) throw IOException("Altın ve döviz fiyatı bulunamadı.")
        return TurkishMarketSnapshot(
            date = root.optString("date"),
            updatedAt = rootUpdatedAt,
            stale = prices.any { it.stale },
            sources = (0 until root.optJSONArray("sources").let { it?.length() ?: 0 })
                .mapNotNull { root.optJSONArray("sources")?.optString(it) }
                .filter { it.isNotBlank() },
            prices = prices
        )
    }

    fun searchFinnhubSymbols(query: String, apiKey: String): List<FinanceSymbolCandidate> {
        require(apiKey.isNotBlank()) { "Finnhub API anahtarı girilmedi." }
        val clean = query.trim()
        require(clean.length in 1..60) { "Hisse araması 1–60 karakter olmalı." }
        val address = "$FINNHUB_BASE/search?q=" + encode(clean)
        val json = request(address, apiKey)
        return parseFinnhubSymbols(json)
    }

    internal fun parseFinnhubSymbols(json: String): List<FinanceSymbolCandidate> {
        val root = JSONObject(json)
        val array = root.optJSONArray("result") ?: return emptyList()
        val output = ArrayList<FinanceSymbolCandidate>()
        val seen = HashSet<String>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val symbol = item.optString("symbol").trim().uppercase(Locale.ROOT)
            val description = item.optString("description").trim()
            if (!isValidSymbol(symbol) || description.isBlank() || !seen.add(symbol)) continue
            output += FinanceSymbolCandidate(
                symbol = symbol,
                description = description.take(120),
                displaySymbol = item.optString("displaySymbol").ifBlank { symbol }.take(40),
                type = item.optString("type").take(50)
            )
            if (output.size >= 12) break
        }
        return output
    }

    fun fetchFinnhubQuote(symbol: String, apiKey: String): FinanceQuote {
        require(apiKey.isNotBlank()) { "Finnhub API anahtarı girilmedi." }
        val clean = symbol.trim().uppercase(Locale.ROOT)
        require(isValidSymbol(clean)) { "Hisse kodu geçersiz." }
        val json = request("$FINNHUB_BASE/quote?symbol=" + encode(clean), apiKey)
        return parseFinnhubQuote(clean, json)
    }

    internal fun parseFinnhubQuote(symbol: String, json: String): FinanceQuote {
        val root = JSONObject(json)
        val current = root.optDouble("c", Double.NaN)
        if (!current.isFinite() || current <= 0.0) {
            throw IOException("$symbol için Finnhub fiyat döndürmedi. Sembol kapsamını ve veri erişimini kontrol et.")
        }
        val change = root.optDouble("d", Double.NaN).takeIf { it.isFinite() }
        val changePercent = root.optDouble("dp", Double.NaN).takeIf { it.isFinite() }
        val previousClose = root.optDouble("pc", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
        return FinanceQuote(
            symbol = symbol,
            current = current,
            change = change,
            changePercent = changePercent,
            previousClose = previousClose,
            timestampSeconds = root.optLong("t", 0L)
        )
    }

    internal fun timestampIsStale(value: String, maxAgeHours: Long = 2L): Boolean {
        if (value.isBlank()) return true
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        val date = patterns.firstNotNullOfOrNull { pattern ->
            runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(value)
            }.getOrNull()
        } ?: return true
        val age = System.currentTimeMillis() - date.time
        return age > TimeUnitHours.toMillis(maxAgeHours) || age < -TimeUnitHours.toMillis(1)
    }

    private object TimeUnitHours {
        fun toMillis(hours: Long): Long = hours * 60L * 60L * 1000L
    }

    fun isValidSymbol(symbol: String): Boolean =
        symbol.length in 1..24 &&
            symbol == symbol.uppercase(Locale.ROOT) &&
            Regex("^[A-Z0-9][A-Z0-9._:-]{0,23}$").matches(symbol)

    internal class RetryableHttpException(val code: Int, message: String) : IOException(message)

    internal fun <T> executeWithRetry(
        maxRetries: Int = MAX_RETRY_ATTEMPTS,
        baseDelayMs: Long = 500L,
        sleeper: (Long) -> Unit = { Thread.sleep(it) },
        block: () -> T
    ): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: RetryableHttpException) {
                if (attempt >= maxRetries) throw e
                val delayMs = baseDelayMs * (1L shl attempt)
                attempt++
                if (delayMs > 0L) sleeper(delayMs)
            }
        }
    }

    private fun request(address: String, finnhubApiKey: String? = null): String {
        val (bytes, contentType) = requestBytes(address, "application/json", finnhubApiKey)
        val charset = contentType?.let { header ->
            Regex("""charset\s*=\s*["']?([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE)
                .find(header)?.groupValues?.getOrNull(1)?.let { name ->
                    runCatching { Charset.forName(name.trim()) }.getOrNull()
                }
        } ?: Charsets.UTF_8
        return String(bytes, charset)
    }

    private fun requestBytes(
        address: String,
        accept: String = "application/json",
        finnhubApiKey: String? = null
    ): Pair<ByteArray, String?> = executeWithRetry {
        val headers = buildMap {
            put("Accept", accept)
            put("User-Agent", "Aries-Android/1.23")
            if (!finnhubApiKey.isNullOrBlank()) put("X-Finnhub-Token", finnhubApiKey)
        }
        val connection = try {
            Net.openSafeHttpsConnection(address, 8_000, 12_000, headers)
        } catch (e: BadResponse) {
            throw IOException(e.message ?: "Güvensiz yanıt engellendi.", e)
        }
        try {
            val code = connection.responseCode
            val contentType = connection.contentType
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bytes = try {
                stream?.use { it.readBytesBounded(1_500_000) } ?: ByteArray(0)
            } catch (e: IOException) {
                throw IOException(e.message ?: "Yanıt boyutu sınırı aşıldı.", e)
            }
            if (code !in 200..299) {
                val reason = when (code) {
                    401, 403 -> if (finnhubApiKey.isNullOrBlank()) "Piyasa veri sağlayıcısı isteği reddetti (HTTP $code)." else "Finnhub anahtarı geçersiz veya veri erişimi yok."
                    429 -> if (finnhubApiKey.isNullOrBlank()) "Piyasa veri sağlayıcısının istek sınırına ulaşıldı." else "Finnhub istek sınırına ulaşıldı. Biraz sonra tekrar dene."
                    else -> "Veri sağlayıcısı HTTP $code yanıtı verdi."
                }
                if (code == 429 || code in 500..599) {
                    throw RetryableHttpException(code, reason)
                }
                throw IOException(reason)
            }
            if (bytes.isEmpty()) throw IOException("Veri sağlayıcısı boş yanıt verdi.")
            bytes to contentType
        } finally {
            connection.disconnect()
        }
    }

    private fun java.io.InputStream.readBytesBounded(maxBytes: Int): ByteArray {
        val buffer = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw IOException("Yanıt boyutu sınırı aşıldı.")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
}

/**
 * Stores the Finnhub credential encrypted with a non-exportable Android Keystore AES key.
 * If an older app version left a plain preference, it is migrated and removed on first read.
 */
object FinanceKeyStore {
    private const val SECRET_NAME = "finnhub"
    private const val PREFS = "j"
    private const val ENCRYPTED_PREF = "finnhub_enc"
    private const val LEGACY_PREF = "finnhub"
    private const val LEGACY_KEY_ALIAS = "aries_finnhub_aes_v1"
    private const val GCM_IV_BYTES = 12

    fun hasKey(context: Context): Boolean = read(context).isNotBlank()

    fun save(context: Context, rawKey: String): Boolean {
        val clean = rawKey.trim()
        if (clean.isBlank()) return false
        if (!SecureStore.put(context.applicationContext, SECRET_NAME, clean)) return false
        clearLegacyRecords(context)
        return true
    }

    fun read(context: Context): String {
        val appContext = context.applicationContext
        val secure = SecureStore.get(appContext, SECRET_NAME)
        if (secure.isNotBlank()) {
            clearLegacyRecords(appContext)
            return secure
        }

        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val encrypted = prefs.getString(ENCRYPTED_PREF, "").orEmpty()
        if (encrypted.isNotBlank()) {
            val migrated = decryptLegacyRecord(encrypted)
            if (migrated.isNullOrBlank()) {
                clearLegacyRecords(appContext)
                return ""
            }
            if (SecureStore.put(appContext, SECRET_NAME, migrated)) {
                clearLegacyRecords(appContext)
            }
            return migrated
        }

        val plainLegacy = prefs.getString(LEGACY_PREF, "").orEmpty()
        if (plainLegacy.isBlank()) return ""
        if (SecureStore.put(appContext, SECRET_NAME, plainLegacy)) {
            clearLegacyRecords(appContext)
        }
        return plainLegacy
    }

    fun clear(context: Context) {
        SecureStore.remove(context.applicationContext, SECRET_NAME)
        clearLegacyRecords(context.applicationContext)
    }

    private fun decryptLegacyRecord(encoded: String): String? = runCatching {
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        require(payload.size > GCM_IV_BYTES) { "Legacy encrypted key payload is incomplete" }
        val iv = payload.copyOfRange(0, GCM_IV_BYTES)
        val encrypted = payload.copyOfRange(GCM_IV_BYTES, payload.size)
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keyStore.getKey(LEGACY_KEY_ALIAS, null) as? SecretKey
            ?: throw IllegalStateException("Legacy finance key is unavailable")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    private fun clearLegacyRecords(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(ENCRYPTED_PREF)
            .remove(LEGACY_PREF)
            .apply()
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                deleteEntry(LEGACY_KEY_ALIAS)
            }
        }
    }
}
