package com.cem.jarvis

import java.util.Locale

/**
 * "Başvur" düğmesinin nereye gideceğini ilan metnindeki KANITA göre seçer; tahmin yok.
 * e-Devlet / Kariyer Kapısı geçiyorsa Kariyer Kapısı, İŞKUR geçiyorsa İŞKUR.
 * İkisi birden geçiyorsa ya da hiçbiri yoksa resmî ilan adresi açılır.
 * Giriş aşılmaz; adres dış tarayıcıda açılır.
 */
object CareerApplyRoute {
    enum class Kind { EDEVLET, ISKUR, OFFICIAL }

    /** url null olabilir (resmî ilan adresi yoksa); çağıran düğmeyi gizler. */
    data class Route(val kind: Kind, val url: String?, val label: String)

    const val EDEVLET_URL = "https://kariyerkapisi.gov.tr/isealim"
    const val ISKUR_URL = "https://iskur.gov.tr/"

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
}
