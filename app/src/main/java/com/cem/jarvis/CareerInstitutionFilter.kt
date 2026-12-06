package com.cem.jarvis

/**
 * Kurum kategorisi süzgeci. İlan metnine, kurum adına ve adresin alan adına bakar; tahmin yapmaz.
 * Eşleşme yoksa ilan hiçbir kategoriye girmez.
 */
object CareerInstitutionFilter {
    private val bakanlik = listOf("bakanlig", "genel mudurlug", "baskanlig")
    private val universite = listOf("universite", "universitesi")
    private val belediye = listOf("belediye")
    private val adalet = listOf("adalet", "mahkeme", "cezaevi", "emniyet", "jandarma", "guvenlik", "polis")
    private val saglik = listOf("saglik", "hastane")

    /** Hemen her ilanda geçen şart ifadeleri; kurum türünü göstermez. */
    private val requirementNoise = Regex(
        "guvenlik sorusturma\\w*|sosyal guvenlik|saglik (kurulu )?(raporu|durumu|sartlari|yonunden)\\w*"
    )
    private val municipalPresidency = Regex("belediye(si)? baskanlig\\w*")

    fun matchesBakanlik(text: String): Boolean =
        bakanlik.any { clean(text).replace(municipalPresidency, " ").contains(it) }

    fun matchesUniversite(text: String, url: String = ""): Boolean =
        hasAny(text, universite) || hostIn(url, "edu.tr")

    fun matchesBelediye(text: String, url: String = ""): Boolean =
        hasAny(text, belediye) || hostIn(url, "bel.tr")

    fun matchesAdalet(text: String, url: String = ""): Boolean =
        hasAny(text, adalet) || hostIn(url, "adalet.gov.tr", "egm.gov.tr", "jandarma.gov.tr")

    fun matchesSaglik(text: String, url: String = ""): Boolean =
        hasAny(text, saglik) || hostIn(url, "saglik.gov.tr")

    private fun clean(text: String): String =
        CareerCategoryMapper.normalizeTurkish(text).replace(requirementNoise, " ")

    private fun hasAny(text: String, words: List<String>): Boolean {
        val n = clean(text)
        return words.any { n.contains(it) }
    }

    private fun hostIn(url: String, vararg domains: String): Boolean {
        val host = runCatching { java.net.URI(url.trim()).host }.getOrNull()?.lowercase(java.util.Locale.ROOT)
            ?: return false
        return domains.any { host == it || host.endsWith(".$it") }
    }
}
