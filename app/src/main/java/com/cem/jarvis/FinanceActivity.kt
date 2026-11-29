package com.cem.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private const val MARKET_CACHE_PREF = "finance_market_snapshot_v1"
private const val QUOTE_CACHE_PREFIX = "finance_quote_cache_v1_"

class FinanceActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("j", MODE_PRIVATE) }
    private lateinit var backdropView: UltraBackdropView
    private lateinit var marketStatus: TextView
    private lateinit var marketRows: LinearLayout
    private lateinit var symbolInput: EditText
    private var stockSectionHeader: View? = null
    private var stockCardPanel: LinearLayout? = null
    private lateinit var lookupRows: LinearLayout
    private lateinit var stockRows: LinearLayout
    private lateinit var alertRows: LinearLayout
    private var latestMarket: TurkishMarketSnapshot? = null
    private var latestMarketSuffix: String = ""
    private var marketFilter: Int = 0
    private val latestQuotes = mutableMapOf<String, FinanceQuote>()
    private val ioExecutor: ExecutorService = Executors.newFixedThreadPool(4)
    private val stockExecutor: ExecutorService = Executors.newFixedThreadPool(4)
    private val autoRefreshHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val autoRefreshIntervalMs = 60_000L
    private var symbolDebounceRunnable: Runnable? = null
    private var marketInFlight = false
    private var stocksInFlight = false
    private var marketRequestId = 0
    private var symbolSearchRequestId = 0
    private var stocksRequestId = 0
    private var lastAppliedThemeSig = ""
    private var lastKnownFinnhubKeyPresent = false
    private val autoRefreshRunnable = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed) {
                refreshAll()
                autoRefreshHandler.postDelayed(this, autoRefreshIntervalMs)
            }
        }
    }
    private val themeListener: () -> Unit = {
        if (!isFinishing && !isDestroyed) {
            runOnUiThread {
                if (!isFinishing && !isDestroyed && themeSignature() != lastAppliedThemeSig) {
                    applyThemeLive()
                }
            }
        }
    }

    private val tokens: ThemeTokens get() = ThemeManager.current

    private fun themeSignature(): String =
        "${tokens.resolvedMode.id}:${tokens.accentChoice.id}:${tokens.fontScale.id}:${tokens.followSystem}"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.init(this)
        ThemeManager.syncSystemBars(window)
        ThemeManager.addListener(themeListener)
        lastAppliedThemeSig = themeSignature()
        lastKnownFinnhubKeyPresent = FinanceKeyStore.hasKey(this)
        setContentView(buildScreen())
        refreshAll()
    }

    override fun onResume() {
        super.onResume()
        ThemeManager.reload(this)
        if (themeSignature() != lastAppliedThemeSig) {
            applyThemeLive()
        } else {
            val hasKeyNow = FinanceKeyStore.hasKey(this)
            if (hasKeyNow != lastKnownFinnhubKeyPresent) {
                lastKnownFinnhubKeyPresent = hasKeyNow
                updateStockVisibility()
                if (hasKeyNow) refreshStocks()
            }
        }
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable)
        autoRefreshHandler.postDelayed(autoRefreshRunnable, autoRefreshIntervalMs)
    }

    override fun onPause() {
        autoRefreshHandler.removeCallbacks(autoRefreshRunnable)
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ThemeManager.reload(this)
    }

    override fun onDestroy() {
        symbolDebounceRunnable?.let { autoRefreshHandler.removeCallbacks(it) }
        autoRefreshHandler.removeCallbacksAndMessages(null)
        ThemeManager.removeListener(themeListener)
        marketInFlight = false
        stocksInFlight = false
        marketRequestId++
        symbolSearchRequestId++
        stocksRequestId++
        ioExecutor.shutdownNow()
        stockExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun applyThemeLive() {
        lastAppliedThemeSig = themeSignature()
        val symbolDraft = if (::symbolInput.isInitialized) symbolInput.text.toString() else ""
        ThemeManager.syncSystemBars(window)
        setContentView(buildScreen())
        if (symbolDraft.isNotEmpty() && ::symbolInput.isInitialized) symbolInput.setText(symbolDraft)
        val snapshot = latestMarket
        if (snapshot != null) {
            renderMarket(snapshot, latestMarketSuffix)
        }
        updateStockVisibility()
        renderCachedOrLoadedQuotes()
        renderAlerts()
    }

    private fun buildScreen(): FrameLayout {
        val t = ThemeManager.current
        val shell = FrameLayout(this)
        backdropView = UltraBackdropView(this)
        shell.addView(backdropView, FrameLayout.LayoutParams(-1, -1))

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(10))
            clipToPadding = false
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                dp(16) + bars.left,
                maxOf(dp(8), bars.top + dp(6)),
                dp(16) + bars.right,
                maxOf(dp(10), maxOf(bars.bottom, ime.bottom) + dp(8))
            )
            insets
        }

        val header = Ui.row(this).apply { setPadding(0, dp(4), 0, dp(8)) }
        header.addView(
            Ui.iconBtn(this, "back", "Geri", 48, 22, Pal.TEXT) { finish() },
            LinearLayout.LayoutParams(dp(48), dp(48))
        )
        val heading = Ui.column(this).apply {
            addView(Ui.text(this@FinanceActivity, "Piyasa Merkezi", 20f, Pal.TEXT, true))
            addView(Ui.text(this@FinanceActivity, "Altın · Döviz · Borsa İstanbul", 12f, Pal.MUTED))
        }
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
        header.addView(
            Ui.iconBtn(this, "refresh", "Yenile", 48, 20, Pal.ACCENT_TEXT) { refreshAll() },
            LinearLayout.LayoutParams(dp(48), dp(48))
        )
        root.addView(header)

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = Ui.column(this).apply { setPadding(0, dp(2), 0, dp(24)) }

        val warningRow = Ui.row(this).apply {
            background = Ui.cardBg(this@FinanceActivity, 16)
            setPadding(dp(12), dp(6), dp(6), dp(6))
        }
        warningRow.addView(
            Ui.text(this, "Gösterge fiyatlardır · yatırım tavsiyesi değildir", 11f, Pal.MUTED).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) }
        )
        warningRow.addView(
            Ui.iconBtn(this, "info", "Bilgilendirme ve il rehberi", 48, 20, Pal.ACCENT_TEXT) {
                showFinanceInfoSheet()
            },
            LinearLayout.LayoutParams(dp(48), dp(48))
        )
        content.addView(warningRow, margins(2, 10))

        content.addView(Ui.section(this, "Altın ve döviz"))
        val marketCard = panel()
        lateinit var filterHost: LinearLayout
        filterHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun renderMarketFilter() {
            filterHost.removeAllViews()
            filterHost.addView(
                CareerUiComponents.segmentedControl(
                    this,
                    listOf("Tümü", "Altın", "Döviz"),
                    marketFilter
                ) { next ->
                    marketFilter = next
                    renderMarketFilter()
                    latestMarket?.let { renderMarket(it, latestMarketSuffix) }
                }
            )
        }
        renderMarketFilter()
        marketCard.addView(filterHost, margins(bottom = 8))

        marketStatus = Ui.text(this, "Piyasa verisi alınıyor…", 12f, Pal.MUTED)
        marketCard.addView(marketStatus)
        marketRows = Ui.column(this).apply { setPadding(0, dp(8), 0, 0) }
        marketCard.addView(marketRows)
        marketCard.addView(Ui.primary(this, "Altın ve dövizi yenile") { refreshMarket() }, margins(8))
        content.addView(marketCard, margins(bottom = 12))

        val stockSection = Ui.section(this, "Hisse izleme listesi")
        stockSectionHeader = stockSection
        content.addView(stockSection)

        val stockCard = panel()
        stockCardPanel = stockCard
        stockCard.addView(Ui.text(this, "Hisse ara", 14f, Pal.TEXT, true))
        symbolInput = Ui.input(this, "Hisse kodu veya şirket adı").apply {
            setSingleLine(true)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    symbolDebounceRunnable?.let { autoRefreshHandler.removeCallbacks(it) }
                    val query = s?.toString()?.trim().orEmpty()
                    if (query.length < 2) {
                        if (query.isEmpty() && ::lookupRows.isInitialized) lookupRows.removeAllViews()
                        return
                    }
                    val runnable = Runnable {
                        if (!isFinishing && !isDestroyed && FinanceKeyStore.hasKey(this@FinanceActivity)) {
                            searchSymbols()
                        }
                    }
                    symbolDebounceRunnable = runnable
                    autoRefreshHandler.postDelayed(runnable, 420L)
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        stockCard.addView(symbolInput, margins(6, 6))
        stockCard.addView(Ui.button(this, "Finnhub'da sembol ara") { searchSymbols() })
        lookupRows = Ui.column(this).apply { setPadding(0, dp(6), 0, 0) }
        stockCard.addView(lookupRows)

        val divider = View(this).apply { setBackgroundColor(t.line) }
        stockCard.addView(divider, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(12); bottomMargin = dp(12)
        })
        stockCard.addView(Ui.text(this, "Takip ettiklerin", 14f, Pal.TEXT, true))
        stockCard.addView(Ui.text(
            this,
            "Arama sonucunda Finnhub'ın verdiği tam sembolü ekle. BIST kapsamı ve gecikme Finnhub hesap desteğine bağlıdır.",
            12f, Pal.MUTED
        ), margins(4, 6))
        stockRows = Ui.column(this)
        stockCard.addView(stockRows)
        stockCard.addView(Ui.button(this, "Hisse fiyatlarını güncelle") { refreshStocks() }, margins(8))
        content.addView(stockCard, margins(bottom = 12))
        updateStockVisibility()

        content.addView(Ui.section(this, "Fiyat alarmları"))
        val alertCard = panel()
        alertCard.addView(Ui.text(
            this,
            "Kaydettiğin eşikler ağ bağlantısı olduğunda yaklaşık saatte bir kontrol edilir. Kaynak verisi eskiyse alarm üretilmez.",
            12f, Pal.MUTED
        ))
        if (!notificationsEnabledForApp()) {
            alertCard.addView(Ui.text(
                this,
                "Bildirim izni kapalı. Fiyat eşikleri arka planda kontrol edilse bile bu telefona bildirim gösterilemez.",
                12f, Pal.AMBER
            ), margins(6, 8))
            alertCard.addView(Ui.button(this, "Aries bildirim ayarlarını aç") { openAppNotificationSettings() }, margins(6))
        }
        alertRows = Ui.column(this).apply { setPadding(0, dp(8), 0, 0) }
        alertCard.addView(alertRows)
        content.addView(alertCard, margins(bottom = 12))

        content.addView(Ui.text(
            this,
            "Kaynaklar: Döviz — TCMB XML (yedek currency-api-tr); Altın — currency-api-tr (Truncgil); Hisse — Finnhub.",
            11f, Pal.MUTED
        ).apply { setPadding(dp(4), dp(4), dp(4), dp(8)) })

        scroll.addView(content, FrameLayout.LayoutParams(-1, -2))
        val pullRefresh = PullToRefreshLayout(this, scroll).apply {
            onRefresh = { refreshAll() }
        }
        root.addView(pullRefresh, LinearLayout.LayoutParams(-1, 0, 1f))
        shell.addView(root, FrameLayout.LayoutParams(-1, -1))
        return shell
    }

    private fun updateStockVisibility() {
        val show = FinanceKeyStore.hasKey(this)
        stockSectionHeader?.visibility = if (show) View.VISIBLE else View.GONE
        stockCardPanel?.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun refreshAll() {
        if (::marketRows.isInitialized) refreshMarket()
        updateStockVisibility()
        if (FinanceKeyStore.hasKey(this) && ::stockRows.isInitialized) refreshStocks()
        if (::alertRows.isInitialized) renderAlerts()
    }

    private fun showFinanceInfoSheet() {
        UiEffects.showBottomSheet(this, "Piyasa Merkezi · Bilgilendirme") { body, dlg ->
            val infoCard = panel()
            infoCard.addView(Ui.text(this, "VERİ KAYNAKLARI VE DOĞRULUK", 11f, Pal.ACCENT_TEXT, true))
            infoCard.addView(Ui.text(
                this,
                "Yatırım tavsiyesi değildir. Döviz kurları birincil olarak TCMB XML akışından (yedek olarak currency-api-tr), altın göstergeleri currency-api-tr (Truncgil) akışından, hisseler ise Ayarlar > API Anahtarları bölümündeki Finnhub API anahtarıyla alınır. İşlem öncesi banka, kuyumcu veya aracı kurum ekranından doğrula.",
                12f, Pal.TEXT
            ).apply { setPadding(0, dp(4), 0, 0) })
            infoCard.addView(Ui.text(
                this,
                "Hafta sonu ve resmî tatillerde TCMB son iş günü kuru güncel kabul edilir. Eksik veriler için '--' gösterilir; asla uydurma fiyat üretilmez.",
                11f, Pal.MUTED
            ).apply { setPadding(0, dp(6), 0, 0) })
            body.addView(infoCard, margins(bottom = 10))
            body.addView(Ui.primary(this, "İl bazlı fiyat rehberini aç") {
                dlg.dismiss()
                ExternalLinks.openExternalHttpsUrl(this, "https://kuyumcuodasi.com/il-fiyatlari", "Bağlantı açılamadı.")
            }, margins(top = 2))
        }
    }

    private fun refreshMarket() {
        if (!::marketStatus.isInitialized || isFinishing || isDestroyed) return
        if (marketInFlight) return
        marketInFlight = true
        val requestId = ++marketRequestId
        if (latestMarket == null) {
            val cachedJson = prefs.getString(MARKET_CACHE_PREF, null).orEmpty()
            if (cachedJson.isNotBlank()) {
                val cached = runCatching {
                    FinanceData.asOfflineSnapshot(FinanceData.parseTurkishMarket(cachedJson))
                }.getOrNull()
                if (cached != null) {
                    latestMarket = cached
                    latestMarketSuffix = " · ÇEVRİMDIŞI ÖNBELLEK"
                    renderMarket(cached, latestMarketSuffix)
                }
            }
        }
        if (latestMarket == null) {
            marketStatus.text = "Altın ve döviz verisi alınıyor…"
            marketStatus.setTextColor(tokens.muted)
            marketRows.removeAllViews()
            marketRows.addView(UiEffects.skeletonCard(this), margins(bottom = 8))
            marketRows.addView(UiEffects.skeletonCard(this))
        }
        ioExecutor.execute {
            val result = runCatching {
                val snapshot = FinanceData.fetchTurkishMarket()
                val payload = FinanceData.serializeSnapshotToCacheJson(snapshot)
                snapshot to payload
            }
            runOnUiThread {
                if (requestId == marketRequestId) marketInFlight = false
                if (isFinishing || isDestroyed || requestId != marketRequestId) return@runOnUiThread
                result.onSuccess { (snapshot, payload) ->
                    latestMarket = snapshot
                    latestMarketSuffix = ""
                    prefs.edit().putString(MARKET_CACHE_PREF, payload).apply()
                    AppDiagnostics.recordSuccess(
                        applicationContext,
                        "Piyasa",
                        "TCMB / Truncgil",
                        200,
                        snapshot.prices.size,
                        if (snapshot.stale) "Bazı veriler önceki iş günü" else "Güncel"
                    )
                    renderMarket(snapshot)
                }.onFailure { error ->
                    AppDiagnostics.recordError(
                        applicationContext,
                        "Piyasa",
                        "TCMB / Truncgil",
                        null,
                        error.message ?: error.javaClass.simpleName
                    )
                    val cached = latestMarket
                    marketStatus.text = if (cached == null) {
                        "Veri alınamadı: " + safeError(error)
                    } else {
                        "Çevrimdışı önbellek · yenileme başarısız, eski olabilir."
                    }
                    marketStatus.setTextColor(tokens.amber)
                    if (cached != null) {
                        latestMarketSuffix = " · ÇEVRİMDIŞI ÖNBELLEK"
                        renderMarket(cached, latestMarketSuffix)
                    } else {
                        marketRows.removeAllViews()
                        marketRows.addView(
                            CareerUiComponents.stateCard(
                                ctx = this,
                                iconName = "market",
                                title = "Piyasa verisi yüklenemedi",
                                message = safeError(error) + "\nİnternet bağlantısını kontrol edip tekrar dene. Sahte veri gösterilmez.",
                                toneColor = tokens.amber,
                                primaryLabel = "Tekrar dene",
                                onPrimary = { refreshMarket() }
                            )
                        )
                    }
                }
            }
        }
    }

    private fun renderMarket(snapshot: TurkishMarketSnapshot, suffix: String = "") {
        marketRows.removeAllViews()
        val stale = snapshot.stale
        val time = formatIso(snapshot.updatedAt).ifBlank { snapshot.date.ifBlank { "--" } }
        marketStatus.text = (if (stale) "BAZI FİYATLAR ESKİ / ÖNBELLEK · " else "Güncel · ") +
            "Zaman: $time$suffix · Kaynak: " + snapshot.sources.joinToString(", ") { sourceLabel(it) }.ifBlank { "--" }
        marketStatus.setTextColor(if (stale) tokens.amber else tokens.muted)
        val groups = buildList {
            if (marketFilter == 0 || marketFilter == 1) {
                add("ALTIN" to snapshot.prices.filter { it.id.startsWith("xau_") })
            }
            if (marketFilter == 0 || marketFilter == 2) {
                add("DÖVİZ" to snapshot.prices.filterNot { it.id.startsWith("xau_") })
            }
        }
        var addedAny = false
        for ((title, prices) in groups) {
            if (prices.isEmpty()) continue
            addedAny = true
            marketRows.addView(Ui.section(this, title))
            for (price in prices) {
                val isGold = price.id.startsWith("xau_")
                val stripColor = when {
                    price.stale -> tokens.amber
                    isGold -> tokens.accent
                    else -> tokens.blue
                }
                val (outer, body) = CareerUiComponents.accentStripCard(this, stripColor, Tok.R_CARD)
                val line = Ui.row(this)
                val labels = Ui.column(this)
                labels.addView(Ui.text(this, price.title, 14f, Pal.TEXT, true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                val rowTime = formatIso(price.updatedAt).ifBlank { "--" }
                val rowMeta = buildString {
                    append(sourceLabel(price.source).ifBlank { "--" })
                    append(" · ")
                    append(rowTime)
                    if (price.stale) append(" · eski")
                }
                labels.addView(Ui.text(
                    this,
                    rowMeta,
                    11f, if (price.stale) Pal.AMBER else Pal.MUTED
                ))
                line.addView(labels, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
                val values = Ui.column(this).apply { gravity = Gravity.END }
                values.addView(Ui.text(this, "Alış ${formatPriceOrDash(price.bid)} ₺", 13f, Pal.GREEN, true))
                values.addView(Ui.text(this, "Satış ${formatPriceOrDash(price.ask)} ₺", 12f, Pal.TEXT))
                line.addView(values, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(4) })
                val alertKey = if (isGold) "gold:${price.id}" else "market:${price.id}"
                line.addView(
                    Ui.iconBtn(this, "bell", "${price.title} için fiyat alarmı ekle", 48, 20, Pal.ACCENT_TEXT) {
                        chooseAlert(alertKey, price.title)
                    },
                    LinearLayout.LayoutParams(dp(48), dp(48))
                )
                body.addView(line)
                marketRows.addView(outer, margins(bottom = 7))
            }
        }
        if (!addedAny) {
            marketRows.addView(
                CareerUiComponents.stateCard(
                    ctx = this,
                    iconName = "market",
                    title = "Gösterilecek veri yok (--)",
                    message = "Seçili kategoride geçerli fiyat verisi alınamadı.",
                    toneColor = tokens.muted,
                    primaryLabel = "Yenile",
                    onPrimary = { refreshMarket() }
                )
            )
        }
    }

    private fun searchSymbols() {
        val requestId = ++symbolSearchRequestId
        val key = FinanceKeyStore.read(this)
        val query = symbolInput.text.toString().trim()
        if (key.isBlank()) {
            updateStockVisibility()
            return
        }
        if (query.isBlank()) {
            symbolInput.error = "Hisse kodu veya şirket adı gir."
            return
        }
        lookupRows.removeAllViews()
        lookupRows.addView(UiEffects.skeletonCard(this))
        ioExecutor.execute {
            val result = runCatching { FinanceData.searchFinnhubSymbols(query, key) }
            runOnUiThread {
                if (isFinishing || isDestroyed || requestId != symbolSearchRequestId) return@runOnUiThread
                lookupRows.removeAllViews()
                result.onSuccess { candidates ->
                    AppDiagnostics.recordSuccess(applicationContext, "Piyasa", "Finnhub Arama", 200, candidates.size)
                    if (candidates.isEmpty()) {
                        lookupRows.addView(Ui.text(this, "Sembol bulunamadı. Finnhub bu kodu desteklemiyor olabilir.", 12f, Pal.AMBER))
                    } else {
                        candidates.forEach { candidate ->
                            val row = Ui.row(this).apply {
                                background = Ui.rounded(Pal.CARD2, Pal.LINE, dp(12).toFloat())
                                setPadding(dp(12), dp(8), dp(8), dp(8))
                            }
                            row.addView(Ui.text(
                                this,
                                candidate.symbol + "\n" + candidate.description,
                                12f, Pal.TEXT
                            ), LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
                            row.addView(Ui.primary(this, "Ekle") {
                                Store(this).addWatch(candidate.symbol)
                                lookupRows.removeAllViews()
                                symbolInput.text.clear()
                                refreshStocks()
                            })
                            lookupRows.addView(row, margins(bottom = 6))
                        }
                    }
                }.onFailure { error ->
                    AppDiagnostics.recordError(
                        applicationContext,
                        "Piyasa",
                        "Finnhub Arama",
                        null,
                        error.message ?: error.javaClass.simpleName
                    )
                    lookupRows.addView(Ui.text(this, safeError(error), 12f, Pal.AMBER))
                }
            }
        }
    }

    private fun renderCachedOrLoadedQuotes() {
        if (!::stockRows.isInitialized) return
        stockRows.removeAllViews()
        if (!FinanceKeyStore.hasKey(this)) return
        val watch = Store(this).watch().distinct().take(12)
        if (watch.isEmpty()) {
            stockRows.addView(Ui.text(this, "Henüz hisse eklemedin. Yukarıdaki aramayla sembol bulabilirsin.", 12f, Pal.MUTED))
            return
        }
        var anyShown = false
        watch.forEach { sym ->
            val q = latestQuotes[sym] ?: readQuoteCache(sym)
            if (q != null) {
                stockRows.addView(quoteRow(q), margins(bottom = 7))
                anyShown = true
            }
        }
        if (!anyShown) {
            stockRows.addView(UiEffects.skeletonCard(this))
        }
    }

    private fun refreshStocks() {
        if (!::stockRows.isInitialized || isFinishing || isDestroyed) return
        updateStockVisibility()
        val key = FinanceKeyStore.read(this)
        if (key.isBlank()) return
        if (stocksInFlight) return
        val watch = Store(this).watch().distinct().take(12)
        if (watch.isEmpty()) {
            stockRows.removeAllViews()
            stockRows.addView(Ui.text(this, "Henüz hisse eklemedin. Yukarıdaki aramayla sembol bulabilirsin.", 12f, Pal.MUTED))
            return
        }
        stocksInFlight = true
        val requestId = ++stocksRequestId
        renderCachedOrLoadedQuotes()
        ioExecutor.execute {
            val futures = watch.map { symbol ->
                stockExecutor.submit<Pair<String, Result<FinanceQuote>>> {
                    symbol to runCatching { FinanceData.fetchFinnhubQuote(symbol, key) }
                }
            }
            val results = futures.mapIndexed { idx, f ->
                runCatching { f.get(15, TimeUnit.SECONDS) }
                    .getOrElse { err -> watch[idx] to Result.failure(err) }
            }
            val okCount = results.count { it.second.isSuccess }
            val firstFail = results.firstOrNull { it.second.isFailure }?.second?.exceptionOrNull()
            if (okCount > 0) {
                AppDiagnostics.recordSuccess(applicationContext, "Piyasa", "Finnhub Hisse", 200, okCount)
            } else if (firstFail != null) {
                AppDiagnostics.recordError(
                    applicationContext,
                    "Piyasa",
                    "Finnhub Hisse",
                    null,
                    firstFail.message ?: firstFail.javaClass.simpleName
                )
            }
            runOnUiThread {
                if (requestId == stocksRequestId) stocksInFlight = false
                if (isFinishing || isDestroyed || requestId != stocksRequestId) return@runOnUiThread
                stockRows.removeAllViews()
                results.forEach { (symbol, result) ->
                    result.onSuccess { quote ->
                        latestQuotes[symbol] = quote
                        saveQuoteCache(quote)
                        stockRows.addView(quoteRow(quote), margins(bottom = 7))
                    }.onFailure { error ->
                        val cached = readQuoteCache(symbol)
                        if (cached != null) {
                            latestQuotes[symbol] = cached
                            stockRows.addView(quoteRow(cached), margins(bottom = 7))
                        } else {
                            stockRows.addView(errorQuoteRow(symbol, safeError(error)), margins(bottom = 7))
                        }
                    }
                }
            }
        }
    }

    private fun quoteCacheKey(symbol: String): String =
        QUOTE_CACHE_PREFIX + symbol.uppercase(Locale.ROOT)

    private fun saveQuoteCache(quote: FinanceQuote) {
        val json = JSONObject()
            .put("symbol", quote.symbol)
            .put("current", quote.current)
            .put("change", quote.change)
            .put("changePercent", quote.changePercent)
            .put("previousClose", quote.previousClose)
            .put("timestampSeconds", quote.timestampSeconds)
        prefs.edit().putString(quoteCacheKey(quote.symbol), json.toString()).apply()
    }

    private fun readQuoteCache(symbol: String): FinanceQuote? = runCatching {
        val raw = prefs.getString(quoteCacheKey(symbol), null) ?: return null
        val json = JSONObject(raw)
        val current = json.optDouble("current", Double.NaN)
        if (!current.isFinite() || current <= 0.0) return null
        FinanceQuote(
            symbol = json.optString("symbol", symbol),
            current = current,
            change = json.optDouble("change", Double.NaN).takeIf { it.isFinite() },
            changePercent = json.optDouble("changePercent", Double.NaN).takeIf { it.isFinite() },
            previousClose = json.optDouble("previousClose", Double.NaN).takeIf { it.isFinite() && it > 0.0 },
            timestampSeconds = json.optLong("timestampSeconds", 0L),
            stale = true
        )
    }.getOrNull()

    private fun watchOnlyRow(symbol: String): View {
        val row = Ui.row(this).apply {
            background = Ui.rounded(Pal.CARD2, Pal.LINE, dp(14).toFloat())
            setPadding(dp(12), dp(6), dp(6), dp(6))
        }
        row.addView(Ui.text(this, symbol, 14f, Pal.TEXT, true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Ui.iconBtn(this, "trash", "Sil", 48, 20, Pal.MUTED) { removeWatch(symbol) })
        return row
    }

    private fun quoteRow(quote: FinanceQuote): LinearLayout {
        val up = (quote.changePercent ?: 0.0) >= 0.0
        val stripTone = if (up) tokens.green else tokens.red
        val (outer, card) = CareerUiComponents.accentStripCard(this, stripTone, Tok.R_CARD)

        val top = Ui.row(this)
        val labels = Ui.column(this)
        labels.addView(Ui.text(this, quote.symbol, 15f, Pal.TEXT, true))
        val changeText = quote.changePercent?.let { "%+.2f%%".format(Locale.US, it) } ?: "--"
        labels.addView(Ui.text(
            this,
            "${formatPriceOrDash(quote.current)} · $changeText",
            15f, if (up) Pal.GREEN else Pal.RED, true
        ))
        labels.addView(
            Ui.text(
                this,
                "Finnhub · " + quoteTimeLabel(quote.timestampSeconds, quote.stale),
                11f,
                if (quoteIsStale(quote.timestampSeconds, quote.stale)) Pal.AMBER else Pal.MUTED
            )
        )
        top.addView(labels, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
        top.addView(
            Ui.iconBtn(this, "bell", "${quote.symbol} için fiyat alarmı ekle", 48, 20, Pal.ACCENT_TEXT) {
                chooseAlert(quote.symbol, quote.symbol)
            },
            LinearLayout.LayoutParams(dp(48), dp(48))
        )
        top.addView(Ui.iconBtn(this, "trash", "Sil", 48, 20, Pal.MUTED) { removeWatch(quote.symbol) })
        card.addView(top)
        outer.isClickable = true
        outer.setOnClickListener {
            ThemeManager.performHaptic(outer)
            showQuoteDetails(quote)
        }
        return outer
    }

    private fun errorQuoteRow(symbol: String, error: String): LinearLayout {
        val (outer, body) = CareerUiComponents.accentStripCard(this, tokens.amber, Tok.R_CARD)
        val line = Ui.row(this)
        line.addView(Ui.text(this, "$symbol\n$error", 11f, Pal.AMBER), LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(Ui.iconBtn(this, "trash", "Sil", 48, 20, Pal.MUTED) { removeWatch(symbol) })
        body.addView(line)
        return outer
    }

    private fun showQuoteDetails(quote: FinanceQuote) {
        val message = "Son fiyat: " + formatPriceOrDash(quote.current) + "\n" +
            "Günlük değişim: " + (quote.change?.let { "%+.2f".format(Locale.US, it) } ?: "--") + "\n" +
            "Değişim yüzdesi: " + (quote.changePercent?.let { "%+.2f%%".format(Locale.US, it) } ?: "--") + "\n" +
            "Önceki kapanış: " + (quote.previousClose?.let { formatPriceOrDash(it) } ?: "--") + "\n" +
            "Veri zamanı: " + quoteTimeLabel(quote.timestampSeconds, quote.stale) + "\n\n" +
            "Kaynak: Finnhub. Bu bilgi yatırım tavsiyesi değildir; fiyat gecikmeli olabilir."
        AlertDialog.Builder(this).setTitle(quote.symbol).setMessage(message)
            .setPositiveButton("Kapat", null).show()
    }

    private fun chooseAlert(key: String, title: String) {
        AlertDialog.Builder(this).setTitle("$title fiyat alarmı")
            .setItems(arrayOf("Hedefin üzerine çıkınca", "Hedefin altına düşünce")) { _, index ->
                enterAlertThreshold(key, title, if (index == 0) "above" else "below")
            }.setNegativeButton("Vazgeç", null).show()
    }

    private fun enterAlertThreshold(key: String, title: String, direction: String) {
        val isTlAsset = key.startsWith("gold:") || key.startsWith("market:")
        val unitHint = if (isTlAsset) "Hedef fiyat (TL)" else "Hedef fiyat (sembolün para birimi)"
        val input = Ui.input(this, unitHint).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle(if (direction == "above") "Üst eşik" else "Alt eşik")
            .setMessage("$title için fiyat sınırını gir. Hisse için para birimi Finnhub sembolüne bağlıdır.")
            .setView(input)
            .setPositiveButton("Alarmı kaydet") { _, _ ->
                val target = input.text.toString().trim().replace(",", ".").toDoubleOrNull()
                if (target == null || !target.isFinite() || target <= 0.0) {
                    android.widget.Toast.makeText(this, "Geçerli bir fiyat gir.", android.widget.Toast.LENGTH_LONG).show()
                } else {
                    FinanceAlerts.add(this, key, title, direction, target)
                    renderAlerts()
                    android.widget.Toast.makeText(this, "Fiyat alarmı kaydedildi.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }.setNegativeButton("İptal", null).show()
    }

    private fun renderAlerts() {
        if (!::alertRows.isInitialized) return
        alertRows.removeAllViews()
        val alerts = FinanceAlerts.read(this)
        if (alerts.length() == 0) {
            alertRows.addView(Ui.text(this, "Henüz fiyat alarmı yok.", 12f, Pal.MUTED))
            return
        }
        for (i in 0 until alerts.length()) {
            val item = alerts.optJSONObject(i) ?: continue
            val direction = if (item.optString("direction") == "above") "üzerine çıkınca" else "altına düşünce"
            val fired = item.optBoolean("fired", false)
            val keyStr = item.optString("key")
            val unit = if (keyStr.startsWith("gold:") || keyStr.startsWith("market:")) " ₺" else ""
            val title = item.optString("title")
            val targetStr = formatPriceOrDash(item.optDouble("target"))
            val row = Ui.row(this).apply {
                background = Ui.rounded(Pal.CARD2, Pal.LINE, dp(14).toFloat())
                setPadding(dp(12), dp(8), dp(6), dp(8))
            }
            val textCol = Ui.column(this)
            textCol.addView(Ui.text(this, "$title · $targetStr$unit $direction", 12f, Pal.TEXT, true))
            val pillTone = if (fired) tokens.green else tokens.accentText
            textCol.addView(
                CareerUiComponents.statusPill(
                    this,
                    if (fired) "TETİKLENDİ" else "ETKİN",
                    pillTone,
                    ColorUtils.setAlphaComponent(pillTone, if (tokens.isLight) 24 else 38),
                    ColorUtils.setAlphaComponent(pillTone, 110)
                ),
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) }
            )
            row.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
            row.addView(Ui.iconBtn(this, "trash", "Sil", 48, 20, Pal.MUTED) {
                FinanceAlerts.remove(this, item.optString("id"))
                renderAlerts()
            })
            alertRows.addView(row, margins(bottom = 6))
        }
    }

    private fun removeWatch(symbol: String) {
        val remaining = Store(this).watch().filterNot { it.equals(symbol, true) }
        prefs.edit().putString("watch", remaining.joinToString(",")).apply()
        latestQuotes.remove(symbol)
        refreshStocks()
    }

    private fun sourceLabel(source: String): String = when (source.lowercase(Locale.ROOT)) {
        "tcmb" -> "TCMB"
        "truncgil" -> "Truncgil"
        "belirtilmedi" -> "--"
        else -> source.uppercase(Locale("tr", "TR"))
    }

    private fun notificationsEnabledForApp(): Boolean {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }

    private fun openAppNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }
        runCatching { startActivity(intent) }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }

    private fun quoteIsStale(seconds: Long, forcedStale: Boolean = false): Boolean {
        if (forcedStale || seconds <= 0L) return true
        val age = System.currentTimeMillis() - seconds * 1000L
        return age > TimeUnit.HOURS.toMillis(24) || age < -TimeUnit.MINUTES.toMillis(5)
    }

    private fun quoteTimeLabel(seconds: Long, forcedStale: Boolean = false): String {
        if (seconds <= 0L) return "Veri zamanı sağlayıcı tarafından verilmedi"
        val time = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))
            .format(Date(seconds * 1000L))
        return if (quoteIsStale(seconds, forcedStale)) "Eski / önbellek verisi · $time" else "Veri zamanı · $time"
    }

    private fun formatIso(value: String): String {
        val clean = value.trim()
        if (clean.isBlank()) return ""
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd"
        )
        val parsed = patterns.firstNotNullOfOrNull { pattern ->
            runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                    isLenient = false
                }.parse(clean)
            }.getOrNull()
        } ?: return clean
        return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).format(parsed)
    }

    private fun formatPriceOrDash(value: Double): String =
        if (!value.isFinite() || value <= 0.0) "--" else formatTry(value)

    private fun formatTry(value: Double): String =
        DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale("tr", "TR"))).format(value)

    private fun safeError(error: Throwable): String =
        (error.message ?: "Bilinmeyen bağlantı hatası").take(180)

    private fun panel(): LinearLayout = Ui.column(this).apply {
        background = Ui.cardBg(this@FinanceActivity, Tok.R_CARD)
        elevation = dp(2).toFloat()
        setPadding(dp(15), dp(13), dp(15), dp(13))
    }

    private fun margins(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, -2).apply {
            if (top > 0) topMargin = dp(top)
            if (bottom > 0) bottomMargin = dp(bottom)
        }

    private fun dp(value: Int): Int = Ui.dp(this, value)
}

