package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerContentClassifierTest {
    @Test
    fun separatesKgmLotteryAnnouncementFromAnOpenWorkerVacancy() {
        val kura = CareerContentClassifier.classify(
            "Karayolları Genel Müdürlüğü 175 sürekli işçi alımı noter kurası duyurusu",
            "29 Aralık 2025 – 2 Ocak 2026 başvurularının ardından kura duyurusu yayımlandı.",
            "https://www.kgm.gov.tr/duyurular"
        )
        assertEquals(CareerContentType.PROCESS_NOTICE, kura.type)
        assertFalse(kura.isJobListing)

        val vacancy = CareerContentClassifier.classify(
            "Karayolları Genel Müdürlüğü elektrik teknisyeni işçi alımı",
            "Sürekli işçi pozisyonları için başvurular başladı. Başvuru koşulları ve son tarih ilanda yer alıyor.",
            "https://www.kgm.gov.tr/duyurular/elektrik-teknisyeni"
        )
        assertEquals(CareerContentType.JOB_LISTING, vacancy.type)
        assertTrue(vacancy.isJobListing)
    }

    @Test
    fun genericRegistrationOpeningIsNotAutomaticallyAJobVacancy() {
        val result = CareerContentClassifier.classify(
            "Kurum içi eğitim programı başvuruları başladı",
            "Katılımcı kayıtları açıldı. Etkinliğe çevrim içi başvuru yapılabilir.",
            "https://example.org/duyuru/egitim-programi"
        )
        assertEquals(CareerContentType.NEWS, result.type)
        assertFalse(result.isJobListing)
    }

    @Test
    fun recognizesCommonJobBoardDetailUrls() {
        val result = CareerContentClassifier.classify(
            "Elektrik Teknisyeni",
            "Görev tanımı, aranan nitelikler ve başvuru koşulları.",
            "https://www.kariyer.net/is-ilani/elektrik-teknisyeni-12345"
        )
        assertEquals(CareerContentType.JOB_LISTING, result.type)
        assertTrue(result.isJobListing)
    }

    @Test
    fun recognizesIskurOpenJobSearchPortal() {
        val result = CareerContentClassifier.classify(
            "İŞKUR Açık İş İlanları",
            "Türkiye İş Kurumu açık iş arama ekranı.",
            "https://esube.iskur.gov.tr/Istihdam/IstAcikIsIlanlari.aspx"
        )
        assertEquals(CareerContentType.JOB_LISTING, result.type)
        assertTrue(result.isJobListing)
    }

    @Test
    fun putsKuraExamAndFinalResultNoticesOutsideTheJobListingFeed() {
        val examples = listOf(
            "Noter kurası sonuçları açıklandı" to "Asıl ve yedek aday listesi yayımlandı.",
            "Sözlü sınav sonuçları" to "Nihai liste ve evrak teslim süreci.",
            "Teknisyen alımı yerleştirme sonucu" to "Başvuru sonuçları açıklandı."
        )
        examples.forEach { (title, snippet) ->
            val result = CareerContentClassifier.classify(title, snippet, "https://www.gov.tr/duyuru")
            assertEquals(title, CareerContentType.PROCESS_NOTICE, result.type)
            assertFalse(result.isJobListing)
        }
    }

    @Test
    fun doesNotTreatGenericInstitutionNewsAsAJob() {
        val result = CareerContentClassifier.classify(
            "Karayolları Genel Müdürlüğü yeni projelerini duyurdu",
            "Kurum tarafından basın açıklaması ve bilgilendirme yayımlandı.",
            "https://www.kgm.gov.tr/haberler"
        )
        assertEquals(CareerContentType.INSTITUTION_NOTICE, result.type)
        assertFalse(result.isJobListing)
    }

    @Test
    fun treatsStudentProgramsAsProgramsNotVacancies() {
        val result = CareerContentClassifier.classify(
            "Ulusal Staj Programı başvuruları",
            "Üniversite öğrencileri için staj ve gençlik programı.",
            "https://ulusalstajprogrami.iskur.gov.tr/"
        )
        assertEquals(CareerContentType.STUDENT_PROGRAM, result.type)
        assertFalse(result.isJobListing)
    }

    @Test
    fun refusesToGuessWhenOnlyACompanyOrInstitutionNameIsMentioned() {
        val result = CareerContentClassifier.classify(
            "Elektrik alanında güncel gelişmeler",
            "Karayolları Genel Müdürlüğü hakkında haber ve bilgilendirme.",
            "https://www.kgm.gov.tr/haberler"
        )
        assertEquals(CareerContentType.INSTITUTION_NOTICE, result.type)
        assertFalse(result.isJobListing)

        val ambiguous = CareerContentClassifier.classify(
            "Teknik personel bilgisi",
            "Yeni düzenlemenin teknik ayrıntıları.",
            "https://example.org/"
        )
        assertEquals(CareerContentType.REVIEW_REQUIRED, ambiguous.type)
    }

    @Test
    fun routesUnconfirmedComingSoonRecruitmentHeadlinesToNews() {
        val result = CareerContentClassifier.classify(
            "Jandarmaya 10 Bin Personel Alımı Geliyor",
            "Başvuru tarihi bekleniyor; henüz resmî başvuru ilanı yayımlanmadı.",
            "https://memur365.com/kamu-personel-alimi/jandarma-10-bin-personel"
        )
        assertEquals(CareerContentType.NEWS, result.type)
        assertFalse(result.isJobListing)
        assertTrue(result.label.contains("başvuru doğrulanmadı"))
    }

    @Test
    fun recognizesAnActualJandarmaApplicationNoticeAsAJobCandidate() {
        val result = CareerContentClassifier.classify(
            "9.000 Uzman Erbaş Alımı İçin Başvurular Başladı",
            "Son başvuru tarihi: 07.12.2026",
            "https://personeltemin.jandarma.gov.tr/"
        )
        assertEquals(CareerContentType.JOB_LISTING, result.type)
        assertTrue(result.isJobListing)
    }


    @Test
    fun keepsEvenApparentlyOpenMemur365StoriesInNewsUntilPrimarySourceIsFound() {
        val result = CareerContentClassifier.classify(
            "Uzman erbaş alımı başvuruları başladı",
            "Başvurular başladı. Son başvuru tarihi: 07.12.2026. Ayrıntılar haberimizde.",
            "https://memur365.com/kamu-personel-alimi/uzman-erbas"
        )
        assertEquals(CareerContentType.NEWS, result.type)
        assertFalse(result.isJobListing)
        assertTrue(result.reason.contains("doğrudan kurumun"))
    }

    @Test
    fun recognizesAsciiSpelledDeadlineOnAnOfficialRecruitmentNotice() {
        val result = CareerContentClassifier.classify(
            "Jandarmaya 10 Bin Personel Alımı Geliyor",
            "Son basvuru tarihi: 07.12.2026",
            "https://jandarma.gov.tr/duyurular/personel-alimi"
        )
        assertEquals(CareerContentType.JOB_LISTING, result.type)
        assertTrue(result.isJobListing)
    }

    @Test
    fun rejectsStaticInstitutionPagesAndTableSnippetsFromJobListings() {
        val staticTitles = listOf(
            "Sıkça Sorulan Sorular",
            "Duyurular",
            "Hakkımızda",
            "Mevzuat",
            "İletişim",
            "Personel Durumu",
            "Kariyer ve Staj",
            "İşgücü İstemi Detayı"
        )
        staticTitles.forEach { title ->
            val res = CareerContentClassifier.classify(
                title = title,
                snippet = "Kurum bilgi sayfası | personel alımı detayları",
                url = "https://www.dsi.gov.tr/sayfa"
            )
            assertFalse("$title should not be JOB_LISTING", res.isJobListing)
            assertEquals(CareerContentType.INSTITUTION_NOTICE, res.type)
        }
    }


    @Test
    fun sbbDetailPageWithProcedureWordsInBodyStaysAJobListing() {
        val res = CareerContentClassifier.classify(
            "Türkiye İş Kurumu Genel Müdürlüğü Sözleşmeli Bilişim Personeli",
            "Başvurular elektronik ortamda alınacaktır. Sözlü sınav yeri ve sınav tarihi ayrıca duyurulacaktır. Evrak teslim süresi içinde istenen belgeler teslim edilmelidir.",
            "https://kamuilan.sbb.gov.tr/ilanDetay/123456"
        )
        assertEquals(CareerContentType.JOB_LISTING, res.type)
        assertTrue(res.isJobListing)
    }

    @Test
    fun sbbDetailPageWhoseTitleAnnouncesResultsIsAProcessNotice() {
        val res = CareerContentClassifier.classify(
            "Sözleşmeli Personel Alımı Kura Sonuçları",
            "Noter kurası sonuçları yayımlanmıştır. Asıl ve yedek adaylar listede yer almaktadır.",
            "https://kamuilan.sbb.gov.tr/ilanDetay/123457"
        )
        assertEquals(CareerContentType.PROCESS_NOTICE, res.type)
        assertFalse(res.isJobListing)
    }
}
