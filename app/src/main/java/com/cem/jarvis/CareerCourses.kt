package com.cem.jarvis

import android.content.Context
import android.content.SharedPreferences
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class HalkCourse(
    val number: String,
    val name: String,
    val district: String,
    val institution: String,
    val place: String,
    val startDate: String,
    val endDate: String,
    val hours: String,
    val quota: String,
    val terms: String
) {
    val key: String get() = "$number|$name"
}

/** İstek gövdesi ve il listesi; il listesi sayfanın kendisinden okunur. */
data class CourseForm(
    val provinceField: String,
    /** il adı -> seçenek değeri */
    val provinces: LinkedHashMap<String, String>,
    val fields: LinkedHashMap<String, String>
)

data class CourseResult(
    val courses: List<HalkCourse>,
    val provinces: List<String>,
    val error: String? = null
)

/** MEB e-Yaygın "Açılan Kurslar" sayfası: giriş istemez; il seçilip "Kursları Listele" gönderilir. */
object CareerCourses {
    const val PREF_CITY = "career_course_city"
    const val PREF_NOTIFY = "career_course_notify"
    private const val PREF_SEEN = "career_course_seen_"
    private const val PREF_CHECKED_AT = "career_course_checked_at"
    private const val CHECK_EVERY_MS = 20L * 60L * 60L * 1000L
    private const val MAX_PAGE_BYTES = 4 * 1024 * 1024
    private val tr: Locale = Locale.forLanguageTag("tr")

    fun parseForm(html: String): CourseForm? {
        val doc = Jsoup.parse(html)
        val form = doc.selectFirst("form") ?: return null
        val province = form.select("select[name]").firstOrNull { select ->
            val names = select.select("option").map { CareerCityFilter.normalizeCityToken(it.text()) }
            names.any { "ankara" in it } && names.any { "malatya" in it }
        } ?: return null
        val fields = LinkedHashMap<String, String>()
        form.select("input[name]").forEach { input ->
            when (input.attr("type").lowercase(Locale.ROOT)) {
                "hidden", "text", "" -> fields[input.attr("name")] = input.attr("value")
            }
        }
        form.select("select[name]").forEach { select ->
            val option = select.selectFirst("option[selected]") ?: select.selectFirst("option")
            fields[select.attr("name")] = option?.attr("value").orEmpty()
        }
        if (!addSubmit(form, fields)) return null
        val provinces = LinkedHashMap<String, String>()
        province.select("option").forEach { option ->
            val name = option.text().trim()
            if (name.isNotEmpty() && !name.startsWith("-")) provinces[name] = option.attr("value")
        }
        return CourseForm(province.attr("name"), provinces, fields)
    }

    private fun addSubmit(form: Element, fields: LinkedHashMap<String, String>): Boolean {
        val button = form.select("input[type=submit], input[type=button], input[type=image]")
            .firstOrNull { isListText(it.attr("value") + " " + it.attr("title")) }
        if (button != null && button.attr("name").isNotBlank()) {
            fields[button.attr("name")] = button.attr("value")
            return true
        }
        val link = form.select("a, button, input").firstOrNull {
            isListText(it.text() + " " + it.attr("value"))
        } ?: return false
        val target = Regex("""(?:__doPostBack\(|WebForm_PostBackOptions\()\s*['"]([^'"]+)['"]""")
            .find(link.attr("href") + link.attr("onclick"))?.groupValues?.get(1)
        return when {
            target != null -> { fields["__EVENTTARGET"] = target; fields["__EVENTARGUMENT"] = ""; true }
            link.attr("name").isNotBlank() -> { fields[link.attr("name")] = link.attr("value"); true }
            else -> false
        }
    }

    /** "LİSTELE" gibi büyük harfli yazımlar da eşleşir. */
    private fun isListText(text: String): Boolean = "listele" in CareerCategoryMapper.normalizeTurkish(text)

