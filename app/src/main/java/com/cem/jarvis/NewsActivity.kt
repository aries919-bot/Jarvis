package com.cem.jarvis

import android.app.Activity
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class NewsActivity : Activity() {
    private val newsVerificationStore by lazy {
        CareerNewsVerificationStore(getSharedPreferences("j", MODE_PRIVATE))
    }
    private val newsVerificationUi by lazy { CareerNewsVerificationUi(this, newsVerificationStore) }

    companion object {
        const val EXTRA_NEWS_TAB = "news_tab"
        private const val PAGE_SIZE = 20
    }

    private val tokens: ThemeTokens get() = ThemeManager.current
    private lateinit var backdropView: UltraBackdropView
    private lateinit var headerRefreshBtn: FrameLayout
    private lateinit var headerRefreshSpin: ProgressBar
    private lateinit var tabHost: LinearLayout
    private lateinit var statusLabel: TextView
    private lateinit var listContainer: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var pullRefresh: PullToRefreshLayout

    private var activeTab: NewsTab = NewsTab.GENERAL
    private var selectedCategory: String = "Tümü"
    private val tabState = HashMap<NewsTab, NewsLoadResult>()
    private val visibleCounts = HashMap<NewsTab, Int>()
    private val loadingTabs = HashSet<NewsTab>()
    private var requestSeq = 0
    private var lastAppliedThemeSig = ""
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val themeListener: () -> Unit = {
        if (!isFinishing && !isDestroyed) {
            runOnUiThread {
                if (!isFinishing && !isDestroyed && themeSignature() != lastAppliedThemeSig) {
                    applyThemeLive()
                }
            }
        }
    }

    private fun themeSignature(): String =
        "${tokens.resolvedMode.id}:${tokens.accentChoice.id}:${tokens.fontScale.id}:${tokens.followSystem}"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.init(this)
        ThemeManager.syncSystemBars(window)
        ThemeManager.addListener(themeListener)
        lastAppliedThemeSig = themeSignature()
        activeTab = NewsTab.fromIndex(intent?.getIntExtra(EXTRA_NEWS_TAB, 0) ?: 0)
        setContentView(buildScreen())
        loadTab(activeTab, force = false)
    }

    override fun onResume() {
        super.onResume()
        ThemeManager.reload(this)
        ThemeManager.syncSystemBars(window)
        if (themeSignature() != lastAppliedThemeSig) {
            applyThemeLive()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ThemeManager.reload(this)
        ThemeManager.syncSystemBars(window)
        if (themeSignature() != lastAppliedThemeSig) {
            applyThemeLive()
        }
    }

    override fun onDestroy() {
        ThemeManager.removeListener(themeListener)
        requestSeq++
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun applyThemeLive() {
        lastAppliedThemeSig = themeSignature()
        ThemeManager.syncSystemBars(window)
        val scrollY = if (::scrollView.isInitialized) scrollView.scrollY else 0
        setContentView(buildScreen())
        renderActiveTab()
        if (::scrollView.isInitialized) {
            scrollView.post { scrollView.scrollTo(0, scrollY) }
        }
    }

    private lateinit var categoryHost: android.widget.HorizontalScrollView

    private fun buildScreen(): FrameLayout {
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
            addView(Ui.text(this@NewsActivity, "Haberler", 20f, Pal.TEXT, true).apply { maxLines = 1 })
            addView(Ui.text(this@NewsActivity, "TRT · NTV · BBC Türkçe · AA", 12f, Pal.MUTED).apply { maxLines = 1 })
        }
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
        header.addView(
            Ui.iconBtn(this, "info", "Haber kaynakları bilgisi", 48, 20, Pal.MUTED) { showInfoSheet() },
            LinearLayout.LayoutParams(dp(48), dp(48))
        )
        headerRefreshBtn = Ui.iconBtn(this, "refresh", "Haberleri yenile", 48, 20, Pal.ACCENT_TEXT, Pal.CARD2, Pal.LINE) {
            loadTab(activeTab, force = true)
        }
        headerRefreshSpin = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(tokens.accent)
            visibility = View.GONE
        }
        headerRefreshBtn.addView(headerRefreshSpin, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        header.addView(headerRefreshBtn, LinearLayout.LayoutParams(dp(48), dp(48)).apply { leftMargin = dp(4) })
        root.addView(header)

        tabHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        renderTabs()
        root.addView(tabHost, margins(bottom = 8))

        categoryHost = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        renderCategoryChips()
        root.addView(categoryHost, margins(bottom = 8))

        val infoStrip = Ui.row(this).apply {
            background = Ui.cardBg(this@NewsActivity, 16)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        statusLabel = Ui.text(this, "Önbellek kontrol ediliyor…", 11f, Pal.MUTED).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        infoStrip.addView(statusLabel, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(infoStrip, margins(bottom = 10))

        scrollView = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        listContainer = Ui.column(this).apply { setPadding(0, dp(2), 0, dp(24)) }
        scrollView.addView(listContainer, FrameLayout.LayoutParams(-1, -2))

        scrollView.viewTreeObserver.addOnScrollChangedListener {
            val child = scrollView.getChildAt(0) ?: return@addOnScrollChangedListener
            val remaining = child.bottom - (scrollView.height + scrollView.scrollY)
            if (remaining <= dp(180)) {
                val filtered = filteredItemsForActiveTab()
                val shown = visibleCounts[activeTab] ?: PAGE_SIZE
                if (shown < filtered.size) {
                    visibleCounts[activeTab] = minOf(shown + PAGE_SIZE, filtered.size)
                    renderActiveTab()
                }
            }
        }

        pullRefresh = PullToRefreshLayout(this, scrollView).apply {
            onRefresh = { loadTab(activeTab, force = true) }
        }
        root.addView(pullRefresh, LinearLayout.LayoutParams(-1, 0, 1f))
        shell.addView(root, FrameLayout.LayoutParams(-1, -1))
        ViewCompat.requestApplyInsets(root)
        return shell
    }

    private fun renderTabs() {
        if (!::tabHost.isInitialized) return
        tabHost.removeAllViews()
        val allTabs = NewsTab.entries
        tabHost.addView(
            CareerUiComponents.segmentedControl(
                this,
                allTabs.map { it.label },
                activeTab.index.coerceIn(0, allTabs.lastIndex)
            ) { idx ->
                val next = NewsTab.fromIndex(idx)
                if (next != activeTab) {
                    activeTab = next
                    selectedCategory = "Tümü"
                    renderTabs()
                    renderCategoryChips()
                    if (::scrollView.isInitialized) scrollView.scrollTo(0, 0)
                    loadTab(next, force = false)
                }
            }
        )
    }

    private fun renderCategoryChips() {
        if (!::categoryHost.isInitialized) return
        categoryHost.removeAllViews()
        if (activeTab != NewsTab.GENERAL) {
            categoryHost.visibility = View.GONE
            return
        }
        categoryHost.visibility = View.VISIBLE
        val row = Ui.row(this)
        val categories = listOf("Tümü", "Gündem", "Ekonomi", "KPSS & Kamu")
        for (cat in categories) {
            row.addView(
                Ui.chip(this, cat, selectedCategory == cat) {
                    if (selectedCategory != cat) {
                        selectedCategory = cat
                        renderCategoryChips()
                        renderActiveTab()
                    }
                }
            )
        }
        categoryHost.addView(row)
    }

    private fun filteredItemsForActiveTab(): List<NewsItem> {
        val items = tabState[activeTab]?.items.orEmpty()
        if (activeTab != NewsTab.GENERAL || selectedCategory == "Tümü") return items
        return items.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    private fun syncLoadingSpinner() {
        if (!::headerRefreshBtn.isInitialized || !::headerRefreshSpin.isInitialized) return
        val busy = activeTab in loadingTabs
        headerRefreshBtn.getChildAt(0)?.visibility = if (busy) View.INVISIBLE else View.VISIBLE
        headerRefreshSpin.indeterminateTintList = ColorStateList.valueOf(tokens.accent)
        headerRefreshSpin.visibility = if (busy) View.VISIBLE else View.GONE
        headerRefreshBtn.isEnabled = !busy
    }

    private fun loadTab(tab: NewsTab, force: Boolean) {
        val cached = NewsEngine.readCached(this, tab)
        if (cached.items.isNotEmpty() || tab !in tabState) {
            tabState[tab] = cached
            if (tab !in visibleCounts) visibleCounts[tab] = PAGE_SIZE
        }
        if (tab == activeTab) renderActiveTab()

        if (!force && !cached.isStaleOrOffline && cached.items.isNotEmpty()) {
            return
        }

        if (tab in loadingTabs && !force) return
        loadingTabs.add(tab)
        if (tab == activeTab) {
            syncLoadingSpinner()
            renderActiveTab()
        }

        val reqId = ++requestSeq
        ioExecutor.execute {
            val result = NewsEngine.fetchTab(applicationContext, tab, force = force)
            runOnUiThread {
                loadingTabs.remove(tab)
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (result.items.isNotEmpty() || tab !in tabState || reqId == requestSeq) {
                    tabState[tab] = result
                    if (force || (visibleCounts[tab] ?: 0) < PAGE_SIZE) {
                        visibleCounts[tab] = PAGE_SIZE
                    }
                }
                if (tab == activeTab) {
                    syncLoadingSpinner()
                    renderActiveTab()
                }
            }
        }
    }

    private var footballSchedule: FootballScheduleResult? = null
    private var loadingFootball = false

    private fun ensureFootballSchedule(force: Boolean = false) {
        val prefs = getSharedPreferences("j", MODE_PRIVATE)
        val team = FootballPreferences.getFavoriteTeam(prefs)
        if (team.isBlank()) return
        val cached = FootballPreferences.readCache(prefs)
        if (cached != null && (footballSchedule == null || !force)) {
            footballSchedule = cached
        }
        if (loadingFootball) return
        val isStale = cached == null ||
            ConditionalHttpCache.isStaleOrMissing(cached.updatedAtMs)
        if (!force && !isStale) return
        loadingFootball = true
        ioExecutor.execute {
            val res = FootballScheduleRepository.fetchSchedule(applicationContext, force = force)
            runOnUiThread {
                loadingFootball = false
                if (!isFinishing && !isDestroyed) {
                    if (res.ok || footballSchedule == null) {
                        footballSchedule = res
                    }
                    if (activeTab == NewsTab.SPORTS) renderActiveTab()
                }
            }
        }
    }

    private fun renderSportsTeamCard(): LinearLayout {
        val prefs = getSharedPreferences("j", MODE_PRIVATE)
        val team = FootballPreferences.getFavoriteTeam(prefs)
        val (outer, body) = CareerUiComponents.accentStripCard(
            this,
            if (team.isBlank()) tokens.muted else tokens.green,
            Tok.R_CARD
        )
        if (team.isBlank()) {
            body.addView(Ui.text(this, "Süper Lig Takım Takibi", 14f, Pal.TEXT, true))
            body.addView(
                Ui.text(
                    this,
                    "Ayarlar > Spor ve Futbol bölümünden tuttuğun takımı seçersen maç günü sabah bildirim alırsın.",
                    12f,
                    Pal.MUTED
                ).apply { setPadding(0, dp(3), 0, 0) }
            )
            return outer
        }

        body.addView(Ui.text(this, "TUTULAN TAKIM · $team", 11f, Pal.ACCENT_TEXT, true))
        val sched = footballSchedule
        when {
            loadingFootball && sched == null -> {
                body.addView(Ui.text(this, "Süper Lig maç programı kontrol ediliyor…", 12f, Pal.MUTED))
            }
            sched == null || !sched.ok || sched.matches.isEmpty() -> {
                body.addView(Ui.text(this, "Maç bilgisi alınamadı", 13f, Pal.AMBER, true))
                body.addView(
                    Ui.button(this, "Fikstürü yenile") { ensureFootballSchedule(force = true) },
                    LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(6) }
                )
            }
            else -> {
                val todayMatch = FootballScheduleParser.findTodaysMatchForTeam(team, sched.matches)
                val nextMatch = todayMatch ?: FootballScheduleParser.findNextMatchForTeam(team, sched.matches)
                if (todayMatch != null) {
                    body.addView(
                        Ui.text(
                            this,
                            FootballScheduleParser.formatNotificationText(team, todayMatch),
                            14f,
                            Pal.GREEN,
                            true
                        )
                    )
                } else if (nextMatch != null) {
                    val opp = nextMatch.opponentFor(team)
                    body.addView(
                        Ui.text(
                            this,
                            "Sıradaki maç: $opp · ${nextMatch.dateDdMmYyyy} ${nextMatch.timeHhMm}",
                            13f,
                            Pal.TEXT,
                            true
                        )
                    )
                } else {
                    body.addView(Ui.text(this, "Takvimde yaklaşan maç görünmüyor (${sched.sourceName}).", 12f, Pal.MUTED))
                }
                val fixtureClock = ConditionalHttpCache.formatUpdatedClock(sched.fetchedAtMs)
                body.addView(
                    Ui.text(this, "${sched.sourceName} · Son güncelleme: $fixtureClock", 11f, Pal.MUTED)
                        .apply { setPadding(0, dp(4), 0, 0) }
                )
            }
        }
        return outer
    }

    private fun renderActiveTab() {
        if (!::listContainer.isInitialized || !::statusLabel.isInitialized) return
        syncLoadingSpinner()
        listContainer.removeAllViews()
        if (activeTab == NewsTab.SPORTS) {
            ensureFootballSchedule(force = false)
            listContainer.addView(renderSportsTeamCard(), margins(bottom = 10))
        }

        val state = tabState[activeTab]
        val isLoading = activeTab in loadingTabs
        val allItems = state?.items.orEmpty()
        val items = filteredItemsForActiveTab()

        val updatedClock = ConditionalHttpCache.formatUpdatedClock(state?.updatedAtMs ?: 0L)
        statusLabel.text = when {
            isLoading && allItems.isEmpty() -> "RSS kaynakları kontrol ediliyor…"
            state != null && state.isStaleOrOffline && allItems.isNotEmpty() ->
                "Önbellek · Son güncelleme: $updatedClock"
            allItems.isNotEmpty() ->
                "${items.size} haber · Son güncelleme: $updatedClock"
            state?.errorMessage != null -> state.errorMessage
            else -> "Henüz haber verisi yok"
        }
        statusLabel.setTextColor(
            if (state?.isStaleOrOffline == true) tokens.amber else tokens.muted
        )

        if (isLoading && allItems.isEmpty()) {
            repeat(4) { idx ->
                listContainer.addView(UiEffects.skeletonCard(this), margins(bottom = if (idx < 3) 8 else 0))
            }
            return
        }

        if (items.isEmpty()) {
            val hasError = !state?.errorMessage.isNullOrBlank() && allItems.isEmpty()
            listContainer.addView(
                CareerUiComponents.stateCard(
                    ctx = this,
                    iconName = if (hasError) "info" else "career_news",
                    title = if (hasError) "Haberler yüklenemedi" else "Bu kategoride haber yok",
                    message = if (allItems.isNotEmpty() && selectedCategory != "Tümü") {
                        "\"$selectedCategory\" kategorisinde güncel kayıt bulunamadı. Tümü sekmesine dönebilirsin."
                    } else {
                        state?.errorMessage ?: "Güncel başlıkları getirmek için yenileme düğmesine dokun."
                    },
                    toneColor = if (hasError) tokens.amber else tokens.accent,
                    primaryLabel = if (allItems.isNotEmpty() && selectedCategory != "Tümü") "Tümünü göster" else "Tekrar dene",
                    onPrimary = {
                        if (allItems.isNotEmpty() && selectedCategory != "Tümü") {
                            selectedCategory = "Tümü"
                            renderCategoryChips()
                            renderActiveTab()
                        } else {
                            loadTab(activeTab, force = true)
                        }
                    }
                ),
                margins(top = 4)
            )
            return
        }

        val limit = (visibleCounts[activeTab] ?: PAGE_SIZE).coerceAtMost(items.size)
        val shownItems = items.take(limit)

        for (item in shownItems) {
            listContainer.addView(newsCard(item), margins(bottom = 8))
        }

        if (limit < items.size) {
            val remaining = items.size - limit
            listContainer.addView(
                Ui.button(this, "Daha fazla yükle ($remaining kaldı)") {
                    visibleCounts[activeTab] = minOf(limit + PAGE_SIZE, items.size)
                    renderActiveTab()
                },
                margins(top = 4, bottom = 12)
            )
        }
    }

    private fun newsCard(item: NewsItem): LinearLayout {
        val stripTone = when {
            activeTab == NewsTab.CAREER || item.category == "KPSS & Kamu" -> tokens.accent
            activeTab == NewsTab.SPORTS || item.category == "Futbol" || item.category == "Spor" -> tokens.green
            item.category == "Ekonomi" -> tokens.green
            else -> tokens.blue
        }
        val (outer, body) = CareerUiComponents.accentStripCard(this, stripTone, Tok.R_CARD)

        if (item.category.isNotBlank()) {
            val catHex = when (item.category) {
                "Ekonomi", "Futbol", "Spor" -> Pal.GREEN
                "KPSS & Kamu" -> Pal.ACCENT_TEXT
                else -> Pal.BLUE
            }
            body.addView(
                Ui.badge(this, item.category, catHex),
                LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(6) }
            )
        }
        body.addView(
            Ui.text(this, item.title, 15f, Pal.TEXT, true).apply {
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
            }
        )
        body.addView(
            Ui.text(this, "${item.source} · ${item.publishedLabel}", 11f, Pal.MUTED).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(3), 0, 0)
            }
        )
        if (item.summary.isNotBlank()) {
            body.addView(
                Ui.text(this, item.summary, 12f, Pal.MUTED).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(5), 0, 0)
                }
            )
        }
        val openBtn = Ui.button(this, "Haberi aç") {
            ExternalLinks.openExternalHttpsUrl(this, item.url, "Haber bağlantısı açılamadı.")
        }
        if (activeTab == NewsTab.CAREER || item.category == "KPSS & Kamu") {
            val nowMs = System.currentTimeMillis()
            body.addView(
                newsVerificationUi.createActionButton(
                    headline = item.title,
                    publisher = item.source,
                    sourceUrl = item.url,
                    collectedAtMillis = nowMs,
                    firstSeenAtMillis = nowMs
                ),
                LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) }
            )
        }
        body.addView(openBtn, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })
        return outer
    }

    private fun showInfoSheet() {
        UiEffects.showBottomSheet(this, "Haberler · Kaynak Politikası") { body, _ ->
            val card1 = Ui.column(this).apply {
                background = Ui.cardBg(this@NewsActivity, Tok.R_CARD)
                setPadding(dp(15), dp(13), dp(15), dp(13))
            }
            card1.addView(Ui.text(this, "RSS VE RESMÎ DUYURU AKIŞI", 11f, Pal.ACCENT_TEXT, true))
            card1.addView(
                Ui.text(
                    this,
                    "Genel Haberler sekmesi TRT Haber, NTV, BBC Türkçe ve Anadolu Ajansı RSS akışlarını; İş ve Kariyer Haberleri sekmesi KPSS, ÖSYM ve İŞKUR duyurularını (son 30 gün); Spor / Futbol sekmesi doğrulanan TRT Haber Spor ve AA Spor RSS akışları ile TFF Süper Lig fikstürünü listeler.",
                    12f,
                    Pal.TEXT
                ).apply { setPadding(0, dp(4), 0, 0) }
            )
            body.addView(card1, margins(bottom = 10))

            val card2 = Ui.column(this).apply {
                background = Ui.cardBg(this@NewsActivity, Tok.R_CARD)
                setPadding(dp(15), dp(13), dp(15), dp(13))
            }
            card2.addView(Ui.text(this, "ÖNBELLEK VE İŞ İLANI AYRIMI", 11f, Pal.ACCENT_TEXT, true))
            card2.addView(
                Ui.text(
                    this,
                    "Önbellek anında açılır; 3 saatten eskiyse arka planda sessizce güncellenir. WorkManager ayrıca 6 saatte bir (günde 4 kez) arka plan taraması yapar. İş ilanı kayıtları yalnızca İş ve Kariyer ekranında tutulur.",
                    12f,
                    Pal.MUTED
                ).apply { setPadding(0, dp(4), 0, 0) }
            )
            body.addView(card2)
        }
    }

    private fun margins(top: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, -2).apply {
            if (top > 0) topMargin = dp(top)
            if (bottom > 0) bottomMargin = dp(bottom)
        }

    private fun dp(value: Int): Int = Ui.dp(this, value)
}
