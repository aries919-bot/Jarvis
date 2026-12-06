package com.cem.jarvis

/**
 * Kurum kategorisi süzgeci. İlan metnindeki kurum adına bakar; tahmin yapmaz.
 * Eşleşme yoksa ilan hiçbir kategoriye girmez.
 */
object CareerInstitutionFilter {
    private val bakanlik = listOf("bakanlig", "genel mudurlug", "baskanlig")
    private val universite = listOf("universite", "universitesi")
    private val belediye = listOf("belediye", ".bel.tr")
    private val adalet = listOf("adalet", "mahkeme", "cezaevi", "emniyet", "jandarma", "guvenlik", "polis")
    private val saglik = listOf("saglik", "hastane")

    fun matchesBakanlik(text: String): Boolean = hasAny(text, bakanlik)
    fun matchesUniversite(text: String): Boolean = hasAny(text, universite)
    fun matchesBelediye(text: String): Boolean = hasAny(text, belediye)
    fun matchesAdalet(text: String): Boolean = hasAny(text, adalet)
    fun matchesSaglik(text: String): Boolean = hasAny(text, saglik)

    private fun hasAny(text: String, words: List<String>): Boolean {
        val n = CareerCategoryMapper.normalizeTurkish(text)
        return words.any { n.contains(it) }
    }
}
