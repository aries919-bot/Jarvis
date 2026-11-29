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
            addView(Ui.text(this@NewsActivity, "Genel gündem · İş ve kariyer", 12f, Pal.MUTED).apply { maxLines = 1 })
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
                val state = tabState[activeTab] ?: return@addOnScrollChangedListener
                val shown = visibleCounts[activeTab] ?: PAGE_SIZE
                if (shown < state.items.size) {
                    visibleCounts[activeTab] = minOf(shown + PAGE_SIZE, state.items.size)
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
        tabHost.addView(
            CareerUiComponents.segmentedControl(
                this,
                listOf(NewsTab.GENERAL.label, NewsTab.CAREER.label),
                activeTab.index
            ) { idx ->
                val next = NewsTab.fromIndex(idx)
                if (next != activeTab) {
                    activeTab = next
                    renderTabs()
                    if (::scrollView.isInitialized) scrollView.scrollTo(0, 0)
                    loadTab(next, force = false)
                }
            }
        )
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

    private fun renderActiveTab() {
        if (!::listContainer.isInitialized || !::statusLabel.isInitialized) return
        syncLoadingSpinner()
        listContainer.removeAllViews()

        val state = tabState[activeTab]
        val isLoading = activeTab in loadingTabs
        val items = state?.items.orEmpty()

        val updatedLabel = NewsDateParser.formatTr(state?.updatedAtMs)
        statusLabel.text = when {
            isLoading && items.isEmpty() -> "RSS kaynakları kontrol ediliyor…"
            state != null && state.isStaleOrOffline && items.isNotEmpty() ->
                "Çevrimdışı / önbellek · Son güncelleme: $updatedLabel"
            items.isNotEmpty() ->
                "${items.size} haber · Son güncelleme: $updatedLabel"
            state?.errorMessage != null -> state.errorMessage
            else -> "Henüz haber verisi yok"
        }
        statusLabel.setTextColor(
            if (state?.isStaleOrOffline == true) tokens.amber else tokens.muted
        )

        if (isLoading && items.isEmpty()) {
            repeat(4) { idx ->
                listContainer.addView(UiEffects.skeletonCard(this), margins(bottom = if (idx < 3) 8 else 0))
            }
            return
        }

        if (items.isEmpty()) {
            val hasError = !state?.errorMessage.isNullOrBlank()
            listContainer.addView(
                CareerUiComponents.stateCard(
                    ctx = this,
                    iconName = if (hasError) "info" else "career_news",
                    title = if (hasError) "Haberler yüklenemedi" else "Gösterilecek haber yok",
                    message = state?.errorMessage
                        ?: "Güncel başlıkları getirmek için yenileme düğmesine dokun.",
                    toneColor = if (hasError) tokens.amber else tokens.accent,
                    primaryLabel = "Tekrar dene",
                    onPrimary = { loadTab(activeTab, force = true) }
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
        val stripTone = if (activeTab == NewsTab.GENERAL) tokens.blue else tokens.accent
        val (outer, body) = CareerUiComponents.accentStripCard(this, stripTone, Tok.R_CARD)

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
                    "Genel Haberler sekmesi BBC Türkçe ve Google Haberler Türkiye RSS akışlarını, İş ve Kariyer Haberleri sekmesi ise KPSS, kamu personel alımı, İŞKUR, belediye, staj ve kura duyurularını listeler. Tam metin kopyalanmaz; 'Haberi aç' bağlantısı harici tarayıcıda açılır.",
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
                    "Kayıtlı önbellek en az 5 dakika korunur ve koşulsal ETag/Last-Modified başlıklarıyla yenilenir. İş ilanı kayıtları yalnızca İş ve Kariyer ekranında tutulur.",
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
