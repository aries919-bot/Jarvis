package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CareerSearchInfrastructureTest {

    @Before
    fun resetState() {
        CareerSearchEngine.clearCachesForTests()
    }

    @Test
    fun pureKotlinBingUrlResolverUnwrapsBase64UrlWithoutAndroidRuntime() {
        // SENTETİK ÖRNEK: aHR0cHM6Ly9rYXJpeWVya2FwaXNpLmdvdi50ci9pc2VhbGlt == https://kariyerkapisi.gov.tr/isealim
        val raw = "https://www.bing.com/ck/a?!&&p=abc&u=a1aHR0cHM6Ly9rYXJpeWVya2FwaXNpLmdvdi50ci9pc2VhbGlt&ntb=1"
        assertEquals("https://kariyerkapisi.gov.tr/isealim", Net.resolveBingUrl(raw))
    }

    @Test
    fun circuitBreakerTripsImmediatelyOnCaptchaAndRecoversAfterCooldown() {
        var now = 1_000_000L
        val breaker = ProviderCircuitBreaker(
            clock = { now },
            transientFailureThreshold = 3,
            transientCooldownMs = 60_000L,
            challengeCooldownMs = 300_000L
        )
        assertTrue(breaker.canAttempt("duckduckgo"))
        breaker.recordFailure("duckduckgo", "CAPTCHA tespit edildi", isSecurityChallengeOrRateLimit = true)
        assertEquals(ProviderCircuitBreaker.State.OPEN, breaker.stateOf("duckduckgo"))
        assertFalse(breaker.canAttempt("duckduckgo"))

        now += 300_001L
        assertEquals(ProviderCircuitBreaker.State.HALF_OPEN, breaker.stateOf("duckduckgo"))
        assertTrue(breaker.canAttempt("duckduckgo"))
        breaker.recordSuccess("duckduckgo")
        assertEquals(ProviderCircuitBreaker.State.CLOSED, breaker.stateOf("duckduckgo"))
    }

    @Test
    fun circuitBreakerTripsAfterConsecutiveTransientFailures() {
        var now = 50_000L
        val breaker = ProviderCircuitBreaker(clock = { now }, transientFailureThreshold = 2, transientCooldownMs = 30_000L)
        breaker.recordFailure("bing", "HTTP 502", isSecurityChallengeOrRateLimit = false)
        assertTrue(breaker.canAttempt("bing"))
        breaker.recordFailure("bing", "HTTP 503", isSecurityChallengeOrRateLimit = false)
        assertFalse(breaker.canAttempt("bing"))
    }

    @Test
    fun searchCacheExpiresAfterThirtyMinutes() {
        var now = 10_000L
        val cache = CareerSearchCache<String>(ttlMs = 30L * 60_000L, maxEntries = 2, clock = { now })
        cache.put("q1", "sonuc_1")
        assertEquals("sonuc_1", cache.get("q1"))

        now += 29L * 60_000L
        assertEquals("sonuc_1", cache.get("q1"))

        now += 61_000L
        assertNull(cache.get("q1"))
    }

    @Test
    fun robotsTxtPolicyRespectsAgentSpecificDisallowAndCrawlDelay() {
        // SENTETİK ÖRNEK robots.txt içeriği
        val robots = """
            User-agent: *
            Disallow: /private/
            Crawl-delay: 2

            User-agent: AriesKaynakTara
            Allow: /duyurular/acik
            Disallow: /duyurular/
            Crawl-delay: 3
        """.trimIndent()
        val rules = RobotsTxtPolicy.parseRobotsTxt(robots)
        assertEquals(3000L, rules.crawlDelayMs)
        assertFalse(RobotsTxtPolicy.isPathAllowed(rules, "/duyurular/arsiv"))
        assertTrue(RobotsTxtPolicy.isPathAllowed(rules, "/duyurular/acik/2026"))
        assertTrue(RobotsTxtPolicy.isPathAllowed(rules, "/ilanlar"))
    }

    @Test
    fun officialSourceExtractorParsesOnlyTrustedJobAndAnnouncementLinks() {
        // SENTETİK ÖRNEK kamu duyuru sayfası HTML'i
        val html = """
            <html><body>
              <div class="row">
                <span>18.12.2026</span>
                <a href="/duyuru/elektrik-teknisyeni-personel-alimi-2026">&Uuml;niversite ve Elektrik Teknisyeni S&uuml;rekli İşçi Alımı Başvuru İlanı</a>
              </div>
              <a href="/duyuru/cop">######</a>
              <a href="/duyuru/detay">DuyuruDetay</a>
              <a href="https://untrusted.example.com/is-ilani">Dış Bağlantı İş İlanı</a>
              <a href="/hakkimizda">Hakkımızda</a>
            </body></html>
        """.trimIndent()
        val hits = CareerSourceAdapters.extractPublicAnnouncements(
            html = html,
            baseUrl = "https://www.dsi.gov.tr/duyurular",
            sourceLabel = "DSİ"
        )
        assertEquals(1, hits.size)
        assertEquals("https://www.dsi.gov.tr/duyuru/elektrik-teknisyeni-personel-alimi-2026", hits.first().url)
        assertTrue(hits.first().title.contains("Üniversite"))
        assertFalse(hits.first().title.contains("&Uuml;"))
        assertTrue(hits.first().snippet.contains("18.12.2026"))
        assertTrue(CareerSourceAdapters.looksLikeAuthOrCaptchaWall("<div>e-Devlet ile giriş yapınız</div>"))
    }

    @Test
    fun fallbackChainOrderAndVerificationLabelsMatchPolicy() {
        assertEquals(
            listOf("official_adapters", "bulut", "duckduckgo", "bing", "brave"),
            CareerSearchEngine.providerFallbackChainOrder()
        )
        CareerHitProvenance.record(
            "Elektrik Teknisyeni",
            "https://www.dsi.gov.tr/duyuru/1",
            CareerVerificationLevel.OFFICIAL_DIRECT
        )
        assertEquals(
            CareerVerificationLevel.OFFICIAL_DIRECT,
            CareerHitProvenance.levelFor("Elektrik Teknisyeni", "https://www.dsi.gov.tr/duyuru/1")
        )
        assertEquals(
            "Arama sonucu, doğrulanmadı",
            CareerHitProvenance.levelFor("Bilinmeyen İlan", "https://www.kariyer.net/is-ilani/test").badgeLabel
        )
    }

    @Test
    fun sourceHealthSummaryFormatsTimeAndCountsSafely() {
        assertEquals("Son tarama --, 0 / 0 kaynak okundu", CareerSourceHealthStore.formatSummary(0, 0, 0L))
        val ts = 1_764_320_400_000L
        val expectedHm = SimpleDateFormat("HH:mm", Locale("tr", "TR")).format(Date(ts))
        assertEquals("Son tarama $expectedHm, 4 / 5 kaynak okundu", CareerSourceHealthStore.formatSummary(4, 5, ts))
    }

    @Test
    fun officialSourceSpecsAreDebiasedAndIsLikelyJobResultRejectsStaticPages() {
        assertTrue(CareerSourceAdapters.specs.none { it.url.contains("ozal.edu.tr", ignoreCase = true) })
        assertTrue(CareerSourceAdapters.specs.any { it.url.contains("ilan.gov.tr", ignoreCase = true) })

        assertFalse(CareerSourceCatalog.isLikelyJobResult("Sıkça Sorulan Sorular", "Başvuru ve alım hakkında sorular"))
        assertFalse(CareerSourceCatalog.isLikelyJobResult("Kadro | Adet", "--- | ---"))
        assertTrue(CareerSourceCatalog.isLikelyJobResult("Elektrik Teknisyeni Personel Alımı", "Son başvuru 20.12.2026."))
    }

    @Test
    fun sbbListPaginationAndDetailParserExtractFullStructuredFields() {
        val listHtml = """
            <html><body>
              <table>
                <tbody>
                  <tr>
                    <td>Millî Eğitim Bakanlığı</td>
                    <td>4/B Sözleşmeli Destek Personeli Alım İlanı</td>
                    <td>01.12.2026 - 15.12.2026</td>
                    <td>450 kişi</td>
                    <td><a href="/IlanDetay/4501">Detay</a></td>
                  </tr>
                  <tr>
                    <td>Malatya Turgut Özal Üniversitesi</td>
                    <td>Sürekli İşçi Alım İlanı</td>
                    <td>02.12.2026 - 16.12.2026</td>
                    <td>12 kişi</td>
                    <td><a href="/IlanDetay/4502">İlan Detayı</a></td>
                  </tr>
                </tbody>
              </table>
              <ul class="pagination">
                <li><a href="/?page=2">2</a></li>
                <li><a href="/?page=3">3</a></li>
              </ul>
            </body></html>
        """.trimIndent()

        val entries = CareerSourceAdapters.extractSbbListEntries(listHtml, "https://kamuilan.sbb.gov.tr/")
        assertEquals(2, entries.size)
        assertEquals("https://kamuilan.sbb.gov.tr/IlanDetay/4501", entries[0].url)
        assertEquals("Millî Eğitim Bakanlığı", entries[0].institution)
        assertEquals("01.12.2026", entries[0].startDate)
        assertEquals("15.12.2026", entries[0].deadlineDate)

        val pages = CareerSourceAdapters.extractSbbPaginationUrls(listHtml, "https://kamuilan.sbb.gov.tr/")
        assertEquals(
            listOf("https://kamuilan.sbb.gov.tr/?page=2", "https://kamuilan.sbb.gov.tr/?page=3"),
            pages
        )

        val detailHtml = """
            <html><body>
              <main>
                <h1>4/B Sözleşmeli Destek Personeli Alım İlanı</h1>
                <table>
                  <tr><th>Kurum Adı</th><td>Millî Eğitim Bakanlığı</td></tr>
                  <tr><th>Toplam Kontenjan</th><td>450</td></tr>
                  <tr><th>Alım Türü</th><td>4/B Sözleşmeli</td></tr>
                  <tr><th>Mezuniyet Şartı</th><td>Ortaöğretim / Lise, Ön Lisans</td></tr>
                  <tr><th>KPSS Puan Türü</th><td>KPSS P94 en az 60 puan</td></tr>
                  <tr><th>Görev Yeri</th><td>Malatya, Ankara</td></tr>
                  <tr><th>Başvuru Başlangıç</th><td>01.12.2026</td></tr>
                  <tr><th>Son Başvuru</th><td>15.12.2026</td></tr>
                  <tr><th>Başvuru Şekli</th><td>e-Devlet / Kariyer Kapısı</td></tr>
                </table>
                <a href="https://www.turkiye.gov.tr/meb-kariyer">e-Devlet Başvuru Yap</a>
                <table>
                  <thead><tr><th>Unvan</th><th>Kontenjan</th><th>İl</th></tr></thead>
                  <tbody>
                    <tr><td>Elektrik Teknisyeni</td><td>120</td><td>Malatya</td></tr>
                    <tr><td>Büro Personeli</td><td>330</td><td>Ankara</td></tr>
                  </tbody>
                </table>
              </main>
            </body></html>
        """.trimIndent()

        val meta = CareerSourceAdapters.parseSbbDetailHtml(
            detailHtml,
            "https://kamuilan.sbb.gov.tr/IlanDetay/4501",
            entries[0].title,
            entries[0]
        )
        assertEquals("Millî Eğitim Bakanlığı", meta.institution)
        assertEquals("450", meta.quota)
        assertEquals("4/B Sözleşmeli", meta.recruitmentType)
        assertTrue(meta.education.orEmpty().contains("Ön Lisans"))
        assertTrue(meta.kpssRequirement.orEmpty().contains("P94"))
        assertTrue(meta.kpssRequirement.orEmpty().contains("60"))
        assertEquals("Malatya, Ankara", meta.workLocation)
        assertEquals("01.12.2026", meta.startDate)
        assertEquals("15.12.2026", meta.deadlineDate)
        assertEquals("e-Devlet / Kariyer Kapısı", meta.applicationMethod)
        assertEquals("https://www.turkiye.gov.tr/meb-kariyer", meta.applicationLink)
        assertEquals(2, meta.branches.size)
    }

    @Test
    fun textCleanerStripsOcrGarbageGluedWordsAndRepeatedTitles() {
        val dirty = "Sp699382 -s900899782 - B980898982 Sürekliİşçi Alımı Duyurusu Sürekliİşçi Alımı Duyurusu"
        val cleaned = CareerTextCleaner.cleanTitle(dirty)
        assertFalse(cleaned.contains("Sp699382"))
        assertFalse(cleaned.contains("s900899782"))
        assertFalse(cleaned.contains("B980898982"))
        assertTrue(cleaned.contains("Sürekli İşçi"))
        assertEquals("Sürekli İşçi Alımı Duyurusu", cleaned)

        val snippet = CareerTextCleaner.cleanSnippet(
            "Sürekli İşçi Alımı Duyurusu · SonBaşvuru:25.12.2026 · P94 ile alım",
            cleaned
        )
        assertFalse(snippet.startsWith("Sürekli İşçi Alımı Duyurusu"))
        assertTrue(snippet.contains("Son Başvuru: 25.12.2026"))
        assertTrue(snippet.contains("P94"))
    }

    @Test
    fun deduplicateHitsMergesSameInstitutionTitleAndDateAcrossUrls() {
        val h1 = Net.Hit(
            "Millî Eğitim Bakanlığı — Destek Personeli Alım İlanı",
            "https://kamuilan.sbb.gov.tr/IlanDetay/101",
            "Kurum: Millî Eğitim Bakanlığı · Son başvuru: 20.12.2026 · Başvuru e-Devlet üzerinden."
        )
        val h2 = Net.Hit(
            "Destek Personeli Alım İlanı",
            "https://www.meb.gov.tr/duyuru/destek-personeli-101",
            "Kurum: Millî Eğitim Bakanlığı · Son başvuru: 20.12.2026"
        )
        val merged = CareerSearchEngine.deduplicateHits(listOf(h2, h1))
        assertEquals(1, merged.size)
    }

    @Test
    fun degradedSourceHealthIsNotCached() {
        fun h(ok: Boolean, disabled: Boolean = false, browserOnly: Boolean = false) = CareerSourceHealth(
            id = "x", name = "x", url = "https://example.gov.tr", ok = ok, itemCount = if (ok) 3 else 0,
            statusText = "", checkedAtMs = 1L, requiresOfficialBrowserOnly = browserOnly, disabled = disabled
        )
        assertTrue(CareerSearchEngine.isCleanHealth(listOf(h(true), h(false, disabled = true), h(false, browserOnly = true))))
        assertFalse(CareerSearchEngine.isCleanHealth(listOf(h(true), h(false))))
    }
}
