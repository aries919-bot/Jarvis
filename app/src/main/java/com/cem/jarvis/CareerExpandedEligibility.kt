package com.cem.jarvis

import android.content.SharedPreferences
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

enum class MilitaryOption(val id: String, val label: String) {
    UNKNOWN("unknown", "Belirtilmedi"),
    DONE("done", "Yaptı"),
    DEFERRED("deferred", "Tecilli"),
    EXEMPT("exempt", "Muaf");

    companion object {
        fun fromId(id: String?): MilitaryOption = entries.firstOrNull { it.id == id } ?: UNKNOWN
    }
}

enum class GenderOption(val id: String, val label: String) {
    UNKNOWN("unknown", "Belirtilmedi"),
    MALE("male", "Erkek"),
    FEMALE("female", "Kadın");

    companion object {
        fun fromId(id: String?): GenderOption = entries.firstOrNull { it.id == id } ?: UNKNOWN
    }
}

enum class ExpandedVerdict(val label: String) {
    SUITABLE("Uygun"),
    PARTIAL("Kısmen Uygun"),
    MISSING_DOC_CHECK("Belge Eksik / Kontrol Et"),
    NOT_ELIGIBLE("Engel Şart Var"),
    LOW_MATCH("Düşük Eşleşme (<%70)"),
    UNREADABLE("Şart Okunamadı")
}

enum class ExtendedEduLevel(val prefCode: String, val label: String) {
    HIGH_SCHOOL("ortaogretim", "Ortaöğretim / Lise"),
    ASSOCIATE("onlisans", "Ön Lisans"),
    BACHELOR("lisans", "Lisans"),
    UNKNOWN("ortaogretim", "Belirtilmedi");

    companion object {
        fun fromCode(raw: String?): ExtendedEduLevel = when (raw?.trim()?.lowercase(Locale("tr", "TR"))) {
            "onlisans", "önlisans" -> ASSOCIATE
            "lisans" -> BACHELOR
            "ortaogretim", "ortaöğretim", "lise" -> HIGH_SCHOOL
            else -> HIGH_SCHOOL
        }
    }
}

data class ExtendedCandidateProfile(
    val birthYear: Int? = null,
    val gender: GenderOption = GenderOption.UNKNOWN,
    val heightCm: Int? = null,
    val weightKg: Int? = null,
    val residenceCity: String = "",
    val military: MilitaryOption = MilitaryOption.UNKNOWN,
    val formalEducation: Boolean = true,
    val educationLevel: ExtendedEduLevel = ExtendedEduLevel.ASSOCIATE,
    // Kullanıcı girmediyse bilinmiyor (null). Eskiden 2024 varsayılıyordu; 2027'de herkese "geçerlilik aşıldı" çıkarırdı.
    val kpssYear: Int? = null,
    val kpssType: String = "P93",
    val kpssScore: Double? = null,
    val kpssScores: Map<String, Double> = emptyMap(),
    val certificatesText: String = "",
    val departmentKeywords: List<String> = emptyList(),
    /** CV metni; belgedeki dal listesiyle karşılaştırmak için. Kaydedilen profile yazılmaz. */
    val cvText: String = ""
)

data class ExpandedCriterionCheck(
    val area: String,
    val state: CriterionState,
    val detail: String
)

data class ExpandedEligibilityResult(
    val verdict: ExpandedVerdict,
    val scorePercent: Int,
    val isLowMatch: Boolean,
    val criteria: List<ExpandedCriterionCheck>,
    val detectedQualCodes: List<String>,
    val summary: String,
    val disclaimerNote: String = "Uygunluk sonucu ön değerlendirmedir; OCR veya PDF metin çözümlemesiyle eksik/yanlış okunan şartları resmî ilandan kontrol edin."
) {
    private val blocked get() = verdict == ExpandedVerdict.NOT_ELIGIBLE
    /** Engel şart varken yüzde gösterilmez; yüksek yüzde uygunluk izlenimi veriyordu. */
    val percentText: String get() = if (blocked || verdict == ExpandedVerdict.UNREADABLE) "" else "%$scorePercent"
    val labelWithPercent: String get() = if (percentText.isEmpty()) verdict.label else "${verdict.label} (%$scorePercent)"
    /** Liste sıralaması: engelli ilanlar düşük eşleşmelerle birlikte sona gider. */
    val rankScore: Int get() = if (blocked) 0 else scorePercent
}

