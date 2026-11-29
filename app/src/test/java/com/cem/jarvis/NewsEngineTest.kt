package com.cem.jarvis

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsEngineTest {

    @Test
    fun parseToEpochMs_parsesRfc822AndIso8601_rejectsInvalid() {
        val rfc = NewsDateParser.parseToEpochMs("Sat, 28 Nov 2026 14:30:00 GMT")
        assertNotNull(rfc)
        assertTrue((rfc ?: 0L) > 0L)

        val rfcOffset = NewsDateParser.parseToEpochMs("Sat, 28 Nov 2026 17:30:00 +0300")
        assertNotNull(rfcOffset)
        assertEquals(rfc, rfcOffset)

        val isoZ = NewsDateParser.parseToEpochMs("2026-11-28T14:30:00Z")
        assertNotNull(isoZ)
        assertEquals(rfc, isoZ)

        val isoOffset = NewsDateParser.parseToEpochMs("2026-11-28T17:30:00+03:00")
        assertNotNull(isoOffset)
        assertEquals(isoZ, isoOffset)

        assertNull(NewsDateParser.parseToEpochMs(null))
        assertNull(NewsDateParser.parseToEpochMs(""))
        assertNull(NewsDateParser.parseToEpochMs("tarih-yok"))
        assertEquals("--", NewsDateParser.formatTr(null))
        assertEquals("--", NewsDateParser.formatTr(0L))
    }

    @Test
    fun parseFeedXml_handlesMissingFieldsBadDatesHtmlAndNonHttps_syntheticFixture() {
        // SENTETİK ÖRNEK: RSS 2.0 XML yapısı ve ayrıştırıcı sınır durumları için test yükü
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Test Akışı</title>
                <item>
                  <title>Ekonomi toplantısı tamamlandı - Örnek Ajans</title>
                  <link>https://example.org/haber-1</link>
                  <source>Örnek Ajans</source>
                  <pubDate>Sat, 28 Nov 2026 12:00:00 GMT</pubDate>
                  <description>&lt;p&gt;Toplantı kararları yayımlandı.&lt;/p&gt;</description>
                </item>
                <item>
                  <title>Tarihi eksik duyuru</title>
                  <link>https://example.org/haber-2</link>
                  <pubDate>gecersiz-tarih</pubDate>
                  <description>Tarihi eksik duyuru</description>
                </item>
                <item>
                  <title>Güvensiz HTTP bağlantısı</title>
                  <link>http://example.org/insecure</link>
                  <pubDate>Sat, 28 Nov 2026 13:00:00 GMT</pubDate>
                </item>
                <item>
                  <title></title>
                  <link>https://example.org/bos-baslik</link>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = NewsFeedParser.parseFeedXml(xml, "Varsayılan Kaynak")
        assertEquals(2, items.size)

        assertEquals("Ekonomi toplantısı tamamlandı", items[0].title)
        assertEquals("Örnek Ajans", items[0].source)
        assertEquals("Toplantı kararları yayımlandı.", items[0].summary)
        assertNotNull(items[0].publishedAtMs)

        assertEquals("Tarihi eksik duyuru", items[1].title)
        assertEquals("Varsayılan Kaynak", items[1].source)
        assertNull(items[1].publishedAtMs)
        assertEquals("--", items[1].publishedLabel)
        assertEquals("", items[1].summary)
    }

    @Test
    fun parseFeedXml_malformedXmlDoesNotCrash() {
        val broken = "<rss><channel><item><title>Yarım kalan"
        val items = NewsFeedParser.parseFeedXml(broken, "Kaynak")
        assertTrue(items.isEmpty())
    }

    @Test
    fun sortAndDeduplicate_ordersNewestFirstWithMissingDatesLastAndMergesDuplicates_syntheticFixture() {
        // SENTETİK ÖRNEK: Sıralama ve tekilleştirme davranışı için test öğeleri
        val items = listOf(
            NewsItem(
                title = "Eski haber",
                url = "https://example.org/old",
                source = "A",
                publishedAtMs = 1_700_000_000_000L
            ),
            NewsItem(
                title = "Tarihsiz kayıt",
                url = "https://example.org/nodate",
                source = "A",
                publishedAtMs = null
            ),
            NewsItem(
                title = "Yeni gelişme",
                url = "https://example.org/new?utm_source=test",
                source = "A",
                publishedAtMs = 1_800_000_000_000L,
                summary = ""
            ),
            NewsItem(
                title = "Yeni gelişme",
                url = "https://example.org/new-copy",
                source = "B",
                publishedAtMs = 1_800_000_000_000L,
                summary = "Detaylı özet metni"
            ),
            NewsItem(
                title = "Yeni gelişme (Aynı URL)",
                url = "https://example.org/new",
                source = "C",
                publishedAtMs = 1_750_000_000_000L
            )
        )

        val result = NewsFeedParser.sortAndDeduplicate(items)
        assertEquals(3, result.size)
        assertEquals("Yeni gelişme", result[0].title)
        assertEquals("Detaylı özet metni", result[0].summary)
        assertEquals("Eski haber", result[1].title)
        assertEquals("Tarihsiz kayıt", result[2].title)
        assertNull(result[2].publishedAtMs)
    }

    @Test
    fun newsCacheStore_enforcesFiveMinuteCooldownAndPersistsConditionalHeaders_syntheticFixture() {
        // SENTETİK ÖRNEK: Önbellek TTL ve ETag/Last-Modified testi
        var now = 10_000_000L
        val prefs = InMemoryPrefs()
        val store = NewsCacheStore(prefs, clockMs = { now })

        assertFalse(store.canSkipRefresh(NewsTab.GENERAL, force = false))

        store.saveConditionalHeaders("bbc_tr", "\"etag-123\"", "Sat, 28 Nov 2026 10:00:00 GMT")
        assertEquals("\"etag-123\"", store.getETag("bbc_tr"))
        assertEquals("Sat, 28 Nov 2026 10:00:00 GMT", store.getLastModified("bbc_tr"))

        store.saveTabItems(
            NewsTab.GENERAL,
            listOf(
                NewsItem(
                    title = "Başlık",
                    url = "https://feeds.bbci.co.uk/turkce/articles/1",
                    source = "BBC Türkçe",
                    publishedAtMs = now
                )
            )
        )

        now += 4 * 60_000L
        assertTrue(store.canSkipRefresh(NewsTab.GENERAL, force = false))
        assertFalse(store.canSkipRefresh(NewsTab.GENERAL, force = true))

        now += 60_001L
        assertFalse(store.canSkipRefresh(NewsTab.GENERAL, force = false))
        assertEquals(1, store.readTabItems(NewsTab.GENERAL).size)
    }

    @Test
    fun careerNewsFilter_rejectsDirectJobListings_syntheticFixture() {
        // SENTETİK ÖRNEK: İş ilanı ile kariyer haberinin ayrılması
        val jobItem = NewsItem(
            title = "Elektrik Teknisyeni İş İlanı - Son Başvuru 30.12.2026",
            url = "https://esube.iskur.gov.tr/Istihdam/AcikIsIlanAra.aspx",
            source = "İŞKUR",
            publishedAtMs = 1_800_000_000_000L,
            summary = "Açık pozisyon, başvuru şartları ve ilan detayları."
        )
        val newsItem = NewsItem(
            title = "KPSS ve istihdam takvimine ilişkin yeni açıklama yayımlandı",
            url = "https://news.google.com/rss/articles/CBMiTest",
            source = "Google Haberler",
            publishedAtMs = 1_800_000_000_000L,
            summary = "Kamu istihdam planlaması hakkında bilgilendirme."
        )

        assertTrue(NewsEngine.isDirectJobPosting(jobItem))
        assertFalse(NewsEngine.isDirectJobPosting(newsItem))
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
