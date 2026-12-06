package com.cem.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

data class QualCodeEntry(
    val code: String,
    val level: String, // "O", "N", "L", "OZEL"
    val description: String,
    val source: String
)

data class PlacementCutoffRow(
    val series: String,
    val levelCode: String, // "O", "N", "L"
    val institution: String,
    val department: String,
    val city: String,
    val qualificationCodes: String,
    val minScore: Double,
    val maxScore: Double,
    val quota: Int
)

data class KpssSubjectInput(
    val name: String,
    val maxQuestions: Int,
    val correct: Int,
    val wrong: Int
)

data class KpssSubjectBreakdown(
    val name: String,
    val maxQuestions: Int,
    val correct: Int,
    val wrong: Int,
    val net: Double
)

data class KpssScoreEstimate(
    val scoreType: String, // "P3", "P93", "P94"
    val totalGyNet: Double,
    val totalGkNet: Double,
    val totalNet: Double,
    val estimatedScore: Double,
    val breakdowns: List<KpssSubjectBreakdown>,
    val disclaimer: String = "Tahmini değerdir; resmî ÖSYM puanı değildir. Gerçek puan ÖSYM Türkiye ortalaması ve standart sapmasına göre değişir."
)

data class KpssTargetSubjectNet(
    val subjectName: String,
    val maxQuestions: Int,
    val recommendedNet: Double
)

data class KpssTargetNetPlan(
    val scoreType: String,
    val targetScore: Double,
    val requiredTotalNet: Double,
    val achievable: Boolean,
    val subjects: List<KpssTargetSubjectNet>,
    val note: String
)

object KpssExtendedCalculator {
    private val subjectWeights = listOf(
        "Türkçe" to 30,
        "Matematik" to 30,
        "Tarih" to 27,
        "Coğrafya" to 18,
        "Vatandaşlık" to 15
    )

    /** 4 yanlış 1 doğruyu götürür. */
    fun computeNet(correct: Int, wrong: Int, maxQuestions: Int): Double {
        val safeC = correct.coerceIn(0, maxQuestions)
        val safeW = wrong.coerceIn(0, maxQuestions - safeC)
        val raw = safeC - (safeW / 4.0)
        return ((raw * 100.0).roundToInt() / 100.0)
    }

    fun estimateScore(scoreType: String, inputs: List<KpssSubjectInput>): KpssScoreEstimate {
        val breakdowns = inputs.map { inp ->
            KpssSubjectBreakdown(
                name = inp.name,
                maxQuestions = inp.maxQuestions,
                correct = inp.correct.coerceIn(0, inp.maxQuestions),
                wrong = inp.wrong.coerceIn(0, (inp.maxQuestions - inp.correct).coerceAtLeast(0)),
                net = computeNet(inp.correct, inp.wrong, inp.maxQuestions)
            )
        }
        val gyNet = breakdowns.filter {
            it.name.contains("Türkçe", true) || it.name.contains("Matematik", true)
        }.sumOf { it.net }
        val gkNet = breakdowns.filterNot {
            it.name.contains("Türkçe", true) || it.name.contains("Matematik", true)
        }.sumOf { it.net }
        val totalNet = gyNet + gkNet

        // Katsayı tabanlı tahmin modeli (resmî puan yerine rehber tahmin)
        val (baseConst, gyCoeff, gkCoeff) = when (scoreType.uppercase(Locale.ROOT)) {
            "P94" -> Triple(40.8, 0.505, 0.485)
            "P93" -> Triple(40.2, 0.510, 0.485)
            else -> Triple(41.5, 0.495, 0.485) // P3
        }
        val rawScore = (baseConst + (gyNet * gyCoeff) + (gkNet * gkCoeff)).coerceIn(0.0, 100.0)
        val rounded = (rawScore * 1000.0).roundToInt() / 1000.0

        return KpssScoreEstimate(
            scoreType = scoreType.uppercase(Locale.ROOT),
            totalGyNet = ((gyNet * 100.0).roundToInt() / 100.0),
            totalGkNet = ((gkNet * 100.0).roundToInt() / 100.0),
            totalNet = ((totalNet * 100.0).roundToInt() / 100.0),
            estimatedScore = rounded,
            breakdowns = breakdowns
        )
    }

