package com.cem.jarvis

import java.net.URI
import java.util.Locale

enum class CareerContentType {
    JOB_LISTING,
    PROCESS_NOTICE,
    STUDENT_PROGRAM,
    INSTITUTION_NOTICE,
    NEWS,
    REVIEW_REQUIRED
}

data class CareerContentClassification(
    val type: CareerContentType,
    val label: String,
    val reason: String,
    val confidence: String
) {
    val isJobListing: Boolean get() = type == CareerContentType.JOB_LISTING
}

object CareerContentClassifier {
    private const val MAX_CLASSIFY_CHARS = 20_000
    private val nonAlnumRegex = Regex("[^a-z0-9/._-]")
    private val whitespaceRegex = Regex("\\s+")
    private val directJobPageRegex = Regex("""/(?:ilan|ilan-detay|job|jobs|position|vacancy|is-ilani|is-ilanlari)(?:/|$)""")

    private fun normalize(value: String): String {
        val bounded = if (value.length > MAX_CLASSIFY_CHARS) value.substring(0, MAX_CLASSIFY_CHARS) else value
        return bounded.lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(nonAlnumRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    private val definitiveResultPhrases = listOf(
        "noter kurasi sonuc", "kura sonucu", "kura sonuclari", "kurada asil",
        "kura cekim sonuc", "kura cekimi sonuc", "kura cekilis sonuc", "kura cekilisi sonuc",
        "asil ve yedek", "asil aday", "yedek aday",
        "sinav sonucu", "sinav sonuclari", "mulakat sonucu", "mulakat sonuclari",
        "sozlu sinav sonucu", "sozlu sinav sonuclari",
        "yazili sinav sonucu", "yazili sinav sonuclari",
        "nihai liste", "nihai sonuc", "nihai basari listesi",
        "yerlestirme sonucu", "yerlestirme sonuclari",
        "basvuru sonucu", "basvuru sonuclari",
        "atamaya esas", "degerlendirme sonucu",
        "sonuc listesi", "aday listesi",
        "sinava girmeye hak kazanan", "mulakata girmeye hak kazanan",
        "atama sonuclari"
    )

    private val proceduralStagePhrases = listOf(
        "noter kurasi", "kura cekimi", "kura cekilisi", "kura tarihi", "kuraya katilacak",
        "sinav tarihi", "sinava girecek", "sinav yeri", "sinav yerleri",
        "sozlu sinav", "yazili sinav", "mulakat tarihi",
        "evrak teslim", "evrak kontrol", "belge kontrol", "belgelerin teslim", "eksik evrak"
    )

    private val vacancyPatternForward = Regex(
        """\b(?:personel|personeli|surekli isci|isci|memur|memuru|teknisyen|tekniker|muhendis|usta|operator|sofor|guvenlik gorevlisi|gorevlisi|destek personeli|uzman erbas|uzman yardimcisi|uzman|mufettis|denetmen|hemsire|hekim|avukat|astsubay|subay)\b[^.]{0,55}\b(?:alim|alimi|ilan|ilani|istihdam|alinacak|alacak|alacaktir|acik pozisyon)\b"""
    )
    private val vacancyPatternBackward = Regex(
        """\b(?:alim|alimi|alinacak|alacak|alacaktir|istihdam)\b[^.]{0,55}\b(?:personel|personeli|surekli isci|isci|memur|memuru|teknisyen|tekniker|muhendis|usta|operator|sofor|uzman erbas|uzman yardimcisi|uzman|mufettis|denetmen|hemsire|hekim|avukat|astsubay|subay)\b"""
    )

    private val vacancyTerms = listOf(
        "personel alimi", "personel alacak", "isci alimi", "isci alacak",
        "surekli isci alimi", "surekli isci alacak",
        "memur alimi", "memur alacak", "teknisyen alimi", "tekniker alimi",
        "muhendis alimi", "usta alimi", "operator alimi",
        "guvenlik gorevlisi alimi", "uzman erbas alimi", "uzman yardimcisi alimi",
        "astsubay alimi", "subay alimi", "sozlesmeli personel alimi",
        "acik pozisyon", "is ilani", "is ilanlari", "acik is ilanlari",
        "ise alim duyurusu", "isveren personel ariyor"
    )

    private val leadJobKeywords = listOf(
        "alim", "alimi", "alacak", "alacaktir", "alinacak", "ilan", "ilani", "ilanlari", "kadro",
        "basvuru", "basvurular", "basvurusu", "pozisyon",
        "isci", "personel", "sinav", "memur", "teknisyen",
        "tekniker", "muhendis", "uzman", "sozlesmeli", "istihdam", "job", "vacancy"
    )
    private val leadJobKeywordMatchers = leadJobKeywords.map { kw ->
        kw to Regex("(?<![a-z0-9])${Regex.escape(kw)}(?![a-z0-9])")
    }

    fun classify(title: String, snippet: String, url: String): CareerContentClassification {
        val boundedTitle = if (title.length > 500) title.substring(0, 500) else title
        val boundedSnippet = if (snippet.length > 19_500) snippet.substring(0, 19_500) else snippet
        if (NewsFeedParser.isStaticInstitutionOrTable(boundedTitle, boundedSnippet)) {
            return CareerContentClassification(
                CareerContentType.INSTITUTION_NOTICE,
                "Kurum sayfası / statik menü",
                "Sıkça sorulan sorular, duyurular, hakkımızda, mevzuat, iletişim veya tablo satırı iş ilanı değildir.",
                "Yüksek"
            )
        }

        val text = normalize("$boundedTitle $boundedSnippet")
        val firstSentenceRaw = NewsFeedParser.firstSentence(boundedSnippet)
        val normalizedTitle = normalize(boundedTitle)
        val leadOnlyNormalized = normalize(firstSentenceRaw)
        val leadNormalized = normalize("$boundedTitle $firstSentenceRaw")
        val cancelledTitleRegex = Regex(
            """^(?:duyuru\s+)?iptal\b|\b(?:ilan|alim|alimi|sinav|kura|atama|basvuru)\s+iptal\b|\biptal\s+(?:edildi|edilmistir|ilani|duyurusu|karari|olmustur)\b"""
        )
        if (cancelledTitleRegex.containsMatchIn(normalizedTitle) || cancelledTitleRegex.containsMatchIn(leadOnlyNormalized)) {
            return CareerContentClassification(
                CareerContentType.PROCESS_NOTICE,
                "İptal duyurusu",
                "İlan veya alım sürecinin iptal edildiğini bildiren duyuru; aktif iş ilanı olarak gösterilmez.",
                "Yüksek"
            )
        }
        val hasLeadJobKeyword = leadJobKeywordMatchers.any { (kw, rx) ->
            rx.containsMatchIn(leadNormalized) || (kw.length >= 5 && kw in leadNormalized)
        }
        val titleStage = CareerRecruitmentTracker.detectStage(boundedTitle, "")
        val stage = CareerRecruitmentTracker.detectStage(boundedTitle, boundedSnippet)
        val studentProgram = CareerSourceCatalog.isStudentProgram(boundedTitle, boundedSnippet, url)

        if (studentProgram) {
            return CareerContentClassification(
                CareerContentType.STUDENT_PROGRAM,
                "Öğrenci / staj / program",
                "Bu kayıt bir öğrenci, staj veya gençlik programına işaret ediyor; kamu personel kadrosu değildir.",
                "Yüksek"
            )
        }

        // "Alım geliyor / bekleniyor" türü haber başlıkları, personel-alımı kelimesini
        // içerse bile yayımlanmış bir başvuru ilanı değildir. Açık başvuru sinyali veya
        // açıkça etiketlenmiş son tarih yoksa bunları iş ilanı akışına sokma.
        val unconfirmedFuturePhrases = listOf(
            "alimi geliyor", "alim geliyor", "alimi bekleniyor", "alim bekleniyor",
            "alimi gundemde", "personel alimi gundemde", "alimi iddia", "alimi iddiasi",
            "kulislere yansidi", "kulislere gore", "hazirliklari suruyor",
            "alimi planlaniyor", "alinmasi planlaniyor", "alimi yolda",
            "yakinda personel alimi", "basvuru tarihi bekleniyor",
            "basvuru takvimi bekleniyor", "basvuru tarihinin aciklanmasi bekleniyor",
            "resmi aciklama bekleniyor", "henuz resmi aciklama yok"
        )
        val confirmedApplicationPhrases = listOf(
            "basvurular basladi", "basvuru alimi basladi", "basvurular alinmaya baslandi",
            "basvuruya acildi", "basvurular devam ediyor", "basvurular suruyor",
            "basvuru kabul ediliyor", "basvuru kabul edilmektedir",
            "basvurular kabul edilmektedir", "basvuru yapilabilir"
        )
        val rawNoticeText = CareerListingParser.noticeText(boundedTitle, boundedSnippet)
        val hasApplicationEvidence = CareerListingParser.deadlineDate(rawNoticeText) != null ||
            confirmedApplicationPhrases.any(text::contains)
        if (unconfirmedFuturePhrases.any(text::contains) && !hasApplicationEvidence &&
            (stage == null || stage == "BAŞVURU / YENİ ALIM")) {
            val trustedInstitution = CareerSourceCatalog.isTrustedUrl(url) || runCatching {
                val sourceHost = URI(url).host.orEmpty().lowercase(Locale.ROOT)
                sourceHost.endsWith(".gov.tr") || sourceHost.endsWith(".bel.tr")
            }.getOrDefault(false)
            return CareerContentClassification(
                if (trustedInstitution) CareerContentType.INSTITUTION_NOTICE else CareerContentType.NEWS,
                "Yaklaşan alım haberi · başvuru doğrulanmadı",
                "Metin alımın geleceğini, beklendiğini veya hazırlık aşamasında olduğunu anlatıyor; yayımlanmış başvuru açılışı ya da açıkça belirtilmiş son başvuru tarihi bulunmadı. Bu kayıt aktif iş ilanı değil, haber/duyuru olarak ayrıldı.",
                "Yüksek"
            )
        }

        val hasVacancyInTitle = vacancyPatternForward.containsMatchIn(normalizedTitle) ||
            vacancyPatternBackward.containsMatchIn(normalizedTitle) ||
            vacancyTerms.any(normalizedTitle::contains) ||
            listOf("alim ilani", "personel alim", "isci alim", "memur alim", "alacak", "alacaktir")
                .any(normalizedTitle::contains)
        val hasVacancyPattern = vacancyPatternForward.containsMatchIn(text) ||
            vacancyPatternBackward.containsMatchIn(text)
        val explicitJobLanguage = hasVacancyPattern ||
            vacancyTerms.any(text::contains) ||
            listOf(
                "personel alim ilan", "isci alim ilan", "memur alim ilan",
                "teknisyen alim ilan", "tekniker alim ilan",
                "ise alim basvurulari", "recruitment opening", "job vacancy"
            ).any(text::contains)

        val parsedUri = runCatching { URI(url) }.getOrNull()
        val path = parsedUri?.path.orEmpty().lowercase(Locale.ROOT)
        val host = parsedUri?.host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.")
        val roleInTitle = listOf(
            "elektrik", "teknisyen", "tekniker", "muhendis",
            "operator", "bakim", "uretim", "sofor", "depo",
            "personel", "isci", "guvenlik", "destek", "saha", "teknik",
            "memur", "uzman", "hemsire", "hekim", "avukat"
        ).any(normalizedTitle::contains)
        val directJobPage = (
            directJobPageRegex.containsMatchIn(path) && roleInTitle
            ) || (
                host == "esube.iskur.gov.tr" &&
                    path.contains("istacikisilanlari")
            ) || host == "acikisharita.iskur.gov.tr"

        val titleHasResultOrScheduleSignal = listOf(
            "sonuc", "sonuclari", "liste", "listesi", "asil", "yedek",
            "yerleri", "yeri", "tarihi", "tarihleri", "hak kazanan",
            "katilacak", "noter kurasi", "kura", "evrak", "belge"
        ).any(normalizedTitle::contains)
        val titleIsProcessNotice = (titleStage != null && titleStage != "BAŞVURU / YENİ ALIM") &&
            (!hasVacancyInTitle || titleHasResultOrScheduleSignal)
        val leadIsDefinitiveResult = definitiveResultPhrases.any(leadNormalized::contains)
        val leadIsProceduralNotice = proceduralStagePhrases.any(leadOnlyNormalized::contains) &&
            !hasVacancyInTitle && !hasApplicationEvidence
        val bodyIsPureProcessNotice = !hasVacancyInTitle && !hasApplicationEvidence &&
            !directJobPage &&
            ((stage != null && stage != "BAŞVURU / YENİ ALIM") ||
                definitiveResultPhrases.any(text::contains) ||
                proceduralStagePhrases.any(text::contains))

        // Kamu İlan Sistemi ilan sayfalarının gövdesinde "evrak teslim", "sözlü sınav" gibi başvuru
        // şartı cümleleri normaldir; yalnız başlık veya ilk cümle sonuç/kura diyorsa süreç duyurusudur.
        val isSbbDetailPage = host == "kamuilan.sbb.gov.tr" && path.contains("ilandetay")
        if (titleIsProcessNotice || leadIsDefinitiveResult ||
            (!isSbbDetailPage && (leadIsProceduralNotice || bodyIsPureProcessNotice))) {
            return CareerContentClassification(
                CareerContentType.PROCESS_NOTICE,
                "İşe alım süreci / kura / sonuç",
                "Metin yeni başvuru açılışından çok daha önce başlamış bir alımın kura, sınav, evrak veya sonuç aşamasını anlatıyor.",
                "Yüksek"
            )
        }

        if (host == "kamuilan.sbb.gov.tr" && path.contains("ilandetay")) {
            return CareerContentClassification(
                CareerContentType.JOB_LISTING,
                "Resmî ilan · Kamu İlan Sistemi",
                "Resmî Kamu İlan Sistemi ilan detay sayfası.",
                "Yüksek"
            )
        }

        if (CareerSourceCatalog.isNewsDiscoverySource(url)) {
            return CareerContentClassification(
                CareerContentType.NEWS,
                "Kamu personel haberi · resmî ilan değil",
                "Bu bağlantı bir haber/yayın kaynağıdır. Haberde başvuru başladığı yazsa bile şartlar, son tarih ve başvuru adresi doğrudan kurumun veya işverenin kendi sayfasından doğrulanmalıdır.",
                "Yüksek"
            )
        }

        if (hasLeadJobKeyword && (explicitJobLanguage || directJobPage)) {
            return CareerContentClassification(
                CareerContentType.JOB_LISTING,
                "İş ilanı adayı",
                "İşveren alımı, açık pozisyon veya doğrudan iş ilanı sayfası ifadesi bulundu. Başvurunun halen açık olduğu ayrıca kaynak sayfasından doğrulanmalıdır.",
                if (directJobPage || hasVacancyPattern) "Yüksek" else "Orta"
            )
        }

        val newsTerms = listOf(
            "haber", "news", "basin aciklamasi", "aciklama yapildi",
            "etkinlik", "fuar", "toplanti", "ziyaret", "protokol",
            "bilgilendirme", "duyuru", "guncelleme", "istatistik",
            "rapor yayimlandi", "kampanya", "egitim programi"
        )
        val isInstitutionDomain = runCatching {
            val host = URI(url).host.orEmpty().lowercase(Locale.ROOT)
            host.endsWith(".gov.tr") || host.endsWith(".bel.tr") ||
                host.endsWith(".edu.tr") || CareerSourceCatalog.isTrustedUrl(url)
        }.getOrDefault(false)

        if (newsTerms.any(text::contains)) {
            return CareerContentClassification(
                if (isInstitutionDomain) CareerContentType.INSTITUTION_NOTICE else CareerContentType.NEWS,
                if (isInstitutionDomain) "Kurum duyurusu / bilgilendirme" else "Haber / bilgilendirme",
                "Metinde açık bir personel/işçi alımı veya pozisyon ilanı tespit edilmedi.",
                "Orta"
            )
        }

        return CareerContentClassification(
            CareerContentType.REVIEW_REQUIRED,
            "İçerik türü doğrulanmalı",
            "Başlık ve arama özeti, bu kaydın gerçek bir iş ilanı olduğunu kanıtlamak için yeterli değil. Yanlışlıkla ilan listesine alınmadı.",
            "Düşük"
        )
    }
}
