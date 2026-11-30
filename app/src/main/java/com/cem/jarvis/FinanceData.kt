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

data class FinanceChartPoint(
    val timestampSeconds: Long,
    val close: Double
)

data class BistStockData(
    val quote: FinanceQuote,
    val name: String,
    val currency: String = "TRY",
    val series1M: List<FinanceChartPoint> = emptyList()
)

object FinanceData {
    const val TCMB_TODAY_XML_URL = "https://www.tcmb.gov.tr/kurlar/today.xml"
    const val TRUNCGIL_V4_URL = "https://finans.truncgil.com/v4/today.json"
    const val FRANKFURTER_LATEST_URL = "https://api.frankfurter.dev/v1/latest?from=USD&to=TRY,EUR,GBP"
    const val YAHOO_CHART_BASE_URL = "https://query1.finance.yahoo.com/v8/finance/chart"
    const val TURKEY_MARKET_URL =
        "https://cdn.jsdelivr.net/gh/MehmetAkgul/currency-api-tr@main/v1/currencies/try-full.json"

    val DEFAULT_BIST_SYMBOLS = listOf(
        "XU100.IS",
        "THYAO.IS",
        "ASELS.IS",
        "GARAN.IS",
        "EREGL.IS",
        "TUPRS.IS",
        "BIMAS.IS",
        "AKBNK.IS"
    )

    private val bistDisplayNames = mapOf(
        "XU100.IS" to "BIST 100 Endeksi",
        "THYAO.IS" to "Türk Hava Yolları",
        "ASELS.IS" to "Aselsan",
        "GARAN.IS" to "Garanti BBVA",
        "EREGL.IS" to "Ereğli Demir Çelik",
        "TUPRS.IS" to "Tüpraş",
        "BIMAS.IS" to "BİM Mağazalar",
        "AKBNK.IS" to "Akbank",
        "KCHOL.IS" to "Koç Holding",
        "SAHOL.IS" to "Sabancı Holding",
        "SISE.IS" to "Şişecam",
        "PETKM.IS" to "Petkim",
        "TCELL.IS" to "Turkcell",
        "YKBNK.IS" to "Yapı Kredi",
        "ISCTR.IS" to "İş Bankası (C)"
    )