object CareerExpandedEligibility {
    private const val PREF_EXT_PROFILE = "career_extended_profile_v1"
    private const val MAX_SCAN_CHARS = 20_000
    // Bu desen normalizeTurkish çıktısında aranır: Türkçe harf kullanılmaz ("yaş" -> "yas").
    private val ageLimitRegex = Regex(
        """(?<!\d)(\d{2})\s*(?:\([^)]{0,20}\)\s*)?(?:yas(?:ini)?\s*(?:henuz\s+)?(?:doldurmamis|asmamis|gecmemis|bitirmemis)|yasindan\s+gun\s+almamis)|""" +
            """en\s*(?:fazla|cok)\s*(\d{2})\s*(?:\([^)]{0,20}\)\s*)?yas(?!al|am)"""
    )
    private val heightMinRegex = Regex("""en\s*az\s*(\d{3})\s*cm|(\d{3})\s*cm\s*ve\s*uzeri""")
    // Adres kaydı başvuru şartı. "İkamet belgesi teslimi" tek başına şart sayılmaz.
    private val localResidenceRegex = Regex(
        """il\s*/\s*ilce duzeyinde|adrese dayali nufus kayit|ikamet ediyor olmak|ikamet etmek|ikamet sarti|ikametgah sarti|oturma sarti|ilinde ikamet"""
    )
    private val residenceProvinceRegex = Regex(
        """((?:[a-z]+(?:\s*,\s*|\s+ve\s+|\s+veya\s+))*[a-z]+)\s+(?:calisma ve is kurumu il mudurlugu|ilinde ikamet|il sinirlari icinde ikamet)"""
    )
    private val secondaryLevelRegex = Regex("""ortaogretim(?:\s*\(lise ve dengi\))? duzeyinde|egitim duzeyi\s*-\s*ortaogretim""")
    // "Ortaogretim (lise) kurumlarinin ... mezun" yazimi: herhangi bir alan ya da adi verilen alan.
    private val anyBranchSecondaryRegex = Regex(
        """ortaogretim(?:\s*\([^)]{0,30}\))? kurumlarinin herhangi bir alanindan mezun|""" +
            """herhangi bir ortaogretim kurumundan mezun"""
    )
    private val namedBranchSecondaryRegex = Regex(
        """ortaogretim(?:\s*\([^)]{0,30}\))? kurumlarinin ([a-z][a-z -]{5,80}?) alan(?:i|indan)\b"""
    )
    // "İlkokul mezunu olmak", "lise veya dengi okul mezunu": profil (en az lise) bu düzeyi karşılar.
    // "İlköğretim matematik öğretmenliği" gibi bölüm adları öğrenim şartı sayılmaz.
    private val statedLowerLevelRegex = Regex(
        """\b(?:ilkokul|ortaokul|ilkogretim|ortaogretim|lise(?:si|lerin|lerinin)?)\b(?:(?!ogretmen)[^.]){0,80}?\bmezun"""
    )
    // Belgede "aktif örgün öğrenci olmamak" şartı geçiyorsa Eğitim satırına uyarı eklenir.
    private val notStudentRegex = Regex("""aktif orgun egitim ogrencisi""")
    private const val STUDENT_WARNING =
        "Aktif örgün yükseköğretim öğrencisi olmama şartı var; örgün öğrenciysen başvuramazsın."
    private val primaryEduRegex = Regex("""\b(?:ilkokul|ilkogretim|ortaokul|okur yazar)""")
    private val secondaryEduRegex = Regex("""\b(?:ortaogretim|orta ogretim|lise(?:si|ler|nin)?|lise ve dengi)\b""")
    private val associateEduRegex = Regex("""\b(?:on lisans|onlisans|myo|iki yillik|2 yillik|meslek yuksekokul\w*)\b""")
    private val bachelorEduRegex = Regex("""\b(?:lisans|fakulte\w*|dort yillik|4 yillik)\b""")
    private val kpssP94Regex = Regex("""\bp\s*94\b""")
    private val kpssP93Regex = Regex("""\bp\s*93\b""")
    private val kpssP3Regex = Regex("""\bp\s*3\b""")
    private val activeStudentCvRegex = Regex(
        """ogrencisiyim|ogrencisi olarak|halen ogrenci|(?:on lisans|lisans|bolumu|programi|myo|yuksekokul)(?:(?!mezun)[\s\S]){0,60}devam ediyor"""
    )

    /** İlanda geçen en düşük öğrenim düzeyi: 0 ilköğretim, 1 lise, 2 ön lisans, 3 lisans; hiçbiri yoksa null. */
    internal fun lowestMentionedEducationRank(norm: String): Int? {
        val ranks = ArrayList<Int>(4)
        if (primaryEduRegex.containsMatchIn(norm)) ranks += 0
        if (secondaryEduRegex.containsMatchIn(norm)) ranks += 1
        if (associateEduRegex.containsMatchIn(norm)) ranks += 2
        val noAssoc = norm.replace("yuksek lisans", " ").replace("on lisans", " ").replace("onlisans", " ")
        if (bachelorEduRegex.containsMatchIn(noAssoc)) ranks += 3
        if (kpssP94Regex.containsMatchIn(norm)) ranks += 1
        if (kpssP93Regex.containsMatchIn(norm)) ranks += 2
        if (kpssP3Regex.containsMatchIn(norm)) ranks += 3
        return ranks.minOrNull()
    }

    /**
     * Belge okunmadan, yalnız başlık/özet/çıkarılmış alanlarla ilanı eleyen kural.
     * Öğrenim düzeyi profili aşıyorsa veya aktif öğrenci engeli varsa nedeni döner, aksi halde null.
     */
    fun listingBlockReason(text: String, cvText: String, level: ExtendedEduLevel): String? {
        val norm = CareerCategoryMapper.normalizeTurkish(text)
        if (notStudentRegex.containsMatchIn(norm) &&
            activeStudentCvRegex.containsMatchIn(CareerCategoryMapper.normalizeTurkish(cvText))
        ) return "Aktif örgün öğrenci olmama şartı var; CV'nizde öğrenciliğiniz sürüyor."
        val lowest = lowestMentionedEducationRank(norm) ?: return null
        return if (lowest > educationRank(level)) {
            "İlan en az ${educationRankLabel(lowest)} düzeyi istiyor; profilinizde ${level.label}."
        } else null
    }

    private fun educationRankLabel(rank: Int): String = when (rank) {
        0 -> "ilköğretim"
        1 -> "lise"
        2 -> "ön lisans"
        else -> "lisans"
    }