object FinanceAlerts {
    private const val KEY = "finance_alerts"
    private const val WORK_NAME = "aries-finance-price-alerts"
    private const val CHANNEL_ID = "aries_finance_alerts"

    fun read(context: Context): JSONArray = try {
        JSONArray(context.getSharedPreferences("j", Context.MODE_PRIVATE).getString(KEY, "[]"))
    } catch (_: Exception) { JSONArray() }

    fun add(context: Context, key: String, title: String, direction: String, target: Double) {
        val prefs = context.getSharedPreferences("j", Context.MODE_PRIVATE)
        val items = read(context)
        items.put(JSONObject().put("id", UUID.randomUUID().toString())
            .put("key", key).put("title", title.take(100))
            .put("direction", if (direction == "above") "above" else "below")
            .put("target", target).put("fired", false))
        prefs.edit().putString(KEY, items.toString()).apply()
        schedule(context)
    }

    fun remove(context: Context, id: String) {
        val old = read(context)
        val next = JSONArray()
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optString("id") != id) next.put(item)
        }
        context.getSharedPreferences("j", Context.MODE_PRIVATE).edit().putString(KEY, next.toString()).apply()
        if (next.length() == 0) WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    private fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<FinanceAlertWorker>(1, TimeUnit.HOURS)
            .setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request
        )
    }

    fun notify(context: Context, id: Int, title: String, message: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Aries fiyat alarmları", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL_ID)
        else @Suppress("DEPRECATION") Notification.Builder(context)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title)
            .setContentText(message).setStyle(Notification.BigTextStyle().bigText(message)).setAutoCancel(true)
        manager.notify(id, builder.build())
    }
}

class FinanceAlertWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val alerts = FinanceAlerts.read(applicationContext)
        if (alerts.length() == 0) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            applicationContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val activeAlerts = (0 until alerts.length())
            .mapNotNull { alerts.optJSONObject(it) }
            .filter { !it.optBoolean("fired", false) }
        if (activeAlerts.isEmpty()) return Result.success()

        val needsMarket = activeAlerts.any {
            val k = it.optString("key")
            k.startsWith("gold:") || k.startsWith("market:")
        }
        val marketResult = if (needsMarket) runCatching { FinanceData.fetchTurkishMarket() } else null
        val market = marketResult?.getOrNull()
        val token = FinanceKeyStore.read(applicationContext)
        var changed = false
        var anyNetworkFailure = marketResult?.isFailure == true
        for (item in activeAlerts) {
            val key = item.optString("key")
            val price: Double?
            val fresh: Boolean
            val isTlAsset = key.startsWith("gold:") || key.startsWith("market:")
            if (isTlAsset) {
                val assetId = key.removePrefix("gold:").removePrefix("market:")
                val point = market?.prices?.firstOrNull { it.id == assetId }
                price = point?.bid
                fresh = point != null && !point.stale
            } else {
                if (token.isBlank()) continue
                val quoteResult = runCatching { FinanceData.fetchFinnhubQuote(key, token) }
                if (quoteResult.isFailure) anyNetworkFailure = true
                val quote = quoteResult.getOrNull()
                price = quote?.current
                val age = if (quote != null && quote.timestampSeconds > 0L) {
                    System.currentTimeMillis() - (quote.timestampSeconds * 1000L)
                } else Long.MAX_VALUE
                fresh = quote != null && age in 0..TimeUnit.HOURS.toMillis(24)
            }
            if (price == null || !fresh) continue
            val target = item.optDouble("target", Double.NaN)
            if (!target.isFinite() || target <= 0.0) continue
            val hit = if (item.optString("direction") == "above") price >= target else price <= target
            if (!hit) continue
            val title = item.optString("title", key)
            val value = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale("tr", "TR"))).format(price)
            val notifId = ((item.optString("id", key).hashCode() and 0x00FFFFFF) + 75_000)
            FinanceAlerts.notify(
                applicationContext, notifId, "Aries · Fiyat alarmı",
                title + " hedef fiyatına ulaştı. Son alınan fiyat: " + value +
                    (if (isTlAsset) " TL." else " (sembolün işlem para biriminde).") +
                    " Kaynak güncelliğini ve veri saatini kontrol et."
            )
            item.put("fired", true)
            changed = true
        }
        if (changed) prefs.edit().putString("finance_alerts", alerts.toString()).apply()
        return if (!changed && anyNetworkFailure && runAttemptCount < 3) Result.retry() else Result.success()
    }
}
