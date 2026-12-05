package com.cem.jarvis

import android.content.SharedPreferences
import org.json.JSONArray
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Kurum/şirket takibi ve standartlaştırılmış 7 aşamalı ilan yaşam döngüsü.
 *
 * Açık kaynak mimari referansı (MIT Lisansı):
 * - FreeHire & OpenRoles (MIT) iş ilanı yaşam döngüsü ve takip listesi modellemesinden esinlenilmiştir.
 * - Bu modülde AGPL lisanslı hiçbir kod kullanılmamıştır; tamamen özgün Kotlin implementasyonudur.
 */
enum class WatchedInstitution(
    val id: String,
    val displayName: String,
    val domains: List<String>,
    val keywords: List<String>
) {
    ASELSAN(
        id = "aselsan",
        displayName = "ASELSAN",
        domains = listOf("aselsan.com"),
        keywords = listOf("aselsan")
    ),
    TCDD(
        id = "tcdd",
        displayName = "TCDD / TCDD Taşımacılık",
        domains = listOf("tcdd.gov.tr", "tcddtasimacilik.gov.tr"),
        keywords = listOf("tcdd", "tcdd tasimacilik")
    ),
    TUBITAK(
        id = "tubitak",
        displayName = "TÜBİTAK",
        domains = listOf("tubitak.gov.tr"),
        keywords = listOf("tubitak")
    ),
    TUSAS(
        id = "tusas",
        displayName = "TUSAŞ / TAI",
        domains = listOf("tusas.com", "tai.com.tr"),
        keywords = listOf("tusas", "turk havacilik", "tai.com.tr")
    ),
    BELEDIYELER(
        id = "belediyeler",
        displayName = "Belediyeler (.bel.tr)",
        domains = listOf("bel.tr"),
        keywords = listOf("belediyesi", "buyuksehir belediye", ".bel.tr")
    );

    fun matches(title: String, snippet: String, url: String): Boolean {
        val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.") }
            .getOrDefault("")
        if (domains.any { d -> host == d || host.endsWith(".$d") }) return true
        val norm = normalizeTr("$title $snippet")
        return keywords.any { kw ->
            Regex("""(?<![a-z0-9])${Regex.escape(kw)}(?![a-z0-9])""").containsMatchIn(norm) ||
                norm.contains(kw)
        }
    }

    companion object {
        private fun normalizeTr(v: String): String = v.lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
    }
}

data class WatchedInstitutionHit(
    val institution: WatchedInstitution,
    val hit: Net.Hit
)

object CareerCompanyWatchStore {
    const val KEY_WATCHED_COMPANIES = "career_watched_companies_v1"

    fun readWatchedIds(prefs: SharedPreferences): Set<String> {
        val raw = prefs.getString(KEY_WATCHED_COMPANIES, null) ?: return emptySet()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptySet()
        val out = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val id = arr.optString(i).trim()
            if (WatchedInstitution.entries.any { it.id == id }) out += id
        }
        return out
    }

    fun writeWatchedIds(prefs: SharedPreferences, ids: Set<String>) {
        val arr = JSONArray()
        ids.filter { id -> WatchedInstitution.entries.any { it.id == id } }.forEach { arr.put(it) }
        prefs.edit().putString(KEY_WATCHED_COMPANIES, arr.toString()).apply()
    }

    fun isWatched(prefs: SharedPreferences, institution: WatchedInstitution): Boolean =
        institution.id in readWatchedIds(prefs)

    fun setWatched(prefs: SharedPreferences, institution: WatchedInstitution, enabled: Boolean): Set<String> {
        val next = readWatchedIds(prefs).toMutableSet()
        if (enabled) next += institution.id else next -= institution.id
        writeWatchedIds(prefs, next)
        return next
    }

    fun matchingHits(prefs: SharedPreferences, hits: List<Net.Hit>): List<WatchedInstitutionHit> {
        val watchedIds = readWatchedIds(prefs)
        if (watchedIds.isEmpty() || hits.isEmpty()) return emptyList()
        val watched = WatchedInstitution.entries.filter { it.id in watchedIds }
        val out = ArrayList<WatchedInstitutionHit>()
        hits.forEach { hit ->
            // Haber ve duyuru kayıtları şirket yeni ilan bildirimi üretmez.
            if (!CareerContentClassifier.classify(hit.title, hit.snippet, hit.url).isJobListing) return@forEach
            val matched = watched.firstOrNull { inst -> inst.matches(hit.title, hit.snippet, hit.url) }
                ?: return@forEach
            out += WatchedInstitutionHit(matched, hit)
        }
        return out
    }
}