    internal fun educationRank(level: ExtendedEduLevel): Int = when (level) {
        ExtendedEduLevel.HIGH_SCHOOL, ExtendedEduLevel.UNKNOWN -> 1
        ExtendedEduLevel.ASSOCIATE -> 2
        ExtendedEduLevel.BACHELOR -> 3
    }
    private val qualCodeRegex = Regex("""\b([1-7]\d{3})\b""")
    private val codeContextBeforeRegex = Regex("""(?:\bnitelik(?:\s+kod)?|\bkod(?:u|lar|lari|larindan|larina|unu|una)?)\s*[:(\-]?\s*(?:\d{4}\s*(?:,|/|-|ve|veya)?\s*)*$""")
    private val codeContextAfterRegex = Regex("""^\)?(?:\s*(?:,|ve|veya|ile)\s*\d{4})*\s*\)?\s*(?:(?:nolu|numarali)\s+)?(?:nitelik\s+)?kod(?:lu|u\b)""")
    private val codeListRegex = Regex("""\(\s*\d{4}(?:\s*(?:,|/|ve|veya)\s*\d{4})+\s*\)""")
    private val dateBeforeRegex = Regex("""(?:(?<!\d)\d{1,2}[./-]|\d[.,])$""")
    private val dateAfterRegex = Regex("""^(?:[./-]\d{1,2}(?!\d)|[.,]\d{3})""")
    private val lawBeforeRegex = Regex("""(?:kanun|yonetmelik|karar)\w*\s+(?:no|numarasi|sayisi)\s*[:.]?\s*$""")
    private val lawAfterRegex = Regex("""^\s*sayili""")
    private val lawListAfterRegex = Regex("""^(?:\s*(?:,|ve|ile)\s*\d{3,4})+\s*sayili""")
    private val unitAfterRegex = Regex("""^\s*(?:yili|yilinda|tl\b|lira|adet|kisi|m2\b|metre)""")
    private val phoneBeforeRegex = Regex("""(?<!\d)\d{3} $""")
    // "ve uzeri" ve "ve uzerinde" (ustu / ustunde) yazimlari ikisi de okunur.
    private val scoreMinRegex = Regex(
        """(?:en\s*az|taban|asgari)\s*(\d{2})(?:[.,]\d{1,5})?\s*(?:\([^)]{0,30}\)\s*)?(?:ve\s+(?:uzeri|ustu)\w*\s+)?puan|""" +
            """(?<![\d.,])(\d{2})(?:[.,]\d{1,5})?\s*(?:\([^)]{0,30}\)\s*)?""" +
            """(?:puan\s+(?:ve|veya)\s+(?:uzeri|ustu)\w*|(?:ve|veya)\s+(?:uzeri|ustu)\w*\s+(?:\w+\s+)?puan)"""
    )
    private val clauseBreakRegex = Regex("""\.\s|(?:en\s*az|taban|asgari)\s*\d{2}""")
    private val otherExamBeforeRegex = Regex("""(?:\byds\b|yabanci dil|\bales\b|sozlu sinavda|yazili sinavda|uygulama sinavinda)[^.]{0,30}$""")
    private val kpssTypeTokenRegex = Regex("""\bp\s*(94|93|3)\b""")

    private val postponedMilitaryRegex = Regex("""askerlik[^.]{0,200}\bertelenmis""")

    /** Taban puan türe göre okunur. (puan, belirsiz mi). Türe bağlanamazsa (null, true): engel verilmez. */
    internal fun requiredKpssScore(norm: String, type: String): Pair<Double?, Boolean> {
        var previousEnd = 0
        val scored = scoreMinRegex.findAll(norm).mapNotNull { m ->
            val from = maxOf(previousEnd, m.range.first - 120, 0)
            val before = norm.substring(from, m.range.first)
            previousEnd = m.range.last + 1
            val v = (m.groupValues[1].ifEmpty { m.groupValues[2] }).toDoubleOrNull() ?: return@mapNotNull null
            if (otherExamBeforeRegex.containsMatchIn(before)) return@mapNotNull null
            // Tur etiketi onceki cumleden veya onceki taban ifadesinden tasinmaz.
            val clause = before.split(clauseBreakRegex).last()
            val tags = kpssTypeTokenRegex.findAll(clause).map { "P" + it.groupValues[1] }.toSet()
            // "70 ve uzeri puan" kalibi yalniz KPSS baglaminda sayilir.
            if (m.groupValues[1].isEmpty() && tags.isEmpty() && !before.contains("kpss")) return@mapNotNull null
            tags to v
        }.toList()
        if (scored.isEmpty()) return null to false
        scored.firstOrNull { type in it.first }?.let { return it.second to false }
        val otherTyped = scored.any { it.first.isNotEmpty() }
        val untyped = scored.filter { it.first.isEmpty() }.map { it.second }.distinct()
        return when {
            !otherTyped && untyped.size == 1 -> untyped[0] to false
            else -> null to true
        }
    }

    /** Profilde karşılığı olmayan unvan ve "kurumda görevli olma" şartları. Tercih/puan cümleleri eşleşmez. */
    private val academicRequirementRegex = Regex(
        """kadrolarinda gorev yapiyor olmak kaydiyla|""" +
            """doktora (?:veya|ya da) (?:uzeri|daha ust) akademik unvana sahip olmak|""" +
            """doktor ogretim uyesi unvanina sahip|""" +
            """uzman ogretmen (?:veya|ya da) basogretmen unvanina sahip|""" +
            """ogretim uyesi (?:alacak|alimi)"""
    )

    internal fun requiresAcademicOrServingStaff(normalized: String): Boolean =
        academicRequirementRegex.containsMatchIn(normalized)