    /** Sayfa tanınmadığında neyin görüldüğünü kısaca yazar; ekran görüntüsünden düzeltilebilsin. */
    fun diagnose(html: String): String {
        val doc = Jsoup.parse(html)
        val selects = doc.select("select").take(4).joinToString("; ") { s ->
            val options = s.select("option")
            "${s.attr("name").takeLast(30)}(${options.size}: ${options.take(3).joinToString(",") { it.text().take(14) }})"
        }
        val buttons = doc.select("input[type=submit], input[type=button], button, a[href*=__doPostBack]")
            .map { it.attr("value").ifBlank { it.text() }.trim().take(20) }.filter { it.isNotEmpty() }.take(6)
        return "Teşhis: \"${doc.title().take(40)}\" · ${html.length} karakter · form ${doc.select("form").size} · " +
            "seçim kutusu: ${selects.ifBlank { "yok" }} · düğme: ${buttons.joinToString(",").ifBlank { "yok" }}"
    }

    /** null: sonuç tablosu yok. Boş liste: tablo var ama kurs yok. */
    fun parseCourses(html: String): List<HalkCourse>? {
        val doc: Document = Jsoup.parse(html)
        val rows = doc.select("tr")
        fun cells(row: Element) = row.children().toList().filter { it.tagName() == "td" || it.tagName() == "th" }
        fun norm(text: String) = CareerCategoryMapper.normalizeTurkish(text).replace(Regex("[^a-z0-9]"), "")
        val headerIndex = rows.indexOfFirst { row ->
            val names = cells(row).map { norm(it.text()) }
            "kursadi" in names && "kursno" in names
        }
        if (headerIndex < 0) return null
        val header = cells(rows[headerIndex]).map { norm(it.text()) }
        return rows.drop(headerIndex + 1).mapNotNull { row ->
            val values = cells(row).map { it.text().replace('\u00a0', ' ').trim() }
            if (values.size != header.size) return@mapNotNull null
            fun value(vararg names: String): String =
                names.firstNotNullOfOrNull { n -> header.indexOf(n).takeIf { it >= 0 } }?.let { values[it] }.orEmpty()
            val number = value("kursno")
            val name = value("kursadi")
            if (name.isBlank() || number.none(Char::isDigit)) return@mapNotNull null
            HalkCourse(
                number, name, value("ilce"), value("kurum"), value("kursunyapilacagiyer"),
                value("bastarihi"), value("bittarihi"), value("sure"), value("kontenjan"), value("sartlar")
            )
        }.distinctBy { it.key }
    }

    fun findProvince(provinces: Collection<String>, city: String): String? {
        val wanted = CareerCityFilter.normalizeCityToken(city)
        return provinces.firstOrNull { CareerCityFilter.normalizeCityToken(it) == wanted }
    }

    /** Kayıtlı kurs ili; yoksa arama konumundaki il. */
    fun city(prefs: SharedPreferences): String =
        prefs.getString(PREF_CITY, "").orEmpty().ifBlank {
            CareerCityFilter.extractCityOrNull(prefs.getString("career_place", "").orEmpty(), "", "").orEmpty()
        }

    /** Daha önce hiç liste görülmediyse hiçbiri "yeni" sayılmaz. */
    fun newOnes(seen: Set<String>?, courses: List<HalkCourse>): List<HalkCourse> =
        if (seen == null) emptyList() else courses.filter { it.key !in seen }

    fun seen(prefs: SharedPreferences, city: String): Set<String>? =
        prefs.getStringSet(PREF_SEEN + city.uppercase(tr), null)?.toSet()

    fun markSeen(prefs: SharedPreferences, city: String, courses: List<HalkCourse>) {
        val all = courses.map { it.key } + seen(prefs, city).orEmpty()
        prefs.edit().putStringSet(PREF_SEEN + city.uppercase(tr), all.distinct().take(600).toSet()).apply()
    }

