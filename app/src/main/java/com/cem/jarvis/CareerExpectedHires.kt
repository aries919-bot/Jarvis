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
    fun active(nowMs: Long, officialTitles: List<String> = emptyList()): List<Item> {
        val norm = officialTitles.map(::ascii)
        return all.filter { item ->
            nowMs < item.showUntilMs && norm.none { t ->
                item.publishedAll.all(t::contains) && item.publishedAny.any(t::contains)
            }
        }
    }

    /** Resmî kaynakta ilanı çıkmış beklenen alımlar ve eşleşen ilan başlığı (bildirim için). */
    fun published(nowMs: Long, officialTitles: List<String>): List<Pair<Item, String>> =
        all.filter { nowMs < it.showUntilMs }.mapNotNull { item ->
            val hit = officialTitles.firstOrNull { raw ->
                val t = ascii(raw)
                item.publishedAll.all(t::contains) && item.publishedAny.any(t::contains)
            }
            hit?.let { item to it }
        }
}
