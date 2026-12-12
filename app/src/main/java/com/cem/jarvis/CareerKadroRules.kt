package com.cem.jarvis

/**
 * Kadro kartına özel kurallar: puan türleri karıştırılmaz, kadronun öğrenim düzeyi ve
 * "aktif örgün öğrenci olmamak" şartı yalnız o kadronun metninden okunur.
 */
object CareerKadroRules {
    private val gluedDigit = Regex("""\b\d(?=lisans)""")
    private val spaces = Regex("""\s+""")
    private val bachelorRequired = Regex("""(?<!\bon )(?<!\bon)\blisans programlari""")
    private val associateRequired = Regex("""\bon ?lisans programlari""")
    private val notStudentRequired = Regex("""aktif orgun egitim ogrencisi""")
    private const val STUDENT_NOTE =
        "Aktif örgün yükseköğretim öğrencisi olmama şartı var; örgün öğrenciysen başvuramazsın."

    private fun normalize(text: String): String =
        CareerCategoryMapper.normalizeTurkish(text).replace(spaces, " ").replace(gluedDigit, "")

    /** Kayıtlı tek puan yalnız kendi türünde kullanılır (P94 puanı P93 veya P3 yerine geçmez). */
    fun profileFor(entryText: String, profile: ExtendedCandidateProfile): ExtendedCandidateProfile {
        val norm = normalize(entryText)
        val type = listOf("94", "93", "3").firstOrNull { Regex("""\bp ?$it\b""").containsMatchIn(norm) }
            ?.let { "P$it" } ?: return profile
        return if (profile.kpssScores[type] != null || profile.kpssType == type) profile
        else profile.copy(kpssScore = null)
    }

    fun apply(
        entryText: String,
        profile: ExtendedCandidateProfile,
        result: ExpandedEligibilityResult
    ): ExpandedEligibilityResult {
        val norm = normalize(entryText)
        val bachelor = bachelorRequired.containsMatchIn(norm)
        val associate = associateRequired.containsMatchIn(norm)
        val level = profile.educationLevel
        val levelBlock = when {
            bachelor && !associate && level != ExtendedEduLevel.BACHELOR -> "Bu kadro lisans mezuniyeti istiyor."
            associate && !bachelor && level == ExtendedEduLevel.HIGH_SCHOOL -> "Bu kadro ön lisans mezuniyeti istiyor."
            else -> null
        }
        val student = notStudentRequired.containsMatchIn(norm)
        if (levelBlock == null && !student) return result

        val criteria = result.criteria.map { check ->
            if (check.area != "Eğitim") return@map check
            val state = when {
                levelBlock != null -> CriterionState.NOT_MET
                check.state == CriterionState.MET -> CriterionState.PARTIAL
                else -> check.state
            }
            // Genel değerlendirme aynı uyarıyı zaten eklemiş olabilir; ikinci kez yazılmaz.
            val addNote = student && (levelBlock != null || !check.detail.contains(STUDENT_NOTE))
            val detail = listOfNotNull(levelBlock ?: check.detail, STUDENT_NOTE.takeIf { addNote }).joinToString(" ")
            check.copy(state = state, detail = detail)
        }
        val verdict = when {
            levelBlock != null -> ExpandedVerdict.NOT_ELIGIBLE
            result.verdict == ExpandedVerdict.SUITABLE -> ExpandedVerdict.PARTIAL
            else -> result.verdict
        }
        val summary = when {
            levelBlock != null -> "Engel Şart Var · $levelBlock"
            verdict == ExpandedVerdict.PARTIAL -> "Kısmen Uygun · $STUDENT_NOTE"
            else -> result.summary
        }
        return result.copy(
            verdict = verdict,
            criteria = criteria,
            summary = summary,
            isLowMatch = result.isLowMatch || levelBlock != null
        )
    }
}
