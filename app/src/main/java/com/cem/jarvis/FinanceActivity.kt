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
private const val MARKET_CACHE_TS_PREF = "finance_market_updated_at_ms"
private const val BIST_CACHE_PREF = "finance_bist_cache_v1"
private const val BIST_CACHE_TS_PREF = "finance_bist_updated_at_ms"
private const val STOCKS_CACHE_TS_PREF = "finance_stocks_updated_at_ms"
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
    private lateinit var bistInput: EditText
    private lateinit var bistStatus: TextView
    private lateinit var bistRows: LinearLayout
    private lateinit var bistFilterHost: LinearLayout
    private var latestMarket: TurkishMarketSnapshot? = null
    private var latestMarketSuffix: String = ""
    private var marketUpdatedAtMs: Long = 0L
    private var bistUpdatedAtMs: Long = 0L
    private var stocksUpdatedAtMs: Long = 0L
    private var marketFilter: Int = 0
    private var bistFilter: Int = 0 // 0=Tümü, 1=Favoriler
    private val latestQuotes = mutableMapOf<String, FinanceQuote>()
    private val latestBist = mutableMapOf<String, BistStockData>()
    private val ioExecutor: ExecutorService = Executors.newFixedThreadPool(4)
    private val stockExecutor: ExecutorService = Executors.newFixedThreadPool(4)
    private val uiHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var symbolDebounceRunnable: Runnable? = null
    private var marketInFlight = false
    private var bistInFlight = false
    private var stocksInFlight = false
    private var marketRequestId = 0
    private var bistRequestId = 0
    private var symbolSearchRequestId = 0
    private var stocksRequestId = 0
    private var lastAppliedThemeSig = ""
    private var lastKnownFinnhubKeyPresent = false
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
        restorePersistedCaches()
        setContentView(buildScreen())
        renderInitialCaches()
        refreshIfNeeded()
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
            refreshIfNeeded()
        }
    }

    override fun onPause() {
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ThemeManager.reload(this)
    }

    override fun onDestroy() {
        symbolDebounceRunnable?.let { uiHandler.removeCallbacks(it) }
        uiHandler.removeCallbacksAndMessages(null)
        ThemeManager.removeListener(themeListener)
        marketInFlight = false
        bistInFlight = false
        stocksInFlight = false
        marketRequestId++
        bistRequestId++
        symbolSearchRequestId++
        stocksRequestId++
        ioExecutor.shutdownNow()
        stockExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun restorePersistedCaches() {
        marketUpdatedAtMs = prefs.getLong(MARKET_CACHE_TS_PREF, 0L)
        if (latestMarket == null) {
            val cachedJson = prefs.getString(MARKET_CACHE_PREF, null).orEmpty()
            if (cachedJson.isNotBlank()) {
                val cached = runCatching {
                    FinanceData.asOfflineSnapshot(FinanceData.parseTurkishMarket(cachedJson))
                }.getOrNull()
                if (cached != null) {
                    latestMarket = cached
                    latestMarketSuffix = " · ÖNBELLEK"
                }
            }
        }
        bistUpdatedAtMs = prefs.getLong(BIST_CACHE_TS_PREF, 0L)
        if (latestBist.isEmpty()) {
            val bistJson = prefs.getString(BIST_CACHE_PREF, null).orEmpty()
            if (bistJson.isNotBlank()) {
                val parsed = FinanceData.parseBistMapFromJson(bistJson)
                if (parsed.isNotEmpty()) {
                    latestBist.putAll(parsed)
                }
            }
        }
        stocksUpdatedAtMs = prefs.getLong(STOCKS_CACHE_TS_PREF, 0L)
    }

    private fun renderInitialCaches() {
        val snapshot = latestMarket
        if (snapshot != null && ::marketRows.isInitialized) {
            renderMarket(snapshot, latestMarketSuffix)
        }
        if (::bistRows.isInitialized) {
            if (latestBist.isNotEmpty() && ::bistStatus.isInitialized) {
                val clock = ConditionalHttpCache.formatUpdatedClock(bistUpdatedAtMs)
                bistStatus.text = "Önbellek · Yahoo Finance · Son güncelleme: $clock"
                bistStatus.setTextColor(tokens.muted)
            }
            renderBistRows()
        }
        if (::stockRows.isInitialized) {
            updateStockVisibility()
            renderCachedOrLoadedQuotes()
        }
        if (::alertRows.isInitialized) {
            renderAlerts()
        }
    }

    private fun refreshIfNeeded() {
        val marketStale = latestMarket == null || ConditionalHttpCache.isStaleOrMissing(marketUpdatedAtMs)
        if (marketStale && ::marketRows.isInitialized) {
            refreshMarket()
        }
        val watchBist = Store(this).bistWatch().distinct()
        val bistMissing = latestBist.isEmpty() || watchBist.any { it !in latestBist }
        val bistStale = bistMissing || ConditionalHttpCache.isStaleOrMissing(bistUpdatedAtMs)
        if (bistStale && ::bistRows.isInitialized) {
            refreshBist()
        }
        updateStockVisibility()
        if (FinanceKeyStore.hasKey(this) && ::stockRows.isInitialized) {
            val watchStocks = Store(this).watch().distinct()
            val stocksMissing = watchStocks.any { it !in latestQuotes && readQuoteCache(it) == null }
            if (stocksMissing || ConditionalHttpCache.isStaleOrMissing(stocksUpdatedAtMs)) {
                refreshStocks()
            }
        }
        if (::alertRows.isInitialized) renderAlerts()
    }

    private fun applyThemeLive() {
        lastAppliedThemeSig = themeSignature()
        val symbolDraft = if (::symbolInput.isInitialized) symbolInput.text.toString() else ""
        val bistDraft = if (::bistInput.isInitialized) bistInput.text.toString() else ""
        ThemeManager.syncSystemBars(window)
        setContentView(buildScreen())
        if (symbolDraft.isNotEmpty() && ::symbolInput.isInitialized) symbolInput.setText(symbolDraft)
        if (bistDraft.isNotEmpty() && ::bistInput.isInitialized) bistInput.setText(bistDraft)
        val snapshot = latestMarket
        if (snapshot != null) {
            renderMarket(snapshot, latestMarketSuffix)
        }
        renderBistRows()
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

        content.addView(Ui.section(this, "Borsa İstanbul (BIST)"))
        val bistCard = panel()
        bistFilterHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        renderBistFilter()
        bistCard.addView(bistFilterHost, margins(bottom = 8))

        bistStatus = Ui.text(this, "15 dk gecikmeli · Yahoo Finance · Anahtar gerektirmez", 12f, Pal.MUTED)
        bistCard.addView(bistStatus)

        val bistAddRow = Ui.row(this).apply { setPadding(0, dp(8), 0, dp(8)) }
        bistInput = Ui.input(this, "BIST kodu ekle (örn. THYAO, SISE)").apply {
            setSingleLine(true)
        }
        bistAddRow.addView(bistInput, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        bistAddRow.addView(Ui.primary(this, "Ekle") {
            val raw = bistInput.text.toString().trim()
            val added = Store(this).addBistWatch(raw)
            if (added.isBlank()) {
                bistInput.error = "Geçerli bir BIST kodu gir."
            } else {
                bistInput.text.clear()
                bistFilter = 0
                renderBistFilter()
                refreshBist()
            }
        })
        bistCard.addView(bistAddRow)

        bistRows = Ui.column(this).apply { setPadding(0, dp(4), 0, 0) }
        bistCard.addView(bistRows)
        bistCard.addView(Ui.button(this, "BIST fiyatlarını yenile") { refreshBist() }, margins(8))
        content.addView(bistCard, margins(bottom = 12))

        val stockSection = Ui.section(this, "Küresel hisse izleme (Finnhub)")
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
                    symbolDebounceRunnable?.let { uiHandler.removeCallbacks(it) }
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
                    uiHandler.postDelayed(runnable, 420L)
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
            "Arama sonucunda Finnhub'ın verdiği tam sembolü ekle.",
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
            "Kaydettiğin eşikler ağ bağlantısı olduğunda 30 dakikada bir kontrol edilir. Kaynak verisi eskiyse alarm üretilmez.",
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
            "Kaynaklar: Döviz — TCMB XML / Truncgil / Frankfurter; Altın — Truncgil v4; BIST — Yahoo Finance (15 dk gecikmeli); Küresel Hisse — Finnhub.",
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

    private fun renderBistFilter() {
        if (!::bistFilterHost.isInitialized) return
        bistFilterHost.removeAllViews()
        bistFilterHost.addView(
            CareerUiComponents.segmentedControl(
                this,
                listOf("Tümü", "Favoriler"),
                bistFilter
            ) { next ->
                bistFilter = next
                renderBistFilter()
                renderBistRows()
            }
        )
    }

    private fun updateStockVisibility() {
        val show = FinanceKeyStore.hasKey(this)
        stockSectionHeader?.visibility = if (show) View.VISIBLE else View.GONE
        stockCardPanel?.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun refreshAll() {
        if (::marketRows.isInitialized) refreshMarket()
        if (::bistRows.isInitialized) refreshBist()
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
                "Yatırım tavsiyesi değildir. Döviz kurları birincil olarak TCMB XML akışından (yedek olarak Truncgil v4 ve Frankfurter), altın göstergeleri Truncgil v4 akışından, BIST 100 ve BIST hisseleri Yahoo Finance (15 dk gecikmeli, anahtarsız), küresel hisseler ise Ayarlar > API Anahtarları bölümündeki Finnhub API anahtarıyla alınır. İşlem öncesi banka, kuyumcu veya aracı kurum ekranından doğrula.",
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
                val snapshot = FinanceData.fetchTurkishMarket(applicationContext)
                val payload = FinanceData.serializeSnapshotToCacheJson(snapshot)
                snapshot to payload
            }
            runOnUiThread {
                if (requestId == marketRequestId) marketInFlight = false
                if (isFinishing || isDestroyed || requestId != marketRequestId) return@runOnUiThread
                result.onSuccess { (snapshot, payload) ->
                    latestMarket = snapshot
                    latestMarketSuffix = ""
                    marketUpdatedAtMs = System.currentTimeMillis()
                    prefs.edit()
                        .putString(MARKET_CACHE_PREF, payload)
                        .putLong(MARKET_CACHE_TS_PREF, marketUpdatedAtMs)
                        .apply()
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

    private fun refreshBist() {
        if (!::bistRows.isInitialized || isFinishing || isDestroyed) return
        if (bistInFlight) return
        val symbols = Store(this).bistWatch().distinct().take(16)
        if (symbols.isEmpty()) {
            renderBistRows()
            return
        }
        bistInFlight = true
        val reqId = ++bistRequestId
        if (latestBist.isEmpty()) {
            bistRows.removeAllViews()
            bistRows.addView(UiEffects.skeletonCard(this), margins(bottom = 8))
            bistRows.addView(UiEffects.skeletonCard(this))
        }
        ioExecutor.execute {
            val futures = symbols.map { sym ->
                stockExecutor.submit<Pair<String, Result<BistStockData>>> {
                    sym to runCatching { FinanceData.fetchYahooChart(sym, interval = "1d", range = "1mo") }
                }
            }
            val results = futures.mapIndexed { idx, f ->
                runCatching { f.get(18, TimeUnit.SECONDS) }
                    .getOrElse { err -> symbols[idx] to Result.failure(err) }
            }
            val okCount = results.count { it.second.isSuccess }
            val firstFail = results.firstOrNull { it.second.isFailure }?.second?.exceptionOrNull()
            if (okCount > 0) {
                AppDiagnostics.recordSuccess(applicationContext, "Piyasa", "Yahoo BIST", 200, okCount, "15 dk gecikmeli")
            } else if (firstFail != null) {
                AppDiagnostics.recordError(applicationContext, "Piyasa", "Yahoo BIST", null, firstFail.message ?: "BIST hatası")
            }
            runOnUiThread {
                if (reqId == bistRequestId) bistInFlight = false
                if (isFinishing || isDestroyed || reqId != bistRequestId) return@runOnUiThread
                for ((sym, res) in results) {
                    res.onSuccess { data -> latestBist[sym] = data }
                }
                if (okCount > 0) {
                    bistUpdatedAtMs = System.currentTimeMillis()
                    prefs.edit()
                        .putString(BIST_CACHE_PREF, FinanceData.serializeBistMapToJson(latestBist))
                        .putLong(BIST_CACHE_TS_PREF, bistUpdatedAtMs)
                        .apply()
                }
                val clock = ConditionalHttpCache.formatUpdatedClock(bistUpdatedAtMs)
                if (::bistStatus.isInitialized) {
                    bistStatus.text = if (okCount > 0) {
                        "15 dk gecikmeli · Yahoo Finance · ${okCount}/${symbols.size} sembol · Son güncelleme: $clock"
                    } else if (latestBist.isNotEmpty()) {
                        "Önbellek · Son güncelleme: $clock · yenileme başarısız"
                    } else {
                        "BIST verisi alınamadı: ${safeError(firstFail ?: Exception("Bağlantı hatası"))}"
                    }
                    bistStatus.setTextColor(if (okCount > 0) tokens.muted else tokens.amber)
                }
                renderBistRows()
            }
        }
    }

    private fun renderBistRows() {
        if (!::bistRows.isInitialized) return
        bistRows.removeAllViews()
        val store = Store(this)
        val favs = store.bistFavorites()
        val watch = store.bistWatch().distinct()
        val visibleSymbols = if (bistFilter == 1) watch.filter { it in favs } else watch
        if (visibleSymbols.isEmpty()) {
            bistRows.addView(
                Ui.text(
                    this,
                    if (bistFilter == 1) "Henüz favori BIST hissesi işaretlemedin." else "İzleme listen boş.",
                    12f,
                    Pal.MUTED
                )
            )
            return
        }
        val sortedSymbols = visibleSymbols.sortedWith(
            compareByDescending<String> { it == "XU100.IS" }
                .thenByDescending { it in favs }
        )
        for (sym in sortedSymbols) {
            val data = latestBist[sym]
            val isFav = sym in favs
            if (data == null) {
                val (outer, body) = CareerUiComponents.accentStripCard(this, tokens.line, Tok.R_CARD)
                val row = Ui.row(this)
                row.addView(Ui.text(this, "${sym.removeSuffix(".IS")} · ${FinanceData.bistNameFor(sym)}\nVeri bekleniyor", 12f, Pal.MUTED), LinearLayout.LayoutParams(0, -2, 1f))
                if (sym != "XU100.IS") {
                    row.addView(Ui.iconBtn(this, "trash", "Listeden çıkar", 48, 18, Pal.MUTED) {
                        store.removeBistWatch(sym)
                        latestBist.remove(sym)
                        renderBistRows()
                    })
                }
                body.addView(row)
                bistRows.addView(outer, margins(bottom = 7))
                continue
            }

            val q = data.quote
            val pct = q.changePercent
            val up = (pct ?: 0.0) >= 0.0
            val stripTone = when {
                sym == "XU100.IS" -> tokens.accent
                up -> tokens.green
                else -> tokens.red
            }
            val (outer, body) = CareerUiComponents.accentStripCard(this, stripTone, Tok.R_CARD)
            val top = Ui.row(this)

            top.addView(
                Ui.iconBtn(
                    this,
                    if (isFav) "star" else "star_outline",
                    if (isFav) "Favorilerden çıkar" else "Favorilere ekle",
                    48,
                    20,
                    if (isFav) Pal.AMBER else Pal.MUTED
                ) {
                    store.toggleBistFavorite(sym)
                    renderBistRows()
                },
                LinearLayout.LayoutParams(dp(48), dp(48))
            )

            val labels = Ui.column(this)
            val codeShort = sym.removeSuffix(".IS")
            labels.addView(Ui.text(this, codeShort, 15f, Pal.TEXT, true))
            labels.addView(Ui.text(this, data.name, 12f, Pal.MUTED).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            })
            val unitSuffix = if (sym == "XU100.IS") " puan" else " ₺"
            val pctLabel = pct?.let {
                val arrow = if (it >= 0.0) "▲" else "▼"
                "$arrow %+.2f%%".format(Locale.US, it)
            } ?: "--"
            val priceRow = Ui.row(this).apply { setPadding(0, dp(3), 0, 0) }
            priceRow.addView(
                Ui.text(this, formatPriceOrDash(q.current) + unitSuffix, 14f, Pal.TEXT, true),
                LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }
            )
            priceRow.addView(
                Ui.text(this, pctLabel, 13f, if (up) Pal.GREEN else Pal.RED, true)
            )
            labels.addView(priceRow)
            top.addView(labels, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(4); rightMargin = dp(4) })

            top.addView(
                Ui.iconBtn(this, "bell", "$codeShort için fiyat alarmı", 48, 20, Pal.ACCENT_TEXT) {
                    chooseAlert("bist:$sym", "$codeShort (${data.name})")
                },
                LinearLayout.LayoutParams(dp(48), dp(48))
            )
            if (sym != "XU100.IS") {
                top.addView(
                    Ui.iconBtn(this, "trash", "$codeShort kaldır", 48, 18, Pal.MUTED) {
                        store.removeBistWatch(sym)
                        latestBist.remove(sym)
                        renderBistRows()
                    },
                    LinearLayout.LayoutParams(dp(48), dp(48))
                )
            }
            body.addView(top)
            outer.isClickable = true
            outer.setOnClickListener {
                ThemeManager.performHaptic(outer)
                showBistChartSheet(data)
            }
            bistRows.addView(outer, margins(bottom = 7))
        }
    }

    private fun showBistChartSheet(data: BistStockData) {
        val codeShort = data.quote.symbol.removeSuffix(".IS")
        val unitSuffix = if (data.quote.symbol == "XU100.IS") " puan" else " ₺"
        data class RangeSpec(
            val label: String,
            val desc: String,
            val interval: String,
            val range: String,
            val showTime: Boolean
        )
        val ranges = listOf(
            RangeSpec("5G", "5 günlük", "1h", "5d", true),
            RangeSpec("1A", "1 aylık", "1d", "1mo", false),
            RangeSpec("3A", "3 aylık", "1d", "3mo", false),
            RangeSpec("1Y", "1 yıllık", "1wk", "1y", false)
        )
        UiEffects.showBottomSheet(this, "$codeShort · Fiyat Grafiği") { body, dlg ->
            var selectedIdx = 1
            var activeSeries = data.series1M
            var sheetAlive = true
            var chartReqSeq = 0
            val cache = mutableMapOf(1 to data.series1M)
            dlg.setOnDismissListener { sheetAlive = false }

            val headerCard = panel()
            headerCard.addView(Ui.text(this, data.name, 14f, Pal.MUTED))

            val filterHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val readout = Ui.text(
                this,
                "Son: ${formatPriceOrDash(data.quote.current)}$unitSuffix · Dokunup sürükleyerek incele",
                14f,
                Pal.TEXT,
                true
            )
            val statsRangeLine = Ui.text(this, "", 12f, Pal.MUTED)
            val chartView = BistChartView(this).apply {
                this.unitSuffix = unitSuffix
                setSeries(data.series1M, unitSuffix = unitSuffix, showTimeInAxis = false)
                val pointDateFmt = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR"))
                val pointDateTimeFmt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))
                onPointSelected = { pt ->
                    readout.text = if (pt == null) {
                        "Son: ${formatPriceOrDash(data.quote.current)}$unitSuffix"
                    } else {
                        val fmt = if (ranges[selectedIdx].showTime) pointDateTimeFmt else pointDateFmt
                        "${fmt.format(Date(pt.timestampSeconds * 1000L))} · ${formatPriceOrDash(pt.close)}$unitSuffix"
                    }
                }
            }

            fun updateRangeStats(series: List<FinanceChartPoint>, desc: String) {
                val minClose = series.minOfOrNull { it.close }
                val maxClose = series.maxOfOrNull { it.close }
                statsRangeLine.text = "$desc en düşük / yüksek: ${minClose?.let { formatPriceOrDash(it) } ?: "--"} / ${maxClose?.let { formatPriceOrDash(it) } ?: "--"}$unitSuffix"
            }

            fun applySeries(idx: Int, series: List<FinanceChartPoint>) {
                selectedIdx = idx
                activeSeries = series
                chartView.setSeries(series, unitSuffix = unitSuffix, showTimeInAxis = ranges[idx].showTime)
                readout.text = "Son: ${formatPriceOrDash(data.quote.current)}$unitSuffix · Dokunup sürükleyerek incele"
                updateRangeStats(series, ranges[idx].desc)
            }

            fun renderRangeChips() {
                filterHost.removeAllViews()
                filterHost.addView(
                    CareerUiComponents.segmentedControl(this, ranges.map { it.label }, selectedIdx) { next ->
                        if (next == selectedIdx) return@segmentedControl
                        selectedIdx = next
                        renderRangeChips()
                        val cached = cache[next]
                        if (cached != null) {
                            applySeries(next, cached)
                            return@segmentedControl
                        }
                        val spec = ranges[next]
                        val reqId = ++chartReqSeq
                        readout.text = "${spec.desc} grafik yükleniyor…"
                        ioExecutor.execute {
                            val res = runCatching {
                                FinanceData.fetchYahooChart(data.quote.symbol, interval = spec.interval, range = spec.range)
                            }
                            runOnUiThread {
                                if (!sheetAlive || isFinishing || isDestroyed || reqId != chartReqSeq) return@runOnUiThread
                                res.onSuccess { fetched ->
                                    cache[next] = fetched.series1M
                                    if (selectedIdx == next) {
                                        applySeries(next, fetched.series1M)
                                    }
                                }.onFailure {
                                    if (selectedIdx == next) {
                                        readout.text = "${spec.desc} grafik alınamadı · önceki seri gösteriliyor"
                                        chartView.setSeries(activeSeries, unitSuffix = unitSuffix, showTimeInAxis = false)
                                    }
                                }
                            }
                        }
                    }
                )
            }

            renderRangeChips()
            headerCard.addView(filterHost, margins(top = 6, bottom = 6))
            headerCard.addView(readout, margins(top = 2, bottom = 8))
            headerCard.addView(chartView, LinearLayout.LayoutParams(-1, dp(190)))
            body.addView(headerCard, margins(bottom = 10))

            val stats = panel()
            val pctText = data.quote.changePercent?.let { "%+.2f%%".format(Locale.US, it) } ?: "--"
            stats.addView(Ui.text(this, "Günlük değişim: $pctText", 13f, Pal.TEXT, true))
            stats.addView(Ui.text(this, "Önceki kapanış: ${data.quote.previousClose?.let { formatPriceOrDash(it) + unitSuffix } ?: "--"}", 12f, Pal.MUTED), margins(top = 4))
            updateRangeStats(data.series1M, ranges[1].desc)
            stats.addView(statsRangeLine, margins(top = 4))
            stats.addView(Ui.text(this, "Kaynak: Yahoo Finance (15 dk gecikmeli) · ${quoteTimeLabel(data.quote.timestampSeconds, false)}", 11f, Pal.MUTED), margins(top = 6))
            body.addView(stats, margins(bottom = 10))

            body.addView(Ui.primary(this, "$codeShort için fiyat alarmı kur") {
                dlg.dismiss()
                chooseAlert("bist:${data.quote.symbol}", "$codeShort (${data.name})")
            })
        }
    }

    private fun renderMarket(snapshot: TurkishMarketSnapshot, suffix: String = "") {
        marketRows.removeAllViews()
        val stale = snapshot.stale
        val time = formatIso(snapshot.updatedAt).ifBlank { snapshot.date.ifBlank { "--" } }
        val statusPrefix = when {
            suffix.isNotBlank() -> "Önbellek · "
            stale -> "Son iş günü kuru · "
            else -> "Güncel · "
        }
        val clock = ConditionalHttpCache.formatUpdatedClock(marketUpdatedAtMs)
        marketStatus.text = statusPrefix +
            "Son güncelleme: $clock · Zaman: $time$suffix · Kaynak: " + snapshot.sources.joinToString(", ") { sourceLabel(it) }.ifBlank { "--" }
        marketStatus.setTextColor(if (stale || suffix.isNotBlank()) tokens.amber else tokens.muted)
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
                    if (price.source.equals("tcmb", true) && !price.stale) {
                        append(" · Resmî referans")
                    } else if (price.stale) {
                        append(" · son iş günü / önbellek")
                    }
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
                if (okCount > 0) {
                    stocksUpdatedAtMs = System.currentTimeMillis()
                    prefs.edit().putLong(STOCKS_CACHE_TS_PREF, stocksUpdatedAtMs).apply()
                }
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
        val isTlAsset = key.startsWith("gold:") || key.startsWith("market:") || key.startsWith("bist:")
        val unitHint = if (isTlAsset) "Hedef fiyat (TL)" else "Hedef fiyat (sembolün para birimi)"
        val input = Ui.input(this, unitHint).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle(if (direction == "above") "Üst eşik" else "Alt eşik")
            .setMessage("$title için fiyat sınırını gir.")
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
            val unit = if (keyStr.startsWith("gold:") || keyStr.startsWith("market:") || keyStr.startsWith("bist:")) " ₺" else ""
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
        "frankfurter" -> "Frankfurter"
        "yahoo" -> "Yahoo Finance"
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
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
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

    fun ensureScheduledIfActive(context: Context) {
        val alerts = read(context)
        val hasActive = (0 until alerts.length())
            .mapNotNull { alerts.optJSONObject(it) }
            .any { !it.optBoolean("fired", false) }
        if (hasActive) schedule(context)
    }

    private fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<FinanceAlertWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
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
            val isTlAsset = key.startsWith("gold:") || key.startsWith("market:") || key.startsWith("bist:")
            if (key.startsWith("gold:") || key.startsWith("market:")) {
                val assetId = key.removePrefix("gold:").removePrefix("market:")
                val point = market?.prices?.firstOrNull { it.id == assetId }
                price = point?.bid
                fresh = point != null && !point.stale
            } else if (key.startsWith("bist:")) {
                val sym = key.removePrefix("bist:")
                val bistResult = runCatching { FinanceData.fetchYahooChart(sym, interval = "1d", range = "5d") }
                if (bistResult.isFailure) anyNetworkFailure = true
                val quote = bistResult.getOrNull()?.quote
                price = quote?.current
                fresh = quote != null && quote.current > 0.0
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
        if (anyNetworkFailure) {
            AppDiagnostics.recordError(
                applicationContext,
                "Piyasa",
                "FinanceAlertWorker",
                null,
                "Fiyat alarmı arka plan kontrolünde ağ hatası"
            )
        }
        return if (!changed && anyNetworkFailure && runAttemptCount < 3) Result.retry() else Result.success()
    }
}
