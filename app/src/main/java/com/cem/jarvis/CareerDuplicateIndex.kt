package com.cem.jarvis

import java.util.TreeSet

/**
 * S-20: collectRichListings icindeki n*n areDuplicates taramasini kaldirir.
 * areDuplicates yalniz su anahtarlardan biri eslesirse true donebilir: adres,
 * kurum+baslik+tarih, kurum+cekirdek baslik, baslik anahtari. Adaylar bu
 * anahtarlarla bulunur ve areDuplicates ile dogrulanir; en kucuk indeks
 * doner, yani sonuc indexOfFirst ile ayni olur.
 */
class CareerDuplicateIndex {
    private val byUrl = HashMap<String, MutableList<Int>>()
    private val byItd = HashMap<String, MutableList<Int>>()
    private val byOrgCore = HashMap<String, MutableList<Int>>()
    private val byTitle = HashMap<String, MutableList<Int>>()

    private fun keys(hit: Net.Hit): List<Pair<HashMap<String, MutableList<Int>>, String>> {
        val out = ArrayList<Pair<HashMap<String, MutableList<Int>>, String>>(4)
        out += byUrl to CareerSearchEngine.normalizedUrl(hit.url)
        CareerSearchEngine.institutionTitleDateKey(hit)?.let { out += byItd to it }
        val org = CareerSearchEngine.extractInstitutionKey(hit)
        val core = CareerSearchEngine.duplicateTitleKey(CareerSearchEngine.titleWithoutInstitutionPrefix(hit.title, org))
        if (org.isNotBlank() && core.isNotBlank()) out += byOrgCore to (org + "\u0001" + core)
        val title = CareerSearchEngine.duplicateTitleKey(hit.title)
        if (title.isNotBlank()) out += byTitle to title
        return out
    }

    /** Ilan listedeki [index] siradaki yere konduktan sonra cagrilir. */
    fun add(hit: Net.Hit, index: Int) {
        for ((map, key) in keys(hit)) map.getOrPut(key) { ArrayList(2) }.add(index)
    }

    /** Aday ile areDuplicates olan ilk (en kucuk indeksli) ilanin indeksi, yoksa -1. */
    fun findFirst(candidate: Net.Hit, hitAt: (Int) -> Net.Hit): Int {
        val found = TreeSet<Int>()
        for ((map, key) in keys(candidate)) map[key]?.let { found.addAll(it) }
        for (i in found) {
            if (CareerSearchEngine.areDuplicates(hitAt(i), candidate)) return i
        }
        return -1
    }
}