    fun loadProfile(prefs: SharedPreferences): ExtendedCandidateProfile {
        val raw = prefs.getString(PREF_EXT_PROFILE, null)
        val cv = prefs.getString("career_cv", "").orEmpty()
        val place = prefs.getString("career_place", "").orEmpty()
        val assoc = prefs.getBoolean("career_associate_graduated", false)
        val obj = raw?.let { runCatching { JSONObject(it) }.getOrNull() }
        val baseElig = CareerEligibility.profileFromCvAndPrefs(cv, prefs)

        if (obj == null) {
            val baseEdu = ExtendedEduLevel.fromCode(baseElig.educationLevel)
            return ExtendedCandidateProfile(
                residenceCity = if (place.equals("Türkiye", true)) "" else place.substringBefore(',').trim(),
                educationLevel = if (assoc && baseEdu == ExtendedEduLevel.HIGH_SCHOOL) ExtendedEduLevel.ASSOCIATE else baseEdu,
                kpssType = when (baseEdu) {
                    ExtendedEduLevel.HIGH_SCHOOL -> "P94"
                    ExtendedEduLevel.BACHELOR -> "P3"
                    else -> "P93"
                },
                kpssScore = baseElig.kpssScore,
                departmentKeywords = baseElig.majorKeywords.toList(),
                cvText = cv
            )
        }
        return ExtendedCandidateProfile(
            birthYear = obj.optInt("birthYear", 0).takeIf { it in 1950..2012 },
            gender = GenderOption.fromId(obj.optString("gender")),
            heightCm = obj.optInt("heightCm", 0).takeIf { it in 120..230 },
            weightKg = obj.optInt("weightKg", 0).takeIf { it in 30..220 },
            residenceCity = obj.optString("residenceCity", ""),
            military = MilitaryOption.fromId(obj.optString("military")),
            formalEducation = obj.optBoolean("formalEducation", true),
            educationLevel = runCatching {
                ExtendedEduLevel.valueOf(obj.optString("educationLevel"))
            }.getOrDefault(if (assoc) ExtendedEduLevel.ASSOCIATE else ExtendedEduLevel.HIGH_SCHOOL),
            kpssYear = obj.optInt("kpssYear", 0).takeIf { it in 2020..2030 },
            kpssType = obj.optString("kpssType", "P93").ifBlank { "P93" },
            kpssScore = obj.optDouble("kpssScore", -1.0).takeIf { it in 0.0..100.0 },
            kpssScores = obj.optJSONObject("kpssScores")?.let { o ->
                listOf("P94", "P93", "P3").mapNotNull { k ->
                    o.optDouble(k, -1.0).takeIf { v -> v in 0.0..100.0 }?.let { v -> k to v }
                }.toMap()
            } ?: emptyMap(),
            certificatesText = obj.optString("certificatesText", ""),
            departmentKeywords = baseElig.majorKeywords.toList(),
            cvText = cv
        )
    }

    fun saveProfile(prefs: SharedPreferences, p: ExtendedCandidateProfile) {
        val obj = JSONObject()
            .put("birthYear", p.birthYear ?: 0)
            .put("gender", p.gender.id)
            .put("heightCm", p.heightCm ?: 0)
            .put("weightKg", p.weightKg ?: 0)
            .put("residenceCity", p.residenceCity)
            .put("military", p.military.id)
            .put("formalEducation", p.formalEducation)
            .put("educationLevel", p.educationLevel.name)
            .put("kpssYear", p.kpssYear ?: 0)
            .put("kpssType", p.kpssType)
            .put("kpssScore", p.kpssScore ?: -1.0)
            .put("kpssScores", JSONObject().apply { p.kpssScores.forEach { (k, v) -> put(k, v) } })
            .put("certificatesText", p.certificatesText)
        prefs.edit().putString(PREF_EXT_PROFILE, obj.toString()).apply()
    }

    /**
     * Normalize edilmiş metindeki ÖSYM nitelik kodları. Kanun numarası, tarih, tutar ve telefon
     * parçaları elenir. Yıla benzeyen sayılar (2001, 2023 gibi) yalnız kod bağlamında kabul edilir.
     */
    private fun detectQualCodes(norm: String): List<String> {
        val listRanges = codeListRegex.findAll(norm)
            .filter { list -> qualCodeRegex.findAll(list.value).any { it.value.toInt() !in 1900..2099 } }
            .map { it.range }
            .toList()
        return qualCodeRegex.findAll(norm).filter { m ->
            val value = m.value.toInt()
            val before = norm.substring(maxOf(0, m.range.first - 80), m.range.first)
            val after = norm.substring(m.range.last + 1, minOf(norm.length, m.range.last + 81))
            when {
                value < 1100 -> false
                dateBeforeRegex.containsMatchIn(before) || dateAfterRegex.containsMatchIn(after) -> false
                lawBeforeRegex.containsMatchIn(before) || lawAfterRegex.containsMatchIn(after) -> false
                codeContextBeforeRegex.containsMatchIn(before) || codeContextAfterRegex.containsMatchIn(after) -> true
                listRanges.any { m.range.first in it } -> true
                value in 1900..2099 -> false
                else -> !lawListAfterRegex.containsMatchIn(after) &&
                    !unitAfterRegex.containsMatchIn(after) &&
                    !phoneBeforeRegex.containsMatchIn(before)
            }
        }.map { it.value }.distinct().toList()
    }

    // S7: ayni ilan + ayni profil + ayni yil icin sonucu yeniden hesaplama (ayrinti ekrani titremesi).
    private data class EvalKey(
        val title: String, val snippet: String, val url: String,
        val bodyLen: Int, val bodyHash: Int,
        val profile: ExtendedCandidateProfile, val nowYear: Int
    )

