package com.cem.jarvis

import java.net.URLEncoder

/** Uygulama içine içerik çekmeden, kullanıcının tarayıcısında açılan arama adresleri. */
object CareerExternalSearch {
    private fun enc(s: String) = URLEncoder.encode(s.trim(), "UTF-8")

    /** Google'da yalnız verilen sitede arar: site:ilan.memurlar.net kelime */
    fun siteSearchUrl(site: String, query: String): String =
        "https://www.google.com/search?q=" + enc("site:$site ${query.trim()}")

    fun memurlarUrl(query: String): String = siteSearchUrl("ilan.memurlar.net", query)

    fun publicJobsUrl(query: String): String =
        "https://www.google.com/search?q=" + enc("${query.trim()} personel alımı ilanı başvuru son gün")
}
