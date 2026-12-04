package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Metin, resmî bir sözleşmeli personel ilanının kısaltılmış biçimidir (satır kırılmaları korunmuştur). */
class CareerPositionParserTest {

    private val sample = """
        merkez teşkilatında 1 mühendis, 2 tekniker, 2 teknisyen, 16 destek personeli ile taşra
        teşkilatında 36 koruma ve güvenlik görevlisi, 150 destek personeli, 86 orman muhafaza memuru, 62 mühendis, 4 tekniker,
        25 veteriner hekim, 12 biolog ve 10 avukat olmak üzere toplam 406 personel alımı yapılacaktır.
        B. ÖZEL ŞARTLAR:
        GENEL MÜDÜRLÜK MERKEZ (ANKARA) TEŞKİLATINDA İSTIHDAM EDİLECEK POZİSYONLAR:
        Destek Personeli (Şoför) Pozisyonu İçin:
        a) Ortaöğretim (lise) kurumlarının herhangi bir alanından mezun olmak.
        b) 2026 yılı Kamu Personel Seçme Sınavında (KPSS (B) Ortaöğretim), KPSSP94 puan türünden asgari 50 (elli) ve üzerinde
        puan almış olmak.
        c) İlanın yayımlandığı tarihten önce şoförlük işlerinde en az 1 (bir) yıl çalışmış olmak.
        ç) Atamaya hak kazananların, "hastalık bulunmamaktadır." ibareli sağlık kurulu raporunu ibraz
        etmeleri gerekmektedir.
        d) En az D sınıfı sürücü belgesine ve SRC belgesine sahip olmak.
        Teknisyen (Elektrik-Elektronik) Pozisyonu İçin:
        a) Ortaöğretim kurumlarının Elektrik-Elektronik Teknolojisi Alani ve Dallarından mezun olmak.
        b) 2026 yılı Kamu Personel Seçme Sınavında (KPSS (B) Ortaöğretim), KPSSP94 puan türünden asgari 50 (elli) ve üzerinde
        puan almış olmak.
        GENEL MÜDÜRLÜK TAŞRA TEŞKİLATINDA İSTİHDAM EDİLECEK POZİSYONLAR:
        Biolog Pozisyonu İçin:
        a) Biyoloji lisans programlarının birinden mezun olmak.
        b) 2026 yılı Kamu Personel Seçme Sınavında (KPSS (B) Lisans), KPSSP3 puan türünden asgari 70 (yetmiş) ve üzerinde
        puan almış olmak.
        c) Sağlık sorunu bulunmamak. (Adayların sağlık beyan formunu iletmesi yeterli olacaktır.) Destek Personeli (Şoför) Pozisyonu İçin:
        a) Ortaöğretim (lise) kurumlarının herhangi bir alanından mezun olmak.
        d) En az B sınıfı sürücü belgesine sahip olmak.
        Mühendis (Orman) Pozisyonu İçin:
        a) Orman Mühendisliği lisans programından mezun olmak.
        b) 2026 yılı Kamu Personel Seçme Sınavında (KPSS (B)
    """.trimIndent()

    private fun parse() = CareerPositionParser.parse(sample)
    private fun find(name: String, unit: String) = parse().single { it.name == name && it.unit == unit }

    @Test
    fun findsEveryPositionWithItsUnit() {
        assertEquals(
            listOf(
                "Merkez|Destek Personeli (Şoför)", "Merkez|Teknisyen (Elektrik-Elektronik)",
                "Taşra|Biolog", "Taşra|Destek Personeli (Şoför)", "Taşra|Mühendis (Orman)"
            ),
            parse().map { "${it.unit}|${it.name}" }
        )
    }

    @Test
    fun readsEducationLevelAndKpss() {
        val tech = find("Teknisyen (Elektrik-Elektronik)", "Merkez")
        assertEquals(CareerPositionLevel.HIGH_SCHOOL, tech.level)
        assertEquals(false, tech.anyField)
        assertEquals("P94", tech.kpssType)
        assertEquals(50, tech.kpssMin)
        assertEquals(true, find("Destek Personeli (Şoför)", "Merkez").anyField)
        assertEquals(CareerPositionLevel.BACHELOR, find("Biolog", "Taşra").level)
    }

    @Test
    fun keepsExtraConditionsButNotHealthPaperwork() {
        val driver = find("Destek Personeli (Şoför)", "Merkez")
        assertEquals(2, driver.extraConditions.size)
        assertTrue(driver.extraConditions[0].contains("en az 1 (bir) yıl"))
        assertTrue(driver.extraConditions[1].contains("D sınıfı"))
        assertTrue(find("Biolog", "Taşra").extraConditions.isEmpty())
    }

    @Test
    fun quotaIsExactOnlyWhenTitleHasOnePositionInUnit() {
        assertEquals(12, find("Biolog", "Taşra").quota)
        assertEquals(2, find("Teknisyen (Elektrik-Elektronik)", "Merkez").groupQuota)
        assertEquals(150, find("Destek Personeli (Şoför)", "Taşra").groupQuota)
    }

