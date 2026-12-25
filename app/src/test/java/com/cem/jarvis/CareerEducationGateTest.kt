package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CareerEducationGateTest {
    private fun eval(body: String, cv: String = "", level: ExtendedEduLevel = ExtendedEduLevel.HIGH_SCHOOL) =
        CareerExpandedEligibility.evaluate(
            title = "Sözleşmeli personel alımı",
            snippet = "Sözleşmeli personel alınacaktır.",
            url = "https://example.org/ilan",
            fullBodyText = body,
            profile = ExtendedCandidateProfile(educationLevel = level, cvText = cv),
            nowYear = 2026
        )

    private fun education(result: ExpandedEligibilityResult) = result.criteria.first { it.area == "Eğitim" }

    @Test
    fun bachelorOnlyNoticeBlocksHighSchoolProfile() {
        val result = eval("Üniversitelerin ilgili lisans programlarının birinden mezun olmak.")
        assertEquals(CriterionState.NOT_MET, education(result).state)
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, result.verdict)
    }

    @Test
    fun associateOnlyNoticeBlocksHighSchoolProfile() {
        val result = eval("Makine veya ilgili ön lisans programlarının birinden mezun olmak.")
        assertEquals(CriterionState.NOT_MET, education(result).state)
    }

    @Test
    fun noticeWithAHighSchoolPositionStaysOpen() {
        val result = eval(
            "a- Üniversitelerin lisans programlarının birinden mezun olmak.\n" +
                "b- Ortaöğretim kurumlarının herhangi bir alanından mezun olmak."
        )
        assertNotEquals(CriterionState.NOT_MET, education(result).state)
    }

    @Test
    fun primarySchoolPositionIsOpenToHighSchoolGraduate() {
        val result = eval("Temizlik görevlisi alınacaktır. İlkokul veya ortaokul mezunu olmak.")
        assertNotEquals(CriterionState.NOT_MET, education(result).state)
    }

    @Test
    fun primaryOrHighSchoolWordingIsNotUnreadable() {
        listOf(
            "Temizlik görevlisi alınacaktır. İlkokul veya ortaokul mezunu olmak.",
            "Güvenlik görevlisi alınacaktır. Lise veya dengi okul mezunu olmak."
        ).forEach { body ->
            val result = eval(body)
            assertEquals(body, CriterionState.PARTIAL, education(result).state)
            assertNotEquals(body, ExpandedVerdict.UNREADABLE, result.verdict)
            assertNotEquals(body, ExpandedVerdict.NOT_ELIGIBLE, result.verdict)
        }
    }

    @Test
    fun departmentNameWithPrimaryWordIsNotALowerRequirement() {
        val result = eval("İlköğretim matematik öğretmenliği programından mezun olmak.")
        assertNotEquals(CriterionState.PARTIAL, education(result).state)
    }

    @Test
    fun activeStudentIsBlockedByNoActiveStudentRule() {
        val body = "Ortaöğretim (lise) mezunu olmak. Aktif örgün eğitim öğrencisi olmamak."
        val student = eval(body, cv = "Malatya Turgut Özal Üniversitesi Elektrik Programı 2. sınıf öğrencisiyim.")
        assertEquals(CriterionState.NOT_MET, education(student).state)
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, student.verdict)

        val graduate = eval(body, cv = "Meslek lisesi mezunuyum.")
        assertNotEquals(CriterionState.NOT_MET, education(graduate).state)
    }

    @Test
    fun summaryOnlyBlockUsesEducationAndKpssType() {
        val lise = ExtendedEduLevel.HIGH_SCHOOL
        assertNotNull(
            CareerExpandedEligibility.listingBlockReason(
                "Din İşleri Yüksek Kurulu Uzman Yardımcısı Lisans P3: en az 70", "", lise
            )
        )
        assertNotNull(CareerExpandedEligibility.listingBlockReason("Teknisyen alımı KPSS P93 ön lisans", "", lise))
        assertNull(CareerExpandedEligibility.listingBlockReason("Temizlik görevlisi ilkokul mezunu KPSS P94", "", lise))
        assertNull(CareerExpandedEligibility.listingBlockReason("Personel alımı KPSS P94 P93 P3", "", lise))
        assertNull(CareerExpandedEligibility.listingBlockReason("Uzman yardımcısı Lisans P3", "", ExtendedEduLevel.BACHELOR))
    }

    @Test
    fun summaryOnlyBlockCatchesActiveStudentRule() {
        val text = "Aktif örgün eğitim öğrencisi olmamak. Ortaöğretim mezunu."
        assertNotNull(
            CareerExpandedEligibility.listingBlockReason(text, "2. sınıf öğrencisiyim", ExtendedEduLevel.HIGH_SCHOOL)
        )
        assertNull(CareerExpandedEligibility.listingBlockReason(text, "Meslek lisesi mezunuyum", ExtendedEduLevel.HIGH_SCHOOL))
    }

    @Test
    fun workExperienceInProgressIsNotAStudentSignal() {
        val text = "Aktif örgün eğitim öğrencisi olmamak. Ortaöğretim mezunu."
        val cv = "Elektrik Programı (Ön Lisans) 2019 – 2021 mezun.\nElektrik teknisyeni · Firma A · 2022 – devam ediyor"
        assertNull(CareerExpandedEligibility.listingBlockReason(text, cv, ExtendedEduLevel.HIGH_SCHOOL))
        val studentCv = "Malatya Turgut Özal Üniversitesi, Arapgır MYO\nElektrik Programı (Ön Lisans) · 2023 – devam ediyor · GNO: 3,23"
        assertNotNull(CareerExpandedEligibility.listingBlockReason(text, studentCv, ExtendedEduLevel.HIGH_SCHOOL))
    }
}
