package com.cem.jarvis

/** Okunan resmî belge metninden ilan alanlarını çıkarır. Belgede bulunamayan alan önceki değerinde kalır. */
object CareerDocumentFacts {
    private val bachelorRegex = Regex("""(?<!on )\blisans (?:mezunu|duzeyinde|programi)|fakulte mezunu""")
    private val associateRegex = Regex("""\bon ?lisans (?:mezunu|duzeyinde|programi)""")
    private val secondaryRegex = Regex("""ortaogretim|lise ve dengi|lise mezunu""")
    private val fieldRegex = Regex("""(?m)^\s*([^\n;:.]{5,90}?)\s+Alan(?:ı|ının)\s*;""")
    private val iskurApplicationRegex = Regex("""basvuru\w*[^.]{0,200}?(?:calisma ve is kurumu|\biskur\b)""")
    private val workProvinceRegex = Regex("""\b([a-z]+) (?:bolge mudurlug|calisma ve is kurumu il mudurlugu)""")
    /** Online başvurudan sonra "Aday Başvuru Bilgileri" çıktısının şahsen teslimi isteniyorsa. */
    private val inPersonRegex = Regex("""(?s)aday\s+basvuru\s+bilgileri.{0,300}?sahsen\s+teslim""")
    private val inPersonDeadlineRegex = Regex("""(?s)aday\s+basvuru\s+bilgileri.{0,400}?en\s+gec\s+(\d{1,2}\.\d{1,2}\.\d{4})""")
    private val tableDutyRegex =Regex("""\b([a-z]+) (?:adli tip (?:grup baskanlig|sube mudurlug)|merkez teskilati)""")
    private val softWrapRegex = Regex("""(?<![.:;])\n(?=\p{Ll})""")
    /** Adında il geçmeyen üniversiteler; yalnız ilanı veren rektörlük için kullanılır. */
    private val universityCities = mapOf(
        "munzur" to "Tunceli",
        "inonu" to "Malatya",
        "firat" to "Elazığ",
        "dicle" to "Diyarbakır",
        "harran" to "Şanlıurfa",
        "cukurova" to "Adana",
        "erciyes" to "Kayseri"
    )
    private val rectorateRegex = Regex("""\b([a-z]+) universitesi rektorlug""")

    internal fun universityCity(norm: String): String? =
        rectorateRegex.findAll(norm).mapNotNull { universityCities[it.groupValues[1]] }.firstOrNull()

    fun apply(base: CareerParsedListingMetadata?, url: String, title: String, text: String): CareerParsedListingMetadata {
        val norm = CareerCategoryMapper.normalizeTurkishFull(text)
        val start = base ?: CareerParsedListingMetadata(url = url, title = title, parsedAtMs = 0L)
        return start.copy(
            education = education(norm, text) ?: start.education,
            kpssRequirement = kpss(norm) ?: start.kpssRequirement,
            applicationMethod = applicationMethod(norm) ?: start.applicationMethod,
            workLocation = workLocation(norm) ?: start.workLocation,
            recruitmentType = recruitmentType(norm) ?: start.recruitmentType,
            requiredDocuments = documents(norm).ifEmpty { start.requiredDocuments },
            fullCleanText = text.replace("\r", "").replace(softWrapRegex, " ").trim(),
            isDetailVerified = true
        )
    }

    private fun education(norm: String, raw: String): String? {
        if (CareerExpandedEligibility.requiresAcademicOrServingStaff(norm)) {
            return "Akademik unvan / doktora veya kurumda görevli olma şartı var"
        }
        val levels = buildList {
            if (bachelorRegex.containsMatchIn(norm)) add("Lisans")
            if (associateRegex.containsMatchIn(norm)) add("Ön Lisans")
            if (secondaryRegex.containsMatchIn(norm)) add("Ortaöğretim / Lise")
        }
        if (levels.isEmpty()) return null
        val fields = fieldRegex.findAll(raw).map { it.groupValues[1].trim() }.distinct().take(8).toList()
        return levels.joinToString(", ") + if (fields.isEmpty()) "" else " · Alanlar: " + fields.joinToString(", ")
    }

