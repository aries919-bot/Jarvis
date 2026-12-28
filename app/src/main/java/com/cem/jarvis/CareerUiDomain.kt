package com.cem.jarvis

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object CareerCategoryMapper {
    val UI_CATEGORIES = listOf(
        "KPSS'li Kamu",
        "KPSS'siz Kamu",
        "Özel Sektör",
        "Belediye",
        "Kurum",
        "Büyük Şirket",
        "Staj",
        "Kura"
    )
    const val FALLBACK_CATEGORY = "Sınıflandırılamadı"

    fun isPublicCategory(category: String): Boolean = category in setOf(
        "KPSS'li Kamu", "KPSS'siz Kamu", "Belediye", "Kurum", "Kura"
    )

    fun mapToUiCategory(title: String, snippet: String, url: String): String {
        val group = CareerSourceCatalog.recruitmentGroup(title, snippet, url)
        val cat = CareerSourceCatalog.categoryFor(url).lowercase(Locale("tr", "TR"))
        val normText = normalizeTurkish("$title $snippet $url")

        if (group == "Öğrenci / staj / gençlik programı" || CareerSourceCatalog.isStudentProgram(title, snippet, url)) {
            return "Staj"
        }
        if (group == "Kura ile kamu alımı" ||
            group == "Kura duyurusu · statü doğrulanmalı" ||
            group == "Kura duyurusu · şirket süreci doğrulanmalı"
        ) {
            return "Kura"
        }
        if (cat.contains("belediye") || normText.contains("belediyesi") || normText.contains(".bel.tr")) {
            return "Belediye"
        }
        val isNoKpss = group == "KPSS'siz kamu alımı" ||
            normText.contains("kpss siz") ||
            normText.contains("kpss sarti aranmaz") ||
            normText.contains("kpss sarti olmadan")
        if (isNoKpss && (group.contains("kamu", true) || CareerCategoryMapper.normalizeTurkish(cat).contains("iskur") || CareerCategoryMapper.normalizeTurkish(cat).contains("kamu"))) {
            return "KPSS'siz Kamu"
        }
        if (group == "KPSS ile kamu alımı" ||
            (group == "KPSS / şartı doğrulanmalı" && normText.contains("kpss"))
        ) {
            return "KPSS'li Kamu"
        }
        if (group == "Savunma sanayii / şirket alımı" ||
            group == "KİT / kamu şirketi alımı · usul doğrulanmalı" ||
            cat.contains("savunma sanayii") ||
            cat.contains("işveren kariyer portalı") ||
            (CareerSourceCatalog.isTrustedUrl(url) && cat.contains("büyük şirket"))
        ) {
            return "Büyük Şirket"
        }
        if (group == "Kamu / kamu bağlantılı" ||
            cat.contains("kamu") ||
            cat.contains("resmî") ||
            (CareerSourceCatalog.isTrustedUrl(url) && cat.contains("üniversite"))
        ) {
            return "Kurum"
        }
        if (CareerSourceCatalog.isSecondary(url) ||
            (CareerSourceCatalog.isTrustedUrl(url) && (group == "Özel sektör" || cat.contains("özel sektör"))) ||
            (group == "Özel sektör" && (
                normText.contains("sirket") || normText.contains("fabrika") ||
                    normText.contains("sanayi") || normText.contains("ozel sektor")
                ))
        ) {
            return "Özel Sektör"
        }
        return FALLBACK_CATEGORY
    }

    private const val MAX_NORM_CHARS = 20_000
    private const val MAX_DOC_CHARS = 120_000
    private val whitespaceRegex = Regex("\\s+")

    private val kpssSpellingRegex = Regex("""kpss\s*[-–]?\s*\(?\s*p\s*[-–.]?\s*(\d{1,3})\b""")

    internal fun normalizeTurkish(value: String): String {
        val bounded = if (value.length > MAX_NORM_CHARS) value.take(MAX_NORM_CHARS) else value
        return bounded.lowercase(Locale("tr", "TR"))
            .replace('ı', 'i')
            .replace('ş', 's')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace('â', 'a')
            .replace('î', 'i')
            .replace('û', 'u')
            .replace(whitespaceRegex, " ")
            .replace(kpssSpellingRegex, "kpss p$1")
            .trim()
    }
    /** Uzun resmî belge için: tek parça sınırında durmaz, kaldığı yerden devam edip tamamını işler. */
    internal fun normalizeTurkishFull(value: String): String {
        val text = if (value.length > MAX_DOC_CHARS) value.take(MAX_DOC_CHARS) else value
        val parts = ArrayList<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(start + MAX_NORM_CHARS - 1_000, text.length)
            if (end < text.length) {
                var space = end
                while (space > start && !text[space].isWhitespace()) space--
                if (space > start) end = space
            }
            parts += normalizeTurkish(text.substring(start, end))
            start = end
        }
        return parts.joinToString(" ")
    }

}

