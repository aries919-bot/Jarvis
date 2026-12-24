package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
    fun activeStudentIsBlockedByNoActiveStudentRule() {
        val body = "Ortaöğretim (lise) mezunu olmak. Aktif örgün eğitim öğrencisi olmamak."
        val student = eval(body, cv = "Malatya Turgut Özal Üniversitesi Elektrik Programı 2. sınıf öğrencisiyim.")
        assertEquals(CriterionState.NOT_MET, education(student).state)
        assertEquals(ExpandedVerdict.NOT_ELIGIBLE, student.verdict)

        val graduate = eval(body, cv = "Meslek lisesi mezunuyum.")
        assertNotEquals(CriterionState.NOT_MET, education(graduate).state)
    }
}