    private val evalCache = object : LinkedHashMap<EvalKey, ExpandedEligibilityResult>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<EvalKey, ExpandedEligibilityResult>?): Boolean = size > 96
    }

    fun evaluate(
        title: String,
        snippet: String,
        url: String,
        fullBodyText: String = "",
        profile: ExtendedCandidateProfile,
        nowYear: Int = Calendar.getInstance().get(Calendar.YEAR)
    ): ExpandedEligibilityResult {
        val key = EvalKey(title, snippet, url, fullBodyText.length, fullBodyText.hashCode(), profile, nowYear)
        synchronized(evalCache) { evalCache[key] }?.let { return it }
        val result = evaluateUncached(title, snippet, url, fullBodyText, profile, nowYear)
        synchronized(evalCache) { evalCache[key] = result }
        return result
    }

    private fun evaluateUncached(
        title: String,
        snippet: String,
        url: String,
        fullBodyText: String,
        profile: ExtendedCandidateProfile,
        nowYear: Int
    ): ExpandedEligibilityResult {
        val combinedRaw = listOf(title, snippet, fullBodyText).filter { it.isNotBlank() }.joinToString(" ")
            .let(CareerPdfOcrEngine::stripWatermark).take(MAX_SCAN_CHARS)
        val norm = CareerCategoryMapper.normalizeTurkish(combinedRaw)
        val baseProfile = EligibilityProfile(
            educationLevel = profile.educationLevel.prefCode,
            isAssociateGraduated = profile.educationLevel == ExtendedEduLevel.ASSOCIATE ||
                profile.educationLevel == ExtendedEduLevel.BACHELOR,
            majorKeywords = profile.departmentKeywords.toSet(),
            kpssScoreType = profile.kpssType,
            kpssScore = profile.kpssScore,
            certificates = profile.certificatesText.split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()
        )
        val baseReport = CareerEligibility.evaluateDetailed(title, snippet, url, baseProfile)

        if (combinedRaw.length < 25 || (snippet.isBlank() && fullBodyText.isBlank() && !title.contains("kpss", true))) {
            return ExpandedEligibilityResult(
                verdict = ExpandedVerdict.UNREADABLE,
                scorePercent = 50,
                isLowMatch = true,
                criteria = listOf(
                    ExpandedCriterionCheck("Şart Durumu", CriterionState.UNKNOWN, "İlan ayrıntı şartları okunamadı; resmî ilanı veya PDF belgesini inceleyin.")
                ),
                detectedQualCodes = emptyList(),
                summary = "Şart okunamadı · Uygulama ilan koşullarını net çıkaramadı; resmî belgeyi açın."
            )
        }

        val checks = ArrayList<ExpandedCriterionCheck>(9)
        val qualCodes = detectQualCodes(norm)
        var hasHardBlock = false
        var hasMissingDocOrInfo = false

        // 1. Eğitim & Örgün Öğretim
        val baseEdu = baseReport.criteria.firstOrNull { it.label.contains("Öğrenim") || it.label.contains("Mezuniyet") }
        val requiresFormal = norm.contains("orgun ogretim")
        val requiresTitle = requiresAcademicOrServingStaff(norm)
        val cvNormEarly = CareerCategoryMapper.normalizeTurkish(profile.cvText)
        val activeStudent = activeStudentCvRegex.containsMatchIn(cvNormEarly)
        val studentBlocked = activeStudent && notStudentRegex.containsMatchIn(norm)
        val lowestRank = lowestMentionedEducationRank(norm)
        val levelBlocked = lowestRank != null && lowestRank > educationRank(profile.educationLevel)
        val eduState = when {
            requiresTitle -> { hasHardBlock = true; CriterionState.NOT_MET }
            studentBlocked -> { hasHardBlock = true; CriterionState.NOT_MET }
            levelBlocked -> { hasHardBlock = true; CriterionState.NOT_MET }
            requiresFormal && !profile.formalEducation -> { hasHardBlock = true; CriterionState.NOT_MET }
            baseEdu != null -> {
                if (baseEdu.state == CriterionState.NOT_MET) hasHardBlock = true
                if (baseEdu.state == CriterionState.UNKNOWN) hasMissingDocOrInfo = true
                baseEdu.state
            }
            else -> CriterionState.UNKNOWN
        }
        // Cok kadrolu belgede lise mezununun basvurabilecegi kadro varsa egitim karsilanmis sayilir.
        val readSecondary = eduState == CriterionState.UNKNOWN && profile.educationLevel == ExtendedEduLevel.HIGH_SCHOOL
        val cvNorm = cvNormEarly
        val namedBranch = if (!readSecondary) null else namedBranchSecondaryRegex.findAll(norm)
            .map { it.groupValues[1] }.firstOrNull { it != "herhangi bir" && it in cvNorm }
        val anyBranch = readSecondary && anyBranchSecondaryRegex.containsMatchIn(norm)
        val secondaryInDocument = eduState == CriterionState.UNKNOWN && secondaryLevelRegex.containsMatchIn(norm)
        val matchedBranch = if (secondaryInDocument) matchingBranch(combinedRaw, profile.cvText) else null
        val lowerLevelStated = eduState == CriterionState.UNKNOWN && statedLowerLevelRegex.containsMatchIn(norm)
        val eduDetailBase = when {
            requiresTitle -> "İlan akademik unvan, doktora veya kurumda görevli olma şartı arıyor; profilinizde bu yok."
            studentBlocked -> "İlan aktif örgün öğrencilerin başvurmasını kabul etmiyor; CV'nizde öğrenciliğiniz sürüyor."
            levelBlocked -> "İlanda geçen en düşük öğrenim düzeyi (${educationRankLabel(lowestRank ?: 1)}), profilinizdeki düzeyin (${profile.educationLevel.label}) üstünde."
            requiresFormal && !profile.formalEducation -> "İlanda örgün öğretim şartı geçiyor; profiliniz örgün olarak işaretli değil."
            namedBranch != null -> "Belgede alanınız ($namedBranch) için lise kadrosu geçiyor; o kadronun diğer şartlarını kontrol edin."
            anyBranch -> "Belgede lisenin herhangi bir alanından mezun alınan kadro var; o kadronun diğer şartlarını kontrol edin."
            matchedBranch != null -> "Dalınız ($matchedBranch) belgedeki listede geçiyor; hangi kadroya ait olduğunu tablodan teyit edin."
            secondaryInDocument -> "Belgede ortaöğretim (lise) düzeyi geçiyor; bölüm/dal şartını belgedeki tabloyla karşılaştırın."
            lowerLevelStated -> "Belgede ${educationRankLabel(lowestRank ?: 1)} mezunlarının başvurabildiği kadro geçiyor; alan ve üst öğrenim kısıtını ilandan kontrol edin."
            else -> baseEdu?.detail ?: "Eğitim düzeyi (${profile.educationLevel.label}) ile karşılaştırıldı."
        }
        val eduDetail = if (notStudentRegex.containsMatchIn(norm)) "$eduDetailBase $STUDENT_WARNING" else eduDetailBase
        val shownEduState = when {
            namedBranch != null || anyBranch || matchedBranch != null -> CriterionState.MET
            secondaryInDocument || lowerLevelStated -> CriterionState.PARTIAL
            else -> eduState
        }
        checks += ExpandedCriterionCheck("Eğitim", shownEduState, eduDetail)

        // 2. KPSS
        val kpssExempt = norm.contains("kpss sarti aranmaz") || norm.contains("kpss'siz") || norm.contains("kpsssiz") || norm.contains("kpss sartsiz") ||
            (!norm.contains("kpss") && norm.contains("noter kurasi ile belirlen"))
        val kpssValidYear = profile.kpssYear == null || (nowYear - profile.kpssYear) <= 2
        val kpssReqType = when {
            Regex("""\bp\s*94\b""").containsMatchIn(norm) -> "P94"
            Regex("""\bp\s*93\b""").containsMatchIn(norm) -> "P93"
            Regex("""\bp\s*3\b""").containsMatchIn(norm) -> "P3"
            else -> profile.kpssType
        }
        val (requiredScore, scoreAmbiguous) = requiredKpssScore(norm, kpssReqType)
        val effKpssScore = profile.kpssScores[kpssReqType] ?: profile.kpssScore
        val kpssUnread = requiredScore == null && !kpssTypeTokenRegex.containsMatchIn(norm)
        val kpssState = when {
            kpssExempt -> CriterionState.MET
            !norm.contains("kpss") -> CriterionState.UNKNOWN
            !kpssValidYear -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            requiredScore != null && effKpssScore == null -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            requiredScore != null && (effKpssScore ?: 0.0) < requiredScore -> { hasHardBlock = true; CriterionState.NOT_MET }
            scoreAmbiguous -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            kpssUnread -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            effKpssScore != null -> CriterionState.MET
            else -> { hasMissingDocOrInfo = true; CriterionState.UNKNOWN }
        }
        val kpssDetail = when {
            kpssExempt -> "Metinde KPSS şartı yok / kura alımı."
            !kpssValidYear -> "KPSS puan yılı (${profile.kpssYear}) 2 yıllık geçerlilik sınırını aşmış olabilir."
            scoreAmbiguous && requiredScore == null -> "Belgede birden fazla taban puan var, $kpssReqType için olanı ayırt edilemedi; resmî ilandan teyit edin."
            requiredScore != null && effKpssScore != null -> "Taban ${requiredScore.toInt()} puan · Profil ($kpssReqType): $effKpssScore."
            requiredScore != null -> "En az ${requiredScore.toInt()} KPSS puanı isteniyor; profil puanınızı girin."
            kpssUnread -> "Puan türü ve taban puan okunamadı; resmî ilandan teyit edin."
            requiredScore == null && effKpssScore != null -> "Puan türü okundu ($kpssReqType) ama taban puan okunamadı; resmî ilandan teyit edin."
            else -> "KPSS puan türü ve taban puanı resmî ilandan teyit edin."
        }
        checks += ExpandedCriterionCheck("KPSS", kpssState, kpssDetail)

        // 3. Sertifika / Belge
        val certsNorm = CareerCategoryMapper.normalizeTurkish(profile.certificatesText)
        val needsDriving = norm.contains("surucu belgesi") || norm.contains("ehliyet") || qualCodes.any { it == "6506" || it == "6510" || it == "6514" }
        val needsCert = norm.contains("sertifika") || norm.contains("src") || norm.contains("myk") || norm.contains("ustalik") || "6225" in qualCodes
        val certState = when {
            !needsDriving && !needsCert -> CriterionState.MET
            certsNorm.isBlank() -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            (needsDriving && (certsNorm.contains("ehliyet") || certsNorm.contains("sinif") || certsNorm.contains("surucu"))) ||
                (needsCert && (certsNorm.contains("sertifika") || certsNorm.contains("myk") || certsNorm.contains("bilgisayar") || certsNorm.contains("src"))) -> CriterionState.MET
            else -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
        }
        val certDetail = when {
            !needsDriving && !needsCert -> "Ek sertifika veya sürücü belgesi şartı metinde öne çıkmadı."
            certState == CriterionState.MET -> "Belge/sertifika alanınızla uyumlu görünüyor (${profile.certificatesText})."
            else -> "İlanda sertifika/ehliyet şartı geçiyor; belge bilgilerinizi profile ekleyin veya kontrol edin."
        }
        checks += ExpandedCriterionCheck("Sertifika / Belge", certState, certDetail)

        // 4. Yaş
        val candidateAge = profile.birthYear?.let { nowYear - it }
        val isResearchAssistant = norm.contains("arastirma gorevlisi")
        val matchedAgeLimit = ageLimitRegex.find(norm)?.let { m ->
            (m.groupValues[1].ifBlank { m.groupValues[2] }).toIntOrNull()
        } ?: if (isResearchAssistant) 35 else null
        val ageState = when {
            matchedAgeLimit == null -> CriterionState.MET
            candidateAge == null -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            candidateAge < matchedAgeLimit -> CriterionState.MET
            // Yalnız doğum yılı biliniyor: sınır yılında kesin hüküm verilmez.
            candidateAge == matchedAgeLimit -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            else -> { hasHardBlock = true; CriterionState.NOT_MET }
        }
        val ageDetail = when {
            matchedAgeLimit == null -> "Belirli bir üst yaş sınırı metinde tespit edilmedi."
            candidateAge == null -> "${if (isResearchAssistant) "Araştırma görevlisi 35 yaş" else "$matchedAgeLimit yaş"} sınırı var; doğum yılınızı profile ekleyin."
            candidateAge < matchedAgeLimit -> "Yaşınız ($candidateAge) $matchedAgeLimit yaş sınırına uygun."
            candidateAge == matchedAgeLimit -> "$matchedAgeLimit yaş sınırındasınız; ilandaki yaş hesap tarihini doğum gününüzle karşılaştırın."
            else -> "Yaşınız ($candidateAge) ilandaki $matchedAgeLimit yaş sınırını aşıyor."
        }
        checks += ExpandedCriterionCheck("Yaş", ageState, ageDetail)

        // 5. İkamet / Görev Yeri
        val requiresLocal = localResidenceRegex.containsMatchIn(norm)
        val requiresResidence = requiresLocal || norm.contains("ikamet")
        val requiredProvinces = if (!requiresLocal) emptyList() else residenceProvinceRegex.findAll(norm)
            .flatMap { it.groupValues[1].split(' ', ',').asSequence() }
            .mapNotNull { CareerCityFilter.extractCityOrNull(it, "", "") }
            .distinct().toList()
        // Adında il geçmeyen üniversite ilanında (Munzur gibi) görev yeri rektörlüğün ilidir.
        val cityInListing = CareerDocumentFacts.universityCity(norm)
            ?: CareerCityFilter.extractCityOrNull(title, snippet, url)
        val resNorm = CareerCategoryMapper.normalizeTurkish(profile.residenceCity)
        // Serbest metin: "Malatya / Yeşilyurt" -> Malatya. İl adı bulunamazsa kesin hüküm verilmez.
        val userProvince = CareerCityFilter.extractCityOrNull(profile.residenceCity, "", "")
        val inRequiredProvince = userProvince != null && userProvince in requiredProvinces
        val resState = when {
            requiresResidence && resNorm.isBlank() -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            requiredProvinces.isNotEmpty() && userProvince == null -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            requiredProvinces.isNotEmpty() && !inRequiredProvince -> { hasHardBlock = true; CriterionState.NOT_MET }
            requiredProvinces.isNotEmpty() && norm.contains("ilce duzeyinde") -> CriterionState.PARTIAL
            requiredProvinces.isNotEmpty() -> CriterionState.MET
            !requiresResidence && cityInListing == null -> CriterionState.MET
            cityInListing != null && cityInListing == userProvince -> CriterionState.MET
            requiresLocal && cityInListing != null && userProvince != null -> { hasHardBlock = true; CriterionState.NOT_MET }
            else -> CriterionState.PARTIAL
        }
        val resDetail = when {
            requiredProvinces.isNotEmpty() -> "İlan ${requiredProvinces.joinToString(", ")} adres kaydı istiyor görünüyor" +
                "${if (norm.contains("ilce duzeyinde")) " (il/ilçe düzeyinde)" else ""}; kayıtlı iliniz: ${profile.residenceCity.ifBlank { "Belirtilmedi" }}."
            requiresResidence -> "İlanda ikamet ifadesi var${cityInListing?.let { " ($it)" } ?: ""}; kayıtlı iliniz: ${profile.residenceCity.ifBlank { "Belirtilmedi" }}."
            cityInListing != null -> "Görev yeri: $cityInListing (ikamet zorunluluğu görülmedi)."
            else -> "Görev yeri Türkiye geneli veya ilanda belirtilmiş."
        }
        checks += ExpandedCriterionCheck("İkamet / Görev Yeri", resState, resDetail)

        // 6. Cinsiyet
        val onlyMale = "1101" in qualCodes || norm.contains("sadece erkek") || norm.contains("erkek aday")
        val onlyFemale = "1103" in qualCodes || norm.contains("sadece kadin") || norm.contains("kadin aday")
        val genderState = when {
            !onlyMale && !onlyFemale -> CriterionState.MET
            profile.gender == GenderOption.UNKNOWN -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            onlyMale && profile.gender == GenderOption.MALE -> CriterionState.MET
            onlyFemale && profile.gender == GenderOption.FEMALE -> CriterionState.MET
            else -> { hasHardBlock = true; CriterionState.NOT_MET }
        }
        val genderDetail = when {
            !onlyMale && !onlyFemale -> "Cinsiyet kısıtı yok."
            profile.gender == GenderOption.UNKNOWN -> "İlanda cinsiyet şartı var; profilinize cinsiyet bilgisi ekleyin."
            genderState == CriterionState.MET -> "Cinsiyet şartıyla (${profile.gender.label}) uyumlu."
            else -> "İlan yalnızca ${if (onlyMale) "erkek" else "kadın"} adaylar için görünüyor."
        }
        checks += ExpandedCriterionCheck("Cinsiyet", genderState, genderDetail)

        // 7. Boy / Kilo
        val needsHeightWeight = norm.contains("boy ve kilo") || norm.contains("boy kilo") ||
            (norm.contains("boy") && norm.contains("cm") && (norm.contains("infaz") || norm.contains("bekci") || norm.contains("polislik") || norm.contains("guvenlik")))
        val minHeight = heightMinRegex.find(norm)?.let { m ->
            (m.groupValues[1].ifBlank { m.groupValues[2] }).toIntOrNull()
        }
        val hwState = when {
            !needsHeightWeight -> CriterionState.MET
            profile.heightCm == null || profile.weightKg == null -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            minHeight != null && profile.heightCm < minHeight -> { hasHardBlock = true; CriterionState.NOT_MET }
            else -> CriterionState.MET
        }
        val hwDetail = when {
            !needsHeightWeight -> "Boy / kilo şartı tespit edilmedi."
            profile.heightCm == null || profile.weightKg == null -> "İlanda boy/kilo aralığı şartı var; profilde yoksa resmî ilandan kontrol edin."
            hwState == CriterionState.MET -> "Boy/kilo (${profile.heightCm} cm / ${profile.weightKg} kg) uygundur; resmi ölçüm esas alınır."
            else -> "Boyunuz (${profile.heightCm} cm) ilandaki en az $minHeight cm şartının altında."
        }
        checks += ExpandedCriterionCheck("Boy / Kilo", hwState, hwDetail)

        // 8. Askerlik
        val needsMilitary = norm.contains("askerlik") && (norm.contains("yapmis") || norm.contains("iliskisi olmamak") || norm.contains("tecilli"))
        val deferredAccepted = norm.contains("tecil") || norm.contains("iliskisi olmamak") ||
            postponedMilitaryRegex.containsMatchIn(norm)
        val milState = when {
            !needsMilitary -> CriterionState.MET
            profile.gender == GenderOption.FEMALE -> CriterionState.MET
            profile.military == MilitaryOption.UNKNOWN -> { hasMissingDocOrInfo = true; CriterionState.PARTIAL }
            profile.military == MilitaryOption.DONE || profile.military == MilitaryOption.EXEMPT -> CriterionState.MET
            norm.contains("yapmis") && profile.military == MilitaryOption.DEFERRED && !deferredAccepted -> { hasHardBlock = true; CriterionState.NOT_MET }
            else -> CriterionState.MET
        }
        checks += ExpandedCriterionCheck(
            "Askerlik",
            milState,
            if (!needsMilitary) "Askerlik özel engeli görülmedi." else "Askerlik durumu: ${profile.military.label}."
        )

        // 9. ÖSYM Nitelik Kodları & Özel Koşullar
        val detectedCodes = qualCodes.take(12)
        val hasSpecialWord = norm.contains("ozel sart") || norm.contains("nitelik") || detectedCodes.isNotEmpty()
        val qualState = when {
            detectedCodes.isNotEmpty() || hasSpecialWord -> CriterionState.PARTIAL
            else -> CriterionState.MET
        }
        val qualDetail = if (detectedCodes.isNotEmpty()) {
            "Tespit edilen nitelik kodları: ${detectedCodes.joinToString(", ")}. Resmî tablodan mezuniyet uyumunu kontrol edin."
        } else {
            "Özel/kurumsal koşullar metinden özetlendi."
        }
        checks += ExpandedCriterionCheck("Nitelik & Özel Koşullar", qualState, qualDetail)

        // Calculate score percentage across all 9 checks
        var earned = 0
        for (c in checks) {
            earned += when (c.state) {
                CriterionState.MET -> 100
                CriterionState.PARTIAL -> 68
                CriterionState.UNKNOWN -> 60
                CriterionState.NOT_MET -> 0
            }
        }
        val scorePercent = (earned / checks.size.coerceAtLeast(1)).coerceIn(0, 100)
        val isLow = scorePercent < 70 || hasHardBlock

        val verdict = when {
            hasHardBlock -> ExpandedVerdict.NOT_ELIGIBLE
            // Öğrenim şartı okunamadıysa "engel görünmüyor" denmez.
            shownEduState == CriterionState.UNKNOWN -> ExpandedVerdict.UNREADABLE
            scorePercent < 70 -> ExpandedVerdict.LOW_MATCH
            hasMissingDocOrInfo && (needsCert || needsDriving) && certsNorm.isBlank() -> ExpandedVerdict.MISSING_DOC_CHECK
            hasMissingDocOrInfo || checks.any { it.state == CriterionState.PARTIAL || it.state == CriterionState.UNKNOWN } -> ExpandedVerdict.PARTIAL
            else -> ExpandedVerdict.SUITABLE
        }

        val summaryText = when (verdict) {
            ExpandedVerdict.SUITABLE -> "Uygun · Okunan 9 kriter profilinizle uyumlu görünüyor (%$scorePercent)."
            ExpandedVerdict.PARTIAL -> "Kısmen Uygun · Engel şart görünmüyor ancak eksik profil/koşul var (%$scorePercent)."
            ExpandedVerdict.MISSING_DOC_CHECK -> "Belge Eksik / Kontrol Et · İstenen sertifika/belgeyi profile ekleyin veya ilanı kontrol edin (%$scorePercent)."
            ExpandedVerdict.NOT_ELIGIBLE -> "Engel Şart Var · ${checks.filter { it.state == CriterionState.NOT_MET }.joinToString(", ") { it.area }} karşılanmıyor görünüyor; resmî ilandan teyit edin."
            ExpandedVerdict.LOW_MATCH -> "Düşük Eşleşme (<%70) · Eşleşme %$scorePercent, listenin sonunda gösterilir."
            ExpandedVerdict.UNREADABLE -> "Doğrulanamadı · Öğrenim şartı okunamadı; başvurup başvuramayacağını resmî ilandan kontrol et."
        }

        return ExpandedEligibilityResult(
            verdict = verdict,
            scorePercent = scorePercent,
            isLowMatch = isLow,
            criteria = checks,
            detectedQualCodes = detectedCodes,
            summary = summaryText
        )
    }

    /** Belgedeki "-Dal adı" satırlarından CV'de de yazanı döndürür. Bulunamaması uyumsuzluk sayılmaz. */
    private fun matchingBranch(document: String, cvText: String): String? {
        fun flat(s: String) = CareerCategoryMapper.normalizeTurkish(s).replace(Regex("""\s+"""), " ")
        val cv = flat(cvText)
        if (cv.isBlank()) return null
        return document.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("-") }
            .map { it.trimStart('-', ' ').trimEnd('.', ',', ';', ' ') }
            .firstOrNull { it.length >= 12 && it.contains(' ') && flat(it) in cv }
    }

    /** Moves cards with `<70%` match score to the bottom of the list while preserving relative order inside tiers. */
    fun <T> orderLowMatchLast(items: List<T>, scoreSelector: (T) -> Int): List<T> {
        val (highOrNormal, lowMatch) = items.partition { scoreSelector(it) >= 70 }
        return highOrNormal + lowMatch
    }
}
