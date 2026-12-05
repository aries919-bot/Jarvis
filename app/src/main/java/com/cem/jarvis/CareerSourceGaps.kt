package com.cem.jarvis

/** Katalogda olup tarama raporunda kaydi bulunmayan kaynaklar (alan adina gore bir kez). */
object CareerSourceGaps {
    data class Gap(val name: String, val url: String, val needsLogin: Boolean)

    private fun host(url: String) = url.substringAfter("://").substringBefore('/').lowercase().removePrefix("www.")

    fun list(catalog: List<Pair<String, String>>, reportedUrls: List<String>): List<Gap> {
        val seen = reportedUrls.map { host(it) }.toHashSet()
        return catalog.mapNotNull { (name, url) ->
            val h = host(url)
            if (!seen.add(h)) null
            else Gap(name, url, h.endsWith("kariyerkapisi.gov.tr") || h.endsWith("turkiye.gov.tr") || h.endsWith("cbiko.gov.tr"))
        }
    }
}
