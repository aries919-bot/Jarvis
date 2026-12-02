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

class CareerDashboardComponentsTest {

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

    private val istanbulTz = TimeZone.getTimeZone("Europe/Istanbul")

    private fun parseIstanbul(pattern: String, value: String): Long {
        return SimpleDateFormat(pattern, Locale("tr", "TR")).apply {
            timeZone = istanbulTz
        }.parse(value)!!.time
    }

    @Test
    fun buildDayBucketsAndUrgentSummaryAssignDotsAndCountersAccurately() {
        val prefs = InMemorySharedPreferences()
        val nowMs = parseIstanbul("dd.MM.yyyy HH:mm", "10.05.2026 10:00")

        val todayListing = Net.Hit(
            title = "Sağlık Bakanlığı 4/B Sözleşmeli Personel Alımı İlanı",
            url = "https://kamuilan.sbb.gov.tr/ilan/1",
            snippet = "Yayın tarihi: 10.05.2026. Başvuru başlangıç: 10.05.2026. Son başvuru tarihi: 10.05.2026."
        )
        val tomorrowListing = Net.Hit(
            title = "TCDD Elektrik Teknisyeni Alımı İlanı",
            url = "https://kamuilan.sbb.gov.tr/ilan/2",
            snippet = "Başvuru başlangıç: 11.05.2026. Son başvuru tarihi: 11.05.2026."
        )
        val threeDayListing = Net.Hit(
            title = "DSİ Sürekli İşçi Alımı İlanı",
            url = "https://kamuilan.sbb.gov.tr/ilan/3",
            snippet = "Son başvuru tarihi: 13.05.2026."
        )
        val sixDayListing = Net.Hit(
            title = "MEB Destek Personeli Alımı İlanı",
            url = "https://kamuilan.sbb.gov.tr/ilan/4",
            snippet = "Son başvuru tarihi: 16.05.2026."
        )

        val rich = CareerDashboardEngine.collectRichListings(
            prefs = prefs,
            searchHits = listOf(todayListing, tomorrowListing, threeDayListing, sixDayListing),
            nowMillis = nowMs
        )
        assertEquals(4, rich.size)

        val buckets = CareerDashboardEngine.buildDayBuckets(rich, dayCount = 7, nowMillis = nowMs)
        assertEquals(7, buckets.size)
        assertTrue(buckets[0].hasDeadlineDot)
        assertTrue(buckets[0].hasStartDot)
        assertTrue(buckets[0].hasPublishDot)
        assertTrue(buckets[1].hasDeadlineDot)
        assertTrue(buckets[1].hasStartDot)
        assertTrue(buckets[3].hasDeadlineDot)
        assertTrue(buckets[6].hasDeadlineDot)

        val urgent = CareerDashboardEngine.buildUrgentSummary(rich, nowMillis = nowMs)
        assertEquals(1, urgent.todayCount)
        assertEquals(1, urgent.tomorrowCount)
        assertEquals(3, urgent.threeDayCount)
        assertEquals(4, urgent.closingSevenDaysCount)
        assertEquals(6, urgent.urgentDayBuckets.size)
        assertEquals(todayListing.url, urgent.urgentListings.first().hit.url)
    }

    @Test
    fun buildTodayOverviewProduces7dNewBarsAnd14dDeadlineLineSeries() {
        val prefs = InMemorySharedPreferences()
        val nowMs = parseIstanbul("dd.MM.yyyy HH:mm", "10.05.2026 11:00")
        prefs.edit().putInt("career_monitor_result_count", 12).apply()

        val hits = listOf(
            Net.Hit(
                title = "Kurum A Sözleşmeli Personel Alımı İlanı",
                url = "https://kamuilan.sbb.gov.tr/ilan/11",
                snippet = "Yayın tarihi: 10.05.2026. Son başvuru tarihi: 14.05.2026."
            ),
            Net.Hit(
                title = "Kurum B Memur Alımı İlanı",
                url = "https://kamuilan.sbb.gov.tr/ilan/12",
                snippet = "Yayın tarihi: 09.05.2026. Son başvuru tarihi: 14.05.2026."
            )
        )
        val rich = CareerDashboardEngine.collectRichListings(prefs, hits, nowMs)
        val overview = CareerDashboardEngine.buildTodayOverview(prefs, rich, nowMillis = nowMs)

        assertEquals(2, overview.activeCount)
        assertEquals(2, overview.closing7DaysCount)
        assertEquals(1, overview.newTodayCount)
        assertEquals(7, overview.new7DaysSeries.size)
        assertEquals(14, overview.deadline14DaysSeries.size)
        assertEquals(1, overview.new7DaysSeries[5].count) // Dün (09.05)
        assertEquals(1, overview.new7DaysSeries[6].count) // Bugün (10.05)
        assertEquals(2, overview.deadline14DaysSeries[4].count) // +4 gün (14.05)
    }