    private const val FINNHUB_BASE = "https://finnhub.io/api/v1"
    private const val MAX_RETRY_ATTEMPTS = 2
    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Xiaomi 11T) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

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

    fun bistNameFor(symbol: String, fallbackName: String = ""): String {
        val norm = normalizeBistSymbol(symbol)
        return bistDisplayNames[norm] ?: fallbackName.ifBlank { norm.removeSuffix(".IS") }
    }

    fun normalizeBistSymbol(raw: String): String {
        val clean = raw.trim().uppercase(Locale.ROOT).replace(" ", "")
        if (clean.isBlank()) return ""
        val stripped = clean.removePrefix("BIST:")
        if (!isValidSymbol(stripped)) return ""
        return if (!stripped.contains(".") && Regex("^[A-Z0-9]{2,8}$").matches(stripped)) {
            "$stripped.IS"
        } else {
            stripped
        }
    }

    fun fetchTurkishMarket(context: Context? = null): TurkishMarketSnapshot {
        val truncgilResult = runCatching {
            val json = if (context != null) {
                val res = ConditionalHttpCache.getWithConditionalHeaders(
                    context = context,
                    cacheKey = "market_truncgil_v4",
                    url = TRUNCGIL_V4_URL
                )
                if ((res.code in 200..299 || res.code == 304) && res.body.isNotBlank()) res.body
                else throw IOException("Truncgil HTTP ${res.code}")
            } else {
                request(TRUNCGIL_V4_URL)
            }
            parseTruncgilV4(json)
        }
        val tcmbResult = runCatching {
            val (bytes, contentType) = requestBytes(TCMB_TODAY_XML_URL, accept = "application/xml,text/xml")
            val xml = decodeXmlBytes(bytes, contentType)
            parseTcmbXml(xml)
        }
        val truncgil = truncgilResult.getOrNull()
        val tcmb = tcmbResult.getOrNull()

        val frankfurter = if (tcmb == null && truncgil?.prices?.none { it.id == "usd" } != false) {
            runCatching {
                val json = if (context != null) {
                    val res = ConditionalHttpCache.getWithConditionalHeaders(
                        context = context,
                        cacheKey = "market_frankfurter_latest",
                        url = FRANKFURTER_LATEST_URL
                    )
                    if ((res.code in 200..299 || res.code == 304) && res.body.isNotBlank()) res.body
                    else throw IOException("Frankfurter HTTP ${res.code}")
                } else {
                    request(FRANKFURTER_LATEST_URL)
                }
                parseFrankfurterRates(json)
            }.getOrNull()
        } else null

        val legacyFallback = if (truncgil == null) {
            runCatching {
                val json = request(TURKEY_MARKET_URL)
                parseTurkishMarket(json)
            }.getOrNull()
        } else null

        if (truncgil == null && tcmb == null && frankfurter == null && legacyFallback == null) {
            throw IOException(
                truncgilResult.exceptionOrNull()?.message
                    ?: tcmbResult.exceptionOrNull()?.message
                    ?: "Piyasa verisi alınamadı."
            )
        }

        val liveBase = truncgil ?: legacyFallback
        val fxFallback = mergeMarketSnapshotsOrNull(tcmb, frankfurter) ?: frankfurter
        val finalFx = when {
            tcmb != null && !tcmb.stale -> tcmb
            truncgil != null && truncgil.prices.any { it.id == "usd" } -> truncgil
            tcmb != null -> tcmb
            frankfurter != null -> frankfurter
            else -> legacyFallback
        }
        return mergeLiveSnapshots(finalFx, liveBase, fxFallback)
    }

    fun fetchTurkishMarketPayload(): String = serializeSnapshotToCacheJson(fetchTurkishMarket())

    internal fun asOfflineSnapshot(snapshot: TurkishMarketSnapshot): TurkishMarketSnapshot =
        snapshot.copy(stale = true, prices = snapshot.prices.map { it.copy(stale = true) })

    private fun mergeMarketSnapshotsOrNull(
        primary: TurkishMarketSnapshot?,
        secondary: TurkishMarketSnapshot?
    ): TurkishMarketSnapshot? {
        if (primary == null) return secondary
        if (secondary == null) return primary
        return runCatching { mergeMarketSnapshots(primary, secondary) }.getOrNull()
    }

    private fun mergeLiveSnapshots(
        fxPrimary: TurkishMarketSnapshot?,
        goldPrimary: TurkishMarketSnapshot?,
        fxBackup: TurkishMarketSnapshot?
    ): TurkishMarketSnapshot {
        val fxMap = fxPrimary?.prices?.associateBy { it.id }.orEmpty()
        val goldMap = goldPrimary?.prices?.associateBy { it.id }.orEmpty()
        val backupMap = fxBackup?.prices?.associateBy { it.id }.orEmpty()

        val merged = ArrayList<FinancePricePoint>()
        for ((id, _, _) in goldAssets) {
            goldMap[id]?.let(merged::add)
        }
        for ((id, _, _) in currencyAssets) {
            val point = fxMap[id] ?: goldMap[id] ?: backupMap[id]
            if (point != null) merged.add(point)
        }
        if (merged.isEmpty()) throw IOException("Altın ve döviz fiyatı bulunamadı.")

        val sources = linkedSetOf<String>()
        merged.forEach { if (it.source.isNotBlank()) sources.add(it.source) }
        val date = goldPrimary?.date?.takeIf { it.isNotBlank() }
            ?: fxPrimary?.date?.takeIf { it.isNotBlank() }
            ?: fxBackup?.date.orEmpty()
        val updatedAt = goldPrimary?.updatedAt?.takeIf { it.isNotBlank() }
            ?: fxPrimary?.updatedAt?.takeIf { it.isNotBlank() }
            ?: fxBackup?.updatedAt.orEmpty()

        return TurkishMarketSnapshot(
            date = date,
            updatedAt = updatedAt,
            stale = merged.any { it.stale },
            sources = sources.toList(),
            prices = merged
        )
    }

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

    internal fun parseTruncgilV4(
        json: String,
        nowMillis: Long = System.currentTimeMillis()
    ): TurkishMarketSnapshot {
        val root = JSONObject(json)
        val rawUpdate = root.optString("Update_Date").ifBlank { root.optString("updated_at") }.trim()
        val isoUpdatedAt = normalizeTruncgilTimestamp(rawUpdate)
        val dateOnly = isoUpdatedAt.take(10)
        val isStale = if (isoUpdatedAt.isBlank()) false else {
            val parsedMs = parseIsoMillis(isoUpdatedAt)
            if (parsedMs == null) false else {
                val age = nowMillis - parsedMs
                age > TimeUnitHours.toMillis(36L) || age < -TimeUnitHours.toMillis(2L)
            }
        }

        val truncgilMapping = listOf(
            Triple("xau_gram", "Gram altın", listOf("GRA", "gram-altin", "gram_altin", "GA")),
            Triple("xau_ceyrek", "Çeyrek altın", listOf("CEYREKALTIN", "ceyrek-altin", "CEYREK")),
            Triple("xau_yarim", "Yarım altın", listOf("YARIMALTIN", "yarim-altin", "YARIM")),
            Triple("xau_tam", "Tam altın", listOf("TAMALTIN", "tam-altin", "TAM")),
            Triple("xau_cumhuriyet", "Cumhuriyet altını", listOf("CUMHURIYETALTINI", "cumhuriyet-altini", "CUMHURIYET")),
            Triple("usd", "ABD doları", listOf("USD", "usd")),
            Triple("eur", "Euro", listOf("EUR", "eur")),
            Triple("gbp", "İngiliz sterlini", listOf("GBP", "gbp"))
        )

        val prices = ArrayList<FinancePricePoint>()
        for ((id, title, keys) in truncgilMapping) {
            val item = keys.firstNotNullOfOrNull { root.optJSONObject(it) } ?: continue
            val bid = parseFlexibleNumber(item, "Buying", "Alış", "Alis", "buying", "alis")
            val ask = parseFlexibleNumber(item, "Selling", "Satış", "Satis", "selling", "satis") ?: bid
            if (bid == null || ask == null || bid <= 0.0 || ask <= 0.0) continue
            prices.add(
                FinancePricePoint(
                    id = id,
                    title = title,
                    bid = bid,
                    ask = ask,
                    source = "truncgil",
                    updatedAt = isoUpdatedAt,
                    stale = isStale
                )
            )
        }
        if (prices.isEmpty()) throw IOException("Truncgil v4 verisinde fiyat bulunamadı.")
        return TurkishMarketSnapshot(
            date = dateOnly,
            updatedAt = isoUpdatedAt,
            stale = isStale,
            sources = listOf("truncgil"),
            prices = prices
        )
    }

    internal fun parseFrankfurterRates(json: String): TurkishMarketSnapshot {
        val root = JSONObject(json)
        val rates = root.optJSONObject("rates") ?: throw IOException("Frankfurter kur alanı eksik.")
        val date = root.optString("date").trim()
        val tryPerUsd = rates.optDouble("TRY", Double.NaN)
        if (!tryPerUsd.isFinite() || tryPerUsd <= 0.0) {
            throw IOException("Frankfurter USD/TRY oranı eksik.")
        }
        val eurPerUsd = rates.optDouble("EUR", Double.NaN)
        val gbpPerUsd = rates.optDouble("GBP", Double.NaN)
        val updatedAt = if (date.isNotBlank()) "${date}T16:00:00Z" else ""

        val prices = ArrayList<FinancePricePoint>()
        prices.add(FinancePricePoint("usd", "ABD doları", tryPerUsd, tryPerUsd, "frankfurter", updatedAt, false))
        if (eurPerUsd.isFinite() && eurPerUsd > 0.0) {
            val eurTry = tryPerUsd / eurPerUsd
            prices.add(FinancePricePoint("eur", "Euro", eurTry, eurTry, "frankfurter", updatedAt, false))
        }
        if (gbpPerUsd.isFinite() && gbpPerUsd > 0.0) {
            val gbpTry = tryPerUsd / gbpPerUsd
            prices.add(FinancePricePoint("gbp", "İngiliz sterlini", gbpTry, gbpTry, "frankfurter", updatedAt, false))
        }
        return TurkishMarketSnapshot(
            date = date,
            updatedAt = updatedAt,
            stale = false,
            sources = listOf("frankfurter"),
            prices = prices
        )
    }

    fun fetchYahooChart(
        symbol: String,
        interval: String = "1d",
        range: String = "1mo"
    ): BistStockData {
        val norm = normalizeBistSymbol(symbol).ifBlank {
            symbol.trim().uppercase(Locale.ROOT)
        }
        require(isValidSymbol(norm)) { "Geçersiz hisse sembolü." }
        val url = "$YAHOO_CHART_BASE_URL/${encode(norm)}?interval=${encode(interval)}&range=${encode(range)}"
        val json = request(url, customUserAgent = DESKTOP_USER_AGENT)
        return parseYahooChart(norm, json)
    }

    internal fun parseYahooChart(symbol: String, json: String): BistStockData {
        val root = JSONObject(json)
        val chart = root.optJSONObject("chart") ?: throw IOException("Yahoo Finance chart nesnesi eksik.")
        val resultArr = chart.optJSONArray("result")
        if (resultArr == null || resultArr.length() == 0) {
            val errDesc = chart.optJSONObject("error")?.optString("description").orEmpty()
            throw IOException(errDesc.ifBlank { "$symbol için Yahoo Finance verisi bulunamadı." })
        }
        val first = resultArr.getJSONObject(0)
        val meta = first.optJSONObject("meta") ?: throw IOException("$symbol meta verisi eksik.")

        val timestamps = first.optJSONArray("timestamp")
        val closeArr = first.optJSONObject("indicators")
            ?.optJSONArray("quote")
            ?.optJSONObject(0)
            ?.optJSONArray("close")

        val series = ArrayList<FinanceChartPoint>()
        if (timestamps != null && closeArr != null) {
            val count = minOf(timestamps.length(), closeArr.length())
            for (i in 0 until count) {
                val ts = timestamps.optLong(i, 0L)
                val c = closeArr.optDouble(i, Double.NaN)
                if (ts > 0L && c.isFinite() && c > 0.0) {
                    series.add(FinanceChartPoint(ts, c))
                }
            }
        }

        val current = meta.optDouble("regularMarketPrice", Double.NaN)
            .takeIf { it.isFinite() && it > 0.0 }
            ?: series.lastOrNull()?.close
            ?: throw IOException("$symbol için güncel fiyat alınamadı.")

        val refTs = meta.optLong("regularMarketTime", 0L)
            .takeIf { it > 0L }
            ?: series.lastOrNull()?.timestampSeconds
            ?: 0L
        val recentDailyPrevClose = derivePreviousTradingDayClose(series, refTs)

        val prevClose = meta.optDouble("regularMarketPreviousClose", Double.NaN)
            .takeIf { it.isFinite() && it > 0.0 }
            ?: meta.optDouble("previousClose", Double.NaN).takeIf { it.isFinite() && it > 0.0 }
            ?: recentDailyPrevClose
            ?: meta.optDouble("chartPreviousClose", Double.NaN).takeIf { it.isFinite() && it > 0.0 }

        val change = if (prevClose != null && prevClose > 0.0) current - prevClose else null
        val changePct = if (prevClose != null && prevClose > 0.0 && change != null) {
            (change / prevClose) * 100.0
        } else null

        val ts = refTs

        val metaName = meta.optString("longName")
            .ifBlank { meta.optString("shortName") }
            .trim()
        val displayName = bistNameFor(symbol, metaName)
        val currency = meta.optString("currency", "TRY").ifBlank { "TRY" }

        return BistStockData(
            quote = FinanceQuote(
                symbol = symbol,
                current = current,
                change = change,
                changePercent = changePct,
                previousClose = prevClose,
                timestampSeconds = ts,
                stale = false
            ),
            name = displayName,
            currency = currency,
            series1M = series
        )
    }

    internal fun derivePreviousTradingDayClose(
        series: List<FinanceChartPoint>,
        refTimestampSeconds: Long
    ): Double? {
        if (series.isEmpty()) return null
        val tz = TimeZone.getTimeZone("Europe/Istanbul")
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val effectiveRefTs = if (refTimestampSeconds > 0L) refTimestampSeconds else series.last().timestampSeconds
        val refDayKey = dayFmt.format(java.util.Date(effectiveRefTs * 1000L))
        val maxWindowSec = 7L * 86_400L
        val candidate = series.lastOrNull { pt ->
            val ptDayKey = dayFmt.format(java.util.Date(pt.timestampSeconds * 1000L))
            val ageSec = effectiveRefTs - pt.timestampSeconds
            ptDayKey < refDayKey && ageSec in 1L..maxWindowSec
        }
        return candidate?.close
    }

    internal fun serializeBistMapToJson(items: Map<String, BistStockData>): String {
        val arr = JSONArray()
        for ((sym, data) in items) {
            val pts = JSONArray()
            data.series1M.takeLast(35).forEach { pt ->
                pts.put(JSONObject().put("t", pt.timestampSeconds).put("c", pt.close))
            }
            arr.put(
                JSONObject()
                    .put("symbol", sym)
                    .put("name", data.name)
                    .put("currency", data.currency)
                    .put("current", data.quote.current)
                    .put("change", data.quote.change)
                    .put("changePercent", data.quote.changePercent)
                    .put("previousClose", data.quote.previousClose)
                    .put("timestampSeconds", data.quote.timestampSeconds)
                    .put("series", pts)
            )
        }
        return arr.toString()
    }

    internal fun parseBistMapFromJson(raw: String): Map<String, BistStockData> {
        if (raw.isBlank()) return emptyMap()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<String, BistStockData>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val sym = o.optString("symbol").trim()
            val current = o.optDouble("current", Double.NaN)
            if (sym.isBlank() || !current.isFinite() || current <= 0.0) continue
            val ptsArr = o.optJSONArray("series")
            val series = ArrayList<FinanceChartPoint>(ptsArr?.length() ?: 0)
            if (ptsArr != null) {
                for (j in 0 until ptsArr.length()) {
                    val p = ptsArr.optJSONObject(j) ?: continue
                    val t = p.optLong("t", 0L)
                    val c = p.optDouble("c", Double.NaN)
                    if (t > 0L && c.isFinite() && c > 0.0) {
                        series += FinanceChartPoint(t, c)
                    }
                }
            }
            val quote = FinanceQuote(
                symbol = sym,
                current = current,
                change = o.optDouble("change", Double.NaN).takeIf { it.isFinite() },
                changePercent = o.optDouble("changePercent", Double.NaN).takeIf { it.isFinite() },
                previousClose = o.optDouble("previousClose", Double.NaN).takeIf { it.isFinite() && it > 0.0 },
                timestampSeconds = o.optLong("timestampSeconds", 0L),
                stale = true
            )
            out[sym] = BistStockData(
                quote = quote,
                name = o.optString("name", bistNameFor(sym)).ifBlank { bistNameFor(sym) },
                currency = o.optString("currency", "TRY").ifBlank { "TRY" },
                series1M = series
            )
        }
        return out
    }

    private fun parseFlexibleNumber(obj: JSONObject, vararg keys: String): Double? {
        for (key in keys) {
            if (!obj.has(key) || obj.isNull(key)) continue
            val raw = obj.opt(key) ?: continue
            when (raw) {
                is Number -> {
                    val v = raw.toDouble()
                    if (v.isFinite() && v > 0.0) return v
                }
                is String -> {
                    val v = parseFlexibleNumberString(raw)
                    if (v != null && v.isFinite() && v > 0.0) return v
                }
            }
        }
        return null
    }

    internal fun parseFlexibleNumberString(raw: String?): Double? {
        val clean = raw?.trim()?.replace("₺", "")?.replace("$", "")?.replace(" ", "") ?: return null
        if (clean.isBlank()) return null
        val lastDot = clean.lastIndexOf('.')
        val lastComma = clean.lastIndexOf(',')
        val normalized = when {
            lastDot >= 0 && lastComma >= 0 -> {
                if (lastComma > lastDot) {
                    clean.replace(".", "").replace(",", ".")
                } else {
                    clean.replace(",", "")
                }
            }
            lastComma >= 0 -> clean.replace(",", ".")
            else -> clean
        }
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun normalizeTruncgilTimestamp(raw: String): String {
        if (raw.isBlank()) return ""
        if (raw.contains("T")) return raw
        val match = Regex("""^(\d{4}-\d{2}-\d{2})\s+(\d{2}:\d{2}:\d{2})$""").matchEntire(raw)
        if (match != null) {
            return "${match.groupValues[1]}T${match.groupValues[2]}+03:00"
        }
        val trMatch = Regex("""^(\d{2})\.(\d{2})\.(\d{4})\s+(\d{2}:\d{2})(?::(\d{2}))?$""").matchEntire(raw)
        if (trMatch != null) {
            val sec = trMatch.groupValues[5].ifBlank { "00" }
            return "${trMatch.groupValues[3]}-${trMatch.groupValues[2]}-${trMatch.groupValues[1]}T${trMatch.groupValues[4]}:$sec+03:00"
        }
        return raw
    }

    private fun parseIsoMillis(value: String): Long? {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        return patterns.firstNotNullOfOrNull { pattern ->
            runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(value)?.time
            }.getOrNull()
        }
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

    private fun request(
        address: String,
        finnhubApiKey: String? = null,
        customUserAgent: String? = null
    ): String {
        val (bytes, contentType) = requestBytes(address, "application/json", finnhubApiKey, customUserAgent)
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
        finnhubApiKey: String? = null,
        customUserAgent: String? = null
    ): Pair<ByteArray, String?> = executeWithRetry {
        val headers = buildMap {
            put("Accept", accept)
            put("User-Agent", customUserAgent ?: "Aries-Android/1.23")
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
