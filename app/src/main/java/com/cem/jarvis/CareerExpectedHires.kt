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
        val showUntilMs: Long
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
            showUntilMs = UNTIL_2027_01_31
        )
    )

    fun active(nowMs: Long): List<Item> = all.filter { nowMs < it.showUntilMs }
}
