package com.cem.jarvis

/** İlanın işvereni kamu mu özel mi? Kanıt yoksa tahmin edilmez, "Belli değil" kalır. */
enum class CareerSector(val label: String) {
    KAMU("Kamu"),
    OZEL("Özel"),
    BELIRSIZ("Belli değil");

    companion object {
        private val publicGroups = setOf(
            "KPSS ile kamu alımı",
            "KPSS'siz kamu alımı",
            "Kura ile kamu alımı",
            "Kamu / kamu bağlantılı",
            "KİT / kamu şirketi alımı · usul doğrulanmalı"
        )
        private val privateGroups = setOf(
            "Özel sektör",
            "Savunma sanayii / şirket alımı",
            "Kura duyurusu · şirket süreci doğrulanmalı"
        )

        // Metinler normalizeTurkish çıktısıdır (küçük harf, Türkçe karaktersiz).
        private val publicWords = Regex(
            "belediye|bakanligi|genel mudurlugu|valiligi|kaymakamligi|il ozel idaresi|" +
                "kamu personel|kamu iscisi|surekli isci|sozlesmeli personel|\\b657\\b|\\bkpss\\b|jandarma|emniyet genel"
        )
        private val privateWords = Regex(
            "(?<![a-z])a\\. ?s\\.|anonim sirket|(?<![a-z])ltd(?![a-z])|limited sirket|" +
                "holding|fabrika|ozel sektor|vakif universitesi"
        )

        fun of(title: String, snippet: String, url: String, category: String, group: String): CareerSector {
            if (group in publicGroups) return KAMU
            if (group in privateGroups) return OZEL
            val text = CareerCategoryMapper.normalizeTurkish("$title $snippet")
            // Önce kamu: belediye şirketleri de "A.Ş." yazar.
            if (publicWords.containsMatchIn(text)) return KAMU
            if (privateWords.containsMatchIn(text)) return OZEL
            val host = runCatching { java.net.URI(url).host.orEmpty().lowercase(java.util.Locale.ROOT) }
                .getOrDefault("")
            // İŞKUR hem kamu hem özel işverenin ilanını yayımlar.
            if (host == "iskur.gov.tr" || host.endsWith(".iskur.gov.tr")) return BELIRSIZ
            if (host.endsWith(".gov.tr") || host.endsWith(".bel.tr")) return KAMU
            // Haber siteleri işveren değildir; diğer ilan platformları özel sektör ilanı taşır.
            if (CareerSourceCatalog.isNewsDiscoverySource(url)) return BELIRSIZ
            if (category == "Özel Sektör") return OZEL
            if (CareerCategoryMapper.isPublicCategory(category)) return KAMU
            return BELIRSIZ
        }
    }
}
