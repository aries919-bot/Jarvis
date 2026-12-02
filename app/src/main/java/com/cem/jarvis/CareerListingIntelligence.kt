package com.cem.jarvis

import java.net.URI
import java.util.Locale

/**
 * Facts are extracted from the search title/snippet only. They are deliberately not
 * presented as proof that an application is currently open or that a person is eligible.
 */
data class CareerListingFacts(
    val employerGroup: String,
    val applicationChannel: String,
    val noticeType: String,
    val applicationStatus: String,
    val explicitDeadline: String?,
    val quotaText: String?,
    val requirementSignals: List<String>,
    val salaryText: String? = null,
    val workTypeText: String? = null,
    val kpssScoreType: String? = null
)

object CareerTextCleaner {
    private const val MAX_TEXT_CHARS = 20_000
    private val urlExtractRegex = Regex("""https?://\S+""")
    // Doğrusal karmaşıklık: iç içe niceleyici yok (katastrofik geri izleme önlenir).
    private val ocrCodeDumpRegex = Regex(
        """\b(?:[A-Za-zÇĞİÖŞÜçğıöşü]{1,4}[-_]?\d{5,}|\d{5,}[A-Za-z]{1,4}|[Ss]p\d{5,}|[Bb]\d{6,})\b"""
    )
    private val junkSymbolsRegex = Regex("""[#*_~=|]{3,}|-{4,}|_{3,}""")
    private val camelBoundaryRegex = Regex("""([a-zçğıöşü])([A-ZÇĞİÖŞÜ])""")
    private val strayLowerRegex = Regex("""(?<=[A-ZÇĞİÖŞÜ])([üöçşğı])(?=[A-ZÇĞİÖŞÜ])""")
    private val letterDigitBoundaryRegex = Regex("""(?<!\b[Pp])(?<!\b[AaBbCcDdEe])([a-zçğıöşüA-ZÇĞİÖŞÜ]{3,})(\d{2,})""")
    private val digitLetterBoundaryRegex = Regex("""(\d{2,})([a-zçğıöşüA-ZÇĞİÖŞÜ]{3,})""")
    private val punctuationSpaceRegex = Regex("""([,;])([A-Za-zÇĞİÖŞÜçğıöşü])""")
    private val colonSpaceRegex = Regex("""([A-Za-zÇĞİÖŞÜçğıöşü]):([A-Za-zÇĞİÖŞÜçğıöşü0-9])""")
    private val multiSepRegex = Regex("""[-–·|](?:\s+[-–·|])+""")
    private val trimEdgeSepRegex = Regex("""^[\s\-–·|,;:]+|[\s\-–·|,;:]+$""")
    private val multiSpaceRegex = Regex("""\s+""")
    private val sepPartsRegex = Regex("""\s+[—\-|·]\s+""")

    fun cleanText(raw: String): String {
        if (raw.isBlank()) return ""
        val bounded = if (raw.length > MAX_TEXT_CHARS) raw.substring(0, MAX_TEXT_CHARS) else raw
        var text = bounded
            .replace('\u00A0', ' ')
            .replace('\r', ' ')
            .replace('\n', ' ')
        // Protect URLs while cleaning spacing/code tokens
        val urls = ArrayList<String>()
        text = urlExtractRegex.replace(text) { match ->
            val idx = urls.size
            urls += match.value
            " __URL_${idx}__ "
        }
        text = ocrCodeDumpRegex.replace(text, " ")
        text = junkSymbolsRegex.replace(text, " ")
        text = strayLowerRegex.replace(text) { it.value.uppercase(Locale("tr", "TR")) }
        text = camelBoundaryRegex.replace(text, "$1 $2")
        text = letterDigitBoundaryRegex.replace(text, "$1 $2")
        text = digitLetterBoundaryRegex.replace(text, "$1 $2")
        text = punctuationSpaceRegex.replace(text, "$1 $2")
        text = colonSpaceRegex.replace(text, "$1: $2")
        text = multiSepRegex.replace(text, " · ")
        text = trimEdgeSepRegex.replace(text, "")
        text = multiSpaceRegex.replace(text, " ").trim()
        urls.forEachIndexed { idx, url ->
            text = text.replace("__URL_${idx}__", url)
        }
        return deduplicateRepeatedPhrases(text)
    }

