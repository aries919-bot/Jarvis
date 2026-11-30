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
        assertNotNull(NewsDateParser.parseToEpochMs("28 Kasım 2026"))
        assertEquals("--", NewsDateParser.formatTr(null))
        assertEquals("--", NewsDateParser.formatTr(0L))
    }

    @Test
    fun parseFeedXml_handlesCdataHttpUpgradeHtmlEntitiesAndRejectsUnsafeSchemes() {
        // SENTETİK ÖRNEK: BBC Türkçe / TRT Haber tarzı CDATA, HTML entity ve http:// -> https:// testi
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Test Akışı</title>
                <item>
                  <title><![CDATA[Ekonomi toplantısı &Uuml;niversite kararları - Örnek Ajans]]></title>
                  <link>https://example.org/haber-1</link>
                  <source>Örnek Ajans</source>
                  <pubDate>Sat, 28 Nov 2026 12:00:00 GMT</pubDate>
                  <description>&lt;p&gt;Büt&ccedil;e ve toplantı kararları yayımlandı.&lt;/p&gt;</description>
                </item>
                <item>
                  <title>Tarihi eksik duyuru kaydı</title>
                  <link>https://example.org/haber-2</link>
                  <pubDate>gecersiz-tarih</pubDate>
                  <description>Tarihi eksik duyuru kaydı</description>
                </item>
                <item>
                  <title><![CDATA[BBC Türkçe HTTP bağlantılı haber başlığı]]></title>
                  <link>http://www.bbc.co.uk/turkce/articles/test123</link>
                  <pubDate>Sat, 28 Nov 2026 13:00:00 GMT</pubDate>
                </item>
                <item>
                  <title>######</title>
                  <link>https://example.org/junk-hash</link>
                </item>
                <item>
                  <title>Güvensiz Javascript Bağlantısı</title>
                  <link>javascript:alert(1)</link>
                </item>
                <item>
                  <title></title>
                  <link>https://example.org/bos-baslik</link>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = NewsFeedParser.parseFeedXml(xml, "Varsayılan Kaynak")
        assertEquals(3, items.size)

        assertEquals("Ekonomi toplantısı Üniversite kararları", items[0].title)
        assertEquals("Örnek Ajans", items[0].source)
        assertEquals("Bütçe ve toplantı kararları yayımlandı.", items[0].summary)
        assertNotNull(items[0].publishedAtMs)

        assertEquals("Tarihi eksik duyuru kaydı", items[1].title)
        assertEquals("Varsayılan Kaynak", items[1].source)
        assertNull(items[1].publishedAtMs)
        assertEquals("--", items[1].publishedLabel)
        assertEquals("", items[1].summary)

        assertEquals("https://www.bbc.co.uk/turkce/articles/test123", items[2].url)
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
                title = "Eski ekonomi haberi",
                url = "https://example.org/old",
                source = "A",
                publishedAtMs = 1_700_000_000_000L
            ),
            NewsItem(
                title = "Tarihsiz kayıt başlığı",
                url = "https://example.org/nodate",
                source = "A",
                publishedAtMs = null
            ),
            NewsItem(
                title = "Yeni önemli gelişme",
                url = "https://example.org/new?utm_source=test",
                source = "A",
                publishedAtMs = 1_800_000_000_000L,
                summary = ""
            ),
            NewsItem(
                title = "Yeni önemli gelişme",
                url = "https://example.org/new-copy",
                source = "B",
                publishedAtMs = 1_800_000_000_000L,
                summary = "Detaylı özet metni"
            ),
            NewsItem(
                title = "Yeni önemli gelişme (Aynı URL)",
                url = "https://example.org/new",
                source = "C",
                publishedAtMs = 1_750_000_000_000L
            )
        )

        val result = NewsFeedParser.sortAndDeduplicate(items)
        assertEquals(3, result.size)
        assertEquals("Yeni önemli gelişme", result[0].title)
        assertEquals("Detaylı özet metni", result[0].summary)
        assertEquals("Eski ekonomi haberi", result[1].title)
        assertEquals("Tarihsiz kayıt başlığı", result[2].title)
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
                    title = "Önemli Gündem Başlığı",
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
    fun careerNewsFilter_rejectsDirectJobListings_andOldAnnouncements() {
        val jobItem = NewsItem(
            title = "Elektrik Teknisyeni İş İlanı - Son Başvuru 30.12.2026",
            url = "https://esube.iskur.gov.tr/Istihdam/AcikIsIlanAra.aspx",
            source = "İŞKUR",
            publishedAtMs = 1_800_000_000_000L,
            summary = "Açık pozisyon, başvuru şartları ve ilan detayları."
        )
        val newsItem = NewsItem(
            title = "KPSS ve istihdam takvimine ilişkin yeni açıklama yayımlandı",
            url = "https://www.trthaber.com/haber/egitim/kpss-takvim-123.html",
            source = "TRT Haber",
            publishedAtMs = 1_800_000_000_000L,
            summary = "Kamu istihdam planlaması hakkında bilgilendirme."
        )

        assertTrue(NewsEngine.isDirectJobPosting(jobItem))
        assertFalse(NewsEngine.isDirectJobPosting(newsItem))
        assertTrue(NewsFeedParser.isGarbageHeadline("######"))
        assertTrue(NewsFeedParser.isGarbageHeadline("DuyuruDetay"))
        assertTrue(NewsFeedParser.isGarbageHeadline("Kurumsal Kimlik"))
        assertFalse(NewsFeedParser.isGarbageHeadline("2026 KPSS tercih kılavuzu açıklandı"))

        val now = 1_800_000_000_000L
        val oldTs = now - (31L * 24L * 60L * 60L * 1000L)
        assertFalse(NewsFeedParser.isWithinDays(oldTs, now, 30))
        assertTrue(NewsFeedParser.isWithinDays(now - 2L * 24L * 60L * 60L * 1000L, now, 30))
        assertTrue(NewsEngine.generalSources.none { it.url.contains("news.google.") })
        assertTrue(NewsEngine.careerSources.none { it.url.contains("news.google.") })
    }

    @Test
    fun sportsTab_usesOnlyVerifiedSportsFeeds_andInfersFootballCategory() {
        val urls = NewsEngine.sportsSources.map { it.url }
        assertTrue(urls.contains("https://www.trthaber.com/spor_articles.rss"))
        assertTrue(urls.contains("https://www.aa.com.tr/tr/rss/default?cat=spor"))
        assertTrue(urls.none { it.contains("ntv.com.tr/spor") || it.contains("trtspor.com.tr") })

        assertEquals(
            "Futbol",
            NewsFeedParser.inferCategory(NewsTab.SPORTS, "Süper Lig derbisinde kritik maç sonucu")
        )
        assertEquals(
            "Spor",
            NewsFeedParser.inferCategory(NewsTab.SPORTS, "Milli yüzücüden Avrupa rekoru")
        )
    }

    @Test
    fun strictKpssKamuMatching_rejectsUnrelatedPoliticalNews_andRequiresWholeWordsInLead() {
        assertFalse(
            NewsFeedParser.matchesStrictKpssKamu(
                "İspanya Başbakanı Sanchez istifa kararı aldı",
                "Parlamentoda genel sekreter ve ticaret bakanı açıklamaları takip ediliyor."
            )
        )
        assertFalse(
            NewsFeedParser.matchesStrictKpssKamu(
                "Ticaret Bakanı yeni dış ticaret verilerini paylaştı",
                "Büyüme ve istihdam beklentilerine değinildi."
            )
        )
        assertFalse(
            NewsFeedParser.matchesStrictKpssKamu(
                "Ekonomi toplantısı değerlendirmesi",
                "Toplantı tamamlandı. İkinci cümlede KPSS ve memur konusu geçti."
            )
        )
        assertTrue(
            NewsFeedParser.matchesStrictKpssKamu(
                "2026 KPSS tercih sonuçları ÖSYM tarafından açıklandı",
                "Adaylar sonuçları sistemden görebilir."
            )
        )
        assertTrue(
            NewsFeedParser.matchesStrictKpssKamu(
                "Yeni personel planlaması açıklandı",
                "Kamu personel alımı ve sözleşmeli personel atama takvimi yayımlandı."
            )
        )
    }

    @Test
    fun staticPagesAndTables_areRejected_andSportsContentIsolatedFromGeneralAndCareer() {
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Personel Durumu", "Kurum tablosu"))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("İşgücü İstemi Detayı", ""))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Kariyer ve Staj", ""))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Sıkça Sorulan Sorular", ""))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Duyurular", ""))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Hakkımızda", ""))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Mevzuat", ""))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("İletişim", ""))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Kadro | Ünvan | Sayı", "Detay"))
        assertTrue(NewsFeedParser.isStaticInstitutionOrTable("Normal Başlık", "--- | ---"))
        assertFalse(NewsFeedParser.isStaticInstitutionOrTable("ÖSYM KPSS tercih duyurusu yayımlandı", "Başvurular başladı."))

        assertTrue(NewsFeedParser.isSportsContent("Süper Lig derbisinde hakem kararları", ""))
        assertTrue(NewsFeedParser.isSportsContent("UEFA Şampiyonlar Ligi maç özeti", ""))
        assertFalse(NewsFeedParser.isSportsContent("2026 KPSS tercih kılavuzu açıklandı", ""))
    }

    @Test
    fun mergeCareerLocalAnnouncements_dropsUndatedEntriesWithoutScanTimeFallback() {
        val prefs = InMemoryPrefs()
        val now = 1_800_000_000_000L
        val rawArr = """
            [
              {
                "title": "Tarihi olmayan KPSS duyurusu",
                "url": "https://www.osym.gov.tr/undated-test",
                "snippet": "ÖSYM duyuru özeti.",
                "seenTs": $now
              },
              {
                "title": "Personel Durumu",
                "url": "https://www.dsi.gov.tr/personel-durumu",
                "snippet": "Birim | Adet | ---",
                "publishedAtMs": $now
              },
              {
                "title": "2026 KPSS Atama ve Sözleşmeli Personel Duyurusu",
                "url": "https://www.osym.gov.tr/dated-kpss-test",
                "snippet": "24.11.2026 tarihli KPSS tercih takvimi açıklandı.",
                "publishedAtMs": ${now - 60_000L}
              }
            ]
        """.trimIndent()
        prefs.edit().putString("career_news_items", rawArr).apply()

        val merged = NewsEngine.mergeCareerLocalAnnouncements(prefs, NewsTab.CAREER, emptyList(), now)
        assertEquals(1, merged.size)
        assertEquals("https://www.osym.gov.tr/dated-kpss-test", merged.first().url)
        assertEquals("KPSS & Kamu", merged.first().category)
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