    /** Ağ çağrısıdır; arka planda çalıştırın. [city] boşsa yalnız il listesi döner. */
    fun fetch(city: String): CourseResult {
        return try {
            val url = URL(IskurLiveClient.MEB_COURSES_URL)
            val rules = RobotsTxtPolicy.rulesForHost(url.host)
            if (!RobotsTxtPolicy.isPathAllowed(rules, url.path)) {
                return CourseResult(emptyList(), emptyList(), "Site otomatik okumaya izin vermiyor.")
            }
            HostRateLimiter.acquire(url.host, maxOf(rules.crawlDelayMs, 1500L))
            val first = Net.openSafeHttpsConnection(url.toString(), 10_000, 20_000)
            val cookies = cookiesOf(first)
            val html = read(first)
            val form = parseForm(html)
                ?: return CourseResult(emptyList(), emptyList(), "Kurs sayfasının yapısı tanınmadı.\n" + diagnose(html))
            val names = form.provinces.keys.toList()
            if (city.isBlank()) return CourseResult(emptyList(), names)
            val province = findProvince(names, city)
                ?: return CourseResult(emptyList(), names, "$city sitede bulunamadı; ili yeniden seç.")
            val fields = LinkedHashMap(form.fields)
            fields[form.provinceField] = form.provinces.getValue(province)
            HostRateLimiter.acquire(url.host, maxOf(rules.crawlDelayMs, 1500L))
            val courses = parseCourses(post(url, fields, cookies))
                ?: return CourseResult(emptyList(), names, "Sitenin yanıtında kurs tablosu yok.")
            CourseResult(courses, names)
        } catch (e: Exception) {
            CourseResult(emptyList(), emptyList(), "Kurs sayfasına bağlanılamadı: " +
                DiagnosticsSanitizer.maskReason(e.message ?: "bilinmeyen hata"))
        }
    }

    private fun cookiesOf(connection: HttpURLConnection): String {
        connection.responseCode
        return connection.headerFields.entries
            .filter { it.key.equals("Set-Cookie", true) }
            .flatMap { it.value }
            .joinToString("; ") { it.substringBefore(';') }
    }

    private fun read(connection: HttpURLConnection): String = try {
        val code = connection.responseCode
        if (code !in 200..299) throw java.io.IOException("HTTP $code")
        connection.inputStream.use { Net.readLimitedText(it, MAX_PAGE_BYTES) }
    } finally {
        connection.disconnect()
    }

    private fun post(url: URL, fields: Map<String, String>, cookies: String): String {
        val body = fields.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }.toByteArray()
        val connection = url.openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = false
        connection.requestMethod = "POST"
        connection.connectTimeout = 10_000
        connection.readTimeout = 25_000
        connection.doOutput = true
        connection.setRequestProperty("User-Agent", Net.ARIES_SOURCE_USER_AGENT)
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        if (cookies.isNotBlank()) connection.setRequestProperty("Cookie", cookies)
        connection.outputStream.use { it.write(body) }
        return read(connection)
    }

    /** Günde bir kez bakar; yeni kurs varsa bildirir. */
    fun notifyNew(context: Context, prefs: SharedPreferences, nowMs: Long = System.currentTimeMillis()) {
        val city = city(prefs)
        if (city.isBlank() || !prefs.getBoolean(PREF_NOTIFY, false)) return
        if (CareerQuietHours.isQuietHours() || nowMs - prefs.getLong(PREF_CHECKED_AT, 0L) < CHECK_EVERY_MS) return
        val result = fetch(city)
        if (result.error != null) return
        val fresh = newOnes(seen(prefs, city), result.courses)
        if (fresh.isNotEmpty()) {
            CareerLocalSyncScheduler.showSimpleNotification(
                context = context,
                notificationId = 8110,
                title = "$city: ${fresh.size} yeni Halk Eğitim kursu",
                text = fresh.take(4).joinToString(", ") { it.name },
                targetPage = CareerTabMapper.TAB_LISTINGS,
                openUrl = IskurLiveClient.MEB_COURSES_URL
            )
        }
        markSeen(prefs, city, result.courses)
        prefs.edit().putLong(PREF_CHECKED_AT, nowMs).apply()
    }
}