    fun cleanTitle(raw: String): String {
        val cleaned = cleanText(if (raw.length > 1000) raw.substring(0, 1000) else raw)
        if (cleaned.isBlank()) return ""
        // Remove exact half duplication: "X Duyurusu X Duyurusu" or "X - X"
        val words = cleaned.split(" ").filter { it.isNotBlank() }
        if (words.size >= 4 && words.size % 2 == 0) {
            val half = words.size / 2
            val firstHalf = words.take(half).joinToString(" ")
            val secondHalf = words.drop(half).joinToString(" ")
            if (firstHalf.equals(secondHalf, ignoreCase = true)) {
                return firstHalf
            }
        }
        val sepParts = cleaned.split(sepPartsRegex).map { it.trim() }.filter { it.isNotBlank() }
        if (sepParts.size >= 2) {
            val distinctParts = ArrayList<String>()
            sepParts.forEach { part ->
                if (distinctParts.none { it.equals(part, ignoreCase = true) }) {
                    distinctParts += part
                }
            }
            if (distinctParts.size != sepParts.size) {
                return distinctParts.joinToString(" · ")
            }
        }
        return cleaned
    }

    fun cleanSnippet(rawSnippet: String, title: String = ""): String {
        var cleaned = cleanText(rawSnippet)
        val cleanTitleText = cleanTitle(title)
        if (cleanTitleText.length >= 10 && cleaned.startsWith(cleanTitleText, ignoreCase = true)) {
            cleaned = cleaned.substring(cleanTitleText.length).trimStart(' ', '-', '—', '·', ':', '|')
        }
        return cleaned
    }

    private fun deduplicateRepeatedPhrases(text: String): String {
        if (text.length < 16) return text
        val segments = text.split(" · ").map { it.trim() }.filter { it.isNotBlank() }
        if (segments.size > 1) {
            val unique = ArrayList<String>()
            segments.forEach { seg ->
                if (unique.none { it.equals(seg, ignoreCase = true) }) {
                    unique += seg
                }
            }
            return unique.joinToString(" · ")
        }
        return text
    }
}

object CareerListingIntelligence {
    private const val MAX_ANALYZE_CHARS = 20_000
    private val whitespaceRegex = Regex("""\s+""")
    private val kpssP94Regex = Regex("""\bkpss[\s/-]*p[\s/-]*94\b""")
    private val kpssP93Regex = Regex("""\bkpss[\s/-]*p[\s/-]*93\b""")
    private val kpssP3Regex = Regex("""\bkpss[\s/-]*p[\s/-]*3\b""")
    private val code2023Regex = Regex("""(?<!\d)2023(?!\d)""")
    private val code3290Regex = Regex("""(?<!\d)3290(?!\d)""")
    private val code2001Regex = Regex("""(?<!\d)2001(?!\d)""")
    private val code2086Regex = Regex("""(?<!\d)2086(?!\d)""")
    private val salaryRangeRegex = Regex("""(\d{1,3}(?:[.,]\d{3})+|\d{4,6})\s*[-–]\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,6})\s*(?:tl|₺|try)\b""")
    private val salarySingleRegex = Regex("""(?:maas|ucret|brut|net|aylik|yevmiye)?\s*[:\-]?\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,6})\s*(?:tl|₺|try)\b(?:\s*(?:brut|net|yevmiye)\b)?""")
    private val vardiyaRegex = Regex("""\b[23]\s*vardiya\b""")
    private val apostropheHyphenRegex = Regex("""['’\-]""")
    private val p94WordRegex = Regex("""\bp\s*94\b""")
    private val p93WordRegex = Regex("""\bp\s*93\b""")
    private val p3WordRegex = Regex("""\bp\s*3\b""")
    private val quotaPatterns = listOf(
        Regex("""toplam\s+(\d[\d.]*)\s*(?:(?:surekli|daimi|sozlesmeli|kadrolu|gecici|mevsimlik)\s+)?(?:kişi|kisi|kişilik|kisilik|personel|işçi|isci|kontenjan|pozisyon|kadro|memur|teknisyen|tekniker)\b"""),
        Regex("""(\d[\d.]*)\s*(?:kişilik|kisilik|kişi|kisi)\s*(?:kadro|personel|alım|alim|kontenjan|pozisyon)?\b"""),
        Regex("""(\d[\d.]*)\s*(?:(?:surekli|daimi|sozlesmeli|kadrolu|gecici|mevsimlik)\s+)?(?:personel|işçi|isci|kontenjan|pozisyon|kadro|memur|teknisyen|tekniker)\b""")
    )

