package com.cem.jarvis

import java.util.Locale

/**
 * "Başvur" düğmesinin nereye gideceğini ilan metnindeki KANITA göre seçer; tahmin yok.
 * e-Devlet / Kariyer Kapısı geçiyorsa Kariyer Kapısı, İŞKUR geçiyorsa İŞKUR.
 * İkisi birden geçiyorsa ya da hiçbiri yoksa resmî ilan adresi açılır.
 * Giriş aşılmaz; adres dış tarayıcıda açılır.
 */
object CareerApplyRoute {
    enum class Kind { EDEVLET, ISKUR, MEBAKBIS, OFFICIAL }

    /** url null olabilir (resmî ilan adresi yoksa); çağıran düğmeyi gizler. */
    data class Route(val kind: Kind, val url: String?, val label: String)

    const val EDEVLET_URL = "https://kariyerkapisi.gov.tr/isealim"
    const val ISKUR_URL = "https://iskur.gov.tr/"
    const val MEBAKBIS_URL = "https://mebakbis.meb.gov.tr/basvuru"

    // "ile devlet" gibi sözcük sonları e-Devlet sayılmasın diye "e" sözcük başında aranır.
    private val edevletRegex = Regex("""\be\s?-\s?devlet|\bedevlet|kariyer\s*kapisi|kariyerkapisi""")
    private val iskurRegex = Regex("""\biskur\b|turkiye is kurumu""")

    private fun norm(s: String): String = s.lowercase(Locale("tr", "TR"))
        .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
        .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')

    private fun hostOf(url: String?): String =
        url?.substringAfter("://", "")?.substringBefore('/')?.substringBefore(':')?.lowercase(Locale.ROOT).orEmpty()

    private fun hostIs(url: String?, domain: String): Boolean {
        val h = hostOf(url)
        return h == domain || h.endsWith(".$domain")
    }

    fun from(listingText: String, officialUrl: String?): Route {
        val n = norm(listingText)
        val edevlet = edevletRegex.containsMatchIn(n)
        val iskur = iskurRegex.containsMatchIn(n)
        return when {
            // MEBAKBİS'e e-Devlet ile girilir ama başvuru yeri Kariyer Kapısı değildir.
            n.contains("mebakbis.meb.gov.tr") -> Route(Kind.MEBAKBIS, MEBAKBIS_URL, "MEBAKBİS ile başvur")
            edevlet && !iskur -> Route(
                Kind.EDEVLET,
                // Resmî adres zaten Kariyer Kapısı ise onu koru (ilana özel olabilir).
                if (hostIs(officialUrl, "kariyerkapisi.gov.tr")) officialUrl else EDEVLET_URL,
                "e-Devlet ile başvur"
            )
            iskur && !edevlet -> Route(
                Kind.ISKUR,
                if (hostIs(officialUrl, "iskur.gov.tr")) officialUrl else ISKUR_URL,
                "İŞKUR'a git"
            )
            else -> Route(Kind.OFFICIAL, officialUrl?.takeIf { it.isNotBlank() }, "Resmî ilanı aç")
        }
    }

    /** Kart, ayrıntı ve PDF ekranında aynı düğme: etiket ve açılacak adres. */
    fun button(listingText: String, applicationMethod: String, link: String): Pair<String, String> {
        val route = from("$listingText\n$applicationMethod", link)
        if (route.kind == Kind.OFFICIAL) return "İlanı aç" to link
        val keepLink = hostIs(link, "turkiye.gov.tr")
        return route.label to if (keepLink) link else route.url ?: link
    }
}