    private fun kpss(norm: String): String? {
        val types = listOf("P94" to """\bp ?94\b""", "P93" to """\bp ?93\b""", "P3" to """\bp ?3\b""")
            .filter { Regex(it.second).containsMatchIn(norm) }.map { it.first }
        return when {
            listOf("kpss sarti aranmaz", "kpss sartsiz", "kpsssiz", "kpss puani aranmaz").any(norm::contains) -> "KPSS şartı aranmıyor"
            types.isNotEmpty() -> types.joinToString("/")
            norm.contains("kpss") -> "KPSS geçiyor; puan türünü belgeden kontrol et"
            norm.contains("noter kurasi ile belirlen") -> "Belgede KPSS yok · noter kurası"
            else -> null
        }
    }

    private fun inPersonStep(norm: String): String {
        if (!inPersonRegex.containsMatchIn(norm)) return ""
        val deadline = inPersonDeadlineRegex.find(norm)?.groupValues?.get(1)
        return " · başvuru çıktısı şahsen teslim" + if (deadline != null) " (en geç $deadline)" else ""
    }

    private fun applicationMethod(norm: String): String? = when {
        norm.contains("mebakbis.meb.gov.tr") -> "MEBAKBİS (mebakbis.meb.gov.tr/basvuru) · e-Devlet girişi"
        norm.contains("kariyer kapisi") || norm.contains("isealimkariyerkapisi") -> "e-Devlet / Kariyer Kapısı" + inPersonStep(norm)
        iskurApplicationRegex.containsMatchIn(norm) ->
            if (norm.contains("online") || norm.contains("internet sitesi uzerinden")) "İŞKUR (online veya il müdürlüğü)" else "İŞKUR"
        else -> null
    }

    private fun workLocation(norm: String): String? =
        sequenceOf(workProvinceRegex, tableDutyRegex)
            .flatMap { it.findAll(norm) }
            .mapNotNull { CareerCityFilter.extractCityOrNull(it.groupValues[1], "", "") }
            .distinct().toList()
            .takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: universityCity(norm)

    /** Her puan türü alt alta, en az puanıyla. Hiçbirinin tabanı okunamazsa tür listesi aynen kalır. */
    fun kpssSummary(requirement: String, documentText: String): String {
        val types = requirement.split("/").filter { it == "P94" || it == "P93" || it == "P3" }
        if (types.isEmpty() || documentText.isBlank()) return requirement
        val norm = CareerCategoryMapper.normalizeTurkishFull(documentText)
        val minimums = types.map { it to CareerExpandedEligibility.requiredKpssScore(norm, it).first }
        if (minimums.all { it.second == null }) return requirement
        return minimums.joinToString("\n") { (type, min) ->
            if (min == null) "$type: tabanı teyit et" else "$type: en az ${min.toInt()}"
        }
    }

    /** Üçten fazla ilde yalnız il sayısı gösterilir. Belge metni sınırda kesildiyse "+" eklenir. */
    fun workLocationSummary(location: String, documentText: String): String {
        val cities = location.split(", ").filter { it.isNotBlank() }
        if (cities.size <= 3) return location
        val truncated = documentText.length >= 119_900
        return "${cities.size}${if (truncated) "+" else ""} il"
    }

    private fun recruitmentType(norm: String): String? = when {
        norm.contains("surekli isci") || norm.contains("daimi isci") -> "Sürekli işçi"
        norm.contains("sozlesmeli personel") -> "Sözleşmeli personel"
        else -> null
    }

    private fun documents(norm: String): List<String> {
        if (!norm.contains("teslim") && !norm.contains("istenen belgeler")) return emptyList()
        return listOf(
            "Diploma (aslı ve fotokopisi)" to """diploma asli|diploma fotokopisi|ogrenim belgesi""",
            "Nüfus cüzdanı fotokopisi" to """nufus cuzdan""",
            "İkametgâh (yerleşim yeri) belgesi" to """ikamet(?:gah)?(?: ve askerlik durum)? belgesi|yerlesim yeri belgesi""",
            "Askerlik durum belgesi" to """askerlik(?: durum)? belgesi""",
            "Adli sicil kaydı" to """adli sicil""",
            "KPSS sonuç belgesi" to """kpss sonuc belgesi""",
            "Çalışabilir sağlık raporu" to """calisabilir oldugunu belgeleyen rapor|saglik raporu"""
        ).filter { Regex(it.second).containsMatchIn(norm) }.map { it.first }
    }
}
