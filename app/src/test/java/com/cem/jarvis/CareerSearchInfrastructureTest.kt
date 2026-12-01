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
}