    private fun normalize(value: String): String {
        val bounded = if (value.length > MAX_ANALYZE_CHARS) value.substring(0, MAX_ANALYZE_CHARS) else value
        return bounded.lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(whitespaceRegex, " ")
            .trim()
    }

    fun analyze(title: String, snippet: String, url: String, nowMillis: Long = System.currentTimeMillis()): CareerListingFacts {
        val rawCombined = "$title $snippet"
        val text = normalize(rawCombined)
        val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.") }
            .getOrDefault("")
        val employerGroup = CareerSourceCatalog.recruitmentGroup(title, snippet, url)
        val studentProgram = CareerSourceCatalog.isStudentProgram(title, snippet, url)
        val stage = CareerRecruitmentTracker.detectStage(title, snippet)
        val deadlineSource = CareerListingParser.noticeText(title, snippet)
        val deadline = CareerListingParser.deadlineDate(deadlineSource)
        val deadlineStatus = CareerListingParser.deadlineStatus(deadlineSource, nowMillis)
        val processOnly = !stage.isNullOrBlank() && stage != "BAŞVURU / YENİ ALIM"
        val noticeType = when {
            processOnly -> "İşe alım süreci / sonuç duyurusu"
            studentProgram -> "Öğrenci / staj / gençlik programı"
            stage == "BAŞVURU / YENİ ALIM" -> "Yeni alım / başvuru duyurusu"
            CareerSourceCatalog.isLikelyJobResult(title, snippet) -> "İlan adayı"
            else -> "Kariyer veya kurum duyurusu"
        }
        val applicationStatus = when {
            CareerListingParser.isInactiveStatus(deadlineStatus) ->
                deadlineStatus.orEmpty()
            processOnly -> "SÜREÇ DUYURUSU · Bu kayıt yeni başvuru açıldığını göstermez."
            deadline != null ->
                "SON TARİH BULUNDU · $deadline · Başvurunun hâlâ açık olduğu kaynak sayfasında teyit edilmeli."
            studentProgram ->
                "PROGRAM DURUMU BİLİNMİYOR · Öğrenci/staj başvurularının açık olup olmadığı resmî portalda teyit edilmeli."
            stage == "BAŞVURU / YENİ ALIM" || CareerSourceCatalog.isLikelyJobResult(title, snippet) ->
                "BAŞVURU DURUMU BİLİNMİYOR · Arama özeti aktif başvuruyu kanıtlamaz."
            else -> "AKTİFLİK BİLİNMİYOR · Kaynak sayfasını kontrol et."
        }
        val applicationChannel = when {
            host == "osym.gov.tr" || host.endsWith(".osym.gov.tr") ->
                "ÖSYM · tercih / sınav işlemleri"
            host == "kariyerkapisi.gov.tr" || host.endsWith(".kariyerkapisi.gov.tr") ||
                host == "isealimkariyerkapisi.cbiko.gov.tr" || host.endsWith(".cbiko.gov.tr") ->
                "Kariyer Kapısı · e-Devlet ile başvuru"
            host == "turkiye.gov.tr" || host.endsWith(".turkiye.gov.tr") ->
                "e-Devlet hizmeti · ilgili başvuru ekranını aç"
            host == "ulusalstajprogrami.iskur.gov.tr" ->
                "Ulusal Staj Programı portalı · doğrudan kayıt"
            host == "guc.iskur.gov.tr" ->
                "İŞKUR GÜÇ · program rehberi; başvuru ilgili program portalından"
            host == "staj.iskur.gov.tr" ->
                "İŞKUR Staj Platformu · staj başvuru portalı"
            host == "stajportali.iskur.gov.tr" ->
                "İŞKUR Lise Staj Portalı · ilgili staj başvuru ekranı"
            host == "personeltemin.jandarma.gov.tr" ->
                "Jandarma Personel Temin Sistemi · kurumun kendi personel başvuru portalı"
            host == "esube.iskur.gov.tr" ->
                "İŞKUR e-Şube · açık iş / program başvurusu"
            host == "iskur.gov.tr" ->
                "İŞKUR · ilgili hizmet sayfasında başvuru yolunu doğrula"
            host.endsWith(".iskur.gov.tr") ->
                "İŞKUR alt portalı · sayfada belirtilen başvuru yolunu doğrula"
            host == "edb.adalet.gov.tr" ->
                "Adalet Bakanlığı duyurusu · kayıt Ulusal Staj Programı portalından"
            CareerSourceCatalog.isSecondary(url) ->
                "İlan platformu · işveren ve başvuru adresi doğrulanmalı"
            employerGroup.startsWith("KİT /") || employerGroup.startsWith("Savunma sanayii /") ->
                "İşverenin kendi kariyer/başvuru portalı"
            host.endsWith(".gov.tr") || host.endsWith(".bel.tr") || host.endsWith(".edu.tr") ->
                "Kurumun kendi duyurusu · başvuru yöntemi ilanda belirtilir"
            CareerSourceCatalog.categoryFor(url).contains("İşveren") ||
                CareerSourceCatalog.categoryFor(url).contains("Özel sektör") ->
                "İşverenin kendi kariyer portalı"
            else -> "Başvuru kanalı kaynakta doğrulanmalı"
        }
        val quotaText = extractQuota(text)
        val salaryText = extractSalaryText(rawCombined)
        val workTypeText = detectWorkType(rawCombined)
        val kpssScoreType = detectKpssScoreType(rawCombined)
        val hasKpssP94 = kpssP94Regex.containsMatchIn(text)
        val hasKpssP93 = kpssP93Regex.containsMatchIn(text)
        val hasKpssP3 = kpssP3Regex.containsMatchIn(text)
        val hasAssociateEducation = text.contains("on lisans") || text.contains("onlisans")
        val hasBachelorEducation = !hasAssociateEducation &&
            (text.contains("lisans mezun") || text.contains("lisans diplom"))
        val hasSecondaryEducation = text.contains("ortaogretim") ||
            text.contains("orta ogretim") || text.contains("lise mezunu") ||
            text.contains("lise ve dengi")
        val requirements = buildList {
            if (hasKpssP94) add("KPSS puan türü: P94 · ortaöğretim")
            if (hasKpssP93) add("KPSS puan türü: P93 · ön lisans")
            if (hasKpssP3) add("KPSS puan türü: P3 · lisans")
            if (!hasKpssP94 && hasSecondaryEducation) add("Öğrenim şartı: ortaöğretim/lise · KPSS puan türü ayrıca belirtilmeli")
            if (!hasKpssP93 && hasAssociateEducation) add("Öğrenim şartı: ön lisans · KPSS puan türü ayrıca belirtilmeli")
            if (!hasKpssP3 && hasBachelorEducation) add("Öğrenim şartı: lisans · KPSS puan türü ayrıca belirtilmeli")
            if (text.contains("elektrik") || text.contains("elektrik elektronik")) add("Elektrik alanı/programı ifadesi · diploma kodu ayrıca kontrol edilmeli")
            if (code2023Regex.containsMatchIn(text)) {
                add("Nitelik kodu 2023 ifadesi · ortaöğretim elektrik-elektronik alan/ dal şartını ÖSYM tablosundan doğrula")
            }
            if (code3290Regex.containsMatchIn(text)) {
                add("Nitelik kodu 3290 ifadesi · elektrik / elektrik teknolojisi ön lisans mezuniyeti ve tercih koşullarını doğrula")
            }
            if (code2001Regex.containsMatchIn(text)) {
                add("Nitelik kodu 2001 ifadesi · ortaöğretim mezuniyet şartını resmî tabloda doğrula")
            }
            if (code2086Regex.containsMatchIn(text)) {
                add("Nitelik kodu 2086 ifadesi · raylı sistem alan/ program koşulunu resmî tabloda doğrula")
            }
            if (text.contains("engelli")) add("Engelli aday şartı ifadesi · yalnızca ilgili ilan koşulları için")
            if (text.contains("eski hukumlu") || text.contains("eski hükümlü")) add("Eski hükümlü aday şartı ifadesi · yalnızca ilgili ilan koşulları için")
        }
        return CareerListingFacts(
            employerGroup = employerGroup,
            applicationChannel = applicationChannel,
            noticeType = noticeType,
            applicationStatus = applicationStatus,
            explicitDeadline = deadline,
            quotaText = quotaText,
            requirementSignals = requirements.distinct(),
            salaryText = salaryText,
            workTypeText = workTypeText,
            kpssScoreType = kpssScoreType
        )
    }

