package com.cem.jarvis

/**
 * Henüz resmî ilanı çıkmamış, haberlerde duyurulan alımlar. İlan DEĞİLDİR: listeye ilan gibi girmez,
 * ayrı "Beklenen alım" kartı olarak gösterilir ve gösterim süresi dolunca kendiliğinden kalkar.
 */
object CareerExpectedHires {
    data class Item(
        val title: String,
        val note: String,
        val sourceName: String,
        val asOf: String,
        val newsUrl: String,
        val officialUrl: String,
        val showUntilMs: Long,
        /** Resmî ilan başlığında hepsi geçmeli (ASCII, küçük harf). */
        val publishedAll: List<String>,
        /** Bunlardan en az biri de geçmeli. */
        val publishedAny: List<String>
    )

    // 31 Ocak 2027 00:00 (UTC+3) = 2027-01-30T21:00:00Z
    private const val UNTIL_2027_01_31 = 1_801_342_800_000L

    val all = listOf(
        Item(
            title = "Sağlık Bakanlığı · yaklaşık 38 bin hekim dışı personel alımı",
            note = "Haberlere göre resmî ilan ve kılavuz henüz yayımlanmadı; ilanın 31 Aralık 2026'ya kadar " +
                "çıkarılması planlanıyor. KPSS'siz (sürekli işçi) kadroların sayısı ve şartları ilanla belli olacak. " +
                "Başvuru yeri ilanla duyurulur (kurumun ekranı / İŞKUR). Bu bir ilan değildir, kesin bilgi için resmî siteyi izle.",
            sourceName = "Milli Gazete haberi",
            asOf = "7 Aralık 2026",
            newsUrl = "https://www.milligazete.com.tr/saglik-bakanligi-38-bin-personel-alimi-kadro-dagilimi-1",
            officialUrl = "https://www.saglik.gov.tr/",
            showUntilMs = UNTIL_2027_01_31,
            publishedAll = listOf("saglik bakanligi"),
            publishedAny = listOf("alim", "alacak", "alinacak", "personel")
        )
    )

    private fun ascii(value: String): String = value.lowercase(java.util.Locale("tr", "TR"))
        .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g').replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')

    /** Resmî kaynaktan gelen ilan başlıkları verilmişse, ilanı çıkmış alımın kartı kalkar. */
    fun active(nowMs: Long, officialTitles: List<String> = emptyList(), extra: List<Item> = emptyList()): List<Item> {
        val norm = officialTitles.map(::ascii)
        return (all + extra).filter { item ->
            nowMs < item.showUntilMs && norm.none { t ->
                item.publishedAll.all(t::contains) && item.publishedAny.any(t::contains)
            }
        }
    }

    /** Resmî kaynakta ilanı çıkmış beklenen alımlar ve eşleşen ilan başlığı (bildirim için). */
    fun published(nowMs: Long, officialTitles: List<String>, extra: List<Item> = emptyList()): List<Pair<Item, String>> =
        (all + extra).filter { nowMs < it.showUntilMs }.mapNotNull { item ->
            val hit = officialTitles.firstOrNull { raw ->
                val t = ascii(raw)
                item.publishedAll.all(t::contains) && item.publishedAny.any(t::contains)
            }
            hit?.let { item to it }
        }

    private val hiringPhrases = listOf(
        "alim yapacak", "alim yapilacak", "alim yapmaya", "alim yapmayi", "alinacak", "alacak",
        "personel alimi", "isci alimi", "kadro mujdesi"
    )
    private val alreadyOutPhrases = listOf(
        "basvuru", "ilan yayimlandi", "ilana cikti", "son gun", "sonuc", "kura", "mulakat", "sozlu sinav", "yerlestirme"
    )
    private val stopWords = setOf("icin", "ile", "yeni", "kamu", "kurum", "alim", "alimi", "personel", "isci", "bin", "kisi", "olmak")
    private const val NEWS_AGE_MS = 30L * 24 * 3600 * 1000

    /**
     * Haber akışından (kariyer haberleri) "alım yapılacak" duyurularını çıkarır. Sabit liste değil, başlıktan okur:
     * alım ifadesi + sayı ya da KPSS'siz geçmeli, resmî ilanın yayımlandığını söyleyen ifade olmamalı, 30 günden eski olmamalı.
     * Kurum kelimeleri başlığın ilk anlamlı kelimeleridir; resmî ilan başlığında bunlar geçince kart kalkar.
     */
    fun fromNews(items: List<NewsItem>, nowMs: Long, max: Int = 3): List<Item> {
        val seen = HashSet<String>()
        val out = ArrayList<Item>()
        for (n in items.sortedByDescending { it.publishedAtMs ?: 0L }) {
            val at = n.publishedAtMs ?: continue
            if (nowMs - at > NEWS_AGE_MS || at > nowMs + 24L * 3600 * 1000) continue
            val t = ascii(n.title)
            if (hiringPhrases.none(t::contains) || alreadyOutPhrases.any(t::contains)) continue
            val hasNumber = Regex("""\d""").containsMatchIn(t) || t.contains("kpss siz") || t.contains("kpsssiz") || t.contains("kpss'siz")
            if (!hasNumber) continue
            val head = t.split(Regex("""[\s,:;'"’.\-–—()]+"""))
                .takeWhile { !it.firstOrNull().let { c -> c != null && c.isDigit() } && it !in hiringPhrases.map { p -> p.substringBefore(' ') } }
                .filter { it.length >= 4 && it !in stopWords }
                .take(3)
            if (head.isEmpty()) continue
            val key = head.joinToString(" ")
            if (!seen.add(key)) continue
            out += Item(
                title = n.title.trim(),
                note = "Haberlere göre alım planlanıyor; resmî ilan henüz görünmüyor. Kadro sayısı ve şartlar ilanla belli olacak. " +
                    "Bu bir ilan değildir, kesin bilgi için resmî siteyi izle.",
                sourceName = n.source.ifBlank { "Haber" },
                asOf = n.publishedLabel,
                newsUrl = n.url,
                officialUrl = "https://kamuilan.sbb.gov.tr/",
                showUntilMs = at + NEWS_AGE_MS,
                publishedAll = head,
                publishedAny = listOf("alim", "alacak", "alinacak", "personel", "isci", "ilan")
            )
            if (out.size >= max) break
        }
        return out
    }
}