    @Test
    fun targetModeAndEducationFiltersClassifyExistingSourcesAccurately() {
        val prefs = InMemorySharedPreferences()
        val kpssHit = Net.Hit(
            title = "Maliye Bakanlığı KPSS P94 Destek Personeli Alımı",
            url = "https://kamuilan.sbb.gov.tr/ilan/21",
            snippet = "Ortaöğretim lise mezunu 4/B sözleşmeli personel alımı."
        )
        val ekpssHit = Net.Hit(
            title = "Engelli Memur EKPSS Tercih Duyurusu İlanı",
            url = "https://kamuilan.sbb.gov.tr/ilan/22",
            snippet = "EKPSS puanı ile engelli memur alımı."
        )
        val academicHit = Net.Hit(
            title = "İnönü Üniversitesi Rektörlüğü Öğretim Üyesi ve Araştırma Görevlisi İlanı",
            url = "https://kamuilan.sbb.gov.tr/ilan/23",
            snippet = "Lisans ve doktora mezunu akademik kadro ilanı."
        )

        assertTrue(CareerDashboardEngine.matchesTargetMode(prefs, kpssHit, CareerTargetMode.KPSS))
        assertFalse(CareerDashboardEngine.matchesTargetMode(prefs, academicHit, CareerTargetMode.KPSS))

        assertTrue(CareerDashboardEngine.matchesTargetMode(prefs, ekpssHit, CareerTargetMode.EKPSS))
        assertFalse(CareerDashboardEngine.matchesTargetMode(prefs, kpssHit, CareerTargetMode.EKPSS))

        assertTrue(CareerDashboardEngine.matchesTargetMode(prefs, academicHit, CareerTargetMode.ACADEMIC))
        assertFalse(CareerDashboardEngine.matchesTargetMode(prefs, kpssHit, CareerTargetMode.ACADEMIC))

        assertTrue(CareerDashboardEngine.matchesEducationFilter(prefs, kpssHit, CareerEducationFilter.HIGH_SCHOOL))
        assertFalse(CareerDashboardEngine.matchesEducationFilter(prefs, kpssHit, CareerEducationFilter.BACHELOR))
        assertTrue(CareerDashboardEngine.matchesEducationFilter(prefs, academicHit, CareerEducationFilter.BACHELOR))
    }

    @Test
    fun profileWizardPersistsPreferencesAndEnrichesEligibilityWithoutBreakingDefaults() {
        val defaultProfile = CareerEligibility.profileFromCvAndPrefs(
            "Elektrik Teknisyeni, KPSS P94: 75",
            InMemorySharedPreferences()
        )
        assertEquals("ortaogretim", defaultProfile.educationLevel)
        assertEquals("P94", defaultProfile.kpssScoreType)

        val prefs = InMemorySharedPreferences()
        val updatedCv = CareerDashboardEngine.saveProfileWizard(
            prefs = prefs,
            educationId = "lisans",
            department = "Elektrik Elektronik Mühendisliği",
            kpssScoreText = "82,4",
            targetMode = CareerTargetMode.KPSS
        )
        assertTrue(updatedCv.contains("Lisans mezunu"))
        assertTrue(prefs.getBoolean(CareerDashboardEngine.PREF_WIZARD_DONE, false))
        assertEquals(CareerTargetMode.KPSS, CareerDashboardEngine.loadTargetMode(prefs))

        val loadedProfile = CareerEligibility.profileFromCvAndPrefs("", prefs)
        assertEquals("lisans", loadedProfile.educationLevel)
        assertEquals("P3", loadedProfile.kpssScoreType)
        assertEquals(82.4, loadedProfile.kpssScore ?: 0.0, 0.01)
        assertTrue("muhendisligi" in loadedProfile.majorKeywords || "elektrik" in loadedProfile.majorKeywords)
    }

    @Test
    fun quietHoursRespectsIstanbul23To07AndBatchesMorningDigest() {
        val beforeQuiet = parseIstanbul("dd.MM.yyyy HH:mm", "10.05.2026 22:59")
        val startQuiet = parseIstanbul("dd.MM.yyyy HH:mm", "10.05.2026 23:00")
        val lateNight = parseIstanbul("dd.MM.yyyy HH:mm", "11.05.2026 03:15")
        val endQuiet = parseIstanbul("dd.MM.yyyy HH:mm", "11.05.2026 06:59")
        val morning = parseIstanbul("dd.MM.yyyy HH:mm", "11.05.2026 07:00")

        assertFalse(CareerQuietHours.isQuietHours(beforeQuiet))
        assertTrue(CareerQuietHours.isQuietHours(startQuiet))
        assertTrue(CareerQuietHours.isQuietHours(lateNight))
        assertTrue(CareerQuietHours.isQuietHours(endQuiet))
        assertFalse(CareerQuietHours.isQuietHours(morning))

        val prefs = InMemorySharedPreferences()
        assertNull(CareerQuietHours.read(prefs))

        CareerQuietHours.accumulate(
            prefs = prefs,
            newJobs = listOf(Net.Hit("Kurum 1 İlanı", "https://kamuilan.sbb.gov.tr/1", "Özet")),
            watched = emptyList(),
            processEvents = emptyList(),
            nowMillis = startQuiet
        )
        CareerQuietHours.accumulate(
            prefs = prefs,
            newJobs = listOf(Net.Hit("Kurum 2 İlanı", "https://kamuilan.sbb.gov.tr/2", "Özet")),
            watched = listOf(WatchedInstitutionHit(WatchedInstitution.ASELSAN, Net.Hit("ASELSAN Teknisyen", "https://akariyer.aselsan.com/1", "Özet"))),
            processEvents = emptyList(),
            nowMillis = lateNight
        )

        val digest = CareerQuietHours.read(prefs)
        assertNotNull(digest)
        assertEquals(2, digest!!.newJobCount)
        assertEquals(listOf("ASELSAN"), digest.watchedNames)
        assertEquals(2, digest.sampleTitles.size)

        CareerQuietHours.clear(prefs)
        assertNull(CareerQuietHours.read(prefs))
    }
}