    fun planTargetNets(targetScore: Double, scoreType: String): KpssTargetNetPlan {
        val clampedTarget = targetScore.coerceIn(50.0, 100.0)
        val (baseConst, gyCoeff, gkCoeff) = when (scoreType.uppercase(Locale.ROOT)) {
            "P94" -> Triple(40.8, 0.505, 0.485)
            "P93" -> Triple(40.2, 0.510, 0.485)
            else -> Triple(41.5, 0.495, 0.485)
        }
        val avgCoeff = (gyCoeff + gkCoeff) / 2.0
        val rawRequiredNet = ((clampedTarget - baseConst) / avgCoeff).coerceAtLeast(0.0)
        val achievable = rawRequiredNet <= 118.0
        val cappedNet = rawRequiredNet.coerceAtMost(120.0)

        // Distribute proportionally across 120 questions, weighting Türkçe/Tarih slightly higher for realistic balance
        val rawShareWeights = listOf(0.26, 0.24, 0.23, 0.15, 0.12)
        val subjects = subjectWeights.mapIndexed { idx, (name, maxQ) ->
            val targetForSubj = (cappedNet * rawShareWeights[idx]).coerceIn(0.0, maxQ.toDouble())
            KpssTargetSubjectNet(
                subjectName = name,
                maxQuestions = maxQ,
                recommendedNet = ((targetForSubj * 4.0).roundToInt() / 4.0)
            )
        }

        val note = if (achievable) {
            "Hedef puan (${"%.1f".format(Locale("tr", "TR"), clampedTarget)} $scoreType) için yaklaşık ${"%.1f".format(Locale("tr", "TR"), cappedNet)} toplam net gerekir (4 yanlış 1 doğruyu götürür)."
        } else {
            "Bu puan hedefi 120 soruluk tam net sınırına yakındır; yüksek standart sapmalı soru dengesi gerekir."
        }
        return KpssTargetNetPlan(
            scoreType = scoreType.uppercase(Locale.ROOT),
            targetScore = clampedTarget,
            requiredTotalNet = ((cappedNet * 10.0).roundToInt() / 10.0),
            achievable = achievable,
            subjects = subjects,
            note = note
        )
    }
}