/**
 * Standartlaştırılmış 7 aşamalı ilan yaşam döngüsü:
 * Yeni -> Başvuru açıldı -> Başvuru yapıldı -> Sınav -> Kura -> Sonuç -> Geçmiş
 */
enum class CareerLifecycleStage(
    val stepIndex: Int,
    val label: String,
    val isTerminal: Boolean = false
) {
    YENI(0, "Yeni"),
    BASVURU_ACILDI(1, "Başvuru açıldı"),
    BASVURU_YAPILDI(2, "Başvuru yapıldı"),
    SINAV(3, "Sınav"),
    KURA(4, "Kura"),
    SONUC(5, "Sonuç", isTerminal = true),
    GECMIS(6, "Geçmiş", isTerminal = true);

    companion object {
        val orderedLabels: List<String> get() = entries.map { it.label }
    }
}

object CareerLifecycleMapper {
    /** Başlangıç tarihi bu kadar günden uzaksa (yıl tahmini hatası olabilir) başvuru "açılmadı" sayılmaz. */
    private const val MAX_FUTURE_START_DAYS = 60L

    /**
     * Yalnızca gerçekten iş ilanı olan kayıtlar için yaşam döngüsü aşaması döndürür.
     * Haber / statik kurum sayfası asla iş ilanı yaşam döngüsüne karıştırılmaz.
     * Başvuru başlangıç tarihi henüz gelmediyse (ör. yarın başlıyor) "Başvuru açıldı" denmez; YENI döner.
     */
    fun inferStageForListing(
        title: String,
        snippet: String,
        url: String,
        nowMillis: Long = System.currentTimeMillis()
    ): CareerLifecycleStage? {
        val classification = CareerContentClassifier.classify(title, snippet, url)
        if (!classification.isJobListing) return null

        val deadlineSummary = CareerDateRules.analyzeDeadline(title, snippet, nowMillis)
        if (deadlineSummary.isExpired) return CareerLifecycleStage.GECMIS

        val todayStart = CareerDashboardEngine.startOfDayMillis(nowMillis)
        val startDayMs = runCatching {
            CareerDashboardEngine.parseTurkishDateDayMillis(
                CareerDashboardEngine.extractStartDateText(title, snippet)
            )
        }.getOrNull()
        val notOpenYet = startDayMs != null && startDayMs > todayStart &&
            startDayMs <= todayStart + TimeUnit.DAYS.toMillis(MAX_FUTURE_START_DAYS)

        val detectedProcess = CareerRecruitmentTracker.detectStage(title, snippet).orEmpty()
        return when {
            detectedProcess.startsWith("NİHAİ SONUÇ") ||
                detectedProcess.startsWith("SINAV SONUCU") ||
                detectedProcess.startsWith("NOTER KURASI SONUCU") -> CareerLifecycleStage.SONUC
            detectedProcess.startsWith("KURA") -> CareerLifecycleStage.KURA
            detectedProcess.startsWith("SINAV") -> CareerLifecycleStage.SINAV
            notOpenYet -> CareerLifecycleStage.YENI
            deadlineSummary.remainingDays != null && deadlineSummary.remainingDays >= 0L ->
                CareerLifecycleStage.BASVURU_ACILDI
            detectedProcess == "BAŞVURU / YENİ ALIM" -> CareerLifecycleStage.BASVURU_ACILDI
            else -> CareerLifecycleStage.YENI
        }
    }

    fun mapSavedStatusToStage(status: String): CareerLifecycleStage = when (status.trim()) {
        "Yeni", "Kaydedildi" -> CareerLifecycleStage.YENI
        "Başvuru açıldı", "Başvurulacak" -> CareerLifecycleStage.BASVURU_ACILDI
        "Başvuru yapıldı", "Başvuruldu", "Evrak teslimi bekleniyor" -> CareerLifecycleStage.BASVURU_YAPILDI
        "Sınav", "Sınav / mülakat bekleniyor" -> CareerLifecycleStage.SINAV
        "Kura", "Kuraya katılma listesi bekleniyor", "Kura tarihi bekleniyor", "Kura sonucu bekleniyor" ->
            CareerLifecycleStage.KURA
        "Sonuç", "Asıl aday", "Yedek aday", "Nihai sonuç bekleniyor", "Teklif alındı", "Yerleşti / atandı" ->
            CareerLifecycleStage.SONUC
        "Geçmiş", "Olumsuz", "Vazgeçildi" -> CareerLifecycleStage.GECMIS
        else -> CareerLifecycleStage.YENI
    }
}