    /**
     * Extracts salary text only when an explicit monetary figure or explicit wage phrase appears.
     */
    fun extractSalaryText(text: String): String? {
        val norm = normalize(text)
        val rangeMatch = salaryRangeRegex.find(norm)
        if (rangeMatch != null) {
            return "${rangeMatch.groupValues[1]} - ${rangeMatch.groupValues[2]} TL"
        }
        val singleMatch = salarySingleRegex.find(norm)
        if (singleMatch != null) {
            val rawNum = singleMatch.groupValues[1].replace(".", "").replace(",", "").toLongOrNull()
            if (rawNum != null && rawNum in 500L..500_000L) {
                val mod = when {
                    singleMatch.value.contains("yevmiye") -> " (yevmiye)"
                    singleMatch.value.contains("brut") -> " (brüt)"
                    singleMatch.value.contains("net") -> " (net)"
                    else -> ""
                }
                return "${singleMatch.groupValues[1]} TL$mod"
            }
        }
        if (norm.contains("asgari ucret")) return "Asgari ücret (ilandaki detay kontrol edilmeli)"
        return null
    }

    fun detectWorkType(text: String): String? {
        val norm = normalize(text)
        return when {
            norm.contains("staj") -> "Staj"
            norm.contains("vardiyali") || vardiyaRegex.containsMatchIn(norm) -> "Vardiyalı"
            norm.contains("uzaktan") || norm.contains("home office") || norm.contains("remote") || norm.contains("hibrit") -> "Uzaktan / Hibrit"
            norm.contains("yari zamanli") || norm.contains("part time") -> "Yarı zamanlı"
            norm.contains("tam zamanli") || norm.contains("full time") -> "Tam zamanlı"
            norm.contains("sozlesmeli") -> "Sözleşmeli"
            norm.contains("gecici") -> "Geçici"
            else -> null
        }
    }

    fun detectKpssScoreType(text: String): String? {
        val norm = apostropheHyphenRegex.replace(normalize(text), " ").replace(whitespaceRegex, " ")
        if (listOf("kpss siz", "kpsssiz", "kpss sarti aranmaz", "kpss sarti olmadan", "kpss puani aranmayacaktir", "kpss istenmez").any(norm::contains)) {
            return "KPSS'siz"
        }
        return when {
            p94WordRegex.containsMatchIn(norm) -> "P94"
            p93WordRegex.containsMatchIn(norm) -> "P93"
            p3WordRegex.containsMatchIn(norm) -> "P3"
            else -> null
        }
    }

    /**
     * Extracts only a number explicitly adjacent to a person/position/quota term.
     * A year, date, score or arbitrary number is not treated as a vacancy count.
     */
    fun extractQuota(text: String): String? {
        val normalized = normalize(text)
        val raw = quotaPatterns.asSequence().mapNotNull { it.find(normalized)?.groupValues?.getOrNull(1) }.firstOrNull()
            ?: return null
        val digits = raw.filter(Char::isDigit)
        val count = digits.toLongOrNull() ?: return null
        if (count !in 1L..100_000L) return null
        return raw
    }
}
