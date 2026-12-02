package com.cem.jarvis

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.cert.CertPathValidatorException
import javax.net.ssl.SSLHandshakeException

class KpssEngineTest {

    @Test
    fun calculateP94Nets_computesExactNetsAndClampsInputs() {
        val normal = KpssCalculator.calculateP94Nets(gyCorrect = 44, gyWrong = 8, gkCorrect = 40, gkWrong = 4)
        assertEquals(42.0, normal.gyNet, 0.001)
        assertEquals(39.0, normal.gkNet, 0.001)
        assertEquals(81.0, normal.totalNet, 0.001)
        assertFalse(normal.summaryText.contains("puanı:"))

        val clamped = KpssCalculator.calculateP94Nets(gyCorrect = 70, gyWrong = 20, gkCorrect = -5, gkWrong = -10)
        assertEquals(60.0, clamped.gyNet, 0.001)
        assertEquals(0.0, clamped.gkNet, 0.001)

        val negativeNet = KpssCalculator.calculateP94Nets(gyCorrect = 0, gyWrong = 0, gkCorrect = 0, gkWrong = 10)
        assertEquals(-2.5, negativeNet.gkNet, 0.001)
    }

    @Test
    fun parseOsymHtml_cleansEntitiesFiltersGarbageAndPreservesMissingDateMessage() {
        // SENTETİK ÖRNEK ÖSYM duyuru listesi HTML parçası
        val html = """
            <html><body>
              <ul>
                <li><span>24.11.2026</span> <a href="/TR,1001/kpss-tercih-kilavuzu.html">KPSS &Uuml;niversite Tercih Kılavuzu Yayımlandı</a></li>
                <li><a href="/TR,1002/takvim-guncelleme.html">ÖSYM Sınav Takvimi Güncelleme Duyurusu</a></li>
                <li><a href="/TR,1003/cop.html">DuyuruDetay</a></li>
                <li><a href="/TR,1004/hash.html">######</a></li>
                <li><a href="https://untrusted.example.com/kpss">Sahte KPSS Linki</a></li>
              </ul>
            </body></html>
        """.trimIndent()

        val items = KpssEngine.parseOsymHtml(html, "https://www.osym.gov.tr/Duyurular/Index", "ÖSYM Duyurular")
        assertEquals(2, items.size)

        assertTrue(items[0].title.contains("KPSS Üniversite Tercih Kılavuzu"))
        assertFalse(items[0].title.contains("&Uuml;"))
        assertNotNull(items[0].publishedAtMs)
        assertEquals("24.11.2026", items[0].publishedLabel)
        assertEquals("Tercih / Kılavuz", items[0].category)

        assertEquals("ÖSYM Sınav Takvimi Güncelleme Duyurusu", items[1].title)
        assertNull(items[1].publishedAtMs)
        assertEquals(CareerCadreRadar.FALLBACK_DATE_MESSAGE, items[1].publishedLabel)
    }

    @Test
    fun isTlsCertificateException_detectsTrustAnchorAndHandshakeErrors() {
        assertTrue(KpssEngine.isTlsCertificateException(SSLHandshakeException("Chain validation failed")))
        assertTrue(
            KpssEngine.isTlsCertificateException(
                RuntimeException(CertPathValidatorException("Trust anchor for certification path not found."))
            )
        )
        assertFalse(KpssEngine.isTlsCertificateException(IllegalStateException("Timeout")))
    }

    @Test
    fun readLimitedBytes_supportsLargeOsymCalendarWithinRaisedLimitAndParsesRows() {
        val row = "<tr><td>KPSS Ortaöğretim</td><td>25.10.2026</td><td>27.08.2026 - 15.09.2026</td></tr>"
        val filler = "<!-- padding -->".repeat(120_000) // ~1.9 MB > 1 MB
        val bigHtml = "<html><body>$filler<table>$row</table></body></html>"
        val bytes = bigHtml.toByteArray(Charsets.UTF_8)
        assertTrue(bytes.size > Net.MAX_RESPONSE_BYTES)

        val readText = Net.readLimitedText(bytes.inputStream(), maxBytes = 4 * 1024 * 1024)
        val parsed = KpssEngine.parseOsymHtml(readText, "https://www.osym.gov.tr/Sayfa/SinavTakvimi", "ÖSYM Sınav Takvimi", 60)
        assertEquals(1, parsed.size)
        assertTrue(parsed[0].title.contains("KPSS Ortaöğretim"))
        assertEquals("25.10.2026", parsed[0].publishedLabel)
    }

    @Test
    fun studyStoreAndWatchlistStore_persistAndEnforceFutureDateForReminders() {
        val prefs = InMemoryPrefs()
        val initialTopics = KpssStudyStore.read(prefs)
        assertTrue(initialTopics.isNotEmpty())
        assertTrue(initialTopics.none { it.done })

        val toggled = KpssStudyStore.toggle(prefs, initialTopics.first().id)
        assertTrue(toggled.first().done)
        assertTrue(KpssStudyStore.read(prefs).first().done)

        val now = 1_800_000_000_000L
        val undatedItem = KpssWatchItem("w1", "Tarihsiz ÖSYM Duyurusu", "https://www.osym.gov.tr/1", null, false)
        val pastItem = KpssWatchItem("w2", "Geçmiş ÖSYM Duyurusu", "https://www.osym.gov.tr/2", now - 10_000L, false)
        val futureItem = KpssWatchItem("w3", "Gelecek ÖSYM Duyurusu", "https://www.osym.gov.tr/3", now + 86_400_000L, false)

        KpssWatchlistStore.addOrUpdate(prefs, undatedItem)
        KpssWatchlistStore.addOrUpdate(prefs, pastItem)
        KpssWatchlistStore.addOrUpdate(prefs, futureItem)

        assertFalse(KpssWatchlistStore.toggleReminder(prefs, "w1", nowMs = now))
        assertFalse(KpssWatchlistStore.toggleReminder(prefs, "w2", nowMs = now))
        assertTrue(KpssWatchlistStore.toggleReminder(prefs, "w3", nowMs = now))
        assertTrue(KpssWatchlistStore.read(prefs).first { it.id == "w3" }.hasReminder)

        KpssWatchlistStore.remove(prefs, "w1")
        assertEquals(2, KpssWatchlistStore.read(prefs).size)
    }

    private class InMemoryPrefs(
        private val map: MutableMap<String, Any?> = mutableMapOf()
    ) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = map
        override fun getString(key: String?, defValue: String?): String? = map[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (map[key] as? MutableSet<String> ?: defValues)
        override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var cleared = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { cleared = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (cleared) map.clear()
                for ((k, v) in pending) {
                    if (v == null) map.remove(k) else map[k] = v
                }
            }
        }
    }
}
