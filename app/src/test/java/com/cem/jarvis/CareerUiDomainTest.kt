package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class CareerUiDomainTest {

    @Test
    fun categoryMapperCoversEightUiCategoriesAndFallback() {
        // SENTETİK ÖRNEK başlık ve URL girdi dizileri
        assertEquals(
            "KPSS'li Kamu",
            CareerCategoryMapper.mapToUiCategory(
                "KPSS P93 ile Elektrik Teknikeri Alımı",
                "Önlisans KPSS en az 60 puan",
                "https://kariyerkapisi.gov.tr/ilan/1"
            )
        )
        assertEquals(
            "KPSS'siz Kamu",
            CareerCategoryMapper.mapToUiCategory(
                "KPSS şartı olmadan sürekli işçi alımı",
                "İŞKUR üzerinden başvuru",
                "https://www.iskur.gov.tr/duyuru/2"
            )
        )
        assertEquals(
            "Özel Sektör",
            CareerCategoryMapper.mapToUiCategory(
                "Pano Montaj Teknisyeni",
                "Tam zamanlı üretim ekibi",
                "https://www.kariyer.net/is-ilani/pano-1"
            )
        )
        assertEquals(
            "Belediye",
            CareerCategoryMapper.mapToUiCategory(
                "Malatya Büyükşehir Belediyesi Teknik Personel İlanı",
                "Sözleşmeli personel alımı",
                "https://www.malatya.bel.tr/duyuru/3"
            )
        )
        assertEquals(
            "Kurum",
            CareerCategoryMapper.mapToUiCategory(
                "DSİ Bölge Müdürlüğü Sözleşmeli Personel",
                "Başvuru ilanı",
                "https://www.dsi.gov.tr/duyuru/4"
            )
        )
        assertEquals(
            "Büyük Şirket",
            CareerCategoryMapper.mapToUiCategory(
                "ASELSAN Elektrik Bakım Teknikeri",
                "Savunma sanayii kariyer ilanı",
                "https://www.aselsan.com/tr/kariyer/5"
            )
        )
        assertEquals(
            "Staj",
            CareerCategoryMapper.mapToUiCategory(
                "Ulusal Staj Programı Başvuruları",
                "Üniversite öğrencileri için yaz stajı",
                "https://kariyerkapisi.gov.tr/staj/6"
            )
        )
        assertEquals(
            "Kura",
            CareerCategoryMapper.mapToUiCategory(
                "Noter Huzurunda Sürekli İşçi Kura Çekimi İlanı",
                "İŞKUR kura usulü alım",
                "https://www.iskur.gov.tr/kura/7"
            )
        )
        assertEquals(
            CareerCategoryMapper.FALLBACK_CATEGORY,
            CareerCategoryMapper.mapToUiCategory(
                "Genel Bilgi Notu",
                "Belirsiz kaynak kaydı",
                "https://example.org/sayfa"
            )
        )
    }

    @Test
    fun dateRulesFormatIstanbulDatesAndDetectExpiredListings() {
        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        }
        val nowMs = sdf.parse("10.05.2026 14:30")!!.time

        // SENTETİK ÖRNEK tarih ifadeleri
        val future = CareerDateRules.analyzeDeadline(
            "DSİ İşçi Alımı",
            "Son başvuru tarihi: 15.05.2026",
            nowMillis = nowMs
        )
        assertEquals("15 Mayıs 2026", future.formattedDate)
        assertEquals(5L, future.remainingDays)
        assertEquals("15 Mayıs 2026 · 5 gün kaldı", future.label)
        assertFalse(future.isExpired)

        val today = CareerDateRules.analyzeDeadline(
            "DSİ İşçi Alımı",
            "Son başvuru tarihi: 10.05.2026",
            nowMillis = nowMs
        )
        assertEquals("10 Mayıs 2026 · Bugün son gün", today.label)
        assertFalse(today.isExpired)

        val expired = CareerDateRules.analyzeDeadline(
            "DSİ İşçi Alımı",
            "Son başvuru tarihi: 05.05.2026",
            nowMillis = nowMs
        )
        assertEquals("5 Mayıs 2026 · Süresi doldu", expired.label)
        assertTrue(expired.isExpired)
        assertTrue(CareerDateRules.isExpired("DSİ İşçi Alımı", "Başvuru süresi doldu", nowMs))
    }

    @Test
    fun turkishCityFilterMatchesCaseInsensitivelyAcrossTurkishCharacters() {
        // SENTETİK ÖRNEK ilan başlık/özetleri
        assertTrue(
            CareerCityFilter.matchesLocation(
                "İstanbul Elektrik Teknisyeni",
                "Anadolu yakası",
                "https://www.iskur.gov.tr/1",
                "istanbul"
            )
        )
        assertTrue(
            CareerCityFilter.matchesLocation(
                "Şanlıurfa Bakım Personeli",
                "OSB şantiye",
                "https://www.iskur.gov.tr/2",
                "sanliurfa"
            )
        )
        assertTrue(
            CareerCityFilter.matchesLocation(
                "Iğdır Tekniker Alımı",
                "Merkez",
                "https://www.iskur.gov.tr/3",
                "ığdır"
            )
        )
        assertFalse(
            CareerCityFilter.matchesLocation(
                "Ankara Bakım Personeli",
                "Çankaya",
                "https://www.iskur.gov.tr/4",
                "Malatya"
            )
        )
        assertTrue(
            CareerCityFilter.matchesLocation(
                "Ankara Bakım Personeli",
                "Çankaya",
                "https://www.iskur.gov.tr/4",
                "Türkiye"
            )
        )
    }

    @Test
    fun structuredFieldExtractorSeparatesPublicAndPrivateFieldsWithFallbackDash() {
        // SENTETİK ÖRNEK ilan içerikleri
        val publicFields = CareerCardFieldExtractor.extract(
            title = "KPSS P93 ile Elektrik Teknikeri Alımı",
            snippet = "Son başvuru tarihi: 20.06.2026 · e-Devlet Kariyer Kapısı",
            url = "https://www.dsi.gov.tr/duyuru/99"
        )
        assertTrue(publicFields is CareerCardStructuredFields.PublicFields)
        publicFields as CareerCardStructuredFields.PublicFields
        assertEquals("Devlet Su İşleri Genel Müdürlüğü", publicFields.institution)
        assertTrue(publicFields.kpssRequirement.contains("KPSS"))
        assertEquals("--", publicFields.quotaText)

        val withQuota = CareerCardFieldExtractor.extract(
            title = "DSİ 25 sürekli işçi alımı",
            snippet = "Elektrik teknisyeni kadrosu için son başvuru: 20.06.2026",
            url = "https://www.dsi.gov.tr/duyuru/100"
        ) as CareerCardStructuredFields.PublicFields
        assertEquals("25 kadro", withQuota.quotaText)

        val privateFields = CareerCardFieldExtractor.extract(
            title = "Pano Montaj Teknisyeni",
            snippet = "Vardiyalı çalışma düzeni",
            url = "https://www.kariyer.net/is-ilani/2"
        )
        assertTrue(privateFields is CareerCardStructuredFields.PrivateFields)
        privateFields as CareerCardStructuredFields.PrivateFields
        assertEquals("--", privateFields.company)
        assertEquals("--", privateFields.location)
        assertEquals("Vardiyalı", privateFields.workType)
        assertEquals("Tarih ilanda", privateFields.deadlineText)
        assertEquals("--", privateFields.quotaText)
    }

    @Test
    fun listingSortPrioritizesDatedOfficialListingsWhileKeepingUndatedActiveEntries() {
        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        }
        val nowMs = sdf.parse("10.05.2026 10:00")!!.time

        val undatedOfficial = Net.Hit(
            "DSİ Elektrik Teknisyeni Alımı",
            "https://www.dsi.gov.tr/duyuru/1",
            "Açık ilan"
        )
        val laterSecondary = Net.Hit(
            "Teknisyen İlanı",
            "https://www.kariyer.net/is-ilani/2",
            "Son başvuru tarihi: 25.05.2026"
        )
        val soonerOfficial = Net.Hit(
            "TCDD Teknisyen Alımı",
            "https://www.tcdd.gov.tr/duyuru/3",
            "Son başvuru tarihi: 15.05.2026"
        )

        val sorted = CareerListingSort.sortActiveHits(
            listOf(undatedOfficial, laterSecondary, soonerOfficial),
            nowMillis = nowMs
        )
        assertEquals(3, sorted.size)
        assertEquals(soonerOfficial.url, sorted[0].url)
        assertEquals(laterSecondary.url, sorted[1].url)
        assertEquals(undatedOfficial.url, sorted[2].url)
    }
    @Test
    fun institutionExtractorRejectsKpssScorePrefixesAsInstitutionNames() {
        // SENTETİK: puan türleri ve sınav şartları kurum adı değildir.
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle("KPSS P93 ile Elektrik Teknikeri Alımı"))
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle("KPSS P94 50 puan şartıyla 12 personel alımı"))
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle("KPSS'siz 12 teknik personel alımı"))
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle("KPSSsiz 12 teknik personel alımı"))
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle(""))
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle("KPSS"))
        assertNull(CareerCardFieldExtractor.extractInstitutionFromTitle("12 personel alımı"))

        // Gerçek kurum kısaltmaları sayıdan önce geldiğinde korunmalıdır.
        assertEquals("DSİ", CareerCardFieldExtractor.extractInstitutionFromTitle("DSİ 25 sürekli işçi alımı"))
        assertEquals("TÜBA", CareerCardFieldExtractor.extractInstitutionFromTitle("TÜBA 5 sürekli personel alımı"))
    }

    @Test
    fun institutionPrefixRejectsRecruitmentWordsAndKeepsInstitutionNames() {
        // SENTETİK: Başvuru/KPSS ifadeleri kurum adı gibi gösterilmemeli.
        assertEquals(null, CareerCardFieldExtractor.extractInstitutionFromTitle("KPSS P93 ile Elektrik Teknikeri Alımı"))
        assertEquals(null, CareerCardFieldExtractor.extractInstitutionFromTitle("KPSS-P93 ile Elektrik Teknikeri Alımı"))
        assertEquals(null, CareerCardFieldExtractor.extractInstitutionFromTitle("EKPSS P1 ile Memur Alımı"))
        assertEquals(null, CareerCardFieldExtractor.extractInstitutionFromTitle("Son başvuru tarihi 20.06.2026"))

        // SENTETİK: Resmî kurum son eki ve kısaltmalar korunmalı.
        assertEquals("TÜBA", CareerCardFieldExtractor.extractInstitutionFromTitle("TÜBA 5 sürekli işçi alımı"))
        assertEquals("DSİ", CareerCardFieldExtractor.extractInstitutionFromTitle("DSİ 25 sürekli işçi alımı"))
        assertEquals(
            "Acil Durum Yönetimi Başkanlığı",
            CareerCardFieldExtractor.extractInstitutionFromTitle("Acil Durum Yönetimi Başkanlığı 10 personel alımı")
        )
    }



    @Test
    fun listingsAreGroupedByDayNewestFirst() {
        val now = CareerDashboardEngine.parseTurkishDateDayMillis("04.12.2026")!!
        val yesterday = CareerDashboardEngine.parseTurkishDateDayMillis("03.12.2026")
        val older = CareerDashboardEngine.parseTurkishDateDayMillis("01.12.2026")
        val days = listOf(older, null, now, yesterday)
        org.junit.Assert.assertEquals(
            listOf(now, yesterday, older, null),
            CareerDashboardEngine.orderNewestDayFirst(days) { it }
        )
        org.junit.Assert.assertEquals(
            listOf("Bugün", "Dün", "1 Aralık 2026", "Tarih yok"),
            listOf(now, yesterday, older, null).map { CareerDashboardEngine.dayGroupLabelForDay(it, now) }
        )
    }
}