object CareerDateRules {
    private val trLocale = Locale("tr", "TR")
    private val istanbulTz: TimeZone = TimeZone.getTimeZone("Europe/Istanbul")

    data class DeadlineSummary(
        val formattedDate: String,
        val remainingDays: Long?,
        val label: String,
        val isExpired: Boolean
    )

    private fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance(istanbulTz, trLocale).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun analyzeDeadline(
        title: String,
        snippet: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DeadlineSummary {
        val notice = CareerListingParser.noticeText(title, snippet)
        val rawStatus = CareerListingParser.deadlineStatus(notice, nowMillis)
        val dateText = CareerListingParser.deadlineDate(notice, nowMillis)
        if (dateText == null) {
            val closed = CareerListingParser.isInactiveStatus(rawStatus)
            return DeadlineSummary(
                formattedDate = "--",
                remainingDays = null,
                label = if (closed) "Süresi doldu" else "Tarih ilanda",
                isExpired = closed
            )
        }

        val parser = SimpleDateFormat("dd.MM.yyyy", trLocale).apply {
            isLenient = false
            timeZone = istanbulTz
        }
        val parsedDate = runCatching { parser.parse(dateText) }.getOrNull()
            ?: return DeadlineSummary(
                "--",
                null,
                if (CareerListingParser.isInactiveStatus(rawStatus)) "Süresi doldu" else "Tarih ilanda",
                CareerListingParser.isInactiveStatus(rawStatus)
            )

        val formatted = SimpleDateFormat("d MMMM yyyy", trLocale).apply {
            timeZone = istanbulTz
        }.format(parsedDate)

        val todayStart = startOfDayMillis(nowMillis)
        val deadlineStart = startOfDayMillis(parsedDate.time)
        val days = TimeUnit.MILLISECONDS.toDays(deadlineStart - todayStart)
        val expiredByTime = CareerListingParser.isInactiveStatus(rawStatus) || days < 0L
        val label = when {
            expiredByTime -> "$formatted · Süresi doldu"
            days == 0L -> "$formatted · Bugün son gün"
            else -> "$formatted · $days gün kaldı"
        }
        return DeadlineSummary(
            formattedDate = formatted,
            remainingDays = days,
            label = label,
            isExpired = expiredByTime
        )
    }

    fun isExpired(
        title: String,
        snippet: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean = analyzeDeadline(title, snippet, nowMillis).isExpired
}

object CareerCityFilter {
    private const val MAX_CITY_CHARS = 20_000
    private val trLocale = Locale("tr", "TR")
    private val nonAlnumRegex = Regex("[^a-z0-9 ]")
    private val whitespaceRegex = Regex("\\s+")

    fun normalizeCityToken(raw: String): String {
        val bounded = if (raw.length > MAX_CITY_CHARS) raw.take(MAX_CITY_CHARS) else raw
        return bounded.trim()
            .lowercase(trLocale)
            .replace('ı', 'i')
            .replace('ş', 's')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace('â', 'a')
            .replace('î', 'i')
            .replace('û', 'u')
            .replace(nonAlnumRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun isAllTurkey(selectedLocation: String): Boolean {
        val norm = normalizeCityToken(selectedLocation)
        return norm.isBlank() || norm == "turkiye" || norm == "turkiye geneli" || norm == "tumu"
    }

    fun matchesLocation(title: String, snippet: String, url: String, selectedLocation: String): Boolean {
        if (isAllTurkey(selectedLocation)) return true
        val cityTokens = selectedLocation.split(',', ';', '/')
            .map(::normalizeCityToken)
            .filter {
                it.length >= 3 &&
                    it != "turkiye" &&
                    it != "turkiye geneli" &&
                    !it.contains("servis") &&
                    !it.contains("konaklama")
            }
        if (cityTokens.isEmpty()) return true
        val haystack = normalizeCityToken("$title $snippet $url")
        return cityTokens.any { token ->
            Regex("""(?<![a-z0-9])${Regex.escape(token)}(?![a-z0-9])""").containsMatchIn(haystack) ||
                haystack.contains(token)
        }
    }

    private val knownProvinces = listOf(
        "Adana", "Adıyaman", "Afyonkarahisar", "Ağrı", "Amasya", "Ankara", "Antalya", "Artvin",
        "Aydın", "Balıkesir", "Bilecik", "Bingöl", "Bitlis", "Bolu", "Burdur", "Bursa", "Çanakkale",
        "Çankırı", "Çorum", "Denizli", "Diyarbakır", "Edirne", "Elazığ", "Erzincan", "Erzurum", "Eskişehir",
        "Gaziantep", "Giresun", "Gümüşhane", "Hakkâri", "Hatay", "Isparta", "Mersin", "İstanbul", "İzmir",
        "Kars", "Kastamonu", "Kayseri", "Kırklareli", "Kırşehir", "Kocaeli", "Konya", "Kütahya", "Malatya",
        "Manisa", "Kahramanmaraş", "Mardin", "Muğla", "Muş", "Nevşehir", "Niğde", "Ordu", "Rize", "Sakarya",
        "Samsun", "Siirt", "Sinop", "Sivas", "Tekirdağ", "Tokat", "Trabzon", "Tunceli", "Şanlıurfa",
        "Uşak", "Van", "Yozgat", "Zonguldak", "Aksaray", "Bayburt", "Karaman", "Kırıkkale", "Batman",
        "Şırnak", "Bartın", "Ardahan", "Iğdır", "Yalova", "Karabük", "Kilis", "Osmaniye", "Düzce"
    )

    val MALATYA_DISTRICTS = listOf(
        "Tümü", "Battalgazi", "Yeşilyurt", "Akçadağ", "Arapgir", "Arguvan",
        "Darende", "Doğanşehir", "Doğanyol", "Hekimhan", "Kale", "Kuluncak", "Pütürge", "Yazıhan"
    )

    private val provinceMatchers: List<Pair<String, Regex>> by lazy {
        knownProvinces.map { city ->
            val norm = normalizeCityToken(city)
            city to Regex("""(?<![a-z0-9])${Regex.escape(norm)}(?![a-z0-9])""")
        }
    }

    private val districtMatchers: List<Pair<String, Regex>> by lazy {
        MALATYA_DISTRICTS.drop(1).map { district ->
            val norm = normalizeCityToken(district)
            district to Regex("""(?<![a-z0-9])${Regex.escape(norm)}(?![a-z0-9])""")
        }
    }

    /** Adında il geçmeyen ama yeri belli kurumlar. */
    private val placeAliases = listOf(
        "Kocaeli" to "gebze", "Adana" to "cukurova universitesi", "Kayseri" to "erciyes universitesi",
        "Malatya" to "inonu universitesi", "Elazığ" to "firat universitesi", "Diyarbakır" to "dicle universitesi",
        "Şanlıurfa" to "harran universitesi", "Tunceli" to "munzur universitesi", "Bursa" to "uludag universitesi",
        "İzmir" to "ege universitesi", "Antalya" to "akdeniz universitesi", "Ankara" to "gazi universitesi",
        "Ankara" to "hacettepe", "Erzurum" to "ataturk universitesi", "Trabzon" to "karadeniz teknik",
        "Konya" to "selcuk universitesi", "Denizli" to "pamukkale universitesi", "Nevşehir" to "kapadokya alan"
    ).map { (city, word) -> city to Regex("""(?<![a-z0-9])${Regex.escape(word)}(?![a-z0-9])""") }

    /** Metinde geçen iller, geçtikleri sıraya göre. */
    private fun citiesIn(text: String): List<String> {
        val haystack = normalizeCityToken(text)
        if (haystack.isEmpty()) return emptyList()
        return (provinceMatchers + placeAliases)
            .mapNotNull { (city, regex) -> regex.find(haystack)?.let { it.range.first to city } }
            .sortedBy { it.first }
            .map { it.second }
            .distinct()
    }

    /**
     * Önce başlık, sonra adres; açıklama metninde yalnız tek il geçiyorsa o alınır.
     * Birden çok il geçen metinden tahmin yapılmaz.
     */
    fun extractCityOrNull(title: String, snippet: String, url: String): String? =
        citiesIn(title).firstOrNull()
            ?: citiesIn(url).firstOrNull()
            ?: citiesIn(snippet).singleOrNull()

    fun extractMalatyaDistrictOrNull(title: String, snippet: String, url: String): String? {
        val haystack = normalizeCityToken("$title $snippet $url")
        return districtMatchers.firstOrNull { (_, regex) -> regex.containsMatchIn(haystack) }?.first
    }
}

data class CareerAdvancedFilter(
    val salaryOnly: Boolean = false,
    val malatyaDistrict: String = "Tümü",
    val workType: String = "Tümü",
    val kpssType: String = "Tümü",
    val sortByDeadlineFirst: Boolean = true
) {
    fun hasActiveFilters(): Boolean =
        salaryOnly || malatyaDistrict != "Tümü" || workType != "Tümü" || kpssType != "Tümü" || !sortByDeadlineFirst

    fun activeCount(): Int {
        var c = 0
        if (salaryOnly) c++
        if (malatyaDistrict != "Tümü") c++
        if (workType != "Tümü") c++
        if (kpssType != "Tümü") c++
        if (!sortByDeadlineFirst) c++
        return c
    }

    fun matches(title: String, snippet: String, url: String): Boolean {
        val facts = CareerListingIntelligence.analyze(title, snippet, url)
        if (salaryOnly && facts.salaryText.isNullOrBlank()) return false
        if (malatyaDistrict != "Tümü") {
            val matchTarget = if (malatyaDistrict == "Malatya") "Malatya" else malatyaDistrict
            if (!CareerCityFilter.matchesLocation(title, snippet, url, matchTarget)) return false
        }
        if (workType != "Tümü") {
            val detected = facts.workTypeText.orEmpty()
            if (!detected.equals(workType, ignoreCase = true)) return false
        }
        if (kpssType != "Tümü") {
            val detectedKpss = facts.kpssScoreType.orEmpty()
            if (!detectedKpss.equals(kpssType, ignoreCase = true)) return false
        }
        return true
    }

    companion object {
        val WORK_TYPE_OPTIONS = listOf("Tümü", "Vardiyalı", "Tam zamanlı", "Uzaktan / Hibrit", "Sözleşmeli")
        val KPSS_TYPE_OPTIONS = listOf("Tümü", "P94", "P93", "P3", "KPSS'siz")
    }
}

sealed class CareerCardStructuredFields {
    data class PublicFields(
        val category: String,
        val institution: String,
        val cadreTitle: String,
        val kpssRequirement: String,
        val applicationChannel: String,
        val deadlineText: String,
        val quotaText: String = "--",
        val salaryText: String = "--"
    ) : CareerCardStructuredFields()

    data class PrivateFields(
        val category: String,
        val company: String,
        val position: String,
        val location: String,
        val workType: String,
        val deadlineText: String,
        val quotaText: String = "--",
        val salaryText: String = "--"
    ) : CareerCardStructuredFields()
}

object CareerCardFieldExtractor {
    private val genericAggregatorNames = setOf(
        "kariyer.net", "eleman.net", "secretcv", "yenibiriş", "işbul.net",
        "manpower türkiye", "jooble türkiye", "bilinmeyen kaynak",
        "memur 365", "memurlar.net", "kamu ilan sistemi", "kamu ilan sistemi (sbb)"
    )

    private val institutionSuffixRegex = Regex(
        """^(.+?\b(?:Bakanlığı|Başkanlığı|Akademisi|Kurumu|Müdürlüğü|Genel\s+Müdürlüğü|Üniversitesi|Belediyesi|Valiliği|Kaymakamlığı|Enstitüsü|Fakültesi|Hastanesi|Komutanlığı|Müftülüğü|Rektörlüğü|Ajansı|Barosu|Odası|Tesisleri|A\.Ş\.))\b""",
        RegexOption.IGNORE_CASE
    )
    private val firstDigitPrefixRegex = Regex("""^(.+?)\s+\d+\b""")
    private val nonInstitutionLeadWords = setOf(
        "acil", "yeni", "güncel", "guncel", "kpss", "ekpss", "kpsssiz", "ekpsssiz", "ales", "ilan", "duyuru",
        "son", "tüm", "tum", "kamu", "personel", "işçi", "isci", "memur", "alımları", "alim"
    )

    /**
     * Extracts institution name from listing title without breaking on " - ".
     * Checks institution keywords (including Akademisi, Başkanlığı, Kurumu, Müdürlüğü),
     * then falls back to the prefix before the first digit (e.g. "TÜBA 5 SÜREKLİ..." -> "TÜBA").
     */
    fun extractInstitutionFromTitle(rawTitle: String): String? {
        val cleaned = rawTitle.replace(Regex("""\s+"""), " ").trim()
        if (cleaned.length < 3) return null

        val suffixMatch = institutionSuffixRegex.find(cleaned)
        if (suffixMatch != null) {
            val candidate = suffixMatch.groupValues[1]
                .trim()
                .trimEnd('(', ',', ':', '/', ';')
                .trim()
            if (candidate.length in 3..100 &&
                genericAggregatorNames.none { candidate.lowercase(Locale("tr", "TR")).contains(it) }
            ) {
                return candidate
            }
        }

        val digitMatch = firstDigitPrefixRegex.find(cleaned)
        if (digitMatch != null) {
            val prefix = digitMatch.groupValues[1]
                .trim()
                .trimEnd('(', ',', ':', '/', ';')
                .trim()
            val lower = prefix.lowercase(Locale("tr", "TR"))
            val containsNonInstitutionLeadWord = Regex("""[\p{L}]+""")
                .findAll(lower)
                .any { it.value in nonInstitutionLeadWords }
            if (prefix.length in 2..85 &&
                !containsNonInstitutionLeadWord &&
                // "Zonguldak İçin 57 işçi" bir kurum adı değil, görev yeri ifadesidir.
                !lower.endsWith(" için") &&
                !lower.startsWith("kpss") &&
                !lower.startsWith("ekpss") &&
                !lower.startsWith("ales") &&
                genericAggregatorNames.none { lower.contains(it) }
            ) {
                return prefix
            }
        }
        return null
    }

    private val parenTurkishDateRangeRegex = Regex(
        """\(\s*\d{1,2}\s+[\p{L}]{3,12}(?:\s+\d{4})?\s*[-–]\s*\d{1,2}\s+[\p{L}]{3,12}(?:\s+\d{4})?\s*\)?""",
        RegexOption.IGNORE_CASE
    )
    private val parenNumericDateRangeRegex = Regex(
        """\(\s*\d{1,2}[./-]\d{1,2}[./-]\d{2,4}\s*[-–]\s*\d{1,2}[./-]\d{1,2}[./-]\d{2,4}\s*\)?"""
    )
    private val trailingTurkishDateRangeRegex = Regex(
        """(?:\s*[-–|·]\s*|\s+)\d{1,2}\s+[\p{L}]{3,12}(?:\s+\d{4})?\s*[-–]\s*\d{1,2}\s+[\p{L}]{3,12}(?:\s+\d{4})?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val trailingNumericDateRangeRegex = Regex(
        """(?:\s*[-–|·]\s*|\s+)\d{1,2}[./-]\d{1,2}[./-]\d{2,4}\s*[-–]\s*\d{1,2}[./-]\d{1,2}[./-]\d{2,4}\s*$"""
    )

    fun stripDateRangeFromPositionTitle(rawTitle: String): String {
        val cleaned = rawTitle
            .replace(parenTurkishDateRangeRegex, " ")
            .replace(parenNumericDateRangeRegex, " ")
            .replace(trailingTurkishDateRangeRegex, " ")
            .replace(trailingNumericDateRangeRegex, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimEnd('(', '-', '–', '·', ',')
            .trim()
        return cleaned.ifBlank { rawTitle.trim() }
    }

    fun extract(
        title: String,
        snippet: String,
        url: String,
        nowMillis: Long = System.currentTimeMillis()
    ): CareerCardStructuredFields {
        val uiCategory = CareerCategoryMapper.mapToUiCategory(title, snippet, url)
        val facts = CareerListingIntelligence.analyze(title, snippet, url, nowMillis)
        val deadline = CareerDateRules.analyzeDeadline(title, snippet, nowMillis)
        val rawQuota = CareerTitleQuota.fromTitle(title) ?: facts.quotaText?.takeIf { it.isNotBlank() }
        val quota = if (rawQuota != null) {
            if (rawQuota.all { it.isDigit() || it == '.' }) "$rawQuota kadro" else rawQuota
        } else {
            "--"
        }
        val sourceName = CareerSourceCatalog.sourceName(url)
            .substringBefore(" – ")
            .trim()
            .takeIf { raw ->
                raw.isNotBlank() && genericAggregatorNames.none { raw.lowercase(Locale("tr", "TR")).contains(it) }
            }

        val cleanTitle = title.trim().ifBlank { "--" }
        val cleanPositionTitle = if (cleanTitle == "--") "--" else stripDateRangeFromPositionTitle(cleanTitle)
        val titleInstitution = extractInstitutionFromTitle(cleanTitle)
        val norm = CareerCategoryMapper.normalizeTurkish("$title $snippet")

        if (CareerCategoryMapper.isPublicCategory(uiCategory)) {
            val institution = titleInstitution ?: sourceName ?: "--"
            val cadreTitle = cleanPositionTitle
            val kpss = when {
                facts.requirementSignals.any { it.startsWith("KPSS") } ->
                    facts.requirementSignals.filter { it.startsWith("KPSS") }.joinToString(" · ")
                norm.contains("kpss siz") || norm.contains("kpss sarti aranmaz") -> "KPSS'siz"
                norm.contains("kpss") -> "KPSS (detay ilanda)"
                else -> "--"
            }
            val channel = facts.applicationChannel.ifBlank { "--" }
            return CareerCardStructuredFields.PublicFields(
                category = uiCategory,
                institution = institution,
                cadreTitle = cadreTitle,
                kpssRequirement = kpss,
                applicationChannel = channel,
                deadlineText = deadline.label,
                quotaText = quota,
                salaryText = facts.salaryText ?: "--"
            )
        } else {
            val company = sourceName ?: titleInstitution ?: "--"
            val location = CareerCityFilter.extractCityOrNull(title, snippet, url) ?: "--"
            val workType = facts.workTypeText ?: "--"
            return CareerCardStructuredFields.PrivateFields(
                category = uiCategory,
                company = company,
                position = cleanPositionTitle,
                location = location,
                workType = workType,
                deadlineText = deadline.label,
                quotaText = quota,
                salaryText = facts.salaryText ?: "--"
            )
        }
    }
}

data class SavedCareerSearch(
    val id: String,
    val what: String,
    val where: String,
    val ariesFocus: Boolean,
    val notificationsEnabled: Boolean,
    val lastResultCount: Int?,
    val newResultCount: Int?,
    val createdAtMs: Long,
    val lastRunAtMs: Long
)

object CareerSavedSearchStore {
    const val KEY_SAVED_SEARCHES = "career_saved_searches_v1"

    fun read(prefs: SharedPreferences): List<SavedCareerSearch> {
        val arr = runCatching { JSONArray(prefs.getString(KEY_SAVED_SEARCHES, "[]")) }.getOrDefault(JSONArray())
        val out = ArrayList<SavedCareerSearch>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            val what = o.optString("what").trim()
            if (id.isBlank() || what.isBlank()) continue
            out += SavedCareerSearch(
                id = id,
                what = what,
                where = o.optString("where", "Türkiye").trim().ifBlank { "Türkiye" },
                ariesFocus = o.optBoolean("ariesFocus", true),
                notificationsEnabled = o.optBoolean("notificationsEnabled", false),
                lastResultCount = if (o.has("lastResultCount") && !o.isNull("lastResultCount")) o.optInt("lastResultCount") else null,
                newResultCount = if (o.has("newResultCount") && !o.isNull("newResultCount")) o.optInt("newResultCount") else null,
                createdAtMs = o.optLong("createdAtMs", 0L),
                lastRunAtMs = o.optLong("lastRunAtMs", 0L)
            )
        }
        return out
    }

    fun write(prefs: SharedPreferences, items: List<SavedCareerSearch>) {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
                .put("id", item.id)
                .put("what", item.what)
                .put("where", item.where)
                .put("ariesFocus", item.ariesFocus)
                .put("notificationsEnabled", item.notificationsEnabled)
                .put("createdAtMs", item.createdAtMs)
                .put("lastRunAtMs", item.lastRunAtMs)
            if (item.lastResultCount != null) obj.put("lastResultCount", item.lastResultCount)
            if (item.newResultCount != null) obj.put("newResultCount", item.newResultCount)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_SAVED_SEARCHES, arr.toString()).apply()
    }

    fun upsert(prefs: SharedPreferences, entry: SavedCareerSearch): List<SavedCareerSearch> {
        val current = read(prefs).toMutableList()
        val existingIdx = current.indexOfFirst {
            it.id == entry.id ||
                (it.what.equals(entry.what, ignoreCase = true) && it.where.equals(entry.where, ignoreCase = true))
        }
        if (existingIdx >= 0) {
            current[existingIdx] = entry
        } else {
            current.add(0, entry)
        }
        val bounded = current.take(20)
        write(prefs, bounded)
        return bounded
    }

    fun delete(prefs: SharedPreferences, id: String): List<SavedCareerSearch> {
        val next = read(prefs).filterNot { it.id == id }
        write(prefs, next)
        return next
    }
}

object CareerListingSort {
    private fun sourceRank(url: String): Int = when {
        CareerSourceCatalog.isTrustedUrl(url) &&
            !CareerSourceCatalog.isSecondary(url) &&
            !CareerSourceCatalog.isNewsDiscoverySource(url) -> 0
        CareerSourceCatalog.isTrustedUrl(url) -> 1
        else -> 2
    }

    fun sortActiveHits(
        hits: List<Net.Hit>,
        role: String = "",
        city: String = "",
        nowMillis: Long = System.currentTimeMillis(),
        sortByDeadlineFirst: Boolean = true
    ): List<Net.Hit> {
        if (!sortByDeadlineFirst) {
            return hits.sortedWith(
                compareByDescending<Net.Hit> { hit ->
                    CareerEligibility.relevance(hit.title, hit.snippet, city.ifBlank { role })
                }.thenBy { hit -> sourceRank(hit.url) }
            )
        }
        return hits.sortedWith(
            compareBy<Net.Hit>(
                { hit ->
                    val d = CareerDateRules.analyzeDeadline(hit.title, hit.snippet, nowMillis)
                    if (!d.isExpired && d.remainingDays != null && d.remainingDays >= 0L) 0 else 1
                },
                { hit ->
                    val d = CareerDateRules.analyzeDeadline(hit.title, hit.snippet, nowMillis)
                    d.remainingDays?.takeIf { !d.isExpired && it >= 0L } ?: Long.MAX_VALUE
                },
                { hit -> sourceRank(hit.url) }
            ).thenByDescending { hit ->
                CareerEligibility.relevance(hit.title, hit.snippet, city.ifBlank { role })
            }
        )
    }

    fun sortActiveJson(
        items: List<JSONObject>,
        nowMillis: Long = System.currentTimeMillis(),
        sortByDeadlineFirst: Boolean = true
    ): List<JSONObject> {
        if (!sortByDeadlineFirst) {
            return items.sortedWith(
                compareByDescending<JSONObject> { it.optInt("profileMatchScore", 0) }
                    .thenBy { item -> sourceRank(item.optString("url")) }
                    .thenByDescending { it.optLong("createdAt", 0L) }
            )
        }
        return items.sortedWith(
            compareBy<JSONObject>(
                { item ->
                    val d = CareerDateRules.analyzeDeadline(item.optString("title"), item.optString("snippet"), nowMillis)
                    if (!d.isExpired && d.remainingDays != null && d.remainingDays >= 0L) 0 else 1
                },
                { item ->
                    val d = CareerDateRules.analyzeDeadline(item.optString("title"), item.optString("snippet"), nowMillis)
                    d.remainingDays?.takeIf { !d.isExpired && it >= 0L } ?: Long.MAX_VALUE
                },
                { item -> sourceRank(item.optString("url")) }
            ).thenByDescending { it.optInt("profileMatchScore", 0) }
                .thenByDescending { it.optLong("createdAt", 0L) }
        )
    }
}
