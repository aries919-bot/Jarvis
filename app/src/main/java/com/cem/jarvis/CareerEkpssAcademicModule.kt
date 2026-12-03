package com.cem.jarvis

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class EkpssEducation(val code: String, val label: String) {
    ORTAOGRETIM("O", "Ortaöğretim"),
    ON_LISANS("N", "Ön Lisans"),
    LISANS("L", "Lisans");

    companion object {
        fun fromCode(code: String?): EkpssEducation =
            entries.firstOrNull { it.code.equals(code, true) } ?: ON_LISANS
    }
}

enum class DisabilityGroup(val id: String, val label: String) {
    GENEL("genel", "Genel Engelli"),
    GORME("gorme", "Görme"),
    ISITME("isitme", "İşitme"),
    ZIHINSEL("zihinsel", "Zihinsel"),
    ORTOPEDIK("ortopedik", "Ortopedik"),
    SUREGEN("suregen", "Süreğen / Diğer");

    companion object {
        fun fromId(id: String?): DisabilityGroup = entries.firstOrNull { it.id == id } ?: GENEL
    }
}

enum class DisabilityRate(val id: String, val label: String) {
    RATE_40_49("40_49", "%40 - %49"),
    RATE_50_69("50_69", "%50 - %69"),
    RATE_70_PLUS("70_plus", "%70 ve üzeri");

    companion object {
        fun fromId(id: String?): DisabilityRate = entries.firstOrNull { it.id == id } ?: RATE_40_49
    }
}

enum class EkpssRoute(val id: String, val label: String) {
    PUAN("puan", "EKPSS Puanıyla Yerleştirme"),
    KURA("kura", "Kura ile Yerleştirme (İlkokul/Ortaokul/Özel Eğitim)");

    companion object {
        fun fromId(id: String?): EkpssRoute = entries.firstOrNull { it.id == id } ?: PUAN
    }
}

data class EkpssProfile(
    val education: EkpssEducation = EkpssEducation.ON_LISANS,
    val disabilityGroup: DisabilityGroup = DisabilityGroup.GENEL,
    val disabilityRate: DisabilityRate = DisabilityRate.RATE_40_49,
    val route: EkpssRoute = EkpssRoute.PUAN,
    val ekpssScore: Double? = null,
    val hasValidReport: Boolean = true
)

data class EkpssArchiveRow(
    val year: Int,
    val levelCode: String, // "O", "N", "L"
    val institution: String,
    val department: String,
    val city: String,
    val minScore: Double,
    val qualCode: String
)

enum class AcademicDegree(val id: String, val label: String) {
    LISANS("lisans", "Lisans Mezunu"),
    YUKSEK_LISANS("yl", "Yüksek Lisans (Tezli)"),
    DOKTORA("dr", "Doktora");

    companion object {
        fun fromId(id: String?): AcademicDegree = entries.firstOrNull { it.id == id } ?: LISANS
    }
}

data class AcademicProfile(
    val degree: AcademicDegree = AcademicDegree.YUKSEK_LISANS,
    val alesScore: Double = 75.0,
    val gpa100: Double = 80.0,
    val foreignLangScore: Double = 65.0,
    val entranceExamScore: Double = 75.0,
    val birthYear: Int? = null,
    val fieldKeyword: String = ""
)

data class AcademicRow(
    val title: String,
    val institution: String,
    val preEvalScore: Double,
    val finalEvalScore: Double,
    val passes65Threshold: Boolean,
    val age35Eligible: Boolean?,
    val statusNote: String
)

object CareerEkpssAcademicModule {
    private const val PREF_EKPSS_LOCAL = "ekpss_local_profile_v1"
    private const val PREF_ACADEMIC_LOCAL = "academic_local_profile_v1"

    const val EKPSS_FREE_PRIVACY_NOTE =
        "EKPSS modülü engelli adaylar için tamamen ücretsizdir. EKPSS/engellilik profil verileriniz yalnızca telefonunuzda saklanır ve bulut yedeğine dahil edilmez."