object CareerKpssCatalog {
    private val builtInQualCodes: List<QualCodeEntry> = listOf(
        QualCodeEntry("1101", "OZEL", "Cinsiyeti erkek olmak.", "ÖSYM 2024-2026 Tercih Kılavuzu"),
        QualCodeEntry("1103", "OZEL", "Cinsiyeti kadın olmak.", "ÖSYM 2024-2026 Tercih Kılavuzu"),
        QualCodeEntry("2001", "O", "Ortaöğretim kurumlarının herhangi bir alanından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("2003", "O", "Ortaöğretim kurumlarının Adalet alanından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("2023", "O", "Ortaöğretim kurumlarının Elektrik-Elektronik Teknolojisi alanından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("2049", "O", "Ortaöğretim kurumlarının Makine Teknolojisi alanından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("2061", "O", "Ortaöğretim kurumlarının Motorlu Araçlar Teknolojisi alanından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("2113", "O", "Ortaöğretim kurumlarının Bilişim Teknolojileri alanından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3001", "N", "Herhangi bir önlisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3003", "N", "Adalet önlisans programından veya Adalet Meslek Yüksekokulundan mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3163", "N", "Bilgi Yönetimi veya Büro Yönetimi ve Yönetici Asistanlığı önlisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3173", "N", "Muhasebe ve Vergi Uygulamaları veya Bilgisayarlı Muhasebe önlisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3179", "N", "Büro Yönetimi ve Sekreterlik / Yönetici Asistanlığı önlisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3222", "N", "Makine veya Makine Resim ve Konstrüksiyonu önlisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3248", "N", "Bilgisayar Programcılığı, Bilgisayar Teknolojisi önlisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3249", "N", "Bilgisayar Operatörlüğü, Bilgisayar Teknolojisi ve Programlama önlisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3291", "N", "Elektrik önlisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3293", "N", "Elektrik-Elektronik Teknikerliği / Endüstriyel Elektronik önlisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("3366", "N", "Harita ve Kadastro önlisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4001", "L", "Herhangi bir lisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4125", "L", "Türk Dili ve Edebiyatı lisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4421", "L", "Ekonomi, İktisat veya İş İdaresi ve İktisat lisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4431", "L", "İşletme, Yönetim Bilimleri lisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4459", "L", "Maliye lisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4503", "L", "Kamu Yönetimi, Siyaset Bilimi ve Kamu Yönetimi lisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4531", "L", "Bilgisayar Mühendisliği, Yazılım Mühendisliği lisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4611", "L", "Elektrik Mühendisliği, Elektrik-Elektronik Mühendisliği lisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4639", "L", "Makine Mühendisliği veya Mekatronik Mühendisliği lisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4669", "L", "İnşaat Mühendisliği lisans programından mezun olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("4703", "L", "Endüstri Mühendisliği veya Sistem Mühendisliği lisans mezunu olmak.", "ÖSYM Kılavuz"),
        QualCodeEntry("6225", "OZEL", "M.E.B.'den onaylı Bilgisayar İşletmeni Sertifikasına sahip olmak (veya okulda bilgisayar dersi almış olmak).", "ÖSYM Özel Koşul"),
        QualCodeEntry("6506", "OZEL", "B sınıfı sürücü belgesine sahip olmak.", "ÖSYM Özel Koşul"),
        QualCodeEntry("6510", "OZEL", "C veya üzeri sınıf sürücü belgesine sahip olmak.", "ÖSYM Özel Koşul"),
        QualCodeEntry("6514", "OZEL", "D sınıfı sürücü belgesine sahip olmak.", "ÖSYM Özel Koşul"),
        QualCodeEntry("7225", "OZEL", "Güvenlik tahkikatının olumlu sonuçlanması.", "ÖSYM Özel Koşul"),
        QualCodeEntry("7257", "OZEL", "Seyahate ve arazide çalışmaya elverişli olmak.", "ÖSYM Özel Koşul"),
        QualCodeEntry("7300", "OZEL", "Vardiyalı sistemde çalışmaya engel bulunmamak.", "ÖSYM Özel Koşul"),
        QualCodeEntry("7322", "OZEL", "Son 5 yıl içinde YDS/e-YDS'den en az belirli düzeyde puan almış olmak.", "ÖSYM Özel Koşul")
    )

    private val builtInCutoffs: List<PlacementCutoffRow> = listOf(
        PlacementCutoffRow("KPSS-2025/2", "O", "TCDD Taşımacılık A.Ş.", "Vagon Teknisyeni", "Ankara", "2049, 7300", 81.42, 85.18, 12),
        PlacementCutoffRow("KPSS-2025/2", "O", "Karayolları Genel Müdürlüğü", "Teknisyen (Elektrik)", "İstanbul", "2023, 6506", 83.10, 86.74, 8),
        PlacementCutoffRow("KPSS-2026/1", "O", "Adalet Bakanlığı / Ceza İnfaz", "Şoför", "Malatya", "2001, 6514", 78.65, 82.90, 4),
        PlacementCutoffRow("KPSS-2025/1", "O", "Devlet Su İşleri (DSİ)", "Teknisyen", "Elazığ", "2023", 82.05, 84.51, 5),
        PlacementCutoffRow("KPSS-2025/2", "N", "TEİAŞ Genel Müdürlüğü", "Tekniker (Elektrik)", "Ankara", "3291, 7257", 82.75, 87.30, 14),
        PlacementCutoffRow("KPSS-2025/2", "N", "EÜAŞ Genel Müdürlüğü", "Tekniker (Elektronik)", "Malatya", "3293", 81.90, 85.40, 6),
        PlacementCutoffRow("KPSS-2026/1", "N", "SGK Başkanlığı", "Büro Personeli", "Ankara", "3163, 6225", 83.40, 88.15, 22),
        PlacementCutoffRow("KPSS-2025/1", "N", "Tapu ve Kadastro GM", "Tekniker", "Adana", "3366, 7257", 79.88, 84.12, 10),
        PlacementCutoffRow("KPSS-2026/1", "N", "Gelir İdaresi Başkanlığı", "Veri Hazırlama ve Kontrol İşletmeni", "İzmir", "3001, 6225", 85.62, 90.04, 15),
        PlacementCutoffRow("KPSS-2025/2", "N", "DHMİ Genel Müdürlüğü", "ARFF Memuru / Tekniker", "Trabzon", "3291, 6510, 7300", 84.95, 89.20, 7),
        PlacementCutoffRow("KPSS-2025/2", "L", "Devlet Demiryolları (TCDD)", "Mühendis (Elektrik-Elektronik)", "Ankara", "4611, 7257", 86.10, 91.45, 9),
        PlacementCutoffRow("KPSS-2026/1", "L", "Toprak Mahsulleri Ofisi (TMO)", "Memur", "Konya", "4421, 4431, 4459", 84.25, 88.60, 11),
        PlacementCutoffRow("KPSS-2025/1", "L", "Maden Tetkik ve Arama (MTA)", "Bilgisayar Mühendisi", "Ankara", "4531, 7322", 85.70, 92.10, 6),
        PlacementCutoffRow("KPSS-2025/2", "L", "Et ve Süt Kurumu", "Endüstri Mühendisi", "Erzurum", "4703", 83.05, 86.80, 3),
        PlacementCutoffRow("KPSS-2026/1", "L", "Üniversiteler Ortak Alım", "Bilgisayar İşletmeni", "Kayseri", "4001, 6225", 87.35, 91.85, 12)
    )

    @Volatile private var cachedQualCodes: List<QualCodeEntry>? = null
    @Volatile private var cachedCutoffs: List<PlacementCutoffRow>? = null

    fun getQualCodes(context: Context? = null): List<QualCodeEntry> {
        cachedQualCodes?.let { return it }
        val merged = LinkedHashMap<String, QualCodeEntry>()
        builtInQualCodes.forEach { merged["${it.code}|${it.level}"] = it }
        if (context != null) {
            loadOptionalQualAsset(context, "nitelik.json").forEach { merged["${it.code}|${it.level}"] = it }
            loadOptionalOsymCodesAsset(context, "osym_codes.json").forEach { merged["${it.code}|${it.level}"] = it }
        }
        return merged.values.toList().also { cachedQualCodes = it }
    }

    fun getCutoffs(context: Context? = null): List<PlacementCutoffRow> {
        cachedCutoffs?.let { return it }
        val out = ArrayList<PlacementCutoffRow>(builtInCutoffs)
        if (context != null) {
            runCatching {
                context.assets.open("taban.json").bufferedReader().use { r ->
                    out.addAll(parseFlexibleCutoffRowsJson(r.readText(), defaultSeries = "KPSS"))
                }
            }
            runCatching {
                context.assets.open("cutoff_archive.json").bufferedReader().use { r ->
                    out.addAll(parseFlexibleCutoffRowsJson(r.readText(), defaultSeries = "Arşiv"))
                }
            }
        }
        return out.distinctBy { "${it.series}|${it.institution}|${it.department}|${it.city}|${it.minScore}" }
            .also { cachedCutoffs = it }
    }

    fun searchQualificationCodes(
        query: String,
        levelFilter: String = "ALL", // "ALL", "O", "N", "L", "OZEL"
        context: Context? = null
    ): List<QualCodeEntry> {
        val normQ = CareerCategoryMapper.normalizeTurkish(query).trim()
        return getQualCodes(context).filter { item ->
            val levelOk = levelFilter == "ALL" || item.level.equals(levelFilter, true)
            val textOk = normQ.isBlank() ||
                item.code.contains(normQ, true) ||
                CareerCategoryMapper.normalizeTurkish(item.description).contains(normQ)
            levelOk && textOk
        }
    }

    fun searchCutoffs(
        query: String,
        levelFilter: String = "ALL", // "ALL", "O", "N", "L"
        maxMinScore: Double? = null,
        context: Context? = null
    ): List<PlacementCutoffRow> {
        val normQ = CareerCategoryMapper.normalizeTurkish(query).trim()
        return getCutoffs(context).filter { row ->
            val lvlOk = levelFilter == "ALL" || row.levelCode.equals(levelFilter, true)
            val scoreOk = maxMinScore == null || row.minScore <= maxMinScore
            val hay = CareerCategoryMapper.normalizeTurkish(
                "${row.series} ${row.institution} ${row.department} ${row.city} ${row.qualificationCodes}"
            )
            val qOk = normQ.isBlank() || hay.contains(normQ)
            lvlOk && scoreOk && qOk
        }.sortedByDescending { it.minScore }
    }

    /**
     * Parses both 11-element (`taban.json`) and 12- or 14-element (`cutoff_archive.json`) arrays
     * without normalizing away schema differences.
     */
    fun parseFlexibleCutoffRowsJson(
        rawJson: String,
        defaultSeries: String = "KPSS"
    ): List<PlacementCutoffRow> {
        if (rawJson.isBlank()) return emptyList()
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val rows = obj.optJSONArray("rows") ?: return emptyList()
        val out = ArrayList<PlacementCutoffRow>(minOf(rows.length(), 2500))
        val limit = minOf(rows.length(), 2500)
        for (i in 0 until limit) {
            val arr = rows.optJSONArray(i) ?: continue
            val len = arr.length()
            val row = when {
                len >= 14 -> PlacementCutoffRow(
                    series = arr.optString(0).ifBlank { defaultSeries },
                    levelCode = arr.optString(1).ifBlank { "L" },
                    institution = arr.optString(2).ifBlank { "Kamu Kurumu" },
                    department = arr.optString(3).ifBlank { arr.optString(4) },
                    city = arr.optString(5).ifBlank { "Türkiye" },
                    qualificationCodes = arr.optString(6),
                    minScore = arr.optDouble(8, 0.0),
                    maxScore = arr.optDouble(9, arr.optDouble(8, 0.0)),
                    quota = arr.optInt(7, 1).coerceAtLeast(1)
                )
                len == 12 -> PlacementCutoffRow(
                    series = arr.optString(0).ifBlank { defaultSeries },
                    levelCode = arr.optString(1).ifBlank { "N" },
                    institution = arr.optString(2).ifBlank { "Kamu Kurumu" },
                    department = arr.optString(3).ifBlank { "Memur / Tekniker" },
                    city = arr.optString(4).ifBlank { "Türkiye" },
                    qualificationCodes = arr.optString(5),
                    minScore = arr.optDouble(7, 0.0),
                    maxScore = arr.optDouble(8, arr.optDouble(7, 0.0)),
                    quota = arr.optInt(6, 1).coerceAtLeast(1)
                )
                len == 11 -> PlacementCutoffRow(
                    series = arr.optString(0).ifBlank { defaultSeries },
                    levelCode = arr.optString(1).ifBlank { "N" },
                    institution = arr.optString(2).ifBlank { "Kamu Kurumu" },
                    department = arr.optString(3).ifBlank { "Kadro" },
                    city = arr.optString(4).ifBlank { "Türkiye" },
                    qualificationCodes = arr.optString(5),
                    minScore = arr.optDouble(7, 0.0),
                    maxScore = arr.optDouble(8, arr.optDouble(7, 0.0)),
                    quota = arr.optInt(6, 1).coerceAtLeast(1)
                )
                else -> null
            }
            if (row != null && row.minScore > 0.0) {
                out += row
            }
        }
        return out
    }

    private fun loadOptionalQualAsset(context: Context, assetName: String): List<QualCodeEntry> {
        val raw = runCatching { context.assets.open(assetName).bufferedReader().use { it.readText() } }.getOrNull()
            ?: return emptyList()
        val out = ArrayList<QualCodeEntry>()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("codes") ?: root.optJSONArray("items") ?: JSONArray()
        for (i in 0 until minOf(arr.length(), 1500)) {
            val o = arr.optJSONObject(i) ?: continue
            val code = o.optString("code").trim()
            val desc = o.optString("description").ifBlank { o.optString("desc") }.trim()
            val src = o.optString("source").ifBlank { "ÖSYM Kılavuz" }
            if (code.isNotBlank() && desc.isNotBlank()) {
                val lvl = when (code.firstOrNull()) {
                    '2' -> "O"
                    '3' -> "N"
                    '4' -> "L"
                    else -> "OZEL"
                }
                out += QualCodeEntry(code, lvl, desc, src)
            }
        }
        return out
    }

    private fun loadOptionalOsymCodesAsset(context: Context, assetName: String): List<QualCodeEntry> {
        val raw = runCatching { context.assets.open(assetName).bufferedReader().use { it.readText() } }.getOrNull()
            ?: return emptyList()
        val out = ArrayList<QualCodeEntry>()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val dict = root.optJSONObject("nitelik") ?: return emptyList()
        val keys = dict.keys()
        while (keys.hasNext()) {
            val code = keys.next()
            val desc = dict.optString(code).trim()
            if (code.isNotBlank() && desc.isNotBlank()) {
                val lvl = when (code.firstOrNull()) {
                    '2' -> "O"
                    '3' -> "N"
                    '4' -> "L"
                    else -> "OZEL"
                }
                out += QualCodeEntry(code, lvl, desc, "ÖSYM 2024-2026 Tercih Kılavuzu")
            }
        }
        return out
    }
}
