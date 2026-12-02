package com.cem.jarvis

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class CareerModuleFeaturesTest {

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = LinkedHashMap<String, Any?>()
        private val listeners = LinkedHashSet<SharedPreferences.OnSharedPreferenceChangeListener>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            (data[key] as? String) ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues

        override fun getInt(key: String?, defValue: Int): Int =
            (data[key] as? Int) ?: defValue

        override fun getLong(key: String?, defValue: Long): Long =
            (data[key] as? Long) ?: defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            (data[key] as? Float) ?: defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (data[key] as? Boolean) ?: defValue

        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = LinkedHashMap<String, Any?>()
            private val removals = LinkedHashSet<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) {
                    removals.remove(key)
                    pending[key] = value
                }
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) {
                    removals.remove(key)
                    pending[key] = values?.toSet()
                }
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) {
                    removals.remove(key)
                    pending[key] = value
                }
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) {
                    removals.remove(key)
                    pending[key] = value
                }
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) {
                    removals.remove(key)
                    pending[key] = value
                }
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) {
                    removals.remove(key)
                    pending[key] = value
                }
            }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) {
                    pending.remove(key)
                    removals.add(key)
                }
            }

            override fun clear(): SharedPreferences.Editor = apply {
                clearAll = true
                pending.clear()
                removals.clear()
            }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                val changed = LinkedHashSet<String>()
                if (clearAll) {
                    changed.addAll(data.keys)
                    data.clear()
                }
                removals.forEach { k ->
                    if (data.containsKey(k)) {
                        data.remove(k)
                        changed.add(k)
                    }
                }
                pending.forEach { (k, v) ->
                    if (v == null) data.remove(k) else data[k] = v
                    changed.add(k)
                }
                changed.forEach { key ->
                    listeners.forEach { it.onSharedPreferenceChanged(this@InMemorySharedPreferences, key) }
                }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            if (listener != null) listeners.add(listener)
        }

        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {
            if (listener != null) listeners.remove(listener)
        }
    }

    // 1. Uygunluk Motoru: KPSS, öğrenim, mezuniyet/bölüm, nitelik kodu, ehliyet, sertifika + 4 sonuç
    @Test
    fun eligibilityEngineEvaluatesSixCriteriaAndAllFourVerdicts() {
        val prefs = InMemorySharedPreferences()
        // SENTETİK ÖRNEK aday CV özeti
        val profile = CareerEligibility.profileFromCvAndPrefs(
            cvText = "Elektrik Elektronik Teknisyeni, KPSS P94: 78,5 puan, B sınıfı ehliyet, MYK belgesi var.",
            prefs = prefs
        )
        assertEquals("ortaogretim", profile.educationLevel)
        assertEquals("P94", profile.kpssScoreType)
        assertEquals(78.5, profile.kpssScore ?: 0.0, 0.01)
        assertTrue("B" in profile.licenses)
        assertTrue("myk" in profile.certificates)

        // Uygun (ELIGIBLE)
        val eligibleReport = CareerEligibility.evaluateDetailed(
            title = "KPSS P94 Ortaöğretim Elektrik Teknisyeni Alımı",
            snippet = "En az 70 puan, B sınıfı ehliyet ve MYK belgesi şartı ile sürekli işçi alımı.",
            url = "https://kariyerkapisi.gov.tr/ilan/101",
            profile = profile
        )
        assertEquals(EligibilityVerdict.ELIGIBLE, eligibleReport.verdict)
        assertEquals(6, eligibleReport.criteria.size)
        assertEquals(CriterionState.MET, eligibleReport.criteria.first { it.key == "kpss" }.state)
        assertEquals(CriterionState.MET, eligibleReport.criteria.first { it.key == "license" }.state)
        assertEquals(CriterionState.MET, eligibleReport.criteria.first { it.key == "certificate" }.state)

        // Uygun değil (NOT_ELIGIBLE - nitelik kodu 3290 + ön lisans / P93 + E sınıfı ehliyet)
        val notEligibleReport = CareerEligibility.evaluateDetailed(
            title = "Ön Lisans Elektrik Teknikeri Alımı (KPSS P93)",
            snippet = "Aranan nitelik kodu: 3290. E sınıfı ehliyet ve ön lisans mezunu olmak gerekir.",
            url = "https://kariyerkapisi.gov.tr/ilan/102",
            profile = profile
        )
        assertEquals(EligibilityVerdict.NOT_ELIGIBLE, notEligibleReport.verdict)
        assertEquals(CriterionState.NOT_MET, notEligibleReport.criteria.first { it.key == "kpss" }.state)
        assertEquals(CriterionState.NOT_MET, notEligibleReport.criteria.first { it.key == "qualification_code" }.state)
        assertEquals(CriterionState.NOT_MET, notEligibleReport.criteria.first { it.key == "license" }.state)

        // Kısmen uygun (PARTIAL - SRC sertifikası CV'de yok)
        val partialReport = CareerEligibility.evaluateDetailed(
            title = "Elektrik Bakım Teknisyeni İş İlanı",
            snippet = "B sınıfı ehliyet ve SRC sertifikası istenir.",
            url = "https://www.tcdd.gov.tr/duyuru/103",
            profile = profile
        )
        assertEquals(EligibilityVerdict.PARTIAL, partialReport.verdict)
        assertEquals(CriterionState.PARTIAL, partialReport.criteria.first { it.key == "certificate" }.state)

        // Doğrulanamadı (UNVERIFIED - hiçbir şart özet metinde yok)
        val unverifiedReport = CareerEligibility.evaluateDetailed(
            title = "Genel Başvuru Duyurusu",
            snippet = "Kurumsal sayfa üzerinde aday havuzu bilgilendirmesi.",
            url = "https://www.dsi.gov.tr/duyuru/104",
            profile = profile
        )
        assertEquals(EligibilityVerdict.UNVERIFIED, unverifiedReport.verdict)
    }

    // 2. Kaynak Kontrol Paneli: son başarılı tarama, son hata zamanı, açık ilan sayısı, eski veri, kaynak türü
    @Test
    fun sourceHealthStorePersistsHistoryOpenCountStalenessAndSourceType() {
        val prefs = InMemorySharedPreferences()
        val t1 = 1_700_000_000_000L
        CareerSourceHealthStore.save(
            prefs,
            listOf(
                CareerSourceHealth(
                    id = "kamu_ilan_sbb",
                    name = "Kamu İlan Sistemi (SBB)",
                    url = "https://kamuilan.sbb.gov.tr/",
                    ok = true,
                    itemCount = 6,
                    statusText = "6 resmî bağlantı okundu",
                    checkedAtMs = t1
                )
            )
        )

        val t2 = t1 + 4L * 3_600_000L // 4 saat sonra hata aldı
        CareerSourceHealthStore.save(
            prefs,
            listOf(
                CareerSourceHealth(
                    id = "kamu_ilan_sbb",
                    name = "Kamu İlan Sistemi (SBB)",
                    url = "https://kamuilan.sbb.gov.tr/",
                    ok = false,
                    itemCount = 0,
                    statusText = "Erişilemedi (HTTP 503)",
                    checkedAtMs = t2
                )
            )
        )

        val stored = CareerSourceHealthStore.read(prefs).single()
        assertEquals(t1, stored.lastSuccessAtMs)
        assertEquals(t2, stored.lastErrorAtMs)
        assertEquals(0, stored.openListingCount)
        assertEquals("Resmî Kurum", stored.sourceType)
        assertTrue(stored.isStale(nowMs = t2))
        assertEquals("Eski veri (>3 sa)", stored.staleLabel(nowMs = t2))
        assertFalse(stored.isStale(nowMs = t1 + 30L * 60_000L))
        assertEquals("Güncel", stored.staleLabel(nowMs = t1 + 30L * 60_000L))
    }

    // 3. Gelişmiş Filtreler: maaşı açıklananlar, Malatya ve ilçeleri, vardiya, KPSS türü, son başvuru sıralama
    @Test
    fun advancedFilterAndSortingEvaluateSalaryDistrictWorkTypeKpssAndDeadline() {
        // SENTETİK ÖRNEK ilan kayıtları
        val matchingHit = Net.Hit(
            title = "Battalgazi Elektrik Bakım Teknisyeni İş İlanı",
            url = "https://www.kariyer.net/is-ilani/battalgazi-1",
            snippet = "Malatya Battalgazi tesisimizde 3 vardiya sisteminde çalışacak KPSS'siz aylık 32.500 TL net maaş, son başvuru 28.05.2026"
        )
        val nonSalaryHit = Net.Hit(
            title = "Yeşilyurt Belediyesi Sözleşmeli Tekniker Alımı",
            url = "https://www.yesilyurt.bel.tr/duyuru/2",
            snippet = "KPSS P93 ile Yeşilyurt Malatya kadro alımı, son başvuru 18.05.2026"
        )

        val facts1 = CareerListingIntelligence.analyze(matchingHit.title, matchingHit.snippet, matchingHit.url)
        assertEquals("32.500 TL (net)", facts1.salaryText)
        assertEquals("Vardiyalı", facts1.workTypeText)
        assertEquals("KPSS'siz", facts1.kpssScoreType)
        assertEquals("Battalgazi", CareerCityFilter.extractMalatyaDistrictOrNull(matchingHit.title, matchingHit.snippet, matchingHit.url))

        // Yıl veya KPSS puanı yanlışlıkla maaş sanılmamalı
        assertNull(CareerListingIntelligence.extractSalaryText("2026 yılı KPSS 75 puan ile memur alımı"))

        val filter = CareerAdvancedFilter(
            salaryOnly = true,
            malatyaDistrict = "Battalgazi",
            workType = "Vardiyalı",
            kpssType = "KPSS'siz",
            sortByDeadlineFirst = true
        )
        assertTrue(filter.matches(matchingHit.title, matchingHit.snippet, matchingHit.url))
        assertFalse(filter.matches(nonSalaryHit.title, nonSalaryHit.snippet, nonSalaryHit.url))

        val sdf = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        }
        val nowMs = sdf.parse("10.05.2026")!!.time
        val sortedByDeadline = CareerListingSort.sortActiveHits(
            hits = listOf(matchingHit, nonSalaryHit),
            nowMillis = nowMs,
            sortByDeadlineFirst = true
        )
        assertEquals(nonSalaryHit.url, sortedByDeadline.first().url)
    }

    // 4. Kurum/Şirket Takibi: ASELSAN, TCDD, TÜBİTAK, TUSAŞ, belediyeler + haberleri ayırma
    @Test
    fun companyWatchMatchesWatchedInstitutionsAndIgnoresNewsItems() {
        val prefs = InMemorySharedPreferences()
        CareerCompanyWatchStore.setWatched(prefs, WatchedInstitution.ASELSAN, true)
        CareerCompanyWatchStore.setWatched(prefs, WatchedInstitution.TCDD, true)
        CareerCompanyWatchStore.setWatched(prefs, WatchedInstitution.BELEDIYELER, true)

        assertTrue(CareerCompanyWatchStore.isWatched(prefs, WatchedInstitution.ASELSAN))
        assertFalse(CareerCompanyWatchStore.isWatched(prefs, WatchedInstitution.TUBITAK))

        val aselsanJob = Net.Hit(
            title = "ASELSAN Elektrik Bakım Teknisyeni İş İlanı",
            url = "https://akariyer.aselsan.com/ilan/55",
            snippet = "Açık pozisyon başvuruları başladı. Son başvuru 30.06.2026"
        )
        val tcddJob = Net.Hit(
            title = "TCDD Taşımacılık Sürekli İşçi Alımı İlanı",
            url = "https://www.tcddtasimacilik.gov.tr/duyurular/iscialimi",
            snippet = "Elektrik teknisyeni alımı başvurusu açıldı."
        )
        val belediyeJob = Net.Hit(
            title = "Malatya Büyükşehir Belediyesi Zabıta ve Teknik Personel Alımı İlanı",
            url = "https://www.malatya.bel.tr/ilan/9",
            snippet = "657 sayılı kanun kapsamında memur alımı ilanı."
        )
        val newsOnlyHit = Net.Hit(
            title = "ASELSAN yeni alım gündemde beklentisi",
            url = "https://www.memurlar.net/haber/aselsan-alimi-bekleniyor",
            snippet = "Kulis bilgilerine göre henüz resmi açıklama yok."
        )

        val matches = CareerCompanyWatchStore.matchingHits(
            prefs,
            listOf(aselsanJob, tcddJob, belediyeJob, newsOnlyHit)
        )
        assertEquals(3, matches.size)
        assertEquals(
            setOf(WatchedInstitution.ASELSAN, WatchedInstitution.TCDD, WatchedInstitution.BELEDIYELER),
            matches.map { it.institution }.toSet()
        )
    }

    // 5. İlan Yaşam Döngüsü: 7 aşama ve haber/ilan ayrımı
    @Test
    fun lifecycleStagesFollowSevenStepOrderAndExcludeNonListings() {
        assertEquals(
            listOf("Yeni", "Başvuru açıldı", "Başvuru yapıldı", "Sınav", "Kura", "Sonuç", "Geçmiş"),
            CareerLifecycleStage.orderedLabels
        )
        val sdf = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        }
        val nowMs = sdf.parse("10.05.2026")!!.time

        // Gerçek açık ilan -> Başvuru açıldı
        val openStage = CareerLifecycleMapper.inferStageForListing(
            title = "DSİ Sürekli İşçi Alımı İlanı",
            snippet = "Başvurular başladı, son başvuru tarihi: 20.05.2026",
            url = "https://www.dsi.gov.tr/duyuru/2026",
            nowMillis = nowMs
        )
        assertEquals(CareerLifecycleStage.BASVURU_ACILDI, openStage)

        // Süresi dolmuş gerçek ilan -> Geçmiş
        val expiredStage = CareerLifecycleMapper.inferStageForListing(
            title = "DSİ Sürekli İşçi Alımı İlanı",
            snippet = "Son başvuru tarihi: 01.05.2026",
            url = "https://www.dsi.gov.tr/duyuru/2025",
            nowMillis = nowMs
        )
        assertEquals(CareerLifecycleStage.GECMIS, expiredStage)

        // Haber / süreç duyurusu -> null (yaşam döngüsü ilanı olarak karıştırılmaz)
        assertNull(
            CareerLifecycleMapper.inferStageForListing(
                title = "Memur alımı geliyor",
                snippet = "Kulislere göre başvuru tarihi bekleniyor",
                url = "https://www.memurlar.net/haber/1",
                nowMillis = nowMs
            )
        )
        assertEquals(CareerLifecycleStage.KURA, CareerLifecycleMapper.mapSavedStatusToStage("Kura tarihi bekleniyor"))
        assertEquals(CareerLifecycleStage.SINAV, CareerLifecycleMapper.mapSavedStatusToStage("Sınav / mülakat bekleniyor"))
        assertEquals(CareerLifecycleStage.BASVURU_YAPILDI, CareerLifecycleMapper.mapSavedStatusToStage("Başvuruldu"))
        assertEquals(CareerLifecycleStage.SONUC, CareerLifecycleMapper.mapSavedStatusToStage("Teklif alındı"))
        assertEquals(CareerLifecycleStage.SONUC, CareerLifecycleMapper.mapSavedStatusToStage("Yerleşti / atandı"))
        assertEquals(CareerLifecycleStage.GECMIS, CareerLifecycleMapper.mapSavedStatusToStage("Geçmiş"))
        assertEquals(CareerLifecycleStage.GECMIS, CareerLifecycleMapper.mapSavedStatusToStage("Olumsuz"))
        assertEquals(CareerLifecycleStage.GECMIS, CareerLifecycleMapper.mapSavedStatusToStage("Vazgeçildi"))
    }

    // 6. Harita ile İş Arama (OSM): İl/ilçe kümeleme ve güvenli HTML üretimi
    @Test
    fun osmMapEngineClustersKnownTurkishLocationsAndGeneratesHtml() {
        val sdf = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        }
        val nowMs = sdf.parse("10.05.2026")!!.time
        val hits = listOf(
            Net.Hit(
                title = "Battalgazi Elektrik Teknisyeni İş İlanı",
                url = "https://www.battalgazi.bel.tr/ilan/1",
                snippet = "Malatya Battalgazi ilçesi sürekli işçi alımı, son başvuru 25.05.2026"
            ),
            Net.Hit(
                title = "ASELSAN Ankara Bakım Teknisyeni Alımı",
                url = "https://akariyer.aselsan.com/ilan/2",
                snippet = "Ankara tesisleri için açık pozisyon, son başvuru 25.05.2026"
            ),
            Net.Hit(
                title = "Türkiye Geneli Mühendis Alımı İlanı",
                url = "https://kariyerkapisi.gov.tr/ilan/3",
                snippet = "Genel başvuru, son başvuru 25.05.2026"
            ),
            Net.Hit(
                title = "Malatya Eski İlan",
                url = "https://www.malatya.bel.tr/ilan/old",
                snippet = "Son başvuru 01.05.2026"
            )
        )

        val summary = CareerOsmMapEngine.buildLocationClusters(hits, nowMillis = nowMs)
        assertEquals(2, summary.clusters.size)
        assertEquals(1, summary.unmappedNationalCount)
        assertNotNull(summary.clusters.firstOrNull { it.location.name == "Battalgazi" })
        assertNotNull(summary.clusters.firstOrNull { it.location.name == "Ankara" })

        val html = CareerOsmMapEngine.buildOsmHtml(summary.clusters, focusMalatya = true, isDarkTheme = true)
        assertTrue(html.contains("https://tile.openstreetmap.org/"))
        assertTrue(html.contains("OpenStreetMap contributors"))
        assertTrue(html.contains("AriesMapBridge.selectLocation"))
        assertTrue(html.contains("Battalgazi"))
        assertTrue(html.contains("Harita karoları çevrimdışı"))
        assertTrue(html.contains("tileFailedCount"))
    }
}