    @Test
    fun truncatedPositionStaysUnreadInsteadOfGuessed() {
        val last = find("Mühendis (Orman)", "Taşra")
        assertNull(last.kpssType)
        assertNull(last.kpssMin)
    }

    @Test
    fun plainTextWithoutPositionsGivesEmptyList() {
        assertTrue(CareerPositionParser.parse("Daimi işçi alımı yapılacaktır.").isEmpty())
    }

    private fun fit(name: String, unit: String, score: Double? = 63.0, cv: String = "Elektrik-Elektronik Teknolojisi alanı") =
        CareerPositionParser.fit(find(name, unit), CareerPositionLevel.HIGH_SCHOOL, score, cv)

    @Test
    fun groupsPositionsForCandidate() {
        assertEquals(CareerPositionFit.OWN_FIELD, fit("Teknisyen (Elektrik-Elektronik)", "Merkez"))
        assertEquals(CareerPositionFit.ANY_FIELD, fit("Destek Personeli (Şoför)", "Merkez"))
        assertEquals(CareerPositionFit.NOT_FIT, fit("Biolog", "Taşra"))
        assertEquals(CareerPositionFit.NOT_FIT, fit("Teknisyen (Elektrik-Elektronik)", "Merkez", score = 45.0))
        assertEquals(CareerPositionFit.CHECK, fit("Teknisyen (Elektrik-Elektronik)", "Merkez", cv = ""))
    }

    @Test
    fun higherDegreeHolderNeedsMatchingScoreForLowerLevelPositions() {
        val driver = find("Destek Personeli (Şoför)", "Merkez")
        assertEquals(CareerPositionFit.ANY_FIELD, CareerPositionParser.fit(driver, CareerPositionLevel.ASSOCIATE, 63.0, ""))
        assertEquals(CareerPositionFit.CHECK, CareerPositionParser.fit(driver, CareerPositionLevel.ASSOCIATE, null, ""))
        assertEquals(CareerPositionFit.CHECK, CareerPositionParser.fit(driver, CareerPositionLevel.UNKNOWN, 63.0, ""))
    }

    @Test
    fun labelsNeverPresentGroupTotalAsPositionQuota() {
        assertEquals("12 kişi", CareerPositionParser.quotaLabel(find("Biolog", "Taşra")))
        assertEquals(
            "Sayısı okunamadı · birimdeki unvan toplamı 150",
            CareerPositionParser.quotaLabel(find("Destek Personeli (Şoför)", "Taşra"))
        )
        assertEquals("KPSS P94 en az 50", CareerPositionParser.kpssLabel(find("Destek Personeli (Şoför)", "Merkez")))
        assertEquals("KPSS okunamadı", CareerPositionParser.kpssLabel(find("Mühendis (Orman)", "Taşra")))
    }

    @Test
    fun quotaIsOneEachWhenPositionCountEqualsGroupTotal() {
        val text = "merkez teşkilatında 2 teknisyen, 16 destek personeli ile taşra teşkilatında 5 avukat olmak üzere " +
            "GENEL MÜDÜRLÜK MERKEZ TEŞKİLATINDA İSTİHDAM EDİLECEK POZİSYONLAR: " +
            "Teknisyen (Tesisat) Pozisyonu İçin: a) Lise mezunu olmak. " +
            "Teknisyen (Elektrik) Pozisyonu İçin: a) Lise mezunu olmak. " +
            "Destek Personeli (Aşçı) Pozisyonu İçin: a) Lise mezunu olmak."
        val parsed = CareerPositionParser.parse(text).associateBy { it.name }
        assertEquals(1, parsed.getValue("Teknisyen (Elektrik)").quota)
        assertNull(parsed.getValue("Destek Personeli (Aşçı)").quota)
    }

    @Test
    fun healthPaperworkIsKeptSeparately() {
        val driver = find("Destek Personeli (Şoför)", "Merkez")
        assertEquals(1, driver.healthNotes.size)
        assertTrue(driver.healthNotes[0].contains("sağlık kurulu raporu"))
    }

    @Test
    fun badgeShowsGroupTotalWhenBranchCountIsUnknown() {
        assertEquals("12 kişi", CareerPositionParser.countBadge(find("Biolog", "Taşra")))
        assertEquals("toplam 150 içinde", CareerPositionParser.countBadge(find("Destek Personeli (Şoför)", "Taşra")))
    }

    @Test
    fun onlyTrailingExplanationIsFoldedNeverTheRequirement() {
        val main = "İlan tarihinden önce şoförlük işlerinde en az 1 (bir) yıl çalışmış olmak."
        assertEquals(main, CareerPositionParser.shortClause("$main (" + "açıklama ".repeat(30) + ")"))
        val licence = "Dağılım tablosunda yer alan " + "uzun il adı ".repeat(30) + "için D sınıfı belge sahibi olmak."
        assertEquals(licence, CareerPositionParser.shortClause(licence))
    }
}
