package com.cem.jarvis

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.View
import android.widget.*
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {
    companion object {
        const val EXTRA_OPEN_PAGE = "open_page"
        const val EXTRA_SETTINGS_SECTION = "settings_section"
        const val SECTION_API_KEYS = "api_keys"
        const val PAGE_HOME = 0
        const val PAGE_VOICE = 1
        const val PAGE_ASSIST = 2
        const val PAGE_FILES = 3
        const val PAGE_SETTINGS = 4
        const val PAGE_FAVORITES = 5
    }

    private lateinit var store: Store
    private var tts: TextToSpeech? = null
    private var lastSpoken = ""
    private var lastPos = 0
    private var voiceTurn = false
    private var barge: SpeechRecognizer? = null
    private var ttsReady = false
    private var pendingSay: String? = null
    private var rec: SpeechRecognizer? = null
    private var continuous = false
    private var awaitingCommand = false
    private var listeningNow = false
    private var manualSession = false // DÜZELTİLDİ
    private var thinkingView: View? = null
    private val uiHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = java.util.concurrent.Executors.newFixedThreadPool(3)
    private val stockExecutor = java.util.concurrent.Executors.newFixedThreadPool(4)
    private val tr = Locale("tr", "TR")
    private val pages = ArrayList<View>()
    private val micBtns = ArrayList<Button>()
    private val toggleBtns = HashMap<String, Button>()
    private val settingSwitches = HashMap<String, Switch>()
    private val keyFields = HashMap<String, EditText>()
    private var settingsScrollView: ScrollView? = null
    private var apiKeysSectionView: View? = null
    private var stockMissingContainer: LinearLayout? = null
    private var stockReadyContainer: LinearLayout? = null
    private val NO_NET = "İnternet yok. Bu özellik internet gerektiriyor; yerel komutlar çalışıyor."

    private val PICK_FILE_REQUEST = 1001
    private lateinit var fileListView: LinearLayout

    private val flagDefs = mapOf("heyJarvis" to false, "aiOn" to true, "histOn" to true, "memOn" to true, "yeniAcilis" to false, "bulutHafizaIzin" to false)
    private var pendingFact: String? = null
    private val flagTitles = mapOf(
        "heyJarvis" to "Hey Jarvis",
        "aiOn" to "Yapay zekâ",
        "histOn" to "Sohbet kaydı",
        "memOn" to "Hafıza",
        "yeniAcilis" to "Açılışta yeni sohbet",
        "bulutHafizaIzin" to "Bulut hafıza izni"
    )

    private val SYS = """
Adın Aries. Türkçe konuşan bir telefon asistanısın. Kullanıcının cümlesini aşağıdaki kalıplardan BİRİne çevir; kalıp uymuyorsa sohbet olarak yanıtla.
Kalıplar (command alanı):
- "<isim> whatsapp <metin>", "<isim> mesaj <metin>", "<isim> ara" (cümlede whatsapp veya mesaj geçiyorsa asla "ara" kalıbını kullanma)
- "müziği durdur", "müziği oynat", "müziği geç", "önceki şarkı", "sesi aç", "sesi kıs", "sesi <0-100> yap"
- "<şarkı adı> çal" (çal, aç, oynat, dinlet, koy, dinleyelim gibi her söylenişi bu kalıba çevir; ad yoksa "müziği oynat"; şarkı için asla "<uygulama adı> aç" yazma)
- "<uygulama>'dan <şarkı adı> çal" (spotify, youtube müzik, deezer gibi bir uygulama adı söylenirse bu kalıbı aynen kullan)
- "<başlık> yarın 15:00 takvime ekle" (takvim, toplantı, randevu; saat yoksa sohbet olarak saati sor)
- İki iş varsa "ve" ile ayır: "07:30 alarm kur ve <şarkı adı> çal"
- Komut gerçekten çalışmadan "oynatılıyor", "kuruldu" gibi sözler yazma
- "<ss>:<dd> alarm kur", "<n> dakika zamanlayıcı", "<n> dakika sonra <metin> hatırlat"
- "youtube <arama metni>", "<uygulama adı> aç"
- "saat kaç", "batarya durumu", "depolama", "görev ekle: <metin>"
- "<yer> yol tarifi", "fener aç", "fener kapat", "kamera aç"
- "<ayar adı> ayarlarını aç" (wifi, bluetooth, ekran, ses, uçak modu, konum)
- "araştır <konu>", "hesapla <ifade>"
Kural: Güncel veya değişebilen bilgi isteyen sorularda (haber, fiyat, kur, skor, hava, şu an görevde olan kişi, açılış/başvuru tarihi, yakın zamandaki olay) command'a "araştır <soru>" yaz. Tarih, bilim, coğrafya, kavram gibi yerleşik genel bilgi ("Osmanlı'yı anlat", "fotosentez nedir") için command boş kalsın, kendi bilginle konunun kendisini reply ile anlat; emin olmadığın ayrıntıyı uydurma. Sohbet, fikir, yaratıcı yazı veya genel mantık için de reply ile doğrudan cevap ver. Bir işlemi yaptığını asla söyleme; kalıp yoksa "Bunu yapamıyorum." de.
Yanıtı yalnızca şu JSON olarak ver: {"command":"...","reply":"..."}
Kalıpla yapılabilen bir istek varsa command'ı doldur, reply'ı boş bırak. Aksi halde command boş olsun, reply kısa ve doğal Türkçe bir cevap olsun (en fazla 3 cümle). Yıldız, başlık gibi biçimlendirme kullanma; cevap sesli okunacak. Sıcak ve samimi ol.
""".trimIndent()

    private val ABOUT = """
Aries telefonda çalışır. Sohbetler telefonda, hafıza hem telefonda hem Aries Bulut'ta saklanır. Hafıza komutları: hatırla: x (sormadan kaydeder), notlarım, notlarda ara: x, unut: x, unut hepsi, profilim: x. Kart, şifre, kimlik kaydedilmez. gizli: ile başlayan mesaj buluta kaydedilmez.
İnternetsiz: saat, tarih, batarya, depolama, alarm, zamanlayıcı, hatırlatmalar, takvim etkinliği, arama (onaylı), WhatsApp ve SMS taslağı, müzik ve ses, uygulama açma, ayar sayfaları, fener, kamera, hesap makinesi, yol tarifi, görevler, hafıza, dosya yönetimi.
İnternetle: yapay zekâ sohbeti, internet araştırması (kaynaklı), çeviri, haber, borsa.
Film ve Dizi verileri: Bu ürün TMDB API'sini kullanır ancak TMDB tarafından onaylanmamış veya sertifikalandırılmıştır.
Not: MIUI pil optimizasyonu nedeniyle uygulama tam kapalıyken 'Hey Jarvis' uykudan uyandırması işletim sistemi tarafından kısıtlanmıştır.
""".trimIndent()

    private var currentPageIdx = 0
    private var lastAppliedThemeSig = ""
    private val themeListener: () -> Unit = {
        runUiAlive {
            val sig = themeSignature()
            if (sig != lastAppliedThemeSig) applyThemeLive()
        }
    }

    private fun themeSignature(): String {
        val t = ThemeManager.current
        return "${t.resolvedMode.id}:${t.accentChoice.id}:${t.fontScale.id}:${t.followSystem}"
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ThemeManager.init(this)
        ioExecutor.execute { com.cem.jarvis.media.TmdbAuth.refresh(applicationContext) }
        ThemeManager.syncSystemBars(window)

        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            val crash = sanitizeCrashStackTrace(android.util.Log.getStackTraceString(e))
            @Suppress("ApplySharedPref")
            getSharedPreferences("j", MODE_PRIVATE).edit()
                .putString("crash", crash.take(2000)).commit()
            android.os.Process.killProcess(android.os.Process.myPid())
        }
        val crash = getSharedPreferences("j", MODE_PRIVATE).getString("crash", null)
        if (crash != null) {
            showCrash(crash)
            return
        }

        store = Store(this)
        ioExecutor.execute { runCatching { ConditionalHttpCache.purgeLegacyBodies(store.prefs) } }
        ThemeManager.addListener(themeListener)
        buildUi()
        lastAppliedThemeSig = themeSignature()
        val currentConv = store.current()
        val startupConv = if (store.flag("yeniAcilis", false) && currentConv.msgs.isNotEmpty()) {
            store.newConv().also { store.setCurrent(it) }
        } else currentConv
        renderConv(startupConv)
        val requestedPage = intent?.getIntExtra(EXTRA_OPEN_PAGE, PAGE_HOME)?.coerceIn(0, pages.lastIndex) ?: PAGE_HOME
        val requestedSection = intent?.getStringExtra(EXTRA_SETTINGS_SECTION)
        showPage(requestedPage)
        if (requestedPage == PAGE_SETTINGS && requestedSection == SECTION_API_KEYS) {
            scrollSettingsToApiKeys()
        }
        setOrb(0)

        tts = TextToSpeech(this) { status -> onTtsInit(status) }
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(perms.toTypedArray(), 1)

        AriesNotifService.gizliSay = { t -> runOnUiThread { sayGizli(t) } }
        refreshStatus()
        ioExecutor.execute { Reminders.restoreAll(applicationContext) }
        NewsSyncScheduler.schedule(applicationContext)
        FinanceAlerts.ensureScheduledIfActive(applicationContext)
        FootballMatchScheduler.scheduleIfSelected(applicationContext)
        CareerMonitorScheduler.scheduleIfEnabled(applicationContext)
        if (requestedPage == PAGE_HOME) sayGizli(greeting())
    }

    override fun onResume() {
        super.onResume()
        try { if (AriesNotifService.instance == null) android.service.notification.NotificationListenerService.requestRebind(android.content.ComponentName(this, AriesNotifService::class.java)) } catch (e: Exception) {}
        if (!::store.isInitialized) return
        ThemeManager.reload(this)
        ThemeManager.syncSystemBars(window)
        refreshStatus()
        refreshTasks()
        refreshReminders()
        refreshAssistStockSection()
        if (store.flag("heyJarvis", false) && hasMic()) listen()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::store.isInitialized) {
            ThemeManager.reload(this)
            ThemeManager.syncSystemBars(window)
        }
    }

    override fun onPause() {
        super.onPause()
        rec?.cancel()
        uiHandler.removeCallbacksAndMessages(null)
        stopBarge()
        listeningNow = false
        setMicUi(false)
        setOrb(0)
        keepScreen(false)
    }

    override fun onDestroy() {
        ThemeManager.removeListener(themeListener)
        uiHandler.removeCallbacksAndMessages(null)
        ioExecutor.shutdownNow()
        stockExecutor.shutdownNow()
        rec?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (chatOpen && kbOpen()) { hideKeyboard(); return }
        if (::sidePanel.isInitialized && sidePanel.visibility == View.VISIBLE) {
            closeSide()
            return
        }
        if (chatOpen && pages.isNotEmpty() && pages[0].visibility == View.VISIBLE) {
            closeChat()
            return
        }
        if (pages.isNotEmpty() && pages[0].visibility != View.VISIBLE) {
            showPage(0)
            return
        }
        super.onBackPressed()
    }

    private fun sanitizeCrashStackTrace(stackTrace: String): String {
        return CrashTraceSanitizer.sanitizeCrashStackTrace(stackTrace)
    }

    private inline fun runUiAlive(crossinline block: () -> Unit) {
        if (isFinishing || isDestroyed) return
        runOnUiThread {
            if (!isFinishing && !isDestroyed) block()
        }
    }

    private fun showCrash(msg: String) {
        getSharedPreferences("j", MODE_PRIVATE).edit().remove("crash").apply()
        val sv = ScrollView(this)
        sv.setBackgroundColor(Color.BLACK)
        val tv = TextView(this)
        tv.text = msg
        tv.textSize = 12f
        tv.setTextColor(Color.WHITE)
        tv.setPadding(30, 80, 30, 30)
        tv.setTextIsSelectable(true)
        sv.addView(tv)
        setContentView(sv)
    }

    private lateinit var holo: HoloView
    private lateinit var wave: WaveView
    private lateinit var holoV: HoloView
    private lateinit var waveV: WaveView
    private lateinit var orbStatus: TextView
    private lateinit var voiceStatus: TextView
    private lateinit var clockTv: TextView
    private lateinit var dateTv: TextView
    private lateinit var chatBox: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var composer: EditText
    private lateinit var voiceText: TextView
    private lateinit var contBtn: Button
    private lateinit var wakeBtn: Button
    private lateinit var scrim: View
    private lateinit var sidePanel: LinearLayout
    private lateinit var sideList: LinearLayout
    private lateinit var backdropView: UltraBackdropView
    private lateinit var mainContentView: LinearLayout
    private lateinit var taskBox: LinearLayout
    private lateinit var factsBox: LinearLayout
    private lateinit var assistInput: EditText
    private lateinit var reminderBox: TextView
    private lateinit var deviceView: TextView
    private lateinit var newsView: TextView
    private lateinit var stockView: TextView
    private lateinit var testOut: TextView
    private lateinit var orderBtn: Button
    private lateinit var homeRoot: View
    private lateinit var homeMid: FrameLayout
    private lateinit var homeMic: FrameLayout
    private lateinit var speakBtn: FrameLayout
    private var chatOpen = false
    private var lastKb = false
    private var muted = false
    private var orbState = 0
    private val ORB_DP = 300
    private val ORB_MIN = 0.18f

    private fun applyThemeLive() {
        if (!::store.isInitialized) return
        ThemeManager.syncSystemBars(window)
        val savedPage = currentPageIdx
        val wasChat = chatOpen
        val wasSide = ::sidePanel.isInitialized && sidePanel.visibility == View.VISIBLE
        val draft = if (::composer.isInitialized) composer.text?.toString().orEmpty() else ""
        val savedTest = if (::testOut.isInitialized) testOut.text?.toString().orEmpty() else ""
        val savedNews = if (::newsView.isInitialized) newsView.text?.toString().orEmpty() else ""
        val savedStock = if (::stockView.isInitialized) stockView.text?.toString().orEmpty() else ""

        chatOpen = false
        pages.clear()
        micBtns.clear()
        toggleBtns.clear()
        settingSwitches.clear()
        keyFields.clear()

        buildUi()
        lastAppliedThemeSig = themeSignature()
        renderConv(store.current())
        showPage(savedPage)
        if (wasChat) openChat()
        if (draft.isNotEmpty() && ::composer.isInitialized) {
            composer.setText(draft)
            composer.setSelection(draft.length)
        }
        setOrb(orbState)
        if (::testOut.isInitialized && savedTest.isNotBlank()) testOut.text = savedTest
        if (::newsView.isInitialized && savedNews.isNotBlank()) newsView.text = savedNews
        if (::stockView.isInitialized && savedStock.isNotBlank()) stockView.text = savedStock
        refreshStatus()
        refreshTasks()
        refreshReminders()
        refreshDevice()
        loadInternalFileList()
        refreshToggles()
        if (wasSide) openSide()
    }

    private fun buildUi() {
        val t = ThemeManager.current
        val root = FrameLayout(this)
        root.setBackgroundColor(t.bg)
        backdropView = UltraBackdropView(this)
        root.addView(backdropView, FrameLayout.LayoutParams(-1, -1))

        mainContentView = Ui.column(this)
        mainContentView.setPadding(dp(18), dp(16), dp(18), dp(10))
        val frame = FrameLayout(this)
        pages.add(buildHome())
        pages.add(buildVoice())
        pages.add(buildAssist())
        pages.add(buildFilesPage())
        pages.add(buildSettings())
        pages.add(buildFavoritesPage())
        for (p in pages) frame.addView(p, FrameLayout.LayoutParams(-1, -1))
        mainContentView.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(mainContentView, FrameLayout.LayoutParams(-1, -1))

        scrim = View(this)
        scrim.setBackgroundColor(t.scrim)
        scrim.visibility = View.GONE
        scrim.setOnClickListener { closeSide() }
        root.addView(scrim, FrameLayout.LayoutParams(-1, -1))

        sidePanel = buildSidebar()
        sidePanel.visibility = View.GONE
        val w = minOf((resources.displayMetrics.widthPixels * 0.82f).toInt(), dp(340))
        root.addView(sidePanel, FrameLayout.LayoutParams(w, -1))
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            mainContentView.setPadding(
                dp(18) + bars.left,
                maxOf(dp(12), bars.top + dp(8)),
                dp(18) + bars.right,
                maxOf(dp(10), maxOf(bars.bottom, ime.bottom) + dp(8))
            )
            sidePanel.setPadding(
                dp(18) + bars.left,
                maxOf(dp(16), bars.top + dp(12)),
                dp(18),
                maxOf(dp(18), bars.bottom + dp(12))
            )
            insets
        }
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun showPage(i: Int) {
        currentPageIdx = i
        for (k in pages.indices) {
            val show = k == i
            if (show && pages[k].visibility != View.VISIBLE && ThemeManager.shouldAnimate(this)) {
                pages[k].alpha = 0f
                pages[k].visibility = View.VISIBLE
                pages[k].animate().alpha(1f).setDuration(180L).start()
            } else {
                pages[k].visibility = if (show) View.VISIBLE else View.GONE
            }
        }
        if (i == 0) refreshStatus()
        if (i == PAGE_ASSIST) {
            refreshTasks()
            refreshReminders()
            refreshDevice()
            refreshAssistStockSection()
        }
        if (i == PAGE_FILES) loadInternalFileList()
        if (i == PAGE_SETTINGS) refreshToggles()
        if (i == PAGE_FAVORITES && ::factsBox.isInitialized) renderFacts(factsBox)
    }

    private fun openSettingsApiKeys() {
        closeSide()
        closeChat()
        showPage(PAGE_SETTINGS)
        scrollSettingsToApiKeys()
    }

    private fun scrollSettingsToApiKeys() {
        val sv = settingsScrollView ?: return
        val target = apiKeysSectionView ?: return
        sv.post {
            sv.smoothScrollTo(0, target.top.coerceAtLeast(0))
        }
    }

    private fun subHeader(title: String): LinearLayout = Ui.row(this).apply {
        setPadding(0, 0, 0, dp(8))
        addView(Ui.iconBtn(this@MainActivity, "back", "Geri", 48, 22, Pal.TEXT, Pal.CARD2, Pal.LINE) {
            showPage(0)
        })
        addView(Ui.text(this@MainActivity, title, 20f, Pal.TEXT, true).apply {
            setPadding(dp(12), 0, 0, 0)
            maxLines = 1
        }, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun add(col: LinearLayout, v: View) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.topMargin = dp(12)
        col.addView(v, lp)
    }

    private fun scrollOf(v: View): ScrollView {
        val s = ScrollView(this)
        s.addView(v)
        return s
    }

    private fun chip(text: String, onClick: () -> Unit): Button {
        val b = Ui.button(this, text, onClick)
        b.textSize = 12f
        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.setMargins(dp(3), 0, dp(3), 0)
        b.layoutParams = lp
        return b
    }

    private fun buildHome(): View {
        val rtx = intent?.getStringExtra("remind_text"); if (!rtx.isNullOrEmpty()) { intent?.removeExtra("remind_text"); window.decorView.postDelayed({ say("Hatırlatma: " + rtx) }, 1000) }
        val col = Ui.column(this)
        col.isFocusable = true
        col.isFocusableInTouchMode = true
        homeRoot = col

        // Üst çubuk: cam menü ikonu, Aries başlığı + durum, Bluetooth çıkışı, Ayarlar
        val top = Ui.row(this)
        top.addView(Ui.iconBtn(this, "jmenu", "Menü", 48, 22, Pal.TEXT, Pal.CARD2, Pal.LINE) { openSide() })
        val titleCol = Ui.column(this)
        titleCol.setPadding(dp(8), 0, 0, 0)
        val title = Ui.text(this, "Aries", 18f, Pal.WHITE, true)
        titleCol.addView(title, LinearLayout.LayoutParams(-1, -2))
        orbStatus = Ui.text(this, "Daima Yanında...", Tok.T_CAPTION, Pal.MUTED)
        titleCol.addView(orbStatus, LinearLayout.LayoutParams(-1, -2))
        top.addView(titleCol, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(Ui.iconBtn(this, "jbt", "Bluetooth", 48, 20, Pal.TEXT) {
            showOutputPicker()
        })
        top.addView(Ui.iconBtn(this, "jgear", "Ayarlar", 48, 20, Pal.TEXT) { showPage(4) })
        col.addView(top, LinearLayout.LayoutParams(-1, -2))
        col.addView(
            View(this).apply { setBackgroundColor(ThemeManager.current.line) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8) }
        )

        clockTv = Ui.text(this, "", 18f)
        dateTv = Ui.text(this, "", Tok.T_CAPTION, Pal.MUTED)
        wave = WaveView(this)

        // Orta alan: sohbet (gizli) + Aries ♈ küresi + selam/hatırlatma kartı (kısayol kartı ve alt menü yok)
        homeMid = FrameLayout(this)
        chatBox = Ui.column(this)
        chatScroll = ScrollView(this)
        chatScroll.addView(chatBox)
        chatScroll.descendantFocusability = android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS
        chatScroll.visibility = View.GONE
        chatScroll.alpha = 0f
        homeMid.addView(chatScroll, FrameLayout.LayoutParams(-1, -1))
        holo = HoloView(this)
        homeMid.addView(holo, FrameLayout.LayoutParams(dp(ORB_DP), dp(ORB_DP), Gravity.CENTER))
        homeMid.addOnLayoutChangeListener { _, _, tp, _, bt, _, otp, _, obt ->
            if (chatOpen && (bt - tp) != (obt - otp)) holo.post {
                val kb = kbOpen()
                lastKb = kb; placeOrb()
            }
        }
        attachOrbGesture()
        val greetBox = Ui.column(this)
        greetBox.gravity = Gravity.CENTER_HORIZONTAL
        val greetMain = Ui.text(this, greeting().removeSuffix("."), 24f, Pal.WHITE, true)
        greetMain.gravity = Gravity.CENTER_HORIZONTAL
        val greetHint = Ui.text(this, "Sohbet için küreyi aşağı çek veya yaz", 14f, Pal.MUTED)
        greetHint.gravity = Gravity.CENTER_HORIZONTAL
        greetBox.addView(greetMain)
        greetBox.addView(greetHint)
        homeMid.addView(greetBox, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        homeGreet = greetBox
        greetBox.post {
            var ty = holo.top + holo.height + dp(8) - greetBox.top
            val panelTop = homePanel?.top ?: homeMid.height
            val maxTy = panelTop - dp(8) - greetBox.height - greetBox.top
            if (ty > maxTy) ty = maxTy
            greetBox.translationY = ty.toFloat()
        }
        val chatStat = Ui.text(this, "", 12f, Pal.MUTED)
        chatStat.gravity = Gravity.CENTER_HORIZONTAL
        val csLp = FrameLayout.LayoutParams(-1, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        csLp.topMargin = dp((ORB_DP * ORB_MIN).toInt() + 8)
        homeMid.addView(chatStat, csLp)
        chatStat.visibility = View.GONE
        chatOrbStatus = chatStat

        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.gravity = Gravity.CENTER_HORIZONTAL
        panel.background = Ui.cardBg(this, Tok.R_CARD)
        panel.setPadding(dp(20), dp(12), dp(20), dp(12))
        panel.elevation = dp(8).toFloat()
        val pt1 = Ui.text(this, "", 16f, Pal.WHITE, true).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = 2
        }
        val pt2 = Ui.text(this, "", Tok.T_CAPTION, Pal.MUTED).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            maxLines = 1
        }
        panel.addView(pt1); panel.addView(pt2)
        val upd = object : Runnable { override fun run() {
            try {
                val up = Reminders.upcoming(this@MainActivity)
                if (up.isNotEmpty()) {
                    val r0 = up[0]; val mins = (r0.time - System.currentTimeMillis()) / 60000L
                    val rel = if (mins < 60) mins.toString() + " dk sonra" else if (mins < 1440) (mins / 60).toString() + " sa " + (mins % 60).toString() + " dk sonra" else SimpleDateFormat("d MMM HH:mm", tr).format(Date(r0.time))
                    pt1.text = r0.text
                    pt2.text = rel + (if (up.size > 1) " · +" + (up.size - 1).toString() + " hatırlatma daha" else "")
                } else {
                    pt1.text = SimpleDateFormat("HH:mm", tr).format(Date())
                    pt2.text = SimpleDateFormat("d MMMM EEEE", tr).format(Date())
                }
            } catch (_: Exception) { }
            if (panel.isAttachedToWindow) panel.postDelayed(this, 30000)
        } }
        panel.setOnLongClickListener { openChat(); AriesNotifService.oku(this) { t -> say(t) }; true }
        panel.setOnClickListener {
            ThemeManager.performHaptic(panel)
            openChat()
            val up = Reminders.upcoming(this)
            say(if (up.isEmpty()) "Yaklaşan hatırlatma yok." else "Yaklaşan hatırlatmalar:\n" + up.take(8).joinToString("\n") { x -> SimpleDateFormat("d MMM HH:mm", tr).format(Date(x.time)) + " - " + x.text })
        }
        val plp = FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL); plp.bottomMargin = dp(10)
        homeMid.addView(panel, plp)
        homePanel = panel
        panel.post(upd)
        col.addView(homeMid, LinearLayout.LayoutParams(-1, 0, 1f))

        // Alt bölge: ses dalgası + tek hap (pill) cam girdi kutusu + parlak vurgu mikrofon/gönder
        col.addView(wave, LinearLayout.LayoutParams(-1, dp(22)).apply {
            topMargin = dp(4)
            bottomMargin = dp(6)
        })
        updateWave()

        val bar = Ui.row(this).apply {
            background = Ui.cardBg(this@MainActivity, Tok.R_SHEET)
            setPadding(dp(6), dp(4), dp(6), dp(4))
            elevation = dp(8).toFloat()
        }
        bar.addView(Ui.iconBtn(this, "jplus", "Ekle", 48, 20, Pal.TEXT) { plusMenu() })
        composer = EditText(this).apply {
            hint = "Aries'e yaz..."
            textSize = ThemeManager.current.scaledSp(15f)
            setTextColor(ThemeManager.current.text)
            setHintTextColor(ThemeManager.current.muted)
            background = null
            setPadding(dp(8), dp(10), dp(8), dp(10))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setHorizontallyScrolling(false)
            minLines = 1
            maxLines = 6
            imeOptions = EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_SEND) { sendComposer(); true } else false
            }
            setOnFocusChangeListener { _, has -> if (has) openChat() }
            setOnClickListener { openChat() }
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { refreshHomeMic() }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        bar.addView(composer, LinearLayout.LayoutParams(0, -2, 1f))
        speakBtn = Ui.iconBtn(this, "jspeaker", "Ses", 48, 20, Pal.TEXT) { speakerTap() }
        bar.addView(speakBtn)
        homeMic = Ui.iconBtn(this, "jmic", "Mikrofon", 48, 22, Pal.ON_ACCENT, Pal.ACCENT, null) { micOrSend() }
        homeMic.elevation = if (ThemeManager.current.isLight) dp(3).toFloat() else dp(10).toFloat()
        val mlp = LinearLayout.LayoutParams(dp(48), dp(48))
        mlp.leftMargin = dp(4)
        homeMic.layoutParams = mlp
        bar.addView(homeMic)
        col.addView(bar, LinearLayout.LayoutParams(-1, -2))
        return col
    }

    // Küreyi aşağı çekince sohbet açılır, yukarı itince kapanır.
    private var homePanel: View? = null
    private var homeGreet: View? = null
    private var chatOrbStatus: TextView? = null

    private fun attachOrbGesture() {
        var downY = 0f
        holo.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downY = e.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = e.rawY - downY
                    if (!chatOpen && dy > 0f) holo.translationY = minOf(dy * 0.5f, dp(160).toFloat())
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dy = e.rawY - downY
                    if (!chatOpen) {
                        if (dy > dp(70)) openChat()
                        else holo.animate().translationY(0f).setDuration(180).start()
                    } else if (dy < -dp(40)) {
                        closeChat()
                    }
                    if (e.actionMasked == MotionEvent.ACTION_UP && Math.abs(dy) < dp(8)) v.performClick()
                    true
                }
                else -> true
            }
        }
    }

    /** Sohbette bostayken dalga seridi gizlenir; alan mesajlara kalir. */
    private fun updateWave() {
        if (!::wave.isInitialized) return
        // Web sürümünde olduğu gibi dalga yalnız dinlerken ve konuşurken görünür.
        wave.visibility = when {
            orbState != 0 -> View.VISIBLE
            chatOpen -> View.GONE
            else -> View.INVISIBLE
        }
    }

    private fun openChat() {
        if (chatOpen || !::homeMid.isInitialized) return
        chatOpen = true
        val clp = chatScroll.layoutParams as FrameLayout.LayoutParams
        clp.bottomMargin = 0
        clp.topMargin = dp((ORB_DP * ORB_MIN).toInt() + 32)
        chatScroll.requestLayout()
        chatScroll.visibility = View.VISIBLE
        chatScroll.bringToFront()
        chatScroll.animate().alpha(1f).setDuration(220).start()
        homePanel?.visibility = View.GONE
        homeGreet?.visibility = View.GONE
        holo.visibility = View.VISIBLE
        holo.bringToFront()
        chatOrbStatus?.visibility = View.VISIBLE
        chatOrbStatus?.bringToFront()
        updateWave()
        placeOrb(true)
    }

    private fun closeChat() {
        if (!chatOpen || !::homeMid.isInitialized) return
        chatOpen = false
        updateWave()
        hideKeyboard()
        homePanel?.visibility = View.VISIBLE
        homeGreet?.visibility = View.VISIBLE
        chatScroll.animate().alpha(0f).setDuration(180).withEndAction {
            if (!chatOpen) chatScroll.visibility = View.GONE
        }.start()
        val clp = chatScroll.layoutParams as FrameLayout.LayoutParams
        clp.topMargin = 0
        chatScroll.requestLayout()
        chatOrbStatus?.visibility = View.GONE
        holo.visibility = View.VISIBLE
        holo.bringToFront()
        holo.dotScale = 1f
        holo.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(260).start()
    }

    private fun kbOpen(): Boolean {
        val r = android.graphics.Rect()
        window.decorView.getWindowVisibleDisplayFrame(r)
        val full = window.decorView.rootView.height
        return full > 0 && full - r.bottom > full * 0.15
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        val rtx = intent?.getStringExtra("remind_text")
        if (!rtx.isNullOrEmpty()) {
            intent.removeExtra("remind_text")
            say("Hatırlatma: $rtx")
        }
        val requestedPage = intent?.getIntExtra(EXTRA_OPEN_PAGE, -1) ?: -1
        if (requestedPage in 0 until pages.size) {
            closeSide()
            closeChat()
            showPage(requestedPage)
            if (requestedPage == PAGE_SETTINGS && intent?.getStringExtra(EXTRA_SETTINGS_SECTION) == SECTION_API_KEYS) {
                scrollSettingsToApiKeys()
            }
        }
    }

    private fun placeOrb(animate: Boolean = false) {
        if (!chatOpen || !::homeMid.isInitialized) return
        chatScroll.post { chatScroll.scrollTo(0, chatBox.height) }
        holo.post {
            if (!chatOpen) return@post
            val mini = ORB_MIN
            holo.pivotX = holo.width / 2f
            holo.pivotY = holo.height / 2f
            val cy = holo.top + holo.height / 2f
            val ty = dp(4) - (cy - holo.width * mini / 2f)
            if (animate) {
                holo.animate().alpha(1f).scaleX(mini).scaleY(mini).translationY(ty).setDuration(260).start()
            } else {
                holo.animate().cancel()
                holo.alpha = 1f
                holo.scaleX = mini
                holo.scaleY = mini
                holo.translationY = ty
            }
        }
    }

    private fun showOutputPicker() {
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        val names = ArrayList<String>()
        val acts = ArrayList<() -> Unit>()
        names.add("Telefon hoparlörü")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 7)
                say("Bluetooth izni ver, sonra düğmeye tekrar bas.")
                return
            }
            populateApi31AudioOutputs(am, names, acts)
        } else {
            @Suppress("DEPRECATION")
            acts.add { am.isSpeakerphoneOn = true; say("Ses telefon hoparlörüne geçti.") }
            names.add("Bluetooth")
            @Suppress("DEPRECATION")
            acts.add { am.isSpeakerphoneOn = false; say("Ses Bluetooth'a döndü.") }
        }
        names.add("Bluetooth ayarlarını aç")
        acts.add { safeStart(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth ayarları açılamadı.") }
        val box = android.widget.LinearLayout(this); box.orientation = android.widget.LinearLayout.VERTICAL; box.background = Ui.rounded(Pal.CARD, Pal.LINE, dp(Tok.R_CARD + 6).toFloat()); box.setPadding(dp(22), dp(18), dp(22), dp(10))
        val dlg = Ui.alert(this).setView(box).create()
        val ttl = android.widget.TextView(this); ttl.text = "Ses çıkışı"; ttl.setTextColor(android.graphics.Color.parseColor(Pal.WHITE)); ttl.textSize = Tok.T_TITLE; ttl.setPadding(0, 0, 0, dp(6)); box.addView(ttl)
        for (i in names.indices) { val tv = android.widget.TextView(this); tv.text = names[i]; tv.setTextColor(android.graphics.Color.parseColor(Pal.TEXT)); tv.textSize = 16f; tv.minHeight = dp(Tok.MIN_TOUCH_DP); tv.gravity = Gravity.CENTER_VERTICAL; tv.setPadding(0, dp(10), 0, dp(10)); tv.setOnClickListener { dlg.dismiss(); acts[i]() }; box.addView(tv) }
        dlg.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)); dlg.show()
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private fun populateApi31AudioOutputs(
        am: android.media.AudioManager,
        names: MutableList<String>,
        acts: MutableList<() -> Unit>
    ) {
        val devs = am.availableCommunicationDevices
        val spk = devs.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        acts.add { if (spk != null && am.setCommunicationDevice(spk)) say("Ses telefon hoparlörüne geçti.") else say("Hoparlöre geçilemedi.") }
        val bts = devs.filter {
            it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (bts.isEmpty()) {
            names.add("Bluetooth bağlı değil")
            acts.add { say("Bağlı Bluetooth cihazı yok.") }
        }
        for (d in bts) {
            names.add("Bluetooth: " + d.productName)
            acts.add { if (am.setCommunicationDevice(d)) say("Ses Bluetooth'a geçti: " + d.productName + ".") else say("Bluetooth'a geçilemedi.") }
        }
        names.add("Varsayılana dön (Bluetooth)")
        acts.add { am.clearCommunicationDevice(); say("Ses varsayılan çıkışa döndü.") }
    }

    private fun hideKeyboard() {
        if (!::composer.isInitialized) return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(composer.windowToken, 0)
        composer.clearFocus()
        if (::homeRoot.isInitialized) homeRoot.requestFocus()
    }

    private fun plusMenu() {
        Ui.alert(this)
            .setItems(arrayOf("Dosya ekle", "Yeni sohbet", "Hatırlatıcılar ve görevler")) { _, i ->
                when (i) {
                    0 -> showPage(3)
                    1 -> newChat()
                    else -> showPage(2)
                }
            }
            .show()
    }

    // Mikrofon düğmesi: yazı varsa gönderir, yoksa sesli sohbeti açar/kapatır.
    private fun micOrSend() {
        if (composer.text.toString().isNotBlank()) {
            sendComposer()
            return
        }
        if (orbState == 2) { tts?.stop(); setOrb(0) } else if (listeningNow) rec?.stopListening() else if (continuous) stopVoice() else { closeChat(); startVoice() }
    }

    private fun startVoice() {
        if (!hasMic()) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return
        }
        continuous = false
        refreshToggles()
        refreshHomeMic()
        listen(true)
    }

    private fun stopVoice() {
        continuous = false
        awaitingCommand = false
        uiHandler.removeCallbacksAndMessages(null)
        rec?.cancel()
        listeningNow = false
        tts?.stop()
        setMicUi(false)
        setOrb(0)
        refreshToggles()
    }

    // Hoparlör düğmesi: konuşurken çarpıdır ve hemen susturur; değilken sesli cevabı açıp kapatır.
    private fun speakerTap() {
        if (orbState == 2) {
            tts?.stop()
            setOrb(if (listeningNow) 1 else 0)
            if (loopActive()) restartLater(300)
        } else {
            muted = !muted
            setOrb(orbState)
        }
    }

    private fun refreshHomeMic() {
        if (!::homeMic.isInitialized) return
        val hasText = ::composer.isInitialized && composer.text.toString().isNotBlank()
        Ui.swapIcon(homeMic, if (hasText) "jsend" else if (continuous) "jstop" else "jmic", Pal.ON_ACCENT)
        // Ekran okuyucu düğmenin o anki işini söylesin.
        homeMic.contentDescription = if (hasText) "Gönder" else if (continuous) "Dinlemeyi durdur" else "Mikrofon"
    }

    private fun pulseOrb(x: Float) {
        if (::holo.isInitialized && x > holo.level) holo.level = x
        if (::holoV.isInitialized && x > holoV.level) holoV.level = x
    }

    private fun prefill(text: String) {
        composer.setText(text)
        composer.setSelection(text.length)
        composer.requestFocus()
    }

    private fun sendComposer() {
        val t = composer.text.toString().trim()
        if (t.isEmpty()) return
        composer.setText("")
        openChat()
        handle(t)
    }

    private fun buildVoice(): View {
        val col = Ui.column(this)
        col.addView(subHeader("Sesli Asistan"))
        holoV = HoloView(this)
        col.addView(holoV, LinearLayout.LayoutParams(-1, dp(220)))
        waveV = WaveView(this)
        col.addView(waveV, LinearLayout.LayoutParams(-1, dp(48)))
        voiceStatus = Ui.text(this, "Hazır", 15f, Pal.MUTED)
        voiceStatus.gravity = Gravity.CENTER_HORIZONTAL
        add(col, voiceStatus)
        voiceText = Ui.card(this, "Son söylenen: -")
        add(col, voiceText)

        val mic = Ui.primary(this, "Konuş") { micTap() }
        mic.tag = "Konuş"
        mic.textSize = ThemeManager.current.scaledSp(17f)
        micBtns.add(mic)
        add(col, mic)

        val r = Ui.row(this)
        contBtn = Ui.button(this, contLabel()) { toggleContinuous() }
        wakeBtn = Ui.button(this, flagLabel("heyJarvis")) { setWake(!store.flag("heyJarvis", false)) }
        r.addView(contBtn, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        r.addView(wakeBtn, LinearLayout.LayoutParams(0, -2, 1f))
        add(col, r)

        add(col, Ui.button(this, "Durdur (ses ve dinleme)") { stopAll() })
        add(col, Ui.card(
            this,
            "Örnekler: saat kaç, 5 artı 3 çarpı 2 kaç eder, Ayşe ara, Ayşe whatsapp geç kalacağım, yarın saat 9'da ilaç hatırlat, Kızılay yol tarifi, fener aç, wifi ayarlarını aç, araştır: ..., İngilizceye çevir: ..., hatırla: ..."
        ))
        return scrollOf(col)
    }

    private fun buildAssist(): View {
        val col = Ui.column(this)
        col.addView(subHeader("Hatırlatmalar ve Görevler"))

        add(col, Ui.section(this, "Hatırlatmalar"))
        reminderBox = Ui.card(this, "")
        add(col, reminderBox)
        add(col, Ui.button(this, "Bütün hatırlatmaları iptal et") {
            confirm("Bütün hatırlatmalar iptal edilsin mi?", {
                Reminders.cancelAll(this)
                refreshReminders()
                say("Hatırlatmaları iptal ettim.")
            }, { })
        })

        add(col, Ui.section(this, "Görevler"))
        taskBox = Ui.column(this)
        add(col, taskBox)
        val row = Ui.row(this)
        assistInput = Ui.input(this, "Yeni görev yaz...")
        row.addView(assistInput, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        row.addView(Ui.primary(this, "Ekle") { addTaskFromUi() })
        add(col, row)
        add(col, Ui.button(this, "Tamamlananları temizle") {
            confirm("Tamamlanan görevler silinsin mi?", { removeDoneTasks() }, { })
        })

        add(col, Ui.section(this, "Cihaz"))
        deviceView = Ui.card(this, "")
        add(col, deviceView)

        add(col, Ui.section(this, "Haberler"))
        newsView = Ui.card(this, "Son başlıkları görüntüle veya Haberler sayfasını aç.")
        add(col, newsView)
        val newsBtnRow = Ui.row(this)
        newsBtnRow.addView(Ui.primary(this, "Haberleri aç") {
            startActivity(Intent(this, NewsActivity::class.java))
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        newsBtnRow.addView(Ui.button(this, "Başlıkları yenile") {
            if (isOnline()) fetchNews(false) else setNewsText(NO_NET)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        add(col, newsBtnRow)

        add(col, Ui.section(this, "Piyasa ve Borsa"))
        val missingBox = Ui.column(this)
        missingBox.addView(Ui.card(this, "Döviz, altın ve BIST anahtarsız çalışır; küresel hisseler için Finnhub anahtarı eklenebilir."))
        val missingRow = Ui.row(this)
        missingRow.addView(Ui.primary(this, "Piyasa Merkezi") {
            startActivity(Intent(this, FinanceActivity::class.java))
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        missingRow.addView(Ui.button(this, "Ayarlar'a git") { openSettingsApiKeys() }, LinearLayout.LayoutParams(0, -2, 1f))
        missingBox.addView(missingRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        stockMissingContainer = missingBox
        add(col, missingBox)

        val readyBox = Ui.column(this)
        stockView = Ui.card(this, "İzlenen hisse yok.")
        readyBox.addView(stockView)
        val readyRow = Ui.row(this)
        readyRow.addView(Ui.primary(this, "Piyasa Merkezi") {
            startActivity(Intent(this, FinanceActivity::class.java))
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        readyRow.addView(Ui.button(this, "Fiyatları yenile") {
            if (isOnline()) fetchWatchlist() else setStockText(NO_NET)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        readyBox.addView(readyRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        stockReadyContainer = readyBox
        add(col, readyBox)
        refreshAssistStockSection()

        return scrollOf(col)
    }

    private fun refreshAssistStockSection() {
        val hasFinnhub = FinanceKeyStore.hasKey(this)
        stockMissingContainer?.visibility = if (hasFinnhub) View.GONE else View.VISIBLE
        stockReadyContainer?.visibility = if (hasFinnhub) View.VISIBLE else View.GONE
    }

    private fun buildFilesPage(): View {
        val col = Ui.column(this)
        col.addView(subHeader("Dosyalar ve Belgeler"))

        val row = Ui.row(this)
        row.addView(Ui.primary(this, "+ Dosya Seç ve Kaydet") { openAndroidFilePicker() }, LinearLayout.LayoutParams(-1, -2))
        add(col, row)

        add(col, Ui.section(this, "Kayıtlı Dosyalarım"))
        fileListView = Ui.column(this)
        add(col, fileListView)
        return scrollOf(col)
    }

    private fun openAndroidFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try {
            startActivityForResult(intent, PICK_FILE_REQUEST)
        } catch (e: Exception) {
            say("Dosya seçici açılamadı.")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_FILE_REQUEST || resultCode != RESULT_OK) return

        val resultIntent = data
        if (resultIntent == null) {
            say("Dosya seçimi boş döndü. Yeniden dene.")
            return
        }
        val uri = resultIntent.data
        if (uri == null || uri.scheme != "content") {
            say("Geçerli bir dosya URI'si alınamadı.")
            return
        }

        val grantedFlags = resultIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
        if (grantedFlags == 0) {
            say("Dosya için okuma izni verilmedi. Dosyayı yeniden seç.")
            return
        }

        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val fileName = try {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            } ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "Dosya"

            saveFileRecord(fileName, uri.toString())
            loadInternalFileList()
            say("Dosya eklendi: $fileName")
        } catch (_: SecurityException) {
            say("Dosya erişim izni kalıcı olarak alınamadı. Dosyayı yeniden seç.")
        } catch (_: Exception) {
            say("Dosya kaydedilemedi. Sağlayıcı erişimini kontrol et.")
        }
    }

    private fun safeFileArray(): JSONArray =
        runCatching { JSONArray(store.str("app_files", "[]")) }.getOrElse { JSONArray() }

    private fun saveFileRecord(name: String, uriStr: String) {
        val arr = safeFileArray()
        arr.put(JSONObject().put("name", name).put("uri", uriStr))
        store.put("app_files", arr.toString())
    }

    private fun loadInternalFileList() {
        if (!::fileListView.isInitialized) return
        fileListView.removeAllViews()
        val arr = safeFileArray()
        if (arr.length() == 0) {
            fileListView.addView(Ui.text(this, "Henüz kayıtlı dosya yok.", 13f, Pal.MUTED))
            return
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name", "Dosya")
            val uriStr = o.optString("uri")
            if (uriStr.isBlank()) continue

            val delBtn = Ui.iconBtn(this, "trash", "Dosyayı kaldır", 48, 18, Pal.RED) {
                confirm(
                    "“$name” kayıt listesinden silinsin mi? Cihazdaki asıl dosya silinmez.",
                    { deleteFileRecord(i) },
                    { }
                )
            }
            val row = Ui.listRow(this, "file", name, "Cihazda kayıtlı belge", delBtn) {
                try {
                    val uri = Uri.parse(uriStr)
                    if (uri.scheme != "content") {
                        say("Dosya bağlantısı geçersiz.")
                    } else {
                        val mimeType = contentResolver.getType(uri) ?: "*/*"
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, mimeType)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        startActivity(viewIntent)
                    }
                } catch (_: ActivityNotFoundException) {
                    say("Bu dosya türünü açabilecek uygulama bulunamadı.")
                } catch (_: SecurityException) {
                    say("Dosyaya erişim izni kaldırılmış. Dosyayı yeniden ekle.")
                } catch (_: IllegalArgumentException) {
                    say("Dosya bağlantısı bozuk.")
                } catch (_: Exception) {
                    say("Dosya açılamadı. Dosyanın taşınmadığını veya silinmediğini kontrol et.")
                }
            }
            add(fileListView, row)
        }
    }

    private fun deleteFileRecord(index: Int) {
        val arr = safeFileArray()
        if (index !in 0 until arr.length()) return

        val removedUri = arr.optJSONObject(index)?.optString("uri").orEmpty()
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (i != index) out.put(item)
        }
        store.put("app_files", out.toString())

        val uriStillReferenced = (0 until out.length()).any {
            out.optJSONObject(it)?.optString("uri") == removedUri
        }
        if (!uriStillReferenced && removedUri.isNotBlank()) {
            try {
                contentResolver.releasePersistableUriPermission(
                    Uri.parse(removedUri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
                // The provider may already have revoked the persisted grant.
            }
        }
        loadInternalFileList()
    }

    private fun buildFavoritesPage(): View {
        val col = Ui.column(this)
        col.addView(subHeader("Favoriler ve Notlar"))
        add(col, Ui.button(this, "Hafızayı panoya kopyala") { exportMemory() })
        factsBox = Ui.column(this)
        add(col, factsBox)
        renderFacts(factsBox)
        return scrollOf(col)
    }

    private fun buildSettings(): View {
        val col = Ui.column(this)
        val t = ThemeManager.current
        col.addView(subHeader("Ayarlar"))

        val apiHeader = Ui.section(this, "API Anahtarları")
        apiKeysSectionView = apiHeader
        add(col, apiHeader)
        add(col, Ui.card(this, "Tüm servis anahtarları yalnızca bu cihazda şifreli olarak saklanır."))
        keyField(col, "Aries Bulut Anahtarı", "bulut")
        keyField(col, "Finnhub API Anahtarı", "finnhub")
        keyField(col, "TMDB API Anahtarı", "tmdb")
        keyField(col, "Groq API Anahtarı", "groq")
        keyField(col, "Mistral API Anahtarı", "mistral")
        keyField(col, "Gemini API Anahtarı", "key")
        val cloudRow = Ui.row(this)
        cloudRow.addView(Ui.primary(this, "Kaydet") { saveSettings() }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        cloudRow.addView(Ui.button(this, "Bağlantıyı test et") { testProvider("bulut") }, LinearLayout.LayoutParams(0, -2, 1f))
        add(col, cloudRow)
        testOut = Ui.text(this, "", 12f, Pal.MUTED)
        add(col, testOut)

        add(col, Ui.section(this, "Sohbet"))
        add(col, Ui.listRow(this, "history", "Sohbet Geçmişi", "${store.convs().size} kayıtlı sohbet", null) {
            MainUiSheets.showChatHistorySheet(
                this,
                store,
                tr,
                onNewChat = { newChat() },
                onOpenConv = { c -> openConv(c) },
                onDeleteConv = { c, after ->
                    val currentId = store.current().id
                    confirm("\"${c.title}\" silinsin mi?", {
                        store.deleteConv(c.id)
                        if (c.id == currentId) {
                            val next = store.newConv()
                            store.setCurrent(next)
                            renderConv(next)
                        }
                        after()
                    }, {})
                },
                onExportConv = { exportConv() }
            )
        })
        val histRow = Ui.switchRow(this, flagTitles["histOn"] ?: "Sohbet kaydı", "Sohbetler cihazda saklanır", store.flag("histOn", true)) {
            store.setFlag("histOn", it)
            refreshToggles()
        }
        settingSwitches["histOn"] = histRow.second
        add(col, histRow.first)
        val memRow = Ui.switchRow(this, flagTitles["memOn"] ?: "Hafıza", "Hatırlama komutları etkin", store.flag("memOn", true)) {
            store.setFlag("memOn", it)
            refreshToggles()
        }
        settingSwitches["memOn"] = memRow.second
        add(col, memRow.first)
        val yeniRow = Ui.switchRow(this, flagTitles["yeniAcilis"] ?: "Açılışta yeni sohbet", "Uygulama açılışında temiz sohbet aç", store.flag("yeniAcilis", false)) {
            store.setFlag("yeniAcilis", it)
            refreshToggles()
        }
        settingSwitches["yeniAcilis"] = yeniRow.second
        add(col, yeniRow.first)
        orderBtn = Ui.button(this, "Yapay zekâ sırası: " + orderLabel()) { pickOrder() }
        add(col, orderBtn)
        add(col, Ui.listRow(this, "jmic", "Sesli Asistan ve Hey Jarvis", "Sürekli dinleme ve uyandırma komutu", null) {
            showPage(PAGE_VOICE)
        })
        add(col, Ui.button(this, "Bulut hafıza iznini kaldır") {
            if (store.flag("bulutHafizaIzin", false)) {
                confirm("Aries Bulut'un hafıza komutlarını almasına verdiğin izin kaldırılsın mı?", {
                    store.setFlag("bulutHafizaIzin", false)
                    say("Bulut hafıza izni kaldırıldı. Yeni gönderim için yeniden onay gerekir.")
                }, { })
            } else {
                say("Bulut hafıza izni zaten kapalı.")
            }
        })
        add(col, Ui.button(this, "Tüm sohbetleri sil") {
            confirm("Tüm sohbetler silinsin mi?", {
                store.clearConvs()
                newChat()
            }, { })
        }.apply { setTextColor(ThemeManager.current.red) })

        add(col, Ui.section(this, "Görünüm"))
        val themeSummary = if (t.followSystem) {
            "Sistem (${t.resolvedMode.label}) · ${t.accentChoice.label}"
        } else {
            "${t.resolvedMode.label} · ${t.accentChoice.label}"
        }
        add(col, Ui.listRow(this, "palette", "Tema ve Vurgu Rengi", themeSummary, null) {
            MainUiSheets.showAppearanceSheet(this)
        })
        add(col, Ui.listRow(this, "font", "Yazı Boyutu", t.fontScale.label, null) {
            MainUiSheets.showAppearanceSheet(this)
        })

        add(col, Ui.section(this, "Spor ve Futbol"))
        val currentTeam = FootballPreferences.getFavoriteTeam(store.prefs)
        lateinit var teamRow: LinearLayout
        fun updateTeamSubtitle(teamName: String) {
            val contentCol = teamRow.getChildAt(1) as? LinearLayout ?: return
            val subTv = contentCol.getChildAt(1) as? TextView ?: return
            subTv.text = teamName.ifBlank { "Seçilmedi" }
        }
        teamRow = Ui.listRow(this, "star", "Tutulan takım", currentTeam.ifBlank { "Seçilmedi" }, null) {
            val teams = FootballTeams.superLigTeams
            val items = (teams + "Seçimi kaldır").toTypedArray()
            val cur = FootballPreferences.getFavoriteTeam(store.prefs)
            val checkedIdx = teams.indexOfFirst { it.equals(cur, ignoreCase = true) }
            Ui.alert(this)
                .setTitle("Tutulan takım (Süper Lig)")
                .setSingleChoiceItems(items, checkedIdx) { dlg, which ->
                    val chosen = if (which in teams.indices) teams[which] else ""
                    FootballPreferences.setFavoriteTeam(store.prefs, chosen)
                    FootballMatchScheduler.scheduleIfSelected(this)
                    if (chosen.isNotBlank()) {
                        val appCtx = applicationContext
                        ioExecutor.execute {
                            val res = FootballScheduleRepository.fetchSchedule(appCtx, force = true)
                            if (res.ok && res.matches.isNotEmpty()) {
                                FootballMatchScheduler.notifyIfMatchToday(appCtx, chosen, res.matches)
                            }
                        }
                    }
                    updateTeamSubtitle(chosen)
                    dlg.dismiss()
                    Toast.makeText(
                        this,
                        if (chosen.isBlank()) "Takım seçimi kaldırıldı." else "$chosen seçildi. Fikstür güncelleniyor.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                .setNegativeButton("Kapat", null)
                .show()
        }
        add(col, teamRow)

        add(col, Ui.section(this, "Bildirim"))
        add(col, Ui.listRow(this, "reminder", "Bildirim erişimi ver", "Gelen bildirimleri okumak için sistem izni", null) {
            safeStart(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"), "Bildirim erişimi ekranı açılamadı.")
        })
        add(col, Ui.listRow(this, "bell", "Aries bildirim ayarları", "Sistem bildirim izinlerini yönet", null) {
            val notifIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            }
            safeStart(notifIntent, "Bildirim ayarları açılamadı.")
        })
        add(col, Ui.listRow(this, "check", "Hatırlatmalar ve Görevler", "Aktif hatırlatmaları ve görevleri yönet", null) {
            showPage(PAGE_ASSIST)
        })

        add(col, Ui.section(this, "Tanılama"))
        add(col, Ui.listRow(this, "globe", "Kaynak ve Hata Tanılaması", "Piyasa, Film, Kariyer ve Haberler son durumları", null) {
            showDiagnosticsSheet()
        })
        if (BuildConfig.DEBUG) {
            add(col, Ui.listRow(this, "file", "Debug Log (WorkManager)", "Canlı arka plan işleri, 24 saatlik hatalar ve RAPOR.md", null) {
                startActivity(Intent(this, DebugLogActivity::class.java))
            })
        }
        add(col, Ui.button(this, "Tüm uygulama verilerini temizle") {
            confirm("Sohbetler, dosyalar, hatırlatıcılar ve modül verileri silinsin mi?", {
                store.clearAllData(keepKeys = false)
                AppDiagnostics.clear(this)
                loadInternalFileList()
                refreshTasks()
                refreshReminders()
                refreshAssistStockSection()
                newChat()
                say("Tüm yerel veriler temizlendi.")
            }, { })
        }.apply { setTextColor(ThemeManager.current.red) })

        add(col, Ui.section(this, "Hakkında"))
        add(col, Ui.listRow(this, "info", "Uygulama Hakkında", "Hafıza komutları, çevrimdışı ve çevrimiçi yetenekler", null) {
            MainUiSheets.showAboutSheet(this, ABOUT)
        })
        return scrollOf(col).also { settingsScrollView = it }
    }

    private fun showDiagnosticsSheet() {
        lateinit var populate: (LinearLayout) -> Unit
        populate = { body ->
            body.removeAllViews()
            val sources = AppDiagnostics.sources(this)
            val errors = AppDiagnostics.errors(this)

            val actionRow = Ui.row(this)
            actionRow.addView(Ui.primary(this, "Panoya kopyala") {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("aries_diagnostics", AppDiagnostics.buildReport(this)))
                Toast.makeText(this, "Tanılama raporu panoya kopyalandı.", Toast.LENGTH_SHORT).show()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
            actionRow.addView(Ui.button(this, "Temizle") {
                AppDiagnostics.clear(this)
                populate(body)
            }, LinearLayout.LayoutParams(-2, -2))
            body.addView(actionRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

            body.addView(Ui.section(this, "Kaynak durumları (${sources.size})"))
            if (sources.isEmpty()) {
                body.addView(Ui.card(this, "Henüz kayıtlı kaynak durumu yok. Piyasa, Film, Kariyer veya Haberler açıldığında güncellenir."),
                    LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            } else {
                for (s in sources) {
                    val codeLabel = s.httpCode?.toString() ?: "--"
                    val statusLabel = when {
                        s.disabled -> "Devre dışı"
                        s.ok -> "Başarılı"
                        else -> "Hata"
                    }
                    val readLabel = if (s.group == "İş ve Kariyer") "${s.itemCount} ilan okundu" else "${s.itemCount} öğe okundu"
                    val sub = "$statusLabel · HTTP $codeLabel · $readLabel · Son başarı: ${AppDiagnostics.formatTime(s.lastSuccessAtMs)}\n${s.message}"
                    val row = Ui.listRow(
                        this,
                        if (!s.disabled && s.ok) "check" else "info",
                        "${s.group} · ${s.sourceName}",
                        sub,
                        null,
                        null
                    )
                    body.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
                }
            }

            body.addView(Ui.section(this, "Son hatalar (${errors.size}/50)").apply {
                setPadding(0, dp(8), 0, dp(4))
            })
            if (errors.isEmpty()) {
                body.addView(Ui.card(this, "Kayıtlı hata yok."))
            } else {
                for (e in errors) {
                    val row = Ui.listRow(
                        this,
                        "info",
                        "${e.group} · ${e.sourceName}",
                        "${AppDiagnostics.formatTime(e.timestampMs)} · ${e.reason}",
                        null,
                        null
                    )
                    body.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
                }
            }
        }
        UiEffects.showBottomSheet(this, "Tanılama") { body, _ ->
            populate(body)
        }
    }

    private fun renderFacts(box: LinearLayout) {
        box.removeAllViews()
        val list = store.facts().split("; ").map { it.trim() }.filter { it.isNotEmpty() }
        if (list.isEmpty()) {
            add(box, Ui.card(this, "Kayıtlı not yok. Sohbette 'hatırla: ...' diyerek ekleyebilirsin."))
            return
        }
        for ((i, f) in list.withIndex()) {
            val delBtn = Ui.iconBtn(this, "trash", "Notu sil", 48, 18, Pal.RED) {
                confirm("Silinsin mi: '$f'?", {
                    store.put("facts", list.filterIndexed { j, _ -> j != i }.joinToString("; "))
                    renderFacts(box)
                }, {})
            }
            add(box, Ui.listRow(this, "star", f, "Kayıtlı not", delBtn, null))
        }
    }

    private fun keyField(col: LinearLayout, hintText: String, prefKey: String) {
        // Acilista Keystore cozmesi yapilmaz; yalniz kaydin varligina bakilir.
        val hasStoredKey = SecureStore.has(this, prefKey) || (prefKey == "finnhub" && FinanceKeyStore.hasKey(this))
        val e = Ui.input(this, if (hasStoredKey) "$hintText (kayıtlı — değiştirmek için yaz)" else hintText)
        e.tag = hintText
        e.setSingleLine()
        e.transformationMethod = android.text.method.PasswordTransformationMethod.getInstance()
        keyFields[prefKey] = e
        val row = Ui.row(this)
        row.addView(e, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        var shown = false
        val eye = Ui.button(this, "Göster") { }
        eye.setOnClickListener {
            ThemeManager.performHaptic(eye)
            shown = !shown
            e.transformationMethod = if (shown) null else android.text.method.PasswordTransformationMethod.getInstance()
            e.setSelection(e.text.length)
            eye.text = if (shown) "Gizle" else "Göster"
        }
        row.addView(eye, LinearLayout.LayoutParams(-2, -2))
        add(col, row)
    }

    private fun saveSettings() {
        var secureSaveFailed = false
        var invalidFormat = false
        var updatedCount = 0
        for ((k, v) in keyFields) {
            val entered = v.text.toString().trim()
            if (entered.isNotEmpty()) {
                if (k == "finnhub" && (entered.length < 8 || entered.any { it.isWhitespace() })) {
                    invalidFormat = true
                    continue
                }
                val saved = if (k == "finnhub") FinanceKeyStore.save(this, entered) else store.put(k, entered)
                if (!saved) {
                    secureSaveFailed = true
                } else {
                    if (k == "tmdb") com.cem.jarvis.media.TmdbAuth.refresh(this)
                    updatedCount++
                    v.setText("")
                    val label = (v.tag as? String).orEmpty().ifBlank { "Anahtar" }
                    v.hint = "$label (kayıtlı — değiştirmek için yaz)"
                }
            }
        }
        refreshAssistStockSection()
        say(
            when {
                invalidFormat -> "Anahtar biçimi geçersiz (boşluk içeremez ve en az 8 karakter olmalı)."
                secureSaveFailed -> "Anahtar güvenli saklanamadı, kaydedilmedi."
                updatedCount > 0 -> "Yeni anahtar güvenli şekilde kaydedildi."
                else -> "Ayarlar korundu."
            }
        )
    }

    private fun flagLabel(flag: String): String =
        (flagTitles[flag] ?: flag) + ": " + (if (store.flag(flag, flagDefs[flag] ?: true)) "AÇIK" else "KAPALI")

    private fun refreshToggles() {
        if (::contBtn.isInitialized) contBtn.text = contLabel()
        if (::wakeBtn.isInitialized) wakeBtn.text = flagLabel("heyJarvis")
        for ((flag, b) in toggleBtns) b.text = flagLabel(flag)
        for ((flag, sw) in settingSwitches) {
            val l = sw.tag as? CompoundButton.OnCheckedChangeListener
            sw.setOnCheckedChangeListener(null)
            sw.isChecked = store.flag(flag, flagDefs[flag] ?: true)
            sw.setOnCheckedChangeListener(l)
        }
        if (::orderBtn.isInitialized) orderBtn.text = "Yapay zekâ sırası: " + orderLabel()
    }

    private fun drawerItem(ico: String, title: String, active: Boolean = false, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(Tok.MIN_TOUCH_DP)
            background = Ui.pressable(
                this@MainActivity,
                Ui.rounded(
                    if (active) Pal.ACCENT_SOFT else "#00000000",
                    if (active) Pal.ACCENT else null,
                    dp(Tok.R_TAB).toFloat()
                ),
                Tok.R_TAB
            )
            setPadding(dp(14), dp(10), dp(12), dp(10))
            addView(Ui.icon(this@MainActivity, ico, 20, if (active) Pal.ACCENT_TEXT else Pal.TEXT), LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                rightMargin = dp(12)
            })
            addView(Ui.text(this@MainActivity, title, 15f, if (active) Pal.ACCENT_TEXT else Pal.TEXT, active).apply {
                maxLines = 1
            }, LinearLayout.LayoutParams(0, -2, 1f))
            isClickable = true
            setOnClickListener {
                ThemeManager.performHaptic(this)
                onClick()
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) }
        }
    }

    private fun buildSidebar(): LinearLayout {
        val t = ThemeManager.current
        val p = Ui.column(this)
        // Web sürümündeki çekmece: düz zemin, ince kenar çizgisi.
        p.background = android.graphics.drawable.GradientDrawable().apply {
            setColor(androidx.core.graphics.ColorUtils.setAlphaComponent(t.bg, 250))
            setStroke(dp(1), t.line)
        }
        p.elevation = dp(18).toFloat()
        p.isClickable = true

        val header = Ui.row(this).apply {
            setPadding(dp(4), dp(4), dp(4), dp(14))
        }
        val crest = FrameLayout(this).apply {
            background = Ui.rounded(Pal.ACCENT_SOFT, Pal.ACCENT, dp(14).toFloat())
            addView(Ui.icon(this@MainActivity, "aries_crest", 22, Pal.ACCENT_TEXT), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        }
        header.addView(crest, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) })
        val headText = Ui.column(this).apply {
            addView(Ui.text(this@MainActivity, "Aries", 18f, Pal.TEXT, true))
            addView(Ui.text(this@MainActivity, "Kişisel Asistan", 12f, Pal.MUTED))
        }
        header.addView(headText, LinearLayout.LayoutParams(0, -2, 1f))
        p.addView(header)

        val sc = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        sideList = Ui.column(this)
        sideList.addView(drawerItem("home", "Ana Sayfa", currentPageIdx == 0) {
            closeSide(); closeChat(); showPage(0)
        })
        sideList.addView(drawerItem("search", "Ara") {
            closeSide(); openSearch()
        })
        fun toolItem(icon: String, label: String, target: String) = drawerItem(icon, label) {
            closeSide()
            startActivity(
                Intent(this, com.cem.jarvis.tools.ToolsActivity::class.java)
                    .putExtra(com.cem.jarvis.tools.ToolsActivity.EXTRA_PAGE, target)
            )
        }
        sideList.addView(toolItem("today", "Günlük Özet", com.cem.jarvis.tools.ToolsActivity.PAGE_TODAY))
        sideList.addView(drawerItem("career", "İş ve Kariyer") {
            closeSide(); startActivity(Intent(this, CareerActivity::class.java))
        })
        fun suitableItem(label: String, sector: CareerSector) = drawerItem("career", label) {
            closeSide()
            startActivity(
                Intent(this, CareerActivity::class.java)
                    .putExtra(CareerActivity.EXTRA_SUITABLE_SECTOR, sector.name)
            )
        }
        sideList.addView(suitableItem("Sana Uygun: Kamu", CareerSector.KAMU))
        sideList.addView(suitableItem("Sana Uygun: Özel", CareerSector.OZEL))
        sideList.addView(drawerItem("kpss", "KPSS") {
            closeSide()
            startActivity(Intent(this, CareerActivity::class.java).putExtra(CareerActivity.EXTRA_OPEN_KPSS, true))
        })
        sideList.addView(drawerItem("market", "Piyasa Merkezi") {
            closeSide(); startActivity(Intent(this, FinanceActivity::class.java))
        })
        sideList.addView(toolItem("budget", "Bütçe", com.cem.jarvis.tools.ToolsActivity.PAGE_BUDGET))
        sideList.addView(toolItem("weather", "Hava Durumu", com.cem.jarvis.tools.ToolsActivity.PAGE_WEATHER))
        sideList.addView(drawerItem("media", "Film ve Dizi") {
            closeSide(); startActivity(Intent(this, com.cem.jarvis.media.FilmDiziActivity::class.java))
        })
        sideList.addView(drawerItem("career_news", "Haberler") {
            closeSide(); startActivity(Intent(this, NewsActivity::class.java))
        })

        val divider = View(this).apply { setBackgroundColor(t.line) }
        sideList.addView(divider, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(8)
            bottomMargin = dp(10)
        })

        sideList.addView(toolItem("agenda", "Ajanda, Alışkanlık ve Odak", com.cem.jarvis.tools.ToolsActivity.PAGE_AGENDA))
        sideList.addView(toolItem("summarize", "Özetle", com.cem.jarvis.tools.ToolsActivity.PAGE_SUMMARY))
        sideList.addView(toolItem("letter", "Ön Yazı ve Mülakat", com.cem.jarvis.tools.ToolsActivity.PAGE_LETTER))
        sideList.addView(toolItem("study", "Çalışma Takibi", com.cem.jarvis.tools.ToolsActivity.PAGE_STUDY))
        sideList.addView(toolItem("dossier", "Başvuru Dosyam", com.cem.jarvis.tools.ToolsActivity.PAGE_DOSSIER))
        sideList.addView(drawerItem("history", "Sohbet Geçmişi") {
            closeSide()
            MainUiSheets.showChatHistorySheet(
                this,
                store,
                tr,
                onNewChat = { newChat() },
                onOpenConv = { c -> openConv(c) },
                onDeleteConv = { c, after ->
                    val currentId = store.current().id
                    confirm("\"${c.title}\" silinsin mi?", {
                        store.deleteConv(c.id)
                        if (c.id == currentId) {
                            val next = store.newConv()
                            store.setCurrent(next)
                            renderConv(next)
                        }
                        after()
                    }, {})
                },
                onExportConv = { exportConv() }
            )
        })
        sideList.addView(drawerItem("reminder", "Hatırlatmalar", currentPageIdx == 2) {
            closeSide(); showPage(2)
        })
        sideList.addView(drawerItem("star", "Favoriler", currentPageIdx == 5) {
            closeSide(); showPage(5)
        })
        sideList.addView(drawerItem("info", "Uygulama Hakkında") {
            closeSide(); MainUiSheets.showAboutSheet(this, ABOUT)
        })
        if (BuildConfig.DEBUG) {
            sideList.addView(drawerItem("file", "Debug Log") {
                closeSide()
                startActivity(Intent(this, DebugLogActivity::class.java))
            })
        }

        sc.addView(sideList)
        p.addView(sc, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottomDiv = View(this).apply { setBackgroundColor(t.line) }
        p.addView(bottomDiv, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(8)
            bottomMargin = dp(8)
        })
        p.addView(drawerItem("jgear", "Ayarlar", currentPageIdx == 4) {
            closeSide(); showPage(4)
        })
        return p
    }

    private fun openSide() {
        if (::mainContentView.isInitialized && !ThemeManager.current.isLight) {
            UiEffects.applyGlassBlur(mainContentView, 14f)
        }
        scrim.visibility = View.VISIBLE
        sidePanel.visibility = View.VISIBLE
        if (ThemeManager.shouldAnimate(this)) {
            sidePanel.alpha = 0f
            sidePanel.translationX = -dp(260).toFloat()
            sidePanel.animate().alpha(1f).translationX(0f).setDuration(200L).start()
        } else {
            sidePanel.alpha = 1f
            sidePanel.translationX = 0f
        }
    }

    private fun closeSide() {
        if (::mainContentView.isInitialized) UiEffects.clearGlassBlur(mainContentView)
        scrim.visibility = View.GONE
        sidePanel.visibility = View.GONE
    }

    private fun openSearch() {
        Thread {
            val media = com.cem.jarvis.media.libraryTitles(this)
                .map { (title, type) -> GlobalSearch.Entry("Film ve Dizi", title, type, "media") }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val chats = store.convs().map { c ->
                    GlobalSearch.Entry("Sohbetler", c.title, "${c.msgs.size} mesaj", "conv:${c.id}", c.msgs.joinToString(" ") { it.second })
                }
                val entries = GlobalSearch.pages() + chats + GlobalSearch.tasks(store.tasks()) +
                    GlobalSearch.notes(store.facts()) + GlobalSearch.savedJobs(store.str("career_jobs", "[]")) + media +
                    com.cem.jarvis.tools.StudyLogic.readNotes(store.str(com.cem.jarvis.tools.ToolJson.KEY_NOTES, "[]"))
                        .map { GlobalSearch.Entry("Kurum ve mülakat notları", it.title, "Not", "tool:dossier", it.text) }
                MainUiSheets.showSearchSheet(this, entries) { goTo(it.key) }
            }
        }.start()
    }

    private fun goTo(key: String) {
        val tools = com.cem.jarvis.tools.ToolsActivity::class.java
        when {
            key == "newchat" -> newChat()
            key.startsWith("conv:") -> store.conv(key.removePrefix("conv:"))?.let { openConv(it) }
            key.startsWith("page:") -> { closeChat(); showPage(key.removePrefix("page:").toInt()) }
            key.startsWith("tool:") -> startActivity(
                Intent(this, tools).putExtra(com.cem.jarvis.tools.ToolsActivity.EXTRA_PAGE, key.removePrefix("tool:"))
            )
            key == "career" -> startActivity(Intent(this, CareerActivity::class.java))
            key.startsWith("suitable:") -> startActivity(
                Intent(this, CareerActivity::class.java)
                    .putExtra(CareerActivity.EXTRA_SUITABLE_SECTOR, key.removePrefix("suitable:"))
            )
            key == "kpss" -> startActivity(Intent(this, CareerActivity::class.java).putExtra(CareerActivity.EXTRA_OPEN_KPSS, true))
            key == "finance" -> startActivity(Intent(this, FinanceActivity::class.java))
            key == "media" -> startActivity(Intent(this, com.cem.jarvis.media.FilmDiziActivity::class.java))
            key == "news" -> startActivity(Intent(this, NewsActivity::class.java))
        }
    }

    private fun newChat() {
        val c = store.newConv()
        store.setCurrent(c)
        renderConv(c)
        closeSide()
        showPage(0)
    }

    private fun openConv(c: Conv) {
        store.setCurrent(c)
        renderConv(c)
        closeSide()
        showPage(0)
    }

    private fun exportConv() {
        val c = store.current()
        val text = c.msgs.joinToString("\n\n") { (r, t) ->
            (if (r == "user") "Sen" else "Aries") + ": " + t
        }
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("jarvis-sohbet", text))
        say("Sohbet panoya kopyalandı.")
    }

    private fun renderConv(c: Conv) {
        if (!::chatBox.isInitialized) return
        chatBox.removeAllViews()
        val lastAries = c.msgs.indexOfLast { it.first != "user" }
        for ((i, m) in c.msgs.withIndex()) {
            val (r, t) = m
            chatBox.addView(Ui.line(this, labelOf(r), t, emptyList(), { speakNow(t) }, { v -> oyGonder(v, t) }, emptyList(), null, i == lastAries))
        }
        chatScroll.post { chatScroll.getChildAt(0)?.let { chatScroll.scrollTo(0, it.bottom) } }
    }

    private fun oyGonder(v: Int, t: String) {
        val tk = store.str("bulut")
        if (tk.isBlank()) return
        Thread { Ai.oyVer(tk, v, t) }.start()
    }

    private fun labelOf(role: String): String = if (role == "user") "Sen" else "J"

    private fun addBubble(who: String, text: String, srcs: List<Pair<String, String>> = emptyList(), ai: Boolean = false) {
        if (!::chatBox.isInitialized) return
        clearSuggest()
        val aries = who == "J" && text != "Düşünüyorum…"
        val oneri = aries && ai
        val onSuggest: ((String) -> Unit)? = if (oneri) { s -> suggestTap(s) } else null
        chatBox.addView(Ui.line(this, who, text, srcs, { speakNow(text) }, { v -> oyGonder(v, text) },
            if (oneri) listOf("Başka bir fikir", "Daha kısa anlat") else emptyList(), onSuggest, aries))
        chatScroll.post { chatScroll.getChildAt(0)?.let { chatScroll.scrollTo(0, it.bottom) } }
    }

    private fun clearSuggest() {
        if (!::chatBox.isInitialized) return
        for (tag in listOf("oneri", "aksiyon")) {
            while (true) {
                val old = chatBox.findViewWithTag<View>(tag) ?: break
                (old.parent as? android.view.ViewGroup)?.removeView(old)
            }
        }
    }

    private fun suggestTap(s: String) {
        composer.setText("")
        openChat()
        handle(s)
    }

    private fun showThinking() {
        hideThinking()
        if (!::chatBox.isInitialized) return
        if (::orbStatus.isInitialized) orbStatus.text = "Düşünüyor…"
        chatOrbStatus?.text = "Düşünüyor…"
        val v = Ui.line(this, "J", "Düşünüyorum…")
        thinkingView = v
        chatBox.addView(v)
        chatScroll.post { chatScroll.getChildAt(0)?.let { chatScroll.scrollTo(0, it.bottom) } }
    }

    private fun orbThink(st: Int) {
        if (::holo.isInitialized) holo.state = st
        if (::holoV.isInitialized) holoV.state = st
    }

    private fun hideThinking() {
        if (thinkingView != null) setOrb(orbState)
        val v = thinkingView ?: return
        if (::chatBox.isInitialized) chatBox.removeView(v)
        thinkingView = null
    }

    private fun say(display: String, spoken: String = display, srcs: List<Pair<String, String>> = emptyList(), ai: Boolean = false) {
        addBubble("J", display, srcs, ai)
        store.addMsg(store.current(), "assistant", display)
        speakNow(spoken)
    }

    private fun sayGizli(metin: String) {
        addBubble("J", metin, emptyList(), false)
        speakNow(metin)
    }

    private fun setOrb(state: Int) {
        orbState = state
        if (!::holo.isInitialized || !::holoV.isInitialized || !::wave.isInitialized || !::waveV.isInitialized) return
        holo.state = state
        wave.state = state
        updateWave()
        holoV.state = state
        waveV.state = state
        val txt = when (state) {
            1 -> "Dinliyor…"
            2 -> "Konuşuyor…"
            else -> "Hazır"
        }
        orbStatus.text = if (state == 0) "Daima Yanında..." else txt
        voiceStatus.text = txt
        chatOrbStatus?.text = when (state) {
            1 -> "Dinliyor…"
            2 -> "Aries konuşuyor"
            else -> ""
        }
        if (::speakBtn.isInitialized) {
            if (state == 2) Ui.swapIcon(speakBtn, "jclose", Pal.RED) else Ui.swapIcon(speakBtn, "jspeaker", Pal.TEXT)
            speakBtn.alpha = if (muted && state != 2) 0.4f else 1f
        }
        refreshHomeMic()
    }

    private fun onTtsInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        val engine = tts ?: return
        engine.setLanguage(tr)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            private fun handleFinished() {
                runOnUiThread { setOrb(0); stopBarge(); voiceTurn = false; keepScreen(false); afterSpeech() }
            }
            override fun onStart(id: String?) { runOnUiThread { setOrb(2); if (voiceTurn) startBarge() } }
            override fun onDone(id: String?) { handleFinished() }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { handleFinished() }
            override fun onError(utteranceId: String?, errorCode: Int) { handleFinished() }
            @android.annotation.SuppressLint("NewApi")
            override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) { lastPos = start; runOnUiThread { pulseOrb(0.9f) } }
        })
        ttsReady = true
        pendingSay?.let { speakNow(it); pendingSay = null }
    }

    private fun speakNow(t: String) {
        if (muted) {
            afterSpeech()
            return
        }
        val engine = tts
        if (!ttsReady || engine == null) {
            pendingSay = t
            return
        }
        lastSpoken = t; lastPos = 0
        keepScreen(true)
        engine.speak(t, TextToSpeech.QUEUE_FLUSH, null, "j")
    }

    private fun stopBarge() {
        val b = barge
        barge = null
        try { b?.cancel(); b?.destroy() } catch (e: Exception) {}
    }

    private fun bargeHit(res: Bundle?, b: SpeechRecognizer): Boolean {
        val t = res?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase(tr) ?: return false
        if (!Regex("(^| )(sus|dur|bekle|yeter)( |$)").containsMatchIn(t)) return false
        if (barge !== b) return true
        stopBarge()
        tts?.stop()
        setOrb(0)
        voiceTurn = false
        uiHandler.postDelayed({ if (orbState != 2 && !listeningNow && hasMic()) listen(true) }, 500)
        return true
    }

    private fun startBarge() {
        if (!hasMic() || !SpeechRecognizer.isRecognitionAvailable(this)) return
        stopBarge()
        val b = SpeechRecognizer.createSpeechRecognizer(this)
        barge = b
        b.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(x: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(p: Bundle?) { bargeHit(p, b) }
            override fun onResults(res: Bundle?) {
                if (!bargeHit(res, b) && orbState == 2 && barge === b) uiHandler.postDelayed({ if (orbState == 2 && barge === b) startBarge() }, 300)
            }
            override fun onError(err: Int) {
                if (orbState == 2 && barge === b && err != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) uiHandler.postDelayed({ if (orbState == 2 && barge === b) startBarge() }, 500)
            }
        })
        b.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        )
    }

    private fun loopActive(): Boolean = continuous || awaitingCommand || store.flag("heyJarvis", false)

    private fun afterSpeech() {
        if (loopActive()) restartLater(400)
    }

    private fun restartLater(ms: Long) {
        uiHandler.postDelayed({ if (loopActive() && hasMic()) listen() }, ms)
    }

    private fun hasMic(): Boolean =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun setContinuous(on: Boolean) {
        continuous = on
        if (!on) rec?.cancel()
        refreshToggles()
        refreshHomeMic()
    }

    private fun contLabel(): String = if (continuous) "Sürekli dinleme: AÇIK" else "Sürekli dinleme: KAPALI"

    private fun toggleContinuous() {
        if (continuous) {
            setContinuous(false)
            say("Sürekli dinleme kapandı.")
        } else {
            setContinuous(true)
            say("Sürekli dinleme açıldı. Konuşabilirsiniz.")
        }
    }

    private fun setWake(on: Boolean) {
        store.setFlag("heyJarvis", on)
        if (!on) {
            rec?.cancel()
            awaitingCommand = false
            refreshToggles()
            return
        }
        if (!hasMic()) {
            store.setFlag("heyJarvis", false)
            refreshToggles()
            say("Hey Jarvis için mikrofon izni gerekli.")
            return
        }
        refreshToggles()
        say("Hey Jarvis açık. 'Jarvis' diyerek çağırabilirsiniz.")
    }

    private fun stopAll() {
        tts?.stop()
        rec?.cancel()
        continuous = false
        awaitingCommand = false
        store.setFlag("heyJarvis", false)
        setOrb(0)
        refreshToggles()
        say("Durdurdum.")
    }

    private fun micTap() {
        if (listeningNow) {
            rec?.stopListening()
            return
        }
        if (continuous) setContinuous(false)
        listen(true)
    }

    private fun setMicUi(on: Boolean) {
        for (b in micBtns) {
            b.text = if (on) "Durdur ve gönder" else (b.tag as? String ?: "Konuş")
        }
        refreshHomeMic()
        keepScreen(on)
    }

    private fun keepScreen(on: Boolean) {
        if (on) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun listen(manual: Boolean = false) {
        if (!hasMic()) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        rec?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        rec = r
        manualSession = manual
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { listeningNow = true; setMicUi(true); setOrb(1) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) { pulseOrb(((v + 2f) / 12f).coerceIn(0f, 1f) * 0.8f) }
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(p: Bundle?) {
                val part = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (manualSession && part != null && ::composer.isInitialized) composer.setText(part)
            }
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onError(err: Int) {
                listeningNow = false
                setMicUi(false)
                setOrb(0)
                if (loopActive() && err != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    restartLater(if (continuous) 700 else 1500)
                }
            }
            override fun onResults(res: Bundle?) {
                listeningNow = false
                setMicUi(false)
                setOrb(0)
                val text = res?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (::composer.isInitialized) composer.setText("")
                if (text.isNullOrBlank()) {
                    if (!manualSession && loopActive()) restartLater(400)
                    return
                }
                voiceTurn = false
                if (::voiceText.isInitialized) voiceText.text = "Son söylenen: $text"
                if (continuous || awaitingCommand) {
                    awaitingCommand = false
                    handle(text)
                    return
                }
                if (store.flag("heyJarvis", false)) {
                    wakeFilter(text)
                    return
                }
                handle(text)
            }
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        )
    }

    private fun wakeFilter(text: String) {
        val m = Regex("\\b(jarvis|jarvıs)\\b[,:]?\\s*(.*)").find(text.lowercase(tr))
        if (m == null) {
            restartLater(400)
            return
        }
        val rest = m.groupValues[2].trim()
        if (rest.isBlank()) {
            awaitingCommand = true
            say("Efendim?")
            return
        }
        handle(rest)
    }

    private fun confirm(msg: String, onYes: () -> Unit, onNo: () -> Unit) {
        if (isFinishing || isDestroyed) return
        Ui.alert(this)
            .setMessage(msg)
            .setPositiveButton("Evet") { _, _ -> onYes() }
            .setNegativeButton("Hayır") { _, _ -> onNo() }
            .setCancelable(false)
            .show()
    }

    private fun handle(raw: String, fromAi: Boolean = false) {
        val c = store.current()
        if (!fromAi) {
            addBubble("Sen", raw)
            store.addMsg(c, "user", raw)
        }
        val s = raw.lowercase(tr).trim().removeSuffix(" lütfen").trim()
        try {
            if (localCommand(raw, s)) return
            if (fromAi) {
                say("Bu isteği yerine getiremedim.")
                return
            }
            if (!store.flag("aiOn", true)) {
                say("Yapay zekâ kapalı. Yerel komutlar çalışıyor.")
                return
            }
            if (isOnline() && hasAiKey()) {
                askAi()
            } else {
                val hits = searchFacts(raw)
                say("Bunu internetsiz anlayamadım." + (if (hits.isNotEmpty()) " Notlarda: " + hits.joinToString(". ") else ""))
            }
        } catch (e: Exception) {
            say("Hata oluştu.")
        }
    }

    private fun safeStart(i: Intent, failMsg: String): Boolean {
        return try {
            startActivity(i)
            true
        } catch (e: ActivityNotFoundException) {
            say(failMsg)
            false
        }
    }

    private fun localCommand(raw: String, s: String): Boolean {
        if (Regex("^(yardım|ne yapabilirsin|komutlar)$").containsMatchIn(s)) {
            say("Saat, tarih, batarya, depolama, alarm, zamanlayıcı, hatırlatma, takvim, arama, mesaj, müzik, ayarlar, fener, kamera, hesaplama, görevler, dosyalar, haberler, spor haberleri, iş ve kariyer, KPSS, piyasa merkezi ve film/dizi.")
            return true
        }

        if (Regex("^(sus|sustur|dur|yeter|bekle|bir dakika|dur biraz|bekle biraz)$").containsMatchIn(s)) {
            tts?.stop(); setOrb(0)
            return true
        }
        if (Regex("^(devam et|devam|devam et lütfen|oradan devam et)$").containsMatchIn(s)) {
            val rest = if (lastPos in 0 until lastSpoken.length) lastSpoken.substring(lastPos) else ""
            if (rest.isNotBlank()) { speakNow(rest); return true }
            say("Devam edecek bir şey yok.")
            return true
        }
        if (Reminders.tryHandle(this, s) { msg -> say(msg) }) {
            refreshReminders()
            return true
        }

        if (Commands.tryHandle(this, s) { msg -> say(msg) }) return true
        val exprVal = evalMath(s)
        if (exprVal != null) {
            say("Sonuç: " + formatNumber(exprVal))
            return true
        }

        if (Regex("^(?:bunu )?hatırla[:,]?\\s+.+|^unut\\s*(?::\\s*|\\s+).+|^notlarım[.!?]*$|^notlarda ara\\s*:?\\s+.+|^profilim\\s*:\\s*.+|^profilim[.!?]*$", RegexOption.IGNORE_CASE).containsMatchIn(raw.trim())) return memCloud(raw)

        if (Regex("^saat kaç(ti)?$").containsMatchIn(s)) {
            val c = Calendar.getInstance()
            say("Saat %02d:%02d.".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)))
            return true
        }

        if (Regex("^(batarya|şarj)( durumu)?$").containsMatchIn(s)) {
            say(batteryText())
            return true
        }

        if (Regex("fener aç").containsMatchIn(s)) {
            say(if (torch(true)) "Fener açıldı." else "Fener açılamadı.")
            return true
        }
        if (Regex("fener kapat").containsMatchIn(s)) {
            say(if (torch(false)) "Fener kapatıldı." else "Fener kapatılamadı.")
            return true
        }

        val task = Regex("^görev ekle[:,]?\\s+(.+)$", RegexOption.IGNORE_CASE).find(raw.trim())
        if (task != null) {
            addTask(task.groupValues[1])
            say("Görevi ekledim.")
            return true
        }

        val flm = Regex("^(film|dizi) (ara|bul)[:,]? +(.+)$").find(s)
        if (flm != null) {
            val tk = store.str("bulut")
            if (tk.isBlank()) { say("Aries Bulut anahtarı yok."); return true }
            showThinking()
            thread {
                try {
                    val r = Ai.film(tk, flm.groupValues[3])
                    runUiAlive { hideThinking(); say(r) }
                } catch (e: Exception) {
                    runUiAlive { hideThinking(); say(Ai.friendly(e)) }
                }
            }
            return true
        }
        val res = Regex("^araştır[:,]?\\s+(.+)$").find(s)
        if (res != null) {
            doResearch(res.groupValues[1])
            return true
        }

        val calc = Regex("^hesapla[:,]?\\s+(.+)$").find(s)
        if (calc != null) {
            val v = evalMath(calc.groupValues[1])
            say(if (v != null) "Sonuç: " + formatNumber(v) else "Bu işlemi hesaplayamadım.")
            return true
        }

        val tra = Regex("^(.+?)(?:ye|ya|e|a)\\s+çevir[:,]?\\s+(.+)$").find(s)
        if (tra != null) {
            doTranslate(tra.groupValues[1], tra.groupValues[2])
            return true
        }

        if (Regex("^(haberler|genel haberler)$").containsMatchIn(s)) {
            startActivity(Intent(this, NewsActivity::class.java).putExtra(NewsActivity.EXTRA_NEWS_TAB, NewsTab.GENERAL.index))
            say("Haberler açılıyor.")
            return true
        }
        if (Regex("^(iş haberleri|is haberleri|iş ve kariyer haberleri|kariyer haberleri)$").containsMatchIn(s)) {
            startActivity(Intent(this, NewsActivity::class.java).putExtra(NewsActivity.EXTRA_NEWS_TAB, NewsTab.CAREER.index))
            say("İş ve kariyer haberleri açılıyor.")
            return true
        }
        if (Regex("^(spor haberleri|futbol haberleri|spor|futbol)$").containsMatchIn(s)) {
            startActivity(Intent(this, NewsActivity::class.java).putExtra(NewsActivity.EXTRA_NEWS_TAB, NewsTab.SPORTS.index))
            say("Spor ve futbol haberleri açılıyor.")
            return true
        }
        if (Regex("^(iş ve kariyer|iş ilanları|is ilanlari|kariyer|kariyer merkezi)$").containsMatchIn(s)) {
            startActivity(Intent(this, CareerActivity::class.java))
            say("İş ve kariyer merkezi açılıyor.")
            return true
        }
        if (Regex("^(kpss|kpss merkezi|kpss takvimi|ösym duyuruları)$").containsMatchIn(s)) {
            startActivity(Intent(this, CareerActivity::class.java).putExtra(CareerActivity.EXTRA_OPEN_KPSS, true))
            say("KPSS ve ÖSYM merkezi açılıyor.")
            return true
        }
        if (Regex("^(piyasa|piyasa merkezi|döviz ve altın|altın ve döviz|borsa merkezi|bist)$").containsMatchIn(s)) {
            startActivity(Intent(this, FinanceActivity::class.java))
            say("Piyasa merkezi açılıyor.")
            return true
        }
        if (Regex("^(film ve dizi|film dizi|filmler|diziler)( aç)?$").containsMatchIn(s)) {
            startActivity(Intent(this, com.cem.jarvis.media.FilmDiziActivity::class.java))
            say("Film ve dizi merkezi açılıyor.")
            return true
        }
        if (Regex("^haberleri (oku|getir|göster)$").containsMatchIn(s)) {
            if (isOnline()) fetchNews(true) else {
                val cached = NewsEngine.readCached(this, NewsTab.GENERAL).items.take(5)
                if (cached.isNotEmpty()) {
                    say("Çevrimdışı önbellekten son başlıklar:\n" + cached.joinToString("\n") { "• ${it.title}" })
                } else say(NO_NET)
            }
            return true
        }

        if (s.endsWith(" aç")) {
            openApp(s.removeSuffix(" aç"))
            return true
        }

        return false
    }

    private fun hasAiKey(): Boolean = store.str("bulut").isNotBlank() || Ai.ALL.any { store.str(keyName(it)).isNotBlank() }
    private fun keyName(who: String): String = if (who == "gemini") "key" else who
    private fun providerKeys(): Map<String, String> = Ai.ALL.associateWith { store.str(keyName(it)) }
    private fun providerModels(): Map<String, String> = mapOf(
        "gemini" to Ai.GEMINI_MODEL,
        "groq" to store.str("groqModel"),
        "mistral" to store.str("mistralModel")
    )
    private fun providerOrder(): List<String> {
        val pref = store.str("order", "auto")
        return if (pref in Ai.ALL) listOf(pref) + Ai.ALL.filter { it != pref } else Ai.ALL
    }

    private fun needsLive(t: String): Boolean {
        val l = t.lowercase(java.util.Locale("tr", "TR"))
        val keys = listOf("altın", "dolar", "euro", "sterlin", "borsa", "bitcoin", "kripto", "hava durumu", "haber", "son dakika", "maç", "skor", "güncel", "fiyat", "kur ")
        return keys.any { l.contains(it) } || l.contains("?") || listOf("kim ", "kimdir", "nedir", "kaç ", "hangi", "nerede", "ne zaman", "neden", "kaçta", "var mı", "ne kadar", "kazandı", "yendi", "sezon", "gol").any { l.contains(it) }
    }

    private fun askAi() {
        val c = store.current()
        val hist = c.msgs.filter { it.first == "user" || it.first == "assistant" }.takeLast(20)
        showThinking()
        val (streamBubble, streamText) = Ui.streamLine(this, "Yanıt hazırlanıyor…")
        chatBox.addView(streamBubble)
        chatScroll.post { chatScroll.fullScroll(ScrollView.FOCUS_DOWN) }
        thread {
            val raw = StringBuilder()
            try {
                uiHandler.post { if (!isFinishing && !isDestroyed) orbThink(4) }
                // Doğrudan sağlayıcılar akıtılır; Aries Bulut uyumlu yedek olarak sonda kalır.
                Ai.chatStream(providerOrder() + listOf("bulut"), providerKeys() + ("bulut" to store.str("bulut")), providerModels(), SYS, hist) { token ->
                    raw.append(token)
                    val partial = AiStreamParser.partialReply(raw.toString())
                    if (!partial.isNullOrEmpty()) {
                        runUiAlive {
                            hideThinking()
                            streamText.text = partial
                            chatScroll.post { chatScroll.fullScroll(ScrollView.FOCUS_DOWN) }
                        }
                    }
                }
                val (cmd, reply) = Ai.parseReply(raw.toString())
                runUiAlive {
                    hideThinking()
                    chatBox.removeView(streamBubble)
                    if (cmd.isNotBlank()) handle(cmd, true)
                    else say(reply.ifEmpty { raw.toString().ifBlank { "Anlaşılamadı." } }, ai = true)
                }
            } catch (e: Exception) {
                val partial = AiStreamParser.partialReply(raw.toString()).orEmpty()
                runUiAlive {
                    hideThinking()
                    chatBox.removeView(streamBubble)
                    if (partial.isNotBlank()) say("$partial\n\nYanıt akışı tamamlanamadı: ${Ai.friendly(e)}", ai = true)
                    else say(Ai.friendly(e))
                }
            }
        }
    }

    private fun doResearch(q: String) {
        if (!store.flag("aiOn", true)) { say("Yapay zekâ kapalı."); return }
        if (!isOnline() || !hasAiKey()) { say(NO_NET); return }
        showThinking()
        thread {
            try {
                uiHandler.post { if (!isFinishing && !isDestroyed) orbThink(5) }
                val tk = store.str("bulut")
                val a = (if (tk.isNotBlank()) try { Ai.hizli(tk, q) } catch (_: Exception) { null } else null)
                    ?: Ai.research(listOf("bulut") + providerOrder(), providerKeys() + ("bulut" to tk), providerModels(), q)
                runUiAlive {
                    hideThinking()
                    say(a.text.ifEmpty { "Sonuç bulamadım." }, a.text, a.sources.take(5).map { it.title to it.url }, ai = true)
                }
            } catch (e: Exception) {
                runUiAlive { hideThinking(); say(Ai.friendly(e)) }
            }
        }
    }

    private fun doTranslate(lang: String, text: String) {
        if (!store.flag("aiOn", true)) { say("Yapay zekâ kapalı."); return }
        if (!isOnline() || !hasAiKey()) { say(NO_NET); return }
        showThinking()
        thread {
            try {
                uiHandler.post { if (!isFinishing && !isDestroyed) orbThink(6) }
                val tk = store.str("bulut")
                val r = Ai.translate(listOf("bulut") + providerOrder(), providerKeys() + ("bulut" to tk), providerModels(), lang, text)
                runUiAlive { hideThinking(); say(r, ai = true) }
            } catch (e: Exception) {
                runUiAlive { hideThinking(); say(Ai.friendly(e)) }
            }
        }
    }

    private fun testProvider(who: String) {
        val key = store.str(keyName(who))
        if (key.isBlank()) { showTest("Anahtar boş."); return }
        showTest("Test ediliyor...")
        thread {
            val result = try { "Başarılı: " + Ai.ping(who, key, providerModels()[who].orEmpty()).take(50) }
            catch (e: Exception) { "Başarısız: " + Ai.friendly(e) }
            runUiAlive { showTest(result) }
        }
    }

    private fun showTest(t: String) { if (::testOut.isInitialized) testOut.text = t }

    private fun orderLabel(): String = store.str("order", "auto")

    private fun pickOrder() {
        if (isFinishing || isDestroyed) return
        val values = arrayOf("auto", "gemini", "groq", "mistral")
        val labels = arrayOf("Otomatik (Bulut öncelikli)", "Gemini öncelikli", "Groq öncelikli", "Mistral öncelikli")
        val current = values.indexOf(orderLabel()).coerceAtLeast(0)
        Ui.alert(this)
            .setTitle("Yapay zekâ öncelik sırası")
            .setSingleChoiceItems(labels, current) { dlg, which ->
                store.put("order", values[which])
                refreshToggles()
                dlg.dismiss()
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun setNewsText(t: String) { if (::newsView.isInitialized) newsView.text = t }
    private fun setStockText(t: String) { if (::stockView.isInitialized) stockView.text = t }

    private fun fetchNews(speak: Boolean) {
        setNewsText("Haberler alınıyor...")
        ioExecutor.execute {
            val result = NewsEngine.fetchTab(applicationContext, NewsTab.GENERAL, force = false)
            val top5 = result.items.take(5)
            val shown = if (top5.isEmpty()) {
                result.errorMessage ?: "Haberler alınamadı."
            } else {
                top5.joinToString("\n\n") { "• ${it.title}" }
            }
            runUiAlive {
                setNewsText(shown)
                if (speak) {
                    if (top5.isEmpty()) say(shown)
                    else say("Son 5 haber başlığı:\n" + top5.joinToString(". ") { it.title })
                }
            }
        }
    }

    private fun fetchWatchlist() {
        val list = store.watch()
        val token = FinanceKeyStore.read(this)
        if (list.isEmpty()) {
            setStockText("İzlenen hisse yok. Piyasa Merkezi'nden hisse ekleyebilirsin.")
            return
        }
        if (token.isBlank()) {
            refreshAssistStockSection()
            setStockText("Finnhub için anahtar eklenmemiş.")
            return
        }
        ioExecutor.execute {
            val futures = list.map { sym ->
                stockExecutor.submit<String> {
                    try { Net.quote(sym, token) } catch (_: Exception) { "$sym: hata" }
                }
            }
            val lines = futures.map { f ->
                runCatching { f.get(15, java.util.concurrent.TimeUnit.SECONDS) }.getOrDefault("--")
            }
            runUiAlive { setStockText(lines.joinToString("\n")) }
        }
    }

    private fun refreshTasks() {
        if (!::taskBox.isInitialized) return
        taskBox.removeAllViews()
        val arr = store.tasks()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val done = o.optBoolean("d", false)
            val row = Ui.listRow(
                this,
                if (done) "check" else "circle_outline",
                o.optString("t"),
                (if (done) "Tamamlandı" else "Yapılacak") +
                    o.optString("due").let { if (it.isBlank()) "" else " · " + com.cem.jarvis.tools.Days.pretty(it) },
                null
            ) { toggleTask(i) }
            taskBox.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        }
    }

    private fun addTask(text: String) {
        val arr = store.tasks()
        arr.put(JSONObject().put("t", text.trim()).put("d", false))
        store.saveTasks(arr)
        refreshTasks()
    }

    private fun addTaskFromUi() {
        val text = assistInput.text.toString().trim()
        if (text.isNotEmpty()) { addTask(text); assistInput.setText("") }
    }

    private fun toggleTask(i: Int) {
        val arr = store.tasks()
        if (arr.optJSONObject(i) == null) return
        store.saveTasks(com.cem.jarvis.tools.ToolJson.toggleTask(arr, i, com.cem.jarvis.tools.Days.today()))
        refreshTasks()
    }

    private fun removeDoneTasks() {
        val arr = store.tasks()
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (!o.optBoolean("d", false)) out.put(o)
        }
        store.saveTasks(out)
        refreshTasks()
    }

    private fun refreshReminders() {
        if (!::reminderBox.isInitialized) return
        val list = Reminders.upcoming(this)
        reminderBox.text = if (list.isEmpty()) "Yaklaşan hatırlatma yok."
        else list.take(5).joinToString("\n") { Reminders.describe(it.time) + " - " + it.text }
    }

    private fun refreshDevice() {
        if (::deviceView.isInitialized) deviceView.text = batteryText() + "\n" + storageLine()
    }

    private fun refreshStatus() {
        if (::clockTv.isInitialized) {
            val now = Date()
            clockTv.text = SimpleDateFormat("HH:mm", tr).format(now)
            dateTv.text = SimpleDateFormat("d MMMM yyyy, EEE", tr).format(now)
        }
    }

    private fun exportMemory() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("jarvis", store.exportJson()))
        say("Hafıza panoya kopyalandı.")
    }

    private fun rejectCloudMemoryConsent() {
        val request = pendingFact
        pendingFact = null
        val fact = request?.let {
            Regex("^(?:bunu )?hatırla[:,]?\\s+(.+)$", RegexOption.IGNORE_CASE)
                .find(it.trim())?.groupValues?.get(1)?.trim()
        }
        if (fact != null) {
            if (Regex("\\d{11,}|şifre|parola|cvv", RegexOption.IGNORE_CASE).containsMatchIn(fact)) {
                say("Kart, şifre ya da kimlik gibi görünüyor, kaydetmedim.")
            } else {
                store.addFact(fact)
                say("Bulut'a göndermedim; notu yalnızca telefona kaydettim.")
            }
        } else {
            say("Bulut hafıza isteği gönderilmedi.")
        }
    }

    private fun requestCloudMemoryConsent(raw: String) {
        if (isFinishing || isDestroyed) return
        pendingFact = raw
        Ui.alert(this)
            .setTitle("Aries Bulut hafıza izni")
            .setMessage("Hafıza komutunun içeriği Aries Bulut'a gönderilecek ve yanıt almak için bulut hizmeti tarafından işlenecek. İzin verirsen bu onay sonraki hafıza komutlarında da geçerli olur. İzni Ayarlar'dan kaldırabilirsin. Devam edilsin mi?")
            .setPositiveButton("İzin ver") { _, _ ->
                val request = pendingFact
                pendingFact = null
                if (request != null) {
                    store.setFlag("bulutHafizaIzin", true)
                    memCloud(request)
                }
            }
            .setNegativeButton("Gönderme") { _, _ -> rejectCloudMemoryConsent() }
            .setOnCancelListener { rejectCloudMemoryConsent() }
            .show()
    }

    private fun memCloud(raw: String): Boolean {
        val t = raw.trim()
        if (!store.flag("memOn", true)) { say("Hafıza kapalı. Ayarlardan açabilirsin."); return true }
        val tk = store.str("bulut")
        val fact = Regex("^(?:bunu )?hatırla[:,]?\\s+(.+)$", RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)?.trim()
        val unutN = Regex("^unut\\s*(?::\\s*|\\s+)(\\d+)$", RegexOption.IGNORE_CASE).find(t)
        if (unutN != null) {
            val n = unutN.groupValues[1].toIntOrNull() ?: 0
            val list = store.facts().split("; ").map { it.trim() }.filter { it.isNotEmpty() }
            if (n < 1 || n > list.size) {
                say(if (list.isEmpty()) "Kayıtlı not yok." else "$n numaralı not yok, toplam " + list.size + " not var.")
            } else {
                store.put("facts", list.filterIndexed { j, _ -> j != n - 1 }.joinToString("; "))
                say("$n numaralı notu sildim: " + list[n - 1])
            }
            return true
        }
        if (tk.isBlank() || !isOnline()) {
            if (fact != null) {
                if (Regex("\\d{11,}|şifre|parola|cvv", RegexOption.IGNORE_CASE).containsMatchIn(fact)) say("Kart, şifre ya da kimlik gibi görünüyor, kaydetmedim.")
                else { store.addFact(fact); say("Not ettim (yalnızca telefonda): " + fact) }
            } else if (Regex("^notlarım", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
                say(store.facts().ifBlank { "Kayıtlı notun yok." })
            } else say("Bu komut için internet ve Aries Bulut anahtarı gerekir.")
            return true
        }
        if (!store.flag("bulutHafizaIzin", false)) {
            requestCloudMemoryConsent(t)
            return true
        }
        showThinking()
        thread {
            try {
                val ans = Ai.chat(listOf("bulut"), mapOf("bulut" to tk), emptyMap(), "", listOf(Pair("user", t)))
                runUiAlive {
                    hideThinking()
                    if (fact != null && ans.startsWith("Not ettim")) store.addFact(fact)
                    if (ans.startsWith("Bütün notları sildim")) store.clearFacts()
                    say(ans)
                }
            } catch (e: Exception) {
                runUiAlive { hideThinking(); say(Ai.friendly(e)) }
            }
        }
        return true
    }

    private fun searchFacts(query: String): List<String> {
        if (!store.flag("memOn", true)) return emptyList()
        val words = query.lowercase(tr).split(Regex("[^a-zçğıöşü0-9]+")).filter { it.length >= 3 }
        if (words.isEmpty()) return emptyList()
        return store.facts().split(Regex("[;.\\n]"))
            .map { it.trim() }
            .filter { seg -> seg.isNotEmpty() && words.any { w -> seg.lowercase(tr).contains(w.take(4)) } }
            .take(3)
    }

    private fun torch(on: Boolean): Boolean {
        return try {
            val cm = getSystemService(CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            if (id != null) { cm.setTorchMode(id, on); true } else false
        } catch (e: Exception) { false }
    }

    private fun openApp(name: String) {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val hit = packageManager.queryIntentActivities(i, 0).firstOrNull { it.loadLabel(packageManager).toString().lowercase(tr).contains(name) }
        val launch = hit?.let { packageManager.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (launch != null) safeStart(launch, "Açılamadı.") else say("$name bulunamadı.")
    }

    private fun isOnline(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun batteryInfo(): Pair<Int, Boolean>? {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (level < 0 || scale <= 0) return null
        return Pair(level * 100 / scale, status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
    }

    private fun batteryText(): String {
        val bat = batteryInfo() ?: return "Batarya okunamadı."
        return "Batarya: %d%% %s".format(bat.first, if (bat.second) "(Şarjda)" else "")
    }

    private fun storageLine(): String = try {
        val st = StatFs(filesDir.absolutePath)
        "Depolama: %.1f GB boş".format(Locale.US, st.availableBytes / 1e9)
    } catch (e: Exception) { "Depolama: bilinmiyor" }

    private fun greeting(): String {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (h) {
            in 5..11 -> "Günaydın, Cem."
            in 12..17 -> "İyi günler, Cem."
            in 18..22 -> "İyi akşamlar, Cem."
            else -> "İyi geceler, Cem."
        }
    }
}