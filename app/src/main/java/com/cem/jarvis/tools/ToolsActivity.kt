package com.cem.jarvis.tools

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.cem.jarvis.Tok
import com.cem.jarvis.FinanceActivity
import com.cem.jarvis.CareerActivity
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.CalendarContract
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.cem.jarvis.CareerCvDocument
import com.cem.jarvis.CareerCvPdf
import com.cem.jarvis.CareerDocumentImportOutcome
import com.cem.jarvis.CareerDocumentImporter
import com.cem.jarvis.CareerExpandedEligibility
import com.cem.jarvis.CareerLocalStore
import com.cem.jarvis.ExtendedEduLevel
import com.cem.jarvis.Pal
import com.cem.jarvis.Reminders
import com.cem.jarvis.Store
import com.cem.jarvis.ThemeManager
import com.cem.jarvis.Ui
import com.cem.jarvis.UltraBackdropView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.Executors

/** Günlük özet, bütçe, ajanda, hava durumu, ön yazı/mülakat ve özetleme ekranları. */
class ToolsActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("j", MODE_PRIVATE) }
    private val store by lazy { Store(this) }
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var content: LinearLayout
    private var page = PAGE_TODAY
    private var tab = 0
    private var month = ""
    private var selectedDay = ""
    private var timer: CountDownTimer? = null
    private var summaryInput = ""
    private var summaryResult: Summary? = null
    private var summaryStatus = ""
    private var letterTone = LetterTone.PUBLIC
    private var letterFields: MutableMap<String, String> = HashMap()
    private var weatherStatus = ""
    private var themeSignature = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeManager.init(this)
        ThemeManager.syncSystemBars(window)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        page = intent.getStringExtra(EXTRA_PAGE) ?: PAGE_TODAY
        tab = savedInstanceState?.getInt("tab") ?: 0
        selectedDay = savedInstanceState?.getString("day") ?: Days.today()
        month = savedInstanceState?.getString("month") ?: selectedDay.substring(0, 7)
        summaryInput = savedInstanceState?.getString("summary").orEmpty()
        themeSignature = signature()
        setContentView(buildScreen())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
        outState.putString("day", selectedDay)
        outState.putString("month", month)
        outState.putString("summary", summaryInput.take(50_000))
    }

    override fun onResume() {
        super.onResume()
        ThemeManager.reload(this)
        if (signature() != themeSignature) {
            recreate()
            return
        }
        // Form ekranları yeniden çizilmez; başka uygulamaya gidip dönünce yazılanlar kaybolmasın.
        val live = page == PAGE_TODAY || page == PAGE_WEATHER || (page == PAGE_AGENDA && tab == 2)
        if (live || content.childCount == 0) render()
    }

    override fun onPause() {
        timer?.cancel()
        super.onPause()
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    private fun signature(): String {
        val t = ThemeManager.current
        return "${t.bgHex}|${t.accentHex}|${t.fontScale.id}"
    }

    // ---------- İskelet ----------

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun buildScreen(): View {
        val shell = FrameLayout(this)
        shell.addView(UltraBackdropView(this), FrameLayout.LayoutParams(-1, -1))
        val root = Ui.column(this)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(dp(16) + bars.left, bars.top + dp(6), dp(16) + bars.right, maxOf(bars.bottom, ime.bottom) + dp(8))
            insets
        }
        val header = Ui.row(this).apply { setPadding(0, dp(4), 0, dp(8)) }
        header.addView(Ui.iconBtn(this, "back", "Geri", 48, 22, Pal.TEXT) { finish() })
        header.addView(Ui.text(this, title(page), 20f, Pal.TEXT, true).apply { setPadding(dp(6), 0, 0, 0) })
        root.addView(header)
        content = Ui.column(this).apply { setPadding(0, 0, 0, dp(32)) }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        shell.addView(root, FrameLayout.LayoutParams(-1, -1))
        return shell
    }

    private fun title(p: String) = when (p) {
        PAGE_BUDGET -> "Bütçe"
        PAGE_AGENDA -> "Ajanda ve Odak"
        PAGE_WEATHER -> "Hava Durumu"
        PAGE_LETTER -> "Ön Yazı ve Mülakat"
        PAGE_SUMMARY -> "Özetle"
        PAGE_STUDY -> "Çalışma Takibi"
        PAGE_DOSSIER -> "Başvuru Dosyam"
        else -> "Günlük Özet"
    }

    private fun render() {
        if (!::content.isInitialized) return
        timer?.cancel()
        // Bir satıra dokununca liste başa atlamasın.
        val scroll = content.parent as? ScrollView
        val y = scroll?.scrollY ?: 0
        content.removeAllViews()
        scroll?.post { scroll.scrollTo(0, y) }
        when (page) {
            PAGE_BUDGET -> budgetPage()
            PAGE_AGENDA -> agendaPage()
            PAGE_WEATHER -> weatherPage()
            PAGE_LETTER -> letterPage()
            PAGE_SUMMARY -> summaryPage()
            PAGE_STUDY -> studyPage()
            PAGE_DOSSIER -> dossierPage()
            else -> todayPage()
        }
    }

    private fun add(view: View, bottom: Int = 8, to: LinearLayout = content) {
        to.addView(view, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(bottom) })
    }

    private fun section(text: String) = add(Ui.section(this, text), 4)
    private fun note(text: String) = add(Ui.text(this, text, 13f, Pal.MUTED))
    private fun card(text: String) = add(Ui.card(this, text))
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun chips(items: List<String>, selected: Int, onPick: (Int) -> Unit) {
        val row = Ui.row(this)
        items.forEachIndexed { i, label -> row.addView(Ui.chip(this, label, i == selected) { onPick(i) }) }
        add(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        })
    }

    private fun field(hint: String, value: String = "", lines: Int = 1, number: Boolean = false): EditText =
        Ui.input(this, hint).apply {
            setText(value)
            if (number) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            if (number) keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789.,")
            if (lines > 1) {
                minLines = lines
                gravity = android.view.Gravity.TOP
            } else if (!number) {
                setSingleLine()
            }
        }

    private fun row(title: String, sub: String?, icon: String, onClick: (() -> Unit)?) =
        add(Ui.listRow(this, icon, title, sub, null, onClick), 6)

    private fun confirm(message: String, action: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("Evet") { _, _ -> action() }
            .setNegativeButton("Vazgeç", null).show()
    }

    private fun pickDate(current: String, onPick: (String) -> Unit) {
        val base = if (Days.isValid(current)) current else Days.today()
        DatePickerDialog(
            this,
            { _, y, m, d -> onPick(Days.of(y, m + 1, d)) },
            base.substring(0, 4).toInt(), base.substring(5, 7).toInt() - 1, base.substring(8).toInt()
        ).show()
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun copy(text: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText("Aries", text))
        toast("Kopyalandı")
    }

    // ---------- Günlük özet ----------

    private fun store(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
        render()
    }

    private fun deleteButton(name: String, action: () -> Unit) =
        add(Ui.button(this, "Sil: $name") { confirm("\"$name\" silinsin mi?", action) })

    private fun studyPage() {
        chips(listOf("Çalışma", "Deneme"), tab) { tab = it; render() }
        if (tab == 1) mockTab() else studyTab()
    }

    private fun studyTab() {
        val all = StudyLogic.readStudy(prefs.getString(ToolJson.KEY_STUDY, null))
        val s = StudyLogic.stats(all, Days.today())
        card("Bugün ${s.todayMinutes} dk\nSon 7 gün ${s.weekMinutes} dk · ${s.weekQuestions} soru\nSeri ${s.streak} gün")
        section("Yeni çalışma")
        val topic = field("Konu")
        val minutes = field("Süre (dakika)", number = true)
        val correct = field("Doğru (isteğe bağlı)", number = true)
        val wrong = field("Yanlış (isteğe bağlı)", number = true)
        listOf(topic, minutes, correct, wrong).forEach { add(it) }
        add(Ui.primary(this, "Kaydet") {
            val m = minutes.text.toString().toIntOrNull() ?: 0
            if (topic.text.isBlank() || m !in 1..1440) return@primary toast("Konu ve süre (1-1440 dk) gerekli.")
            val entry = Study(
                newId(), Days.today(), topic.text.toString().trim(), m,
                correct.text.toString().toIntOrNull() ?: 0, wrong.text.toString().toIntOrNull() ?: 0
            )
            store(ToolJson.KEY_STUDY, StudyLogic.writeStudy(all + entry))
        })
        if (all.isNotEmpty()) section("Kayıtlar (silmek için dokun)")
        all.asReversed().take(30).forEach { e ->
            row("${e.topic} · ${e.minutes} dk", "${Days.pretty(e.dateIso)} · ${e.correct} doğru ${e.wrong} yanlış", "check") {
                confirm("Bu kayıt silinsin mi?") { store(ToolJson.KEY_STUDY, StudyLogic.writeStudy(all.filterNot { it.id == e.id })) }
            }
        }
    }

    private fun mockTab() {
        val all = StudyLogic.readMocks(prefs.getString(ToolJson.KEY_MOCKS, null))
        if (all.isNotEmpty()) {
            val best = all.maxOf { it.totalNet }
            val last = all.takeLast(5).map { it.totalNet }.average()
            card("En iyi ${StudyLogic.format(best)} net\nSon ${minOf(5, all.size)} ortalaması ${StudyLogic.format(last)} net")
        }
        section("Yeni deneme (her bölüm 60 soru)")
        val inputs = listOf("GY doğru", "GY yanlış", "GK doğru", "GK yanlış").map { field(it, number = true) }
        inputs.forEach { add(it) }
        add(Ui.primary(this, "Neti hesapla ve kaydet") {
            val v = inputs.map { it.text.toString().toIntOrNull() ?: 0 }
            if (v.sum() == 0 || !StudyLogic.mockValid(v[0], v[1]) || !StudyLogic.mockValid(v[2], v[3])) {
                return@primary toast("Her bölümde doğru + yanlış en çok 60 olabilir.")
            }
            store(ToolJson.KEY_MOCKS, StudyLogic.writeMocks(all + Mock(newId(), Days.today(), v[0], v[1], v[2], v[3])))
        })
        if (all.isNotEmpty()) section("Denemeler (silmek için dokun)")
        all.asReversed().take(30).forEach { m ->
            row(
                "${StudyLogic.format(m.totalNet)} net",
                "${Days.pretty(m.dateIso)} · GY ${StudyLogic.format(m.gyNet)} · GK ${StudyLogic.format(m.gkNet)}", "check"
            ) {
                confirm("Bu deneme silinsin mi?") { store(ToolJson.KEY_MOCKS, StudyLogic.writeMocks(all.filterNot { it.id == m.id })) }
            }
        }
    }

    private fun dossierPage() {
        chips(listOf("Belgeler", "Kurslar", "Notlar"), tab) { tab = it; render() }
        when (tab) {
            1 -> coursesTab()
            2 -> jobNotesTab()
            else -> docsTab()
        }
    }

    private fun docsTab() {
        val docs = StudyLogic.readDocs(prefs.getString(ToolJson.KEY_DOCS, null))
        fun save(list: List<Doc>) = store(ToolJson.KEY_DOCS, StudyLogic.writeDocs(list))
        note("${docs.count { it.ready }}/${docs.size} belge hazır. Hazır olanı işaretlemek için dokun.")
        docs.forEach { doc ->
            row(doc.title, if (doc.ready) "Hazır" else "Eksik", if (doc.ready) "check" else "circle_outline") {
                save(docs.map { if (it.id == doc.id) it.copy(ready = !it.ready) else it })
            }
            if (doc.url.isNotBlank() && !doc.ready) {
                add(Ui.button(this, "e-Devlet / resmî sayfa") {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(doc.url))) }
                        .onFailure { toast("Sayfayı açacak uygulama yok.") }
                })
            }
        }
        val name = field("Başka belge adı")
        add(name)
        add(Ui.primary(this, "Listeye ekle") {
            val value = name.text.toString().trim()
            if (value.isNotEmpty()) save(docs + Doc(newId(), value, "", false))
        })
    }

    private fun coursesTab() {
        val courses = StudyLogic.readCourses(prefs.getString(ToolJson.KEY_COURSES, null))
        fun save(list: List<Course>) = store(ToolJson.KEY_COURSES, StudyLogic.writeCourses(list))
        if (courses.isEmpty()) note("Henüz kurs veya sertifika yok.")
        courses.forEach { c ->
            row(c.title, listOf(c.provider, c.status).filter { it.isNotBlank() }.joinToString(" · "), "file") {
                save(courses.map { if (it.id == c.id) it.copy(status = StudyLogic.nextStatus(it.status)) else it })
            }
            deleteButton(c.title) { save(courses.filterNot { it.id == c.id }) }
        }
        val name = field("Kurs veya sertifika adı")
        val provider = field("Veren kurum (isteğe bağlı)")
        add(name)
        add(provider)
        add(Ui.primary(this, "Kurs ekle") {
            val value = name.text.toString().trim()
            if (value.isNotEmpty()) {
                save(courses + Course(newId(), value, provider.text.toString().trim(), StudyLogic.COURSE_STATUS[0]))
            }
        })
    }

    private fun jobNotesTab() {
        val notes = StudyLogic.readNotes(prefs.getString(ToolJson.KEY_NOTES, null))
        fun save(list: List<JobNote>) = store(ToolJson.KEY_NOTES, StudyLogic.writeNotes(list))
        if (notes.isEmpty()) note("Kurum araştırması ve mülakat notların burada durur.")
        notes.forEach { n ->
            card("${n.title}\n${n.text}")
            deleteButton(n.title) { save(notes.filterNot { it.id == n.id }) }
        }
        val name = field("Kurum veya mülakat")
        val body = field("Not", lines = 4)
        add(name)
        add(body)
        add(Ui.primary(this, "Notu kaydet") {
            val value = name.text.toString().trim()
            if (value.isNotEmpty()) save(notes + JobNote(newId(), value, body.text.toString().trim()))
        })
    }

    /** AI Studio'daki dörtlü sayı kutuları. */
    private fun statTiles(today: String) {
        val reminders = runCatching { Reminders.upcoming(this).size }.getOrDefault(0)
        val tracked = runCatching { CareerLocalStore.getListingsOrdered(this, 500).count { it.saved } }.getOrDefault(0)
        val alerts = runCatching {
            val a = JSONArray(prefs.getString("finance_alerts", "[]"))
            (0 until a.length()).count { a.optJSONObject(it)?.optBoolean("fired") == false }
        }.getOrDefault(0)
        val focus = runCatching {
            JSONObject(prefs.getString(ToolJson.KEY_FOCUS_LOG, "{}") ?: "{}").optInt(today)
        }.getOrDefault(0)

        fun tile(label: String, value: String, onClick: () -> Unit) = Ui.column(this).apply {
            background = Ui.pressable(context, Ui.cardBg(context), Tok.R_CARD)
            setPadding(Ui.dp(context, 16), Ui.dp(context, 14), Ui.dp(context, 16), Ui.dp(context, 14))
            addView(Ui.text(context, label, 12f, Pal.MUTED))
            addView(Ui.text(context, value, 22f, Pal.TEXT, true))
            isClickable = true
            setOnClickListener { onClick() }
        }

        fun pair(left: View, right: View) = add(Ui.row(this).apply {
            addView(left, LinearLayout.LayoutParams(0, -1, 1f).apply { rightMargin = Ui.dp(context, 10) })
            addView(right, LinearLayout.LayoutParams(0, -1, 1f))
        }, 10)

        pair(
            tile("Aktif Hatırlatma", "$reminders") { open(PAGE_AGENDA) },
            tile("Takipteki İlan", "$tracked") { startActivity(Intent(this, CareerActivity::class.java)) }
        )
        pair(
            tile("Aktif Fiyat Alarmı", "$alerts") { startActivity(Intent(this, FinanceActivity::class.java)) },
            tile("Odak Oturumu", "$focus") { open(PAGE_AGENDA, 2) }
        )
    }

    private fun todayPage() {
        val today = Days.today()
        statTiles(today)
        section("Bugün · ${Days.pretty(today)}")
        val events = events().filter { it.dateIso == today }
        if (events.isEmpty()) card("Bugün için kayıtlı görev, hatırlatma veya son başvuru yok.")
        else events.forEach { row(it.title, it.detail, "reminder") { open(PAGE_AGENDA) } }

        val overdue = openTasksBefore(today)
        if (overdue > 0) row("$overdue gecikmiş görev", "Ajandada tarihine bak", "info") { open(PAGE_AGENDA) }

        section("Yaklaşan (7 gün)")
        val until = Days.plus(today, 7)
        val soon = events().filter { it.dateIso > today && it.dateIso <= until }.sortedBy { it.dateIso }.take(6)
        if (soon.isEmpty()) note("Önümüzdeki 7 gün boş.")
        else soon.forEach { row(it.title, "${Days.pretty(it.dateIso)} · ${it.detail}", "history", null) }

        val habits = ToolJson.readHabits(prefs.getString(ToolJson.KEY_HABITS, null))
        if (habits.isNotEmpty()) {
            val done = habits.count { today in it.done }
            row("Alışkanlık: $done/${habits.size}", "Bugün işaretlenen", "check") {
                open(PAGE_AGENDA, 1)
            }
        }
        val summary = Budget.summary(transactions(), limits(), today.substring(0, 7))
        row(
            "Bu ay net: ${Budget.format(summary.net)}",
            "Gelir ${Budget.format(summary.income)} · Gider ${Budget.format(summary.expense)}",
            "market"
        ) { open(PAGE_BUDGET) }
        val city = city()
        val cached = cachedForecast(city)
        row(
            if (cached == null) "Hava durumu" else "${city.name}: ${cached.first.now.temp.toInt()}° ${WeatherData.describe(cached.first.now.code)}",
            if (cached == null) "Görmek için dokun" else "Ölçüm ${clock(cached.second)}",
            "globe"
        ) { open(PAGE_WEATHER) }
    }

    private fun open(target: String, targetTab: Int = 0) {
        page = target
        tab = targetTab
        intent.putExtra(EXTRA_PAGE, target)
        setContentView(buildScreen())
        render()
    }

    private fun clock(ms: Long): String =
        java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale("tr", "TR")).format(java.util.Date(ms))

    // ---------- Bütçe ----------

    private fun transactions() = ToolJson.readTx(prefs.getString(ToolJson.KEY_TX, null))
    private fun limits() = ToolJson.readLimits(prefs.getString(ToolJson.KEY_LIMITS, null))
    private fun saveTx(list: List<Tx>) = prefs.edit().putString(ToolJson.KEY_TX, ToolJson.writeTx(list)).apply()

    private fun budgetPage() {
        val nav = Ui.row(this)
        nav.addView(Ui.iconBtn(this, "chevron_left", "Önceki ay") { month = Budget.shiftMonth(month, -1); render() })
        nav.addView(
            Ui.text(this, Budget.monthLabel(month), 17f, Pal.TEXT, true).apply { gravity = android.view.Gravity.CENTER },
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        nav.addView(Ui.iconBtn(this, "chevron_right", "Sonraki ay") { month = Budget.shiftMonth(month, 1); render() })
        add(nav)

        val all = transactions()
        val s = Budget.summary(all, limits(), month)
        card("Gelir  ${Budget.format(s.income)}\nGider  ${Budget.format(s.expense)}\nNet  ${Budget.format(s.net)}")

        val carry = Budget.carryOver(all, month) { newId() }
        if (carry.isNotEmpty()) {
            add(Ui.button(this, "Geçen ayın ${carry.size} tekrarlayan kaydını ekle") {
                saveTx(all + carry)
                render()
            })
        }

        if (s.categories.isNotEmpty()) {
            section("Kategoriler (limit için dokun)")
            s.categories.forEach { c ->
                val sub = if (c.limit == null) "Limit yok"
                else "Limit ${Budget.format(c.limit)} · %${c.percent}" + if (c.over) " · AŞILDI" else ""
                row("${c.category}: ${Budget.format(c.spent)}", sub, if (c.over) "info" else "circle_outline") {
                    askLimit(c.category, c.limit)
                }
            }
        }

        section("Yeni kayıt")
        val income = tab == 1
        chips(listOf("Gider", "Gelir"), if (income) 1 else 0) { tab = it; render() }
        val categories = if (income) Budget.INCOME_CATEGORIES else Budget.EXPENSE_CATEGORIES
        var category = categories.first()
        val categoryButton = Ui.button(this, "Kategori: $category") {}
        categoryButton.setOnClickListener {
            AlertDialog.Builder(this).setItems(categories.toTypedArray()) { _, i ->
                category = categories[i]
                categoryButton.text = "Kategori: $category"
            }.show()
        }
        val amount = field("Tutar (ör. 1.250,50)", number = true)
        val description = field("Açıklama (isteğe bağlı)")
        var date = if (selectedDay.startsWith(month)) selectedDay else "$month-01"
        val dateButton = Ui.button(this, "Tarih: ${Days.pretty(date)}") {}
        dateButton.setOnClickListener {
            pickDate(date) { date = it; dateButton.text = "Tarih: ${Days.pretty(it)}" }
        }
        var recurring = false
        val (recurringRow, _) = Ui.switchRow(this, "Her ay tekrarlanır", null, false) { recurring = it }
        add(categoryButton)
        add(amount)
        add(description)
        add(dateButton)
        add(recurringRow)
        add(Ui.primary(this, "Kaydet") {
            val kurus = Budget.parseAmount(amount.text.toString())
            if (kurus == null) {
                toast("Geçerli bir tutar yaz.")
            } else {
                saveTx(transactions() + Tx(newId(), income, kurus, category, description.text.toString().trim(), date, recurring))
                month = date.substring(0, 7)
                render()
            }
        })

        section("Kayıtlar (silmek için dokun)")
        if (s.items.isEmpty()) note("Bu ayda kayıt yok.")
        s.items.forEach { t ->
            val sign = if (t.income) "+" else "−"
            row(
                "$sign${Budget.format(t.kurus)} · ${t.category}",
                listOf(Days.pretty(t.dateIso), t.note, if (t.recurring) "her ay" else "")
                    .filter { it.isNotBlank() }.joinToString(" · "),
                if (t.income) "jplus" else "market"
            ) { confirm("Kayıt silinsin mi?") { saveTx(transactions().filterNot { it.id == t.id }); render() } }
        }
    }

    private fun askLimit(category: String, current: Long?) {
        val input = field("Aylık limit (boş: kaldır)", current?.let { java.math.BigDecimal.valueOf(it, 2).toPlainString().replace('.', ',') }.orEmpty(), number = true)
        AlertDialog.Builder(this).setTitle(category).setView(input)
            .setPositiveButton("Kaydet") { _, _ ->
                val raw = input.text.toString().trim()
                val value = Budget.parseAmount(raw)
                if (raw.isNotEmpty() && value == null) {
                    toast("Geçerli bir tutar yaz.")
                } else {
                    val map = LinkedHashMap(limits())
                    if (value == null) map.remove(category) else map[category] = value
                    prefs.edit().putString(ToolJson.KEY_LIMITS, ToolJson.writeLimits(map)).apply()
                    render()
                }
            }
            .setNegativeButton("Vazgeç", null).show()
    }

    // ---------- Ajanda, alışkanlık, odak ----------

    private fun events(): List<AgendaEvent> {
        val out = ArrayList<AgendaEvent>()
        val tasks = store.tasks()
        for (i in 0 until tasks.length()) {
            val o = tasks.optJSONObject(i) ?: continue
            val due = o.optString("due")
            if (o.optBoolean("d") || !Days.isValid(due)) continue
            val rule = Recurrence.fromId(o.optString("rec"))
            out.add(AgendaEvent(due, o.optString("t"), if (rule == Recurrence.NONE) "Görev" else "Görev · ${rule.label}"))
        }
        val zone = TimeZone.getDefault()
        Reminders.upcoming(this).forEach {
            out.add(AgendaEvent(Days.today(it.time, zone), it.text, "Hatırlatma · ${Reminders.describe(it.time)}"))
        }
        runCatching {
            CareerLocalStore.getListingsOrdered(this, 500).forEach { listing ->
                val end = listing.endDay
                if (listing.saved && end != null) {
                    val iso = Days.of(end / 10_000, end / 100 % 100, end % 100)
                    out.add(AgendaEvent(iso, listing.title, "${listing.institution} · Son başvuru"))
                }
            }
        }
        return out
    }

    private fun openTasksBefore(today: String): Int {
        val tasks = store.tasks()
        return (0 until tasks.length()).count {
            val o = tasks.optJSONObject(it)
            o != null && !o.optBoolean("d") && Days.isValid(o.optString("due")) && o.optString("due") < today
        }
    }

    private fun agendaPage() {
        chips(listOf("Ajanda", "Alışkanlık", "Odak"), tab) { tab = it; render() }
        when (tab) {
            1 -> habitsTab()
            2 -> focusTab()
            else -> calendarTab()
        }
    }

    private fun calendarTab() {
        val year = month.substring(0, 4).toInt()
        val number = month.substring(5, 7).toInt()
        val nav = Ui.row(this)
        nav.addView(Ui.iconBtn(this, "chevron_left", "Önceki ay") { month = Budget.shiftMonth(month, -1); render() })
        nav.addView(
            Ui.text(this, Budget.monthLabel(month), 17f, Pal.TEXT, true).apply { gravity = android.view.Gravity.CENTER },
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        nav.addView(Ui.iconBtn(this, "chevron_right", "Sonraki ay") { month = Budget.shiftMonth(month, 1); render() })
        add(nav)

        val all = events()
        val marked = all.map { it.dateIso }.toSet()
        val names = Ui.row(this)
        listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz").forEach {
            names.addView(
                Ui.text(this, it, 12f, Pal.MUTED, true).apply { gravity = android.view.Gravity.CENTER },
                LinearLayout.LayoutParams(0, -2, 1f)
            )
        }
        add(names, 2)
        val today = Days.today()
        MonthGrid.cells(year, number).chunked(7).forEach { week ->
            val line = Ui.row(this)
            week.forEach { cell ->
                val selected = cell.dateIso == selectedDay
                val color = when {
                    selected -> Pal.ON_ACCENT
                    !cell.inMonth -> Pal.MUTED
                    cell.dateIso == today -> Pal.ACCENT_TEXT
                    else -> Pal.TEXT
                }
                val label = cell.day.toString() + if (cell.dateIso in marked) "\n•" else "\n "
                val view = Ui.text(this, label, 14f, color, cell.dateIso == today).apply {
                    gravity = android.view.Gravity.CENTER
                    if (selected) background = Ui.rounded(Pal.ACCENT, null, dp(12).toFloat())
                    contentDescription = Days.pretty(cell.dateIso) + if (cell.dateIso in marked) ", kayıt var" else ""
                    setOnClickListener {
                        selectedDay = cell.dateIso
                        month = cell.dateIso.substring(0, 7)
                        render()
                    }
                }
                line.addView(view, LinearLayout.LayoutParams(0, dp(48), 1f))
            }
            add(line, 2)
        }

        section(Days.pretty(selectedDay))
        val chosen = all.filter { it.dateIso == selectedDay }
        if (chosen.isEmpty()) note("Bu günde kayıt yok.")
        chosen.forEach { e -> row(e.title, e.detail + " · takvime eklemek için dokun", "reminder") { toCalendar(e) } }

        section("Bu güne görev ekle")
        val text = field("Görev")
        var rule = Recurrence.NONE
        val repeat = Ui.button(this, "Tekrar: ${rule.label}") {}
        repeat.setOnClickListener {
            val values = Recurrence.values()
            AlertDialog.Builder(this).setItems(values.map { it.label }.toTypedArray()) { _, i ->
                rule = values[i]
                repeat.text = "Tekrar: ${rule.label}"
            }.show()
        }
        add(text)
        add(repeat)
        add(Ui.primary(this, "Ekle") {
            val value = text.text.toString().trim()
            if (value.isNotEmpty()) {
                val tasks = store.tasks()
                val task = JSONObject().put("t", value).put("d", false).put("due", selectedDay)
                if (rule != Recurrence.NONE) task.put("rec", rule.id).put("day", selectedDay.substring(8).toInt())
                tasks.put(task)
                store.saveTasks(tasks)
                render()
            }
        })

        val tasks = store.tasks()
        val open = (0 until tasks.length()).filter {
            val o = tasks.optJSONObject(it)
            o != null && !o.optBoolean("d") && Days.isValid(o.optString("due")) && o.optString("due") <= selectedDay
        }
        if (open.isNotEmpty()) {
            section("Tamamlamak için dokun")
            open.forEach { i ->
                val o = tasks.getJSONObject(i)
                row(o.optString("t"), Days.pretty(o.optString("due")), "circle_outline") {
                    store.saveTasks(ToolJson.toggleTask(store.tasks(), i, Days.today()))
                    render()
                }
            }
        }
    }

    private fun toCalendar(e: AgendaEvent) {
        val utc = java.util.GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(e.dateIso.substring(0, 4).toInt(), e.dateIso.substring(5, 7).toInt() - 1, e.dateIso.substring(8).toInt())
        }
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, e.title)
            .putExtra(CalendarContract.Events.DESCRIPTION, e.detail)
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, utc.timeInMillis)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, utc.timeInMillis + 86_400_000L)
        runCatching { startActivity(intent) }.onFailure { toast("Takvim uygulaması bulunamadı.") }
    }

    private fun habitsTab() {
        val today = Days.today()
        val habits = ToolJson.readHabits(prefs.getString(ToolJson.KEY_HABITS, null))
        fun save(list: List<Habit>) {
            prefs.edit().putString(ToolJson.KEY_HABITS, ToolJson.writeHabits(list)).apply()
            render()
        }
        if (habits.isEmpty()) note("Henüz alışkanlık yok.")
        habits.forEach { habit ->
            val s = Habits.stats(habit.done, today)
            val week = s.last7.joinToString(" ") { if (it.second) "●" else "○" }
            row(habit.name, "Seri ${s.current} · en uzun ${s.longest} · $week", if (s.doneToday) "check" else "circle_outline") {
                val done = if (s.doneToday) habit.done - today else habit.done + today
                save(habits.map { if (it.id == habit.id) it.copy(done = done) else it })
            }
            add(Ui.button(this, "Sil: ${habit.name}") {
                confirm("\"${habit.name}\" ve geçmişi silinsin mi?") { save(habits.filterNot { it.id == habit.id }) }
            })
        }
        val name = field("Yeni alışkanlık")
        add(name)
        add(Ui.primary(this, "Ekle") {
            val value = name.text.toString().trim()
            if (value.isNotEmpty()) save(habits + Habit(newId(), value, emptyList()))
        })
    }

    private fun focusTab() {
        val end = prefs.getLong(ToolJson.KEY_FOCUS_END, 0)
        val log = runCatching { JSONObject(prefs.getString(ToolJson.KEY_FOCUS_LOG, "{}") ?: "{}") }.getOrDefault(JSONObject())
        val now = System.currentTimeMillis()
        if (end in 1..now) {
            // Süre ekran kapalıyken dolmuş olabilir; bitiş gününe yazılır.
            val day = Days.today(end)
            log.put(day, log.optInt(day) + 1)
            prefs.edit().putString(ToolJson.KEY_FOCUS_LOG, log.toString()).remove(ToolJson.KEY_FOCUS_END).apply()
        }
        val clock = Ui.text(this, "25:00", 44f, Pal.TEXT, true).apply { gravity = android.view.Gravity.CENTER }
        add(clock)
        if (end > now) {
            timer = object : CountDownTimer(end - now, 500) {
                override fun onTick(left: Long) {
                    val s = (left + 999) / 1000
                    clock.text = "%02d:%02d".format(s / 60, s % 60)
                }

                override fun onFinish() = render()
            }.start()
            add(Ui.button(this, "Durdur") { stopFocus() })
        } else {
            add(Ui.primary(this, "25 dakika başlat") { startFocus(25) })
            add(Ui.button(this, "50 dakika başlat") { startFocus(50) })
        }
        note("Bugün tamamlanan odak: ${log.optInt(Days.today())}. Süre dolunca uygulama kapalıyken de bildirim gelir.")
    }

    private fun startFocus(minutes: Int) {
        val end = System.currentTimeMillis() + minutes * 60_000L
        val text = "$minutes dakikalık odak süresi bitti"
        val item = runCatching { Reminders.add(this, end, text) }
            .getOrElse { Reminders.addFallbackWithWorkManager(this, end, text) }
        prefs.edit().putLong(ToolJson.KEY_FOCUS_END, end).putInt(ToolJson.KEY_FOCUS_ID, item.id).apply()
        if (!Reminders.notificationsEnabled(this)) toast("Bildirim izni kapalı; süre dolunca haber veremem.")
        render()
    }

    private fun stopFocus() {
        Reminders.cancel(this, prefs.getInt(ToolJson.KEY_FOCUS_ID, 0))
        prefs.edit().remove(ToolJson.KEY_FOCUS_END).remove(ToolJson.KEY_FOCUS_ID).apply()
        render()
    }

    // ---------- Hava durumu ----------

    private fun city(): Province {
        val saved = prefs.getString(ToolJson.KEY_CITY, null)
            ?: prefs.getString("career_place", "").orEmpty().substringBefore(',')
        return Provinces.byName(saved) ?: Provinces.all[33]
    }

    private fun cachedForecast(p: Province): Pair<Forecast, Long>? {
        val o = runCatching { JSONObject(prefs.getString(ToolJson.KEY_WEATHER, "") ?: "") }.getOrNull() ?: return null
        if (o.optInt("code") != p.code) return null
        val forecast = WeatherData.parse(o.optString("data")) ?: return null
        return forecast to o.optLong("at")
    }

    private fun weatherPage() {
        val p = city()
        add(Ui.button(this, "İl: ${p.name} (değiştir)") {
            AlertDialog.Builder(this).setItems(Provinces.all.map { it.name }.toTypedArray()) { _, i ->
                prefs.edit().putString(ToolJson.KEY_CITY, Provinces.all[i].name).apply()
                weatherStatus = ""
                render()
            }.show()
        })
        val cached = cachedForecast(p)
        if (cached != null) {
            val (f, at) = cached
            add(Ui.card(this, "${f.now.temp.toInt()}°  ${WeatherData.describe(f.now.code)}\n" +
                "Hissedilen ${f.now.feels.toInt()}° · Nem %${f.now.humidity}\nRüzgar ${f.now.wind.toInt()} km/sa\n" +
                "Güncelleme ${clock(at)}").apply { textSize = ThemeManager.current.scaledSp(18f) })
            section("7 gün")
            f.days.forEach {
                row(
                    "${Days.pretty(it.dateIso)} · ${WeatherData.describe(it.code)}",
                    "${it.min.toInt()}° / ${it.max.toInt()}° · yağış olasılığı %${it.rain}",
                    "globe", null
                )
            }
        }
        if (weatherStatus.isNotEmpty()) note(weatherStatus)
        add(Ui.button(this, "Yenile") { fetchWeather(p) })
        note(WeatherData.ATTRIBUTION)
        val stale = cached == null || System.currentTimeMillis() - cached.second > WeatherData.CACHE_MS
        if (stale && weatherStatus.isEmpty()) fetchWeather(p)
    }

    private fun fetchWeather(p: Province) {
        weatherStatus = "Alınıyor…"
        io.execute {
            val body = runCatching {
                val connection = URL(WeatherData.url(p)).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                try {
                    check(connection.responseCode == 200)
                    connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (body != null && WeatherData.parse(body) != null) {
                    val o = JSONObject().put("code", p.code).put("at", System.currentTimeMillis()).put("data", body)
                    prefs.edit().putString(ToolJson.KEY_WEATHER, o.toString()).apply()
                    weatherStatus = ""
                } else {
                    weatherStatus = "Hava durumu alınamadı. İnterneti kontrol edip Yenile'ye dokun."
                }
                if (page == PAGE_WEATHER) render()
            }
        }
    }

    // ---------- Ön yazı ve mülakat ----------

    private fun letterPage() {
        chips(listOf("Ön yazı", "Mülakat provası"), tab) { tab = it; render() }
        if (tab == 1) interviewTab() else letterTab()
    }

    private fun defaults(): Map<String, String> {
        val cv = prefs.getString("career_cv", "").orEmpty()
        val profile = CareerExpandedEligibility.loadProfile(prefs)
        val education = if (cv.isBlank() || profile.educationLevel == ExtendedEduLevel.UNKNOWN) ""
        else listOf(profile.educationLevel.label, profile.departmentKeywords.firstOrNull().orEmpty())
            .filter { it.isNotBlank() }.joinToString(", ")
        return mapOf(
            "name" to CareerCvDocument.blocks(cv).firstOrNull { it.kind == CareerCvDocument.Kind.TITLE }?.text.orEmpty(),
            "city" to profile.residenceCity,
            "phone" to Regex("(?:\\+90|0)?\\s?5\\d{2}[\\s-]?\\d{3}[\\s-]?\\d{2}[\\s-]?\\d{2}").find(cv)?.value.orEmpty(),
            "email" to Regex("[\\w.+-]+@[\\w-]+\\.[\\w.]+").find(cv)?.value.orEmpty(),
            "education" to education,
            "kpss" to profile.kpssScore?.let { "${profile.kpssType}: $it" }.orEmpty()
        )
    }

    private fun letterTab() {
        if (letterFields.isEmpty()) letterFields.putAll(defaults())
        note("Alanlar CV ve profilinden dolduruldu; göndermeden önce kontrol et.")
        val labels = listOf(
            "institution" to "Kurum", "role" to "Pozisyon", "name" to "Ad soyad", "education" to "Eğitim",
            "kpss" to "Sınav puanı (isteğe bağlı)", "certificates" to "Sertifikalar (virgülle)",
            "highlight" to "Eklemek istediğin cümle", "city" to "İl", "phone" to "Telefon", "email" to "E-posta"
        )
        val inputs = labels.map { (key, label) ->
            add(Ui.text(this, label, 12f, Pal.MUTED), 2)
            val input = field(label, letterFields[key].orEmpty())
            add(input)
            key to input
        }
        chips(LetterTone.values().map { it.label }, letterTone.ordinal) { picked ->
            inputs.forEach { letterFields[it.first] = it.second.text.toString() }
            letterTone = LetterTone.values()[picked]
            render()
        }
        add(Ui.primary(this, "Metni oluştur") primary@{
            inputs.forEach { letterFields[it.first] = it.second.text.toString() }
            fun v(k: String) = letterFields[k].orEmpty()
            if (v("institution").isBlank() || v("role").isBlank()) {
                toast("Önce kurum ve pozisyonu yaz.")
                return@primary
            }
            val text = CoverLetter.generate(
                LetterInput(
                    v("name"), v("city"), v("phone"), v("email"), v("education"), v("kpss"),
                    v("certificates").split(','), v("institution"), v("role"), v("highlight"),
                    Days.pretty(Days.today())
                ),
                letterTone
            )
            prefs.edit().putString(ToolJson.KEY_LETTER, text).apply()
            render()
        })
        val saved = prefs.getString(ToolJson.KEY_LETTER, "").orEmpty()
        if (saved.isNotBlank()) {
            section("Metin (düzenleyebilirsin)")
            val editor = field("Ön yazı", saved, lines = 8)
            add(editor)
            fun keep(): String = editor.text.toString().also { prefs.edit().putString(ToolJson.KEY_LETTER, it).apply() }
            add(Ui.button(this, "Kopyala") { copy(keep()) })
            add(Ui.button(this, "PDF olarak kaydet") {
                keep()
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf")
                    .putExtra(Intent.EXTRA_TITLE, "on_yazi.pdf")
                runCatching { startActivityForResult(intent, REQUEST_LETTER_PDF) }
                    .onFailure { toast("Dosya seçici açılamadı.") }
            })
        }
    }

    private fun interviewTab() {
        note("Soruya dokun: süre başlar, ipucunu görürsün.")
        var lastCategory = ""
        Interview.questions.forEach { q ->
            if (q.category != lastCategory) {
                section(q.category)
                lastCategory = q.category
            }
            row(q.question, "${q.seconds} saniye", "play") { practice(q) }
        }
    }

    private fun practice(q: InterviewQuestion) {
        val body = TextView(this).apply {
            setPadding(dp(24), dp(12), dp(24), 0)
            textSize = 16f
        }
        val dialog = AlertDialog.Builder(this).setTitle(q.question).setView(body)
            .setPositiveButton("Kapat", null).create()
        val countdown = object : CountDownTimer(q.seconds * 1000L, 500) {
            override fun onTick(left: Long) {
                body.text = "Kalan: ${(left + 999) / 1000} sn\n\nİpucu: ${q.hint}"
            }

            override fun onFinish() {
                body.text = "Süre doldu.\n\nİpucu: ${q.hint}"
            }
        }
        dialog.setOnDismissListener { countdown.cancel() }
        dialog.show()
        countdown.start()
    }

    // ---------- Özetle ----------

    private fun summaryPage() {
        note("Metni yapıştır ya da PDF seç. Özet cihazda çıkarılır; metin hiçbir yere gönderilmez.")
        val input = field("Metin", summaryInput, lines = 6).apply { maxLines = 12 }
        add(input)
        add(Ui.primary(this, "Özetle") {
            summaryInput = input.text.toString()
            summaryResult = Summarizer.summarize(summaryInput)
            summaryStatus = ""
            render()
        })
        add(Ui.button(this, "PDF seç (taranmış sayfalar da okunur)") {
            summaryInput = input.text.toString()
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf")
            runCatching { startActivityForResult(intent, REQUEST_SUMMARY_PDF) }
                .onFailure { toast("Dosya seçici açılamadı.") }
        })
        if (summaryStatus.isNotEmpty()) note(summaryStatus)
        val result = summaryResult ?: return
        if (result.warning != null) {
            card(result.warning)
            return
        }
        val text = buildString {
            result.bullets.forEach { append("• ").append(it).append('\n') }
            if (result.dates.isNotEmpty()) append("\nTarihler: ").append(result.dates.joinToString(", "))
            if (result.numbers.isNotEmpty()) append("\nSayılar: ").append(result.numbers.joinToString(", "))
        }.trim()
        section("Özet")
        card(text)
        add(Ui.button(this, "Kopyala") { copy(text) })
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri: Uri = data?.data?.takeIf { resultCode == RESULT_OK } ?: return
        when (requestCode) {
            REQUEST_LETTER_PDF -> {
                val blocks = prefs.getString(ToolJson.KEY_LETTER, "").orEmpty().lines().map {
                    // Boş satır korunur ki paragraflar birleşmesin.
                    CareerCvDocument.Block(CareerCvDocument.Kind.BODY, it.ifBlank { "\u00A0" })
                }
                val ok = runCatching {
                    contentResolver.openOutputStream(uri, "wt")!!.use { CareerCvPdf.write(blocks, it) }
                }.isSuccess
                toast(if (ok) "PDF kaydedildi" else "PDF kaydedilemedi")
            }
            REQUEST_SUMMARY_PDF -> {
                summaryStatus = "PDF okunuyor…"
                summaryResult = null
                render()
                val app = applicationContext
                io.execute {
                    val outcome = runCatching { CareerDocumentImporter.readPdf(app, uri) }.getOrNull()
                    runOnUiThread {
                        if (isDestroyed) return@runOnUiThread
                        when (outcome) {
                            is CareerDocumentImportOutcome.Success -> {
                                summaryInput = outcome.text
                                summaryResult = Summarizer.summarize(outcome.text, 6)
                                summaryStatus = outcome.warnings.joinToString("\n")
                            }
                            is CareerDocumentImportOutcome.Failure -> summaryStatus = outcome.message
                            null -> summaryStatus = "PDF okunamadı."
                        }
                        render()
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PAGE = "page"
        const val PAGE_TODAY = "today"
        const val PAGE_BUDGET = "budget"
        const val PAGE_AGENDA = "agenda"
        const val PAGE_WEATHER = "weather"
        const val PAGE_LETTER = "letter"
        const val PAGE_SUMMARY = "summary"
        const val PAGE_STUDY = "study"
        const val PAGE_DOSSIER = "dossier"
        private const val REQUEST_LETTER_PDF = 41
        private const val REQUEST_SUMMARY_PDF = 42
    }
}
