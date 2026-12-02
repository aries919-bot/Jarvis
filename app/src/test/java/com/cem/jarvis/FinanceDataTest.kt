package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceDataTest {
    @Test
    fun parsesTurkishGoldAndCurrencyWithSourceAndFreshness() {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val json = """
            {
              "date":"2026-11-23",
              "updated_at":"__NOW__",
              "is_stale":false,
              "sources":["tcmb","truncgil"],
              "try":{
                "usd":{"bid":50.40,"ask":50.49,"source":"tcmb","updated_at":"__NOW__","stale":false},
                "xau_gram":{"bid":5730.97,"ask":5731.95,"source":"truncgil","updated_at":"__NOW__","stale":false}
              }
            }
        """.trimIndent().replace("__NOW__", now)

        val snapshot = FinanceData.parseTurkishMarket(json)

        assertEquals("2026-11-23", snapshot.date)
        assertFalse(snapshot.stale)
        assertEquals(listOf("tcmb", "truncgil"), snapshot.sources)
        assertEquals(2, snapshot.prices.size)
        assertEquals(5730.97, snapshot.prices.first { it.id == "xau_gram" }.bid, 0.001)
    }

    @Test
    fun staleProviderOrInstrumentIsSurfacedAsStale() {
        val json = """
            {
              "date":"2026-11-20",
              "updated_at":"2026-11-20T12:00:00.000Z",
              "is_stale":true,
              "sources":["truncgil"],
              "try":{"xau_gram":{"bid":5000,"ask":5100,"source":"truncgil","updated_at":"2026-11-20T12:00:00.000Z","stale":false}}
            }
        """.trimIndent()

        assertTrue(FinanceData.parseTurkishMarket(json).stale)
    }

    @Test
    fun offlineCachedMarketSnapshotIsAlwaysMarkedStale() {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val json = """
            {
              "date":"2026-11-23",
              "updated_at":"__NOW__",
              "is_stale":false,
              "sources":["truncgil"],
              "try":{"xau_gram":{"bid":5700,"ask":5710,"source":"truncgil","updated_at":"__NOW__","stale":false}}
            }
        """.trimIndent().replace("__NOW__", now)
        val offline = FinanceData.asOfflineSnapshot(FinanceData.parseTurkishMarket(json))
        assertTrue(offline.stale)
        assertTrue(offline.prices.all { it.stale })
    }

    @Test
    fun parsesFinnhubQuoteWithoutInventingMissingValues() {
        val quote = FinanceData.parseFinnhubQuote(
            "THYAO.IS",
            """{"c":312.5,"d":4.2,"dp":1.36,"pc":308.3,"t":1795262400}"""
        )

        assertEquals(312.5, quote.current, 0.001)
        assertEquals(1.36, quote.changePercent!!, 0.001)
        assertEquals(1795262400L, quote.timestampSeconds)
    }

    @Test
    fun currentTimestampIsFreshAndOldTimestampIsStale() {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        assertFalse(FinanceData.timestampIsStale(now))
        assertTrue(FinanceData.timestampIsStale("2020-01-01T00:00:00.000Z"))
    }

    @Test
    fun marketSnapshotOlderThanTwoHoursIsMarkedStale() {
        val formatter = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val old = formatter.format(java.util.Date(System.currentTimeMillis() - 3L * 60L * 60L * 1000L))
        assertTrue(FinanceData.timestampIsStale(old))
    }

    @Test
    fun providerGoldStaleFlagDoesNotMarkFreshCurrencyStale() {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val json = """
            {
              "date":"2026-11-23",
              "updated_at":"__NOW__",
              "is_stale":true,
              "sources":["tcmb","truncgil"],
              "try":{
                "usd":{"bid":50.40,"ask":50.49,"source":"tcmb","updated_at":"__NOW__","stale":false},
                "xau_gram":{"bid":5730.97,"ask":5731.95,"source":"truncgil","updated_at":"__NOW__","stale":false}
              }
            }
        """.trimIndent().replace("__NOW__", now)

        val snapshot = FinanceData.parseTurkishMarket(json)

        assertTrue(snapshot.stale)
        assertFalse(snapshot.prices.first { it.id == "usd" }.stale)
        assertTrue(snapshot.prices.first { it.id == "xau_gram" }.stale)
    }

    @Test
    fun symbolValidationRejectsUrlOrWhitespaceInput() {
        assertTrue(FinanceData.isValidSymbol("THYAO.IS"))
        assertTrue(FinanceData.isValidSymbol("BIST:THYAO"))
        assertFalse(FinanceData.isValidSymbol("https://example.com"))
        assertFalse(FinanceData.isValidSymbol("THYAO IS"))
        assertFalse(FinanceData.isValidSymbol(""))
    }

    @Test
    fun timestampWithoutMillisecondsOrMalformedTimestampIsHandledSafely() {
        val noMillis = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        assertFalse(FinanceData.timestampIsStale(noMillis))
        assertTrue(FinanceData.timestampIsStale("not-a-timestamp"))
    }

    @Test
    fun parsesTcmbXmlWithUnitDivisionCommaDecimalsAndInvalidRowFiltering() {
        // SENTETİK ÖRNEK: Gerçek TCMB today.xml şemasına göre sentetik test örneği.
        val calendar = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Istanbul"))
        val yyyy = calendar.get(java.util.Calendar.YEAR)
        val mm = calendar.get(java.util.Calendar.MONTH) + 1
        val dd = calendar.get(java.util.Calendar.DAY_OF_MONTH)
        val tarihAttr = "%02d.%02d.%04d".format(java.util.Locale.US, dd, mm, yyyy)
        val syntheticTcmbXml = """
            <?xml version="1.0" encoding="ISO-8859-9"?>
            <Tarih_Date Tarih="$tarihAttr" Date="${"%02d/%02d/%04d".format(java.util.Locale.US, mm, dd, yyyy)}">
              <Currency CurrencyCode="USD">
                <Unit>1</Unit>
                <Isim>ABD DOLARI</Isim>
                <ForexBuying>35,1234</ForexBuying>
                <ForexSelling>35.2500</ForexSelling>
              </Currency>
              <Currency CurrencyCode="EUR">
                <Unit>10</Unit>
                <Isim>EURO</Isim>
                <ForexBuying>370,0000</ForexBuying>
                <ForexSelling>372,5000</ForexSelling>
              </Currency>
              <Currency CurrencyCode="GBP">
                <Unit>1</Unit>
                <ForexBuying>-1</ForexBuying>
                <ForexSelling></ForexSelling>
              </Currency>
            </Tarih_Date>
        """.trimIndent()

        val bytes = syntheticTcmbXml.toByteArray(java.nio.charset.Charset.forName("ISO-8859-9"))
        val decoded = FinanceData.decodeXmlBytes(bytes, "application/xml")
        assertTrue(decoded.contains("ABD DOLARI"))

        val snapshot = FinanceData.parseTcmbXml(decoded)
        assertEquals(listOf("tcmb"), snapshot.sources)
        assertEquals(2, snapshot.prices.size)

        val usd = snapshot.prices.first { it.id == "usd" }
        assertEquals(35.1234, usd.bid, 0.0001)
        assertEquals(35.25, usd.ask, 0.0001)
        assertEquals("tcmb", usd.source)

        val eur = snapshot.prices.first { it.id == "eur" }
        assertEquals(37.0, eur.bid, 0.0001)
        assertEquals(37.25, eur.ask, 0.0001)
    }

    @Test
    fun tcmbStalenessRespectsWeekendsAndTurkishPublicHolidaysInIstanbulTime() {
        val tz = java.util.TimeZone.getTimeZone("Europe/Istanbul")
        fun istanbulMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
            java.util.Calendar.getInstance(tz, java.util.Locale.US).apply {
                set(year, month - 1, day, hour, minute, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis

        // Cumartesi: Cuma kuru (2026-11-27) güncel kabul edilir.
        val saturdayNoon = istanbulMillis(2026, 11, 28, 12, 0)
        assertFalse(FinanceData.isTcmbFxStale("2026-11-27", saturdayNoon))
        assertTrue(FinanceData.isTcmbFxStale("2026-11-26", saturdayNoon))

        // Pazartesi 10:00 (15:35 öncesi): Cuma kuru hâlâ günceldir.
        val mondayMorning = istanbulMillis(2026, 11, 30, 10, 0)
        assertFalse(FinanceData.isTcmbFxStale("2026-11-27", mondayMorning))

        // Resmî tatil (29 Ekim Perşembe 2026): 28 Ekim Çarşamba kuru günceldir.
        val republicDayAfternoon = istanbulMillis(2026, 10, 29, 16, 0)
        assertFalse(FinanceData.isTcmbFxStale("2026-10-28", republicDayAfternoon))
        assertTrue(FinanceData.isTcmbFxStale("2026-10-27", republicDayAfternoon))
    }

    @Test
    fun mergePrefersTcmbForFxAndSerializesCacheRoundTrip() {
        // SENTETİK ÖRNEK: TCMB + try-full birleşim ve önbellek gidiş-dönüş testi.
        val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())
        val fallbackJson = """
            {
              "date":"2026-11-28",
              "updated_at":"__NOW__",
              "is_stale":false,
              "sources":["tcmb","truncgil"],
              "try":{
                "xau_gram":{"bid":5700.0,"ask":5720.0,"source":"truncgil","updated_at":"__NOW__","stale":false},
                "usd":{"bid":34.0,"ask":34.5,"source":"fallback_fx","updated_at":"__NOW__","stale":false},
                "gbp":{"bid":43.0,"ask":43.5,"source":"fallback_fx","updated_at":"__NOW__","stale":false}
              }
            }
        """.trimIndent().replace("__NOW__", now)
        val fallbackSnapshot = FinanceData.parseTurkishMarket(fallbackJson)

        val tcmbSnapshot = TurkishMarketSnapshot(
            date = "2026-11-28",
            updatedAt = now,
            stale = false,
            sources = listOf("tcmb"),
            prices = listOf(
                FinancePricePoint("usd", "ABD doları", 35.10, 35.20, "tcmb", now, false)
            )
        )

        val merged = FinanceData.mergeMarketSnapshots(tcmbSnapshot, fallbackSnapshot)
        assertEquals("tcmb", merged.prices.first { it.id == "usd" }.source)
        assertEquals(35.10, merged.prices.first { it.id == "usd" }.bid, 0.001)
        assertEquals("fallback_fx", merged.prices.first { it.id == "gbp" }.source)
        assertEquals("truncgil", merged.prices.first { it.id == "xau_gram" }.source)

        val roundTrip = FinanceData.parseTurkishMarket(FinanceData.serializeSnapshotToCacheJson(merged))
        assertEquals(merged.prices.size, roundTrip.prices.size)
    }

    @Test
    fun retryPolicyRetriesMaxTwoTimesOn429And5xxOnly() {
        val recordedDelays = mutableListOf<Long>()
        var attempts = 0
        val value = FinanceData.executeWithRetry(
            maxRetries = 2,
            baseDelayMs = 500L,
            sleeper = { recordedDelays.add(it) }
        ) {
            attempts++
            if (attempts < 3) throw FinanceData.RetryableHttpException(429, "limit")
            "ok"
        }
        assertEquals("ok", value)
        assertEquals(3, attempts)
        assertEquals(listOf(500L, 1000L), recordedDelays)

        var fatalAttempts = 0
        try {
            FinanceData.executeWithRetry(maxRetries = 2, sleeper = {}) {
                fatalAttempts++
                throw java.io.IOException("HTTP 401")
            }
        } catch (_: java.io.IOException) {
        }
        assertEquals(1, fatalAttempts)
    }

    @Test
    fun parsesTruncgilV4JsonWithTurkishNumbersAndGoldAssets() {
        // SENTETİK ÖRNEK: Truncgil v4 today.json biçimi
        val nowStr = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("Europe/Istanbul")
        }.format(java.util.Date())
        val json = """
            {
              "Update_Date": "$nowStr",
              "USD": { "Buying": "35,40", "Selling": "35,55" },
              "EUR": { "Buying": 37.25, "Selling": 37.40 },
              "GRA": { "Buying": "5.730,97", "Selling": "5.760,50" },
              "CEYREKALTIN": { "Buying": "9.400,00", "Selling": "9.550,00" }
            }
        """.trimIndent()

        val snap = FinanceData.parseTruncgilV4(json)
        assertFalse(snap.stale)
        assertEquals(listOf("truncgil"), snap.sources)
        assertEquals(5730.97, snap.prices.first { it.id == "xau_gram" }.bid, 0.01)
        assertEquals(9550.0, snap.prices.first { it.id == "xau_ceyrek" }.ask, 0.01)
        assertEquals(35.40, snap.prices.first { it.id == "usd" }.bid, 0.001)
        assertEquals(37.25, snap.prices.first { it.id == "eur" }.bid, 0.001)
    }

    @Test
    fun parsesFrankfurterCrossRatesCorrectly() {
        val json = """
            {
              "amount": 1.0,
              "base": "USD",
              "date": "2026-11-27",
              "rates": { "EUR": 0.90, "GBP": 0.80, "TRY": 36.0 }
            }
        """.trimIndent()

        val snap = FinanceData.parseFrankfurterRates(json)
        assertFalse(snap.stale)
        assertEquals(36.0, snap.prices.first { it.id == "usd" }.bid, 0.001)
        assertEquals(40.0, snap.prices.first { it.id == "eur" }.bid, 0.001)
        assertEquals(45.0, snap.prices.first { it.id == "gbp" }.bid, 0.001)
    }

    @Test
    fun parsesYahooChartBistQuoteAndOneMonthSeries() {
        val json = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "TRY",
                      "symbol": "THYAO.IS",
                      "shortName": "THY",
                      "regularMarketPrice": 310.50,
                      "chartPreviousClose": 300.00,
                      "regularMarketTime": 1795900000
                    },
                    "timestamp": [1793400000, 1794200000, 1795900000],
                    "indicators": {
                      "quote": [
                        { "close": [298.5, null, 310.5] }
                      ]
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val bist = FinanceData.parseYahooChart("THYAO.IS", json)
        assertEquals("THYAO.IS", bist.quote.symbol)
        assertEquals("Türk Hava Yolları", bist.name)
        assertEquals(310.5, bist.quote.current, 0.01)
        assertEquals(10.5, bist.quote.change!!, 0.01)
        assertEquals(3.5, bist.quote.changePercent!!, 0.01)
        assertEquals(2, bist.series1M.size)
        assertEquals("XU100.IS", FinanceData.normalizeBistSymbol("xu100"))
        assertEquals("THYAO.IS", FinanceData.normalizeBistSymbol("BIST:thyao"))
    }

    @Test
    fun parseYahooChart_prefersYesterdayDailyCloseOverOneMonthChartPreviousClose() {
        // SENTETİK ÖRNEK: 1 aylık seride chartPreviousClose (1 ay önceki = 250.0) yerine dünkü kapanış (295.0) kullanılmalı
        val json = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "TRY",
                      "symbol": "THYAO.IS",
                      "shortName": "THY",
                      "regularMarketPrice": 297.95,
                      "chartPreviousClose": 250.00,
                      "regularMarketTime": 1795957200
                    },
                    "timestamp": [1793365200, 1795870800, 1795957200],
                    "indicators": {
                      "quote": [
                        { "close": [250.0, 295.0, 297.95] }
                      ]
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val bist = FinanceData.parseYahooChart("THYAO.IS", json)
        assertEquals(295.0, bist.quote.previousClose!!, 0.001)
        assertEquals(2.95, bist.quote.change!!, 0.001)
        assertEquals(1.0, bist.quote.changePercent!!, 0.01)

        val serialized = FinanceData.serializeBistMapToJson(mapOf("THYAO.IS" to bist))
        val restored = FinanceData.parseBistMapFromJson(serialized)
        assertEquals(1, restored.size)
        assertEquals(297.95, restored["THYAO.IS"]!!.quote.current, 0.001)
        assertEquals(1.0, restored["THYAO.IS"]!!.quote.changePercent!!, 0.01)
        assertEquals(3, restored["THYAO.IS"]!!.series1M.size)
    }

    @Test
    fun parseYahooChart_parsesXu100IndexSeriesAndNullPointsSafely() {
        // SENTETİK ÖRNEK: XU100.IS 1 yıllık/uzun aralıklı seri ve aralardaki null değerler filtrelenmeli
        val json = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "TRY",
                      "symbol": "XU100.IS",
                      "shortName": "BIST 100",
                      "regularMarketPrice": 10250.40,
                      "regularMarketPreviousClose": 10100.00,
                      "regularMarketTime": 1795957200
                    },
                    "timestamp": [1764421200, 1780000000, 1795957200],
                    "indicators": {
                      "quote": [
                        { "close": [9200.0, null, 10250.40] }
                      ]
                    }
                  }
                ]
              }
            }
        """.trimIndent()

        val xu100 = FinanceData.parseYahooChart("XU100.IS", json)
        assertEquals("XU100.IS", xu100.quote.symbol)
        assertEquals("BIST 100 Endeksi", xu100.name)
        assertEquals(10250.40, xu100.quote.current, 0.01)
        assertEquals(10100.00, xu100.quote.previousClose!!, 0.01)
        assertEquals(2, xu100.series1M.size)
        assertTrue(xu100.series1M.last().timestampSeconds - xu100.series1M.first().timestampSeconds > 150L * 86_400L)
    }
}