    const val ACADEMIC_FORMULA_NOTE =
        "Bilgi amaçlı standart ağırlıklar: ALES %30 + Mezuniyet Notu %30 + Yabancı Dil %10 + Giriş Sınavı %30 (65 barajı). Güncel mevzuat ve üniversite ilanını kontrol edin."

    private val builtInEkpssQuals = listOf(
        QualCodeEntry("1001", "O", "Ortaöğretim kurumlarının herhangi bir alanından mezun olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("1003", "O", "Ortaöğretim İmam Hatip / Din Kültürü alanlarından mezun olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("3001", "N", "Herhangi bir önlisans programından mezun olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("3179", "N", "Büro Yönetimi ve Yönetici Asistanlığı önlisans mezunu olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("3248", "N", "Bilgisayar Programcılığı önlisans mezunu olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("4001", "L", "Herhangi bir lisans programından mezun olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("4421", "L", "İktisat / Ekonomi lisans programından mezun olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("4503", "L", "Kamu Yönetimi lisans programından mezun olmak (EKPSS).", "EKPSS Kılavuzu"),
        QualCodeEntry("7225", "OZEL", "Güvenlik tahkikatının olumlu sonuçlanması (EKPSS Özel Koşul).", "EKPSS Özel"),
        QualCodeEntry("1100", "OZEL", "Engellilik durumuna uygun hizmetli / veri hazırlama kadrosu özel koşulu.", "EKPSS Özel")
    )

    private val builtInEkpssArchive = listOf(
        EkpssArchiveRow(2024, "O", "Millî Eğitim Bakanlığı", "Hizmetli", "İstanbul", 74.20, "1001"),
        EkpssArchiveRow(2025, "O", "Aile ve Sosyal Hizmetler Bakanlığı", "Memur", "Ankara", 79.45, "1001"),
        EkpssArchiveRow(2026, "O", "Sağlık Bakanlığı", "Veri Hazırlama ve Kontrol İşletmeni", "İzmir", 81.10, "1001"),
        EkpssArchiveRow(2024, "N", "Gelir İdaresi Başkanlığı", "Bilgisayar İşletmeni", "Malatya", 76.80, "3248"),
        EkpssArchiveRow(2025, "N", "SGK Başkanlığı", "Memur", "Ankara", 78.30, "3001"),
        EkpssArchiveRow(2026, "N", "Tarım ve Orman Bakanlığı", "Tekniker", "Konya", 77.60, "3291"),
        EkpssArchiveRow(2024, "L", "Çevre, Şehircilik ve İklim Değişikliği Bak.", "Mühendis", "Ankara", 80.15, "4611"),
        EkpssArchiveRow(2025, "L", "Adalet Bakanlığı", "Memur", "Bursa", 82.40, "4001"),
        EkpssArchiveRow(2026, "L", "Üniversiteler Ortak Alım", "Psikolog / Sosyolog / Memur", "Antalya", 79.90, "4001")
    )

    // Strictly local SharedPreferences — excluded from any cloud export
    fun loadEkpssProfile(prefs: SharedPreferences): EkpssProfile {
        val raw = prefs.getString(PREF_EKPSS_LOCAL, null) ?: return EkpssProfile()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return EkpssProfile()
        return EkpssProfile(
            education = EkpssEducation.fromCode(obj.optString("education")),
            disabilityGroup = DisabilityGroup.fromId(obj.optString("disabilityGroup")),
            disabilityRate = DisabilityRate.fromId(obj.optString("disabilityRate")),
            route = EkpssRoute.fromId(obj.optString("route")),
            ekpssScore = obj.optDouble("ekpssScore", -1.0).takeIf { it in 0.0..100.0 },
            hasValidReport = obj.optBoolean("hasValidReport", true)
        )
    }

    fun saveEkpssProfile(prefs: SharedPreferences, profile: EkpssProfile) {
        val obj = JSONObject()
            .put("education", profile.education.code)
            .put("disabilityGroup", profile.disabilityGroup.id)
            .put("disabilityRate", profile.disabilityRate.id)
            .put("route", profile.route.id)
            .put("ekpssScore", profile.ekpssScore ?: -1.0)
            .put("hasValidReport", profile.hasValidReport)
        prefs.edit().putString(PREF_EKPSS_LOCAL, obj.toString()).apply()
    }

    fun getEkpssQuals(query: String = "", levelFilter: String = "ALL", context: Context? = null): List<QualCodeEntry> {
        val list = ArrayList<QualCodeEntry>(builtInEkpssQuals)
        if (context != null) {
            runCatching {
                context.assets.open("ekpss_nitelik.json").bufferedReader().use { r ->
                    val root = JSONObject(r.readText())
                    root.keys().forEach { lvlKey ->
                        val arr = root.optJSONArray(lvlKey) ?: return@forEach
                        val mappedLvl = when {
                            lvlKey.contains("orta", true) -> "O"
                            lvlKey.contains("on", true) || lvlKey.contains("ön", true) -> "N"
                            lvlKey.contains("lisans", true) -> "L"
                            else -> "OZEL"
                        }
                        for (i in 0 until minOf(arr.length(), 600)) {
                            val o = arr.optJSONObject(i) ?: continue
                            val c = o.optString("code").trim()
                            val d = o.optString("description").ifBlank { o.optString("desc") }.trim()
                            if (c.isNotBlank() && d.isNotBlank()) {
                                list += QualCodeEntry(c, mappedLvl, d, "EKPSS Nitelik")
                            }
                        }
                    }
                }
            }
        }
        val normQ = CareerCategoryMapper.normalizeTurkish(query).trim()
        return list.distinctBy { "${it.code}|${it.level}" }.filter { item ->
            val lvlOk = levelFilter == "ALL" || item.level.equals(levelFilter, true)
            val qOk = normQ.isBlank() || item.code.contains(normQ, true) ||
                CareerCategoryMapper.normalizeTurkish(item.description).contains(normQ)
            lvlOk && qOk
        }
    }

    fun getEkpssArchive(query: String = "", levelCode: String = "ALL", context: Context? = null): List<EkpssArchiveRow> {
        val list = ArrayList<EkpssArchiveRow>(builtInEkpssArchive)
        if (context != null) {
            runCatching {
                context.assets.open("ekpss_archive.json").bufferedReader().use { r ->
                    val rows = CareerKpssCatalog.parseFlexibleCutoffRowsJson(r.readText(), "EKPSS")
                    rows.forEach { rRow ->
                        val yr = rRow.series.filter { it.isDigit() }.take(4).toIntOrNull() ?: 2025
                        list += EkpssArchiveRow(
                            year = yr,
                            levelCode = rRow.levelCode,
                            institution = rRow.institution,
                            department = rRow.department,
                            city = rRow.city,
                            minScore = rRow.minScore,
                            qualCode = rRow.qualificationCodes
                        )
                    }
                }
            }
        }
        val normQ = CareerCategoryMapper.normalizeTurkish(query).trim()
        return list.filter { row ->
            val lvlOk = levelCode == "ALL" || row.levelCode.equals(levelCode, true)
            val hay = CareerCategoryMapper.normalizeTurkish("${row.year} ${row.institution} ${row.department} ${row.city} ${row.qualCode}")
            lvlOk && (normQ.isBlank() || hay.contains(normQ))
        }.sortedWith(compareByDescending<EkpssArchiveRow> { it.year }.thenByDescending { it.minScore })
    }

    fun evaluateEkpssSummary(profile: EkpssProfile, archiveRow: EkpssArchiveRow): String {
        if (!profile.hasValidReport) return "Geçerli engelli sağlık kurulu raporu (%40+) gerekli."
        if (profile.route == EkpssRoute.KURA) {
            return "Kura yolu seçili; ilköğretim/ortaokul/özel eğitim kura kadrolarını takip edin."
        }
        val score = profile.ekpssScore ?: return "EKPSS puanınızı girerek ${archiveRow.minScore} tabanıyla kıyaslayın."
        val lvlMatch = profile.education.code.equals(archiveRow.levelCode, true)
        return when {
            !lvlMatch -> "Öğrenim seviyeniz (${profile.education.label}) kadro seviyesiyle (${archiveRow.levelCode}) farklı."
            score >= archiveRow.minScore -> "Uygun (+${"%.2f".format(Locale("tr", "TR"), score - archiveRow.minScore)} puan üzeri)"
            else -> "Geçmiş tabanın ${"%.2f".format(Locale("tr", "TR"), archiveRow.minScore - score)} puan altında"
        }
    }

    // Academic Kadro module (separate from KPSS profile)
    fun loadAcademicProfile(prefs: SharedPreferences): AcademicProfile {
        val raw = prefs.getString(PREF_ACADEMIC_LOCAL, null) ?: return AcademicProfile()
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return AcademicProfile()
        return AcademicProfile(
            degree = AcademicDegree.fromId(obj.optString("degree")),
            alesScore = obj.optDouble("alesScore", 75.0).coerceIn(0.0, 100.0),
            gpa100 = obj.optDouble("gpa100", 80.0).coerceIn(0.0, 100.0),
            foreignLangScore = obj.optDouble("foreignLangScore", 65.0).coerceIn(0.0, 100.0),
            entranceExamScore = obj.optDouble("entranceExamScore", 75.0).coerceIn(0.0, 100.0),
            birthYear = obj.optInt("birthYear", 0).takeIf { it in 1950..2010 },
            fieldKeyword = obj.optString("fieldKeyword", "")
        )
    }

    fun saveAcademicProfile(prefs: SharedPreferences, profile: AcademicProfile) {
        val obj = JSONObject()
            .put("degree", profile.degree.id)
            .put("alesScore", profile.alesScore)
            .put("gpa100", profile.gpa100)
            .put("foreignLangScore", profile.foreignLangScore)
            .put("entranceExamScore", profile.entranceExamScore)
            .put("birthYear", profile.birthYear ?: 0)
            .put("fieldKeyword", profile.fieldKeyword)
        prefs.edit().putString(PREF_ACADEMIC_LOCAL, obj.toString()).apply()
    }

    /**
     * Evaluates academic candidate score using guide weights:
     * ALES %30 + Mezuniyet Notu %30 + Yabancı Dil %10 + Giriş Sınavı %30 (65 barajı)
     */
    fun calculateAcademicScore(profile: AcademicProfile): Pair<Double, Double> {
        val preEval = (profile.alesScore * 0.60) + (profile.foreignLangScore * 0.40)
        val finalScore = (profile.alesScore * 0.30) +
            (profile.gpa100 * 0.30) +
            (profile.foreignLangScore * 0.10) +
            (profile.entranceExamScore * 0.30)
        return ((preEval * 100.0).roundToInt() / 100.0) to ((finalScore * 100.0).roundToInt() / 100.0)
    }

    fun evaluateAcademicRow(
        profile: AcademicProfile,
        title: String,
        institution: String,
        nowYear: Int = Calendar.getInstance().get(Calendar.YEAR)
    ): AcademicRow {
        val norm = CareerCategoryMapper.normalizeTurkish("$title $institution")
        val (preScore, finalScore) = calculateAcademicScore(profile)
        val passes65 = finalScore >= 65.0
        val isArasGor = norm.contains("arastirma gorevlisi") || norm.contains("aras gor")
        val age = profile.birthYear?.let { nowYear - it }
        val age35Ok = if (isArasGor && age != null) age < 35 else null
        val fieldOk = profile.fieldKeyword.isBlank() ||
            norm.contains(CareerCategoryMapper.normalizeTurkish(profile.fieldKeyword))

        val status = when {
            age35Ok == false -> "35 yaş sınırı aşılıyor (${age} yaş)"
            !passes65 -> "65 puan barajının altında (${"%.2f".format(Locale("tr", "TR"), finalScore)})"
            !fieldOk -> "Barajı geçiyor ancak anahtar alan eşleşmedi"
            profile.alesScore < 70.0 -> "ALES < 70 (genel başvuru barajını ilandan kontrol edin)"
            else -> "Ön değerlendirme & nihai baraj uygun (${"%.2f".format(Locale("tr", "TR"), finalScore)})"
        }
        return AcademicRow(
            title = title,
            institution = institution,
            preEvalScore = preScore,
            finalEvalScore = finalScore,
            passes65Threshold = passes65,
            age35Eligible = age35Ok,
            statusNote = status
        )
    }
}
