package com.cem.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Resmî kamu ve işveren kariyer sayfaları; MTSO, İŞKUR ilanlarını aktaran ikincil keşif kaynağıdır. */
object CareerSourceCatalog {
    data class Source(val name: String, val url: String, val category: String, val official: Boolean = true)

    // .edu.tr is a legitimate academic domain, but it does not by itself prove a
    // university is a state institution. Keep an explicit public-university allowlist.
    private val publicUniversityDomains = setOf(
        "ozal.edu.tr",
        "inonu.edu.tr",
        "firat.edu.tr",
        "adiyaman.edu.tr"
    )

    private fun isPublicUniversityHost(host: String): Boolean =
        publicUniversityDomains.any { host == it || host.endsWith(".$it") }

    private fun isUnverifiedUniversityHost(host: String): Boolean =
        host.endsWith(".edu.tr") && !isPublicUniversityHost(host)

    val sources = listOf(
        Source("e-Devlet – İş ve Kariyer hizmetleri", "https://www.turkiye.gov.tr/kriterlere-gore-acik-is-sorgulama", "Kamu / e-Devlet hizmetleri"),
        Source("Kariyer Kapısı – açık kamu ilanları", "https://kariyerkapisi.gov.tr/isealim", "Kamu / başvuru ve değerlendirme"),
        Source("İŞKUR Gençlik Programı", "https://esube.iskur.gov.tr/Istihdam/IstIskurGenclikProgramArama.aspx", "İŞKUR / üniversite programı"),
        Source("İŞKUR İşgücü Uyum Programı (İUP)", "https://esube.iskur.gov.tr/Istihdam/IstNeetIupArama.aspx", "İŞKUR / uyum programı"),
        Source("GÜÇ – Gençliğin Üretim Çağı / Geleceğim Meslekte", "https://guc.iskur.gov.tr/", "Öğrenci / genç istihdam ve MYO son sınıf danışmanlığı"),
        Source("GÜÇ – program ve hizmetler", "https://guc.iskur.gov.tr/hizmetlerimiz/", "İŞKUR / program rehberi"),
        Source("İŞKUR Staj Portalı – lise öğrencileri", "https://stajportali.iskur.gov.tr/", "İŞKUR / lise stajı"),
        Source("İŞKUR Staj Portalı – genel giriş", "https://staj.iskur.gov.tr/", "İŞKUR / staj platformu"),
        Source("Ulusal Staj Programı – üniversite öğrencileri", "https://ulusalstajprogrami.iskur.gov.tr/", "İŞKUR / üniversite stajı"),
        Source("Adalet Bakanlığı – Ulusal Staj Programı duyurusu", CareerCadreRadar.ADALET_UNIVERSITY_INTERNSHIP_URL, "Kamu / üniversite stajı · son tarih kurum duyurusunda"),
        Source("Malatya Turgut Özal Üniversitesi – Personel Daire Başkanlığı", "https://personel.ozal.edu.tr/announcements-all", "Üniversite / kamu personel"),
        Source("İnönü Üniversitesi – Personel Daire Başkanlığı", "https://www.inonu.edu.tr/personeldb/duyurular", "Üniversite / kamu personel"),
        Source("Fırat Üniversitesi – Personel Daire Başkanlığı", "https://personeldb.firat.edu.tr/announcements-all", "Üniversite / kamu personel"),
        Source("Adıyaman Üniversitesi – Personel Daire Başkanlığı", "https://pdb.adiyaman.edu.tr/tr/duyurular", "Üniversite / kamu personel"),
        Source("Kariyer Kapısı – Kamu işe alım", "https://kariyerkapisi.gov.tr/", "Kamu"),
        Source("Kariyer Kapısı eski işe alım bağlantısı", "https://isealimkariyerkapisi.cbiko.gov.tr/", "Kamu / eski adres"),
        Source("ÖSYM – KPSS tercih ve yerleştirme duyuruları", "https://www.osym.gov.tr/Duyurular/Index", "Kamu / KPSS"),
        Source("Kamu İlan Sistemi", "https://kamuilan.sbb.gov.tr/", "Kamu"),
        Source("İŞKUR e-Şube", "https://esube.iskur.gov.tr/", "İŞKUR / açık iş"),
        Source("İŞKUR Açık İş Haritası", "https://acikisharita.iskur.gov.tr/", "İŞKUR / açık iş"),
        Source("ilan.gov.tr – Personel alımı", "https://www.ilan.gov.tr/", "Resmî ilan"),
        Source("Resmî Gazete", "https://www.resmigazete.gov.tr/", "Resmî ilan"),
        Source("Orman Genel Müdürlüğü – kura ve işçi alımı", "https://www.ogm.gov.tr/", "Kamu / kura ve işçi alımı"),
        Source("Karayolları Genel Müdürlüğü – kura ve işçi alımı", "https://www.kgm.gov.tr/", "Kamu / kura ve işçi alımı"),
        Source("ANT Başkanlığı – personel ve kura duyuruları", "https://www.ant.gov.tr/haberler.html", "Kamu / kura ve işçi alımı"),
        Source("İçişleri Bakanlığı – duyurular", "https://www.icisleri.gov.tr/duyurular", "Kamu / bakanlık"),
        Source("Millî Savunma Bakanlığı – Personel Temin Sistemi", "https://personeltemin.msb.gov.tr/", "Kamu / personel temin"),
        Source("Jandarma Genel Komutanlığı – duyurular", "https://jandarma.gov.tr/duyurular", "Kamu / güvenlik personeli"),
        Source("Jandarma Personel Temin Sistemi", "https://personeltemin.jandarma.gov.tr/", "Kamu / personel temin ve güvenlik alımı"),
        Source("Memur 365 – kamu personel haberleri", "https://memur365.com/kamu-personel-alimi", "Haber / kamu personel gündemi · resmî ilan değildir", false),
        Source("Memur 365 – kamu haberleri", "https://memur365.com/kamu-haberleri", "Haber / kamu duyuruları · resmî ilan değildir", false),
        Source("Memurlar.net – kamu personel haberleri", "https://www.memurlar.net/", "Haber / kamu personel gündemi · resmî ilan değildir", false),
        Source("Sahil Güvenlik Komutanlığı", "https://www.sg.gov.tr/", "Kamu / güvenlik personeli"),
        Source("Çalışma ve Sosyal Güvenlik Bakanlığı – duyurular", "https://www.csgb.gov.tr/duyurular/", "Kamu / bakanlık"),
        Source("Kültür ve Turizm Bakanlığı – Personel Genel Müdürlüğü", "https://pgm.ktb.gov.tr/", "Kamu / personel genel müdürlüğü"),
        Source("Savunma Sanayii Başkanlığı – duyurular", "https://www.ssb.gov.tr/duyurular", "Kamu / savunma sanayii"),
        Source("Türkiye Turizm Tanıtım ve Geliştirme Ajansı – kariyer", "https://tga.gov.tr/kariyer", "Kamu bağlantılı / kurumsal kariyer"),
        Source("Sağlık Bakanlığı – personel duyuruları", "https://www.saglik.gov.tr/", "Kamu / bakanlık"),
        Source("Adalet Bakanlığı – personel duyuruları", "https://www.adalet.gov.tr/", "Kamu / bakanlık"),
        Source("Adalet Bakanlığı – Personel Genel Müdürlüğü / alım ilanları", "https://pgm.adalet.gov.tr/", "Kamu / 4/B sözleşmeli personel"),
        Source("Aile ve Sosyal Hizmetler Bakanlığı", "https://www.aile.gov.tr/", "Kamu / bakanlık"),
        Source("Millî Eğitim Bakanlığı – personel duyuruları", "https://www.meb.gov.tr/", "Kamu / bakanlık"),
        Source("Gençlik ve Spor Bakanlığı", "https://www.gsb.gov.tr/", "Kamu / bakanlık"),
        Source("Tarım ve Orman Bakanlığı", "https://www.tarimorman.gov.tr/", "Kamu / bakanlık"),
        Source("Ulaştırma ve Altyapı Bakanlığı", "https://www.uab.gov.tr/duyurular", "Kamu / bakanlık"),
        Source("Devlet Su İşleri Genel Müdürlüğü", "https://www.dsi.gov.tr/", "Kamu / genel müdürlük"),
        Source("Devlet Hava Meydanları İşletmesi", "https://www.dhmi.gov.tr/", "Kamu / KİT"),
        Source("Devlet Malzeme Ofisi", "https://www.dmo.gov.tr/", "Kamu / KİT"),
        Source("Devlet Arşivleri Başkanlığı", "https://www.devletarsivleri.gov.tr/", "Kamu / başkanlık"),
        Source("Darphane ve Damga Matbaası", "https://www.darphane.gov.tr/", "Kamu / KİT"),
        Source("Gelir İdaresi Başkanlığı", "https://www.gib.gov.tr/", "Kamu / başkanlık"),
        Source("Göç İdaresi Başkanlığı", "https://www.goc.gov.tr/", "Kamu / başkanlık"),
        Source("Sosyal Güvenlik Kurumu", "https://www.sgk.gov.tr/", "Kamu / başkanlık"),
        Source("AFAD", "https://www.afad.gov.tr/", "Kamu / başkanlık"),
        Source("Kıyı Emniyeti Genel Müdürlüğü", "https://www.kiyiemniyeti.gov.tr/", "Kamu / KİT"),
        Source("PTT – duyurular", "https://www.ptt.gov.tr/", "Kamu / KİT"),
        Source("İller Bankası", "https://www.ilbank.gov.tr/", "Kamu / KİT"),
        Source("KOSGEB", "https://www.kosgeb.gov.tr/", "Kamu / başkanlık"),
        Source("Kalkınma ajansları – resmî ilan keşfi", "https://www.sanayi.gov.tr/", "Kamu / bağlı kuruluş"),
        Source("Yerel Yönetimler Genel Müdürlüğü", "https://yerelyonetimler.csb.gov.tr/", "Belediye"),
        Source("Malatya Büyükşehir Belediyesi", "https://www.malatya.bel.tr/", "Belediye"),
        Source("Battalgazi Belediyesi", "https://www.battalgazi.bel.tr/", "Belediye"),
        Source("Yeşilyurt Belediyesi", "https://yesilyurt.bel.tr/", "Belediye"),
        Source("Malatya TSO – İŞKUR açık iş keşfi", "https://www.malatyatso.org.tr/iskur-ilanlari", "İŞKUR keşif · ikincil kaynak", false),
        Source("Malatya Merkez 1. OSB – personel duyuruları", "https://malorsa.org.tr/", "Malatya OSB", false),
        Source("Kariyer.net", "https://www.kariyer.net/is-ilanlari", "İlan platformu", false),
        Source("Eleman.net", "https://www.eleman.net/is-ilanlari", "İlan platformu", false),
        Source("SecretCV", "https://www.secretcv.com/", "İlan platformu", false),
        Source("Yenibiriş", "https://www.yenibiris.com/", "İlan platformu", false),
        Source("İşbul.net", "https://www.isbul.net/", "İlan platformu", false),
        Source("Manpower Türkiye", "https://www.manpower.com.tr/", "İşe alım platformu", false),
        Source("Jooble Türkiye", "https://tr.jooble.org/", "İlan platformu", false),
        Source("Koç Kariyerim", "https://www.koccareers.com/", "İşveren grubu"),
        Source("Sabancı Kariyer", "https://www.sabanci.com/en/career/", "İşveren grubu"),
        Source("Borusan Kariyer", "https://careers.borusan.com/", "İşveren grubu"),
        Source("Eczacıbaşı Kariyer", "https://careers.eczacibasi.com/", "İşveren grubu"),
        Source("Anadolu Kariyerim", "https://careers.anadolukariyerim.com/", "İşveren grubu"),
        Source("Çalık Holding Kariyer", "https://calik.com/kariyer", "İşveren grubu"),
        Source("Zorlu / Vestel Kariyer", "https://www.zorlu.com.tr/en/careers", "İşveren grubu"),
        Source("Migros Kariyer", "https://www.migroskurumsal.com/kariyer/simdi-basvurun/ilanlar", "Özel sektör"),
        Source("Coca-Cola İçecek Kariyer", "https://careerscci.com/?locale=tr_TR", "Özel sektör"),
        Source("Turkcell Kariyer", "https://kariyerim.turkcell.com.tr/kariyer-firsatlari", "Özel sektör"),
        Source("Vodafone Türkiye Kariyer", "https://jobs.vodafone.com/", "Özel sektör"),
        Source("Sütaş Açık Pozisyonları", "https://www.sutas.com.tr/acik-pozisyonlarimiz", "Özel sektör"),
        Source("Tırsan Kariyer", "https://tirsan.com.tr/ailemize-katilin-143-pg", "Özel sektör"),
        Source("ASELSAN Kariyer", "https://akariyer.aselsan.com/", "Özel sektör"),
        Source("MKE Kariyer – ilanlar", "https://kariyer.mke.gov.tr/ilanlar", "Kamu şirketi / kariyer"),
        Source("Eti Maden Duyurular", "https://www.etimaden.gov.tr/duyurular", "Kamu şirketi"),
        Source("TÜBİTAK Kariyer", "https://kariyer.tubitak.gov.tr/", "Kamu / teknik personel"),
        Source("TÜRKŞEKER Duyurular", "https://www.turkseker.gov.tr/?MenuID=52&ModulID=9", "Kamu şirketi"),
        Source("Şişecam Kariyer", "https://www.sisecam.com/tr/kariyer", "Özel sektör"),
        Source("Türk Telekom Kariyer", "https://www.turktelekomkariyer.com.tr/", "Özel sektör"),
        Source("TCDD", "https://www.tcdd.gov.tr/", "Kamu şirketi"),
        Source("TCDD Taşımacılık – işe alım duyuruları", "https://www.tcddtasimacilik.gov.tr/duyurular/", "Kamu şirketi"),
        Source("TEİAŞ Duyurular", "https://www.teias.gov.tr/duyurular", "Kamu şirketi"),
        Source("EÜAŞ Kariyer ve Staj", "https://www.euas.gov.tr/kariyer-ve-staj", "Kamu şirketi"),
        Source("TUSAŞ – Elektrik-Elektronik Bakım Teknisyeni", "https://kariyer.tusas.com/ilan-detay/elektrik-elektronik-bakim-teknisyeni", "Özel sektör / doğrudan ilan"),
        Source("TUSAŞ – Genel Başvuru Teknisyen", "https://kariyer.tusas.com/ilan-detay/genel-basvuru-teknisyen", "Özel sektör / genel başvuru"),
        Source("TUSAŞ Kariyer – tüm açık pozisyonlar", "https://kariyer.tusas.com/acik-pozisyonlarimiz", "Özel sektör"),
        Source("BOTAŞ Personel Alımı", "https://www.botas.gov.tr/Sayfa/personel-alimi/124", "Kamu şirketi"),
        Source("TÜPRAŞ Açık İlanlar", "https://tupras.gethirex.com/o/tupras/", "Özel sektör"),
        Source("ROKETSAN – Elektronik Üretim Teknisyeni", "https://kariyer.roketsan.com.tr/6ny5xckybt8n4jn8f4prqdsljx.job", "Özel sektör / doğrudan ilan"),
        Source("ROKETSAN Kariyer – tüm açık pozisyonlar", "https://kariyer.roketsan.com.tr/jobs", "Özel sektör"),
        Source("TEI Kariyer", "https://yetenek.tei.com.tr/jobs", "Özel sektör"),
        Source("HAVELSAN Kariyer", "https://www.havelsan.com/tr/kariyer", "Özel sektör"),
        Source("Baykar Kariyer", "https://kariyer.baykartech.com/tr/open-positions/", "Özel sektör"),
        Source("Türk Hava Yolları Kariyer", "https://careers.turkishairlines.com/", "Devlet ortaklı şirket / kariyer"),
        Source("Ford Otosan Kariyer", "https://www.fordotosan.com.tr/en/careers", "Özel sektör"),
        Source("Erdemir Kariyer", "https://erdemir.com.tr/en/career/career-opportunities", "Özel sektör"),
        Source("OYAK Kariyer", "https://www.oyak.com.tr/en/career", "Özel sektör"),
        Source("TPAO Duyurular", "https://www.tpao.gov.tr/duyurular", "Kamu şirketi"),
        Source("Türkiye Taşkömürü Kurumu (TTK) Duyurular", "https://www.taskomuru.gov.tr/duyuru/duyuru-list.php", "Kamu şirketi"),
        Source("Enerjisa Kariyer", "https://www.enerjisa.com.tr/tr/enerjisa-hakkinda/kariyer", "Özel sektör")
    )

    private val trustedDomains = listOf(
        "turkiye.gov.tr", "ozal.edu.tr", "inonu.edu.tr", "firat.edu.tr", "adiyaman.edu.tr",
        "cbiko.gov.tr", "kariyerkapisi.gov.tr", "osym.gov.tr", "sbb.gov.tr", "iskur.gov.tr", "mke.gov.tr", "etimaden.gov.tr", "tubitak.gov.tr", "turkseker.gov.tr", "sisecam.com", "turktelekomkariyer.com.tr", "ilan.gov.tr", "resmigazete.gov.tr",
        "csb.gov.tr", "ogm.gov.tr", "kgm.gov.tr", "ant.gov.tr", "gov.tr", "bel.tr", "malatya.bel.tr", "battalgazi.bel.tr", "yesilyurt.bel.tr", "aselsan.com", "tcdd.gov.tr", "tcddtasimacilik.gov.tr",
        "teias.gov.tr", "euas.gov.tr", "tusas.com", "botas.gov.tr", "tupras.com.tr", "tupras.gethirex.com", "tai.com.tr",
        "roketsan.com.tr", "tei.com.tr", "havelsan.com", "enerjisa.com.tr", "malatyatso.org.tr",
        "malorsa.org.tr", "kariyer.net", "eleman.net", "secretcv.com", "yenibiris.com",
        "pladis.wd3.myworkdayjobs.com", "kockariyerim.com", "koccareers.com", "sabanci.com",
        "borusan.com", "eczacibasi.com", "anadolukariyerim.com", "calik.com", "zorlu.com.tr", "vestelkariyer.com",
        "vestel.com.tr", "migroskurumsal.com", "careerscci.com", "turkcell.com.tr",
        "vodafone.com", "sutas.com.tr", "tirsan.com.tr"
    )

    /** Parse a URL host without Android framework classes so policy tests run on the JVM too. */
    private fun normalizedHost(url: String): String? {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) &&
            !uri.scheme.equals("http", ignoreCase = true)
        ) return null
        return uri.host?.lowercase(Locale.ROOT)?.removePrefix("www.")?.trimEnd('.')?.takeIf { it.isNotBlank() }
    }

    fun isTrustedUrl(url: String): Boolean {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = normalizedHost(url) ?: return false
        if (isUnverifiedUniversityHost(host)) return false
        return trustedDomains.any { host == it || host.endsWith(".$it") }
    }

    fun sourceName(url: String): String {
        val host = normalizedHost(url).orEmpty()
        if (host.isBlank()) return "Bilinmeyen kaynak"
        return sources.firstOrNull { source ->
            val sourceHost = normalizedHost(source.url).orEmpty()
            sourceHost.isNotBlank() &&
                (host == sourceHost || host.endsWith(".$sourceHost"))
        }?.name ?: host
    }

    private val secondarySourceHosts: Set<String> by lazy {
        sources.asSequence()
            .filterNot { it.official }
            .mapNotNull { normalizedHost(it.url) }
            .toSet()
    }

    fun isSecondary(url: String): Boolean {
        val host = normalizedHost(url) ?: return false
        // Cache the metadata-derived set; non-official sources never become alert-eligible by omission.
        return secondarySourceHosts.any { host == it || host.endsWith(".$it") }
    }

    /** Press/news sites are searchable for context, never treated as official employers. */
    fun isNewsDiscoverySource(url: String): Boolean {
        val host = normalizedHost(url).orEmpty()
        val newsDomains = listOf("memur365.com", "memurlar.net", "kamupersoneli.net", "iskamu.com")
        return newsDomains.any { host == it || host.endsWith(".$it") }
    }

    fun categoryFor(url: String): String {
        val host = runCatching { java.net.URI(url).host.orEmpty().lowercase(Locale.ROOT).removePrefix("www.") }
            .getOrDefault("")
        val defenceDomains = listOf("aselsan.com", "tusas.com", "roketsan.com.tr", "havelsan.com")
        val kitDomains = listOf(
            "mke.gov.tr", "tcdd.gov.tr", "tcddtasimacilik.gov.tr", "teias.gov.tr",
            "euas.gov.tr", "botas.gov.tr", "etimaden.gov.tr", "turkseker.gov.tr",
            "dhmi.gov.tr", "dmo.gov.tr", "ptt.gov.tr", "kiyiemniyeti.gov.tr", "ilbank.gov.tr"
        )
        fun inDomains(domains: List<String>) = domains.any { host == it || host.endsWith(".$it") }
        return when {
            isNewsDiscoverySource(url) -> "Haber / kamu personel gündemi · resmî ilan değil"
            isSecondary(url) && (host.contains("malatyatso") || host.contains("malorsa")) -> "Malatya / İŞKUR keşif kaynağı"
            isSecondary(url) -> "İlan platformu / ikincil keşif"
            host == "turkiye.gov.tr" || host.endsWith(".turkiye.gov.tr") -> "Kamu / e-Devlet hizmetleri"
            host == "osym.gov.tr" || host.endsWith(".osym.gov.tr") ->
                "Kamu / KPSS ve merkezi yerleştirme"
            host == "kariyerkapisi.gov.tr" || host.endsWith(".kariyerkapisi.gov.tr") ||
                host.endsWith(".cbiko.gov.tr") -> "Kamu / işe alım ve başvuru portalı"
            host == "kamuilan.sbb.gov.tr" -> "Kamu / resmî personel ilanı"
            host == "iskur.gov.tr" || host.endsWith(".iskur.gov.tr") -> "İŞKUR / açık iş ve program"
            isPublicUniversityHost(host) -> "Üniversite / kamu personel alımı"
            host.endsWith(".bel.tr") || host == "malatya.bel.tr" ||
                host.endsWith(".malatya.bel.tr") || host.endsWith(".battalgazi.bel.tr") ||
                host.endsWith(".yesilyurt.bel.tr") -> "Belediye / kamu"
            inDomains(defenceDomains) -> "Savunma sanayii / işveren kariyer portalı"
            inDomains(kitDomains) -> "Kamu şirketi / KİT kariyer portalı"
            host.endsWith(".gov.tr") -> "Kamu / resmî kurum"
            host.endsWith(".edu.tr") -> "Üniversite / statü doğrulanmalı"
            host.contains("tga.gov.tr") -> "Kamu bağlantılı kurum / kariyer"
            host.contains("tusas") || host.contains("roketsan") || host.contains("aselsan") ||
                host.contains("havelsan") || host.contains("tupras") || host.contains("vestel") ||
                host.contains("turkcell") || host.contains("vodafone") || host.contains("migros") ||
                host.contains("kockariyerim") || host.contains("koccareers") || host.contains("sabanci") ||
                host.contains("myworkdayjobs") || host.contains("borusan") ||
                host.contains("eczacibasi") || host.contains("anadolukariyerim") || host.contains("calik") ||
                host.contains("careerscci") || host.contains("sutas") || host.contains("tirsan") ->
                "İşveren kariyer portalı"
            else -> "Özel sektör / büyük şirket"
        }
    }


    /** Student internships and youth employment programmes are not civil-service appointments. */
    fun isStudentProgram(title: String, snippet: String, url: String = ""): Boolean {
        val text = (title + " " + snippet + " " + url).lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val studentTerms = listOf(
            "ulusal staj",
            "staj program",
            "stajyer",
            "staj basvur",
            "iskur genclik program",
            "genclik programi",
            "isgucu uyum program",
            "gelecegim meslekte",
            "student internship",
            "internship program"
        )
        return studentTerms.any(text::contains)
    }

    /**
     * Separates public recruitment, lottery rounds, KPSS placements and private employers.
     * Generic job boards are deliberately not guessed as public or private.
     */
    fun recruitmentGroup(title: String, snippet: String, url: String): String {
        val text = (title + " " + snippet).lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val host = normalizedHost(url).orEmpty()
        val defenceDomains = listOf("aselsan.com", "tusas.com", "roketsan.com.tr", "havelsan.com")
        val kitDomains = listOf(
            "mke.gov.tr", "tcdd.gov.tr", "tcddtasimacilik.gov.tr", "teias.gov.tr",
            "euas.gov.tr", "botas.gov.tr", "etimaden.gov.tr", "turkseker.gov.tr",
            "dhmi.gov.tr", "dmo.gov.tr", "ptt.gov.tr", "kiyiemniyeti.gov.tr", "ilbank.gov.tr"
        )
        fun inDomains(domains: List<String>) = domains.any { host == it || host.endsWith(".$it") }
        val isDefenceEmployer = inDomains(defenceDomains) ||
            Regex("""\b(?:aselsan|tusas|roketsan|havelsan)\b""").containsMatchIn(text)
        val isKitEmployer = inDomains(kitDomains) ||
            Regex("""\b(?:mke|tcdd|tcddtasimacilik|teias|euas|botas|ptt|dhmi|dmo|ilbank)\b""").containsMatchIn(text) ||
            listOf("eti maden", "turkseker", "kiyi emniyeti").any(text::contains)
        val kuraTerms = listOf(
            "noter kurasi", "kura cekimi", "kura cekilisi", "kura tarihi",
            "kuraya katilacak", "kura sonucu", "kura sonuclari",
            "asil ve yedek", "asil aday", "yedek aday", "kurada asil"
        )
        val noKpssTerms = listOf(
            "kpss siz", "kpss sarti aranmaz", "kpss sarti aranmamaktadir",
            "kpss puani aranmayacaktir", "kpss puani istenmez",
            "kpss puani bulunma sarti aranmaz"
        )
        val publicLinkedDomains = listOf("gov.tr", "bel.tr")
        val publicCategory = categoryFor(url).lowercase(Locale("tr", "TR"))
        val publicUniversityByName = listOf(
            "malatya turgut ozal universitesi",
            "inonu universitesi",
            "firat universitesi",
            "adiyaman universitesi"
        ).any(text::contains)
        val isUnverifiedUniversity = isUnverifiedUniversityHost(host) && !publicUniversityByName
        val namedPublicEmployer = listOf(
            "orman genel mudurlugu", "karayollari genel mudurlugu",
            "devlet su isleri", "devlet hava meydanlari", "enerji ve tabii kaynaklar",
            "turkiye elektrik iletim", "elektrik uretim", "tcdd", "ptt",
            "milli egitim bakanligi", "saglik bakanligi", "adalet bakanligi",
            "icisleri bakanligi", "belediyesi", "jandarma",
            "sahil guvenlik", "il ozel idaresi"
        ).any(text::contains)
        val publicLinked = publicLinkedDomains.any { host == it || host.endsWith(".$it") } ||
            publicCategory.contains("kamu") || publicCategory.contains("belediye") ||
            publicCategory.contains("resmi ilan") || host == "turkiye.gov.tr" ||
            host.endsWith(".turkiye.gov.tr") || namedPublicEmployer || publicUniversityByName

        // An internship or youth-program notice is not a staff appointment even when the
        // publishing institution is public. Keep it out of KPSS/kura/public-job buckets.
        if (isStudentProgram(title, snippet, url)) return "Öğrenci / staj / gençlik programı"

        // Defence-industry employers and KİT portals recruit as employers; their career
        // pages are not automatically ÖSYM central placement or ordinary civil-service posts.
        if (isDefenceEmployer) {
            return if (kuraTerms.any(text::contains)) "Kura duyurusu · şirket süreci doğrulanmalı"
            else "Savunma sanayii / şirket alımı"
        }
        if (isKitEmployer) {
            return if (kuraTerms.any(text::contains)) "Kura ile kamu alımı"
            else "KİT / kamu şirketi alımı · usul doğrulanmalı"
        }
        if (publicLinked && noKpssTerms.any(text::contains)) return "KPSS'siz kamu alımı"
        if (kuraTerms.any(text::contains)) {
            return if (publicLinked) "Kura ile kamu alımı"
            else "Kura duyurusu · statü doğrulanmalı"
        }
        val kpssRequirementTerms = listOf(
            "kpss sarti", "kpss puan", "kpss tercih",
            "kpss merkezi yerlestirme", "kpss yerles"
        )
        // A portal/domain alone does not prove that KPSS is required; only explicit text does.
        val hasKpssRequirement = kpssRequirementTerms.any(text::contains) ||
            Regex("""kpss p\d{1,2}""").containsMatchIn(text)
        if (hasKpssRequirement) {
            return if (publicLinked) "KPSS ile kamu alımı" else "KPSS / şartı doğrulanmalı"
        }
        if (isUnverifiedUniversity) return "Üniversite / statü doğrulanmalı"
        if (publicLinked) return "Kamu / kamu bağlantılı"
        if (isSecondary(url)) return "Platform / sektör doğrulanmalı"
        if (publicCategory.contains("özel sektör") ||
            publicCategory.contains("işveren") || publicCategory.contains("kariyer portalı")) {
            return "Özel sektör"
        }
        return "Diğer / doğrulanmalı"
    }

    fun isLikelyJobResult(title: String, snippet: String): Boolean {
        if (NewsFeedParser.isStaticInstitutionOrTable(title, snippet)) return false
        val leadNorm = CareerCategoryMapper.normalizeTurkish("$title ${NewsFeedParser.firstSentence(snippet)}")
        val leadIndicators = listOf(
            "personel", "isci", "alim", "alimi", "ilan", "ilani", "ilanlari",
            "kadro", "basvuru", "pozisyon", "sinav", "memur", "teknisyen",
            "tekniker", "muhendis", "kura", "noter", "evrak", "nihai liste",
            "yerlestirme", "staj", "stajyer", "genclik programi", "isgucu uyum",
            "sozlesmeli", "job", "vacancy"
        )
        val hasLeadWord = leadIndicators.any { term ->
            Regex("(?<![a-z0-9])${Regex.escape(term)}(?![a-z0-9])").containsMatchIn(leadNorm) ||
                (term.length >= 5 && term in leadNorm)
        }
        if (!hasLeadWord) return false
        val text = (title + " " + snippet).lowercase(Locale("tr", "TR"))
        val indicators = listOf(
            "personel al", "işçi al", "is ilan", "iş ilan", "ilanı", "ilanlari", "ilanları",
            "açık pozisyon", "acik pozisyon", "başvuru", "basvuru", "son başvuru",
            "son basvuru", "teknisyen", "tekniker", "memur", "işkur", "iskur",
            "kpss", "üretim", "uretim", "bakım", "bakim", "elektrik", "pano",
            "operatör", "operator", "depo", "satış", "satis", "kasiyer", "şoför", "sofor",
            "kura", "noter", "asıl aday", "asil aday", "yedek aday", "evrak teslim",
            "evrak kontrol", "sınav tarihi", "sinav tarihi", "sınav sonucu", "sinav sonucu",
            "nihai liste", "yerleştirme sonucu", "yerlestirme sonucu", "kuraya katılacak",
            "staj", "stajyer", "gençlik programı", "genclik programi", "işgücü uyum", "isgucu uyum"
        )
        return indicators.any(text::contains)
    }
}

enum class EligibilityVerdict(val label: String) {
    ELIGIBLE("Uygun"),
    PARTIAL("Kısmen uygun"),
    NOT_ELIGIBLE("Uygun değil"),
    UNVERIFIED("Doğrulanamadı")
}

enum class CriterionState(val label: String) {
    MET("Karşılanıyor"),
    PARTIAL("Doğrulanmalı"),
    NOT_MET("Karşılanmıyor"),
    UNKNOWN("Belirsiz")
}

data class EligibilityCriterionResult(
    val key: String,
    val label: String,
    val state: CriterionState,
    val detail: String
)

data class EligibilityProfile(
    val educationLevel: String = "ortaogretim",
    val isAssociateGraduated: Boolean = false,
    val majorKeywords: Set<String> = emptySet(),
    val kpssScoreType: String = "P94",
    val kpssScore: Double? = null,
    val licenses: Set<String> = emptySet(),
    val certificates: Set<String> = emptySet(),
    val confirmedQualificationCodes: Set<Int> = emptySet()
)

data class EligibilityReport(
    val verdict: EligibilityVerdict,
    val summary: String,
    val criteria: List<EligibilityCriterionResult>
)

object CareerEligibility {
    private const val MAX_ELIGIBILITY_CHARS = 20_000
    const val QUALIFICATION_CODE_ELECTRIC_ELECTRONICS = 2023
    const val QUALIFICATION_CODE_RAIL_SYSTEMS = 2086
    const val QUALIFICATION_CODE_ANY_HIGH_SCHOOL = 2001
    const val QUALIFICATION_CODE_ELECTRIC_ASSOCIATE = 3290

    private val bracketPlaceholderRegex = Regex("""\[[^\]]+\]""")
    private val p3Regex = Regex("""\bp\s*3\b""")
    private val p93Regex = Regex("""\bp\s*93\b""")
    private val p94Regex = Regex("""\bp\s*94\b""")
    private val scoreCvRegex = Regex("""(?:kpss\s*)?(?:p\s*94|p\s*93|p\s*3)\s*[:\-]?\s*(\d{2}(?:[.,]\d+)?)""")
    private val deptSplitRegex = Regex("""[\s,;/\-]+""")
    private val licenseClassRegex = Regex("""\b([abcde]|a1|a2|b1|be|ce|de)\s*sinifi\s*(?:ehliyet|surucu)""")
    private val licensePrefixRegex = Regex("""(?:ehliyet|surucu belgesi)\s*[:\-]?\s*([abcde]|a1|a2|b1|be|ce|de)\b""")
    private val apostropheHyphenRegex = Regex("""['’\-]""")
    private val whitespaceRegex = Regex("""\s+""")
    private val minScoreRegex = Regex(
        """(?:en az|asgari|taban|en dusuk|min(?:imum)?)\s*(?:kpss\s*)?(?:p\s*(?:94|93|3)\s*)?(?:puan(?:i)?\s*)?(\d{2,3}(?:[.,]\d+)?)\s*puan?"""
    )
    private val minP94ScoreRegex = Regex(
        """(?:en az|asgari|taban|en dusuk|min(?:imum)?)\s*(?:kpss\s*)?(?:p\s*94\s*)?(?:puan(?:i)?\s*)?(\d{2,3}(?:[.,]\d+)?)\s*puan?"""
    )
    private val genericMajorWords = setOf(
        "teknolojisi", "teknolojileri", "bolumu", "program", "programi", "meslek", "yuksekokulu",
        "teknik", "sistemleri", "sistemler", "alani", "anadolu", "lisesi", "universitesi"
    )
    private val qualCodeRegex = Regex("""(?<!\d)(2001|2023|2086|3290)(?!\d)""")
    private val nonAlnumSpaceRegex = Regex("""[^a-z0-9 ]""")

    private fun normalize(value: String): String {
        val bounded = if (value.length > MAX_ELIGIBILITY_CHARS) value.take(MAX_ELIGIBILITY_CHARS) else value
        return bounded.lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
    }

    private fun hasExplicitAssociateRequirement(text: String): Boolean {
        val phrases = listOf(
            "on lisans mezunu olmak", "onlisans mezunu olmak", "myo mezunu olmak",
            "on lisans programindan mezun", "onlisans programindan mezun",
            "iki yillik yuksekogretim mezunu", "mezuniyet sarti: on lisans",
            "elektrik programi mezunu olmak"
        )
        return phrases.any(text::contains)
    }

    fun profileFromCvAndPrefs(
        cvText: String,
        prefs: android.content.SharedPreferences? = null
    ): EligibilityProfile {
        val boundedCv = if (cvText.length > MAX_ELIGIBILITY_CHARS) cvText.take(MAX_ELIGIBILITY_CHARS) else cvText
        val cleaned = boundedCv.replace(bracketPlaceholderRegex, " ")
        val norm = normalize(cleaned)
        val prefEdu = prefs?.getString(CareerDashboardEngine.PREF_PROFILE_EDUCATION, "").orEmpty().trim()
        val prefDept = prefs?.getString(CareerDashboardEngine.PREF_PROFILE_DEPARTMENT, "").orEmpty().trim()
        val prefScore = prefs?.getString(CareerDashboardEngine.PREF_PROFILE_KPSS_SCORE, "").orEmpty()
            .trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 40.0..100.0 }

        val hasBachelorGrad = prefEdu == "lisans" || prefEdu == "yuksek_lisans" ||
            listOf("lisans mezunu", "fakulte mezunu", "muhendislik mezunu").any(norm::contains)
        val isAssocGrad = prefEdu == "onlisans" ||
            (prefs?.getBoolean("career_associate_graduated", false) == true) ||
            listOf("on lisans mezunu", "onlisans mezunu", "myo mezunu").any(norm::contains)
        val eduLevel = when {
            prefEdu == "yuksek_lisans" || prefEdu == "lisans" -> "lisans"
            prefEdu == "onlisans" -> "onlisans"
            prefEdu == "ortaogretim" -> "ortaogretim"
            hasBachelorGrad -> "lisans"
            isAssocGrad -> "onlisans"
            else -> "ortaogretim"
        }
        val kpssType = when {
            eduLevel == "lisans" || (p3Regex.containsMatchIn(norm) && hasBachelorGrad) -> "P3"
            eduLevel == "onlisans" || (p93Regex.containsMatchIn(norm) && isAssocGrad) -> "P93"
            else -> "P94"
        }
        val scoreMatch = prefScore ?: scoreCvRegex
            .find(norm)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
            ?.takeIf { it in 40.0..100.0 }

        val knownMajors = buildSet {
            listOf(
                "elektrik", "elektronik", "pano", "otomasyon", "bakim",
                "mekanik", "makine", "bilgisayar", "endustri", "rayli sistem"
            ).filter(norm::contains).forEach(::add)
            if (prefDept.isNotBlank()) {
                normalize(prefDept).split(deptSplitRegex)
                    .map { it.trim() }
                    .filter { it.length >= 3 }
                    .forEach(::add)
            }
        }

        val licenses = buildSet {
            licenseClassRegex.findAll(norm)
                .forEach { add(it.groupValues[1].uppercase(Locale.ROOT)) }
            licensePrefixRegex.findAll(norm)
                .forEach { add(it.groupValues[1].uppercase(Locale.ROOT)) }
        }

        val certificates = buildSet {
            listOf("myk", "ustalik", "kalfalik", "ekat", "src", "psikoteknik", "hijyen", "forklift", "is guvenligi")
                .forEach { cert -> if (norm.contains(cert)) add(cert) }
        }

        val confirmedCodes = if (eduLevel == "ortaogretim" || isAssocGrad || hasBachelorGrad) {
            setOf(QUALIFICATION_CODE_ANY_HIGH_SCHOOL)
        } else emptySet()

        return EligibilityProfile(
            educationLevel = eduLevel,
            isAssociateGraduated = isAssocGrad,
            majorKeywords = knownMajors,
            kpssScoreType = kpssType,
            kpssScore = scoreMatch,
            licenses = licenses,
            certificates = certificates,
            confirmedQualificationCodes = confirmedCodes
        )
    }

    fun evaluateDetailed(
        title: String,
        snippet: String,
        url: String = "",
        profile: EligibilityProfile = EligibilityProfile()
    ): EligibilityReport {
        val text = normalize("$title $snippet $url")

        // 1. KPSS puanı / türü
        val requiresKpss = text.contains("kpss")
        val textNoPunct = text.replace(apostropheHyphenRegex, " ").replace(whitespaceRegex, " ")
        val noKpssExplicit = listOf(
            "kpss siz", "kpsssiz", "kpss sarti aranmaz", "kpss sarti olmadan", "kpss puani aranmayacaktir", "kpss istenmez"
        ).any(textNoPunct::contains)
        val p3 = p3Regex.containsMatchIn(text)
        val p93 = p93Regex.containsMatchIn(text)
        val p94 = p94Regex.containsMatchIn(text)
        val minScore = minScoreRegex.find(text)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()

        val kpssCriterion = when {
            noKpssExplicit -> EligibilityCriterionResult(
                "kpss", "KPSS Puanı / Türü", CriterionState.MET,
                "KPSS şartı aranmıyor."
            )
            requiresKpss && (p3 || p93) && !p94 && profile.kpssScoreType == "P94" -> EligibilityCriterionResult(
                "kpss", "KPSS Puanı / Türü", CriterionState.NOT_MET,
                "İlan ${if (p3) "P3" else "P93"} istiyor; mevcut profil puan türü (${profile.kpssScoreType}) uyuşmuyor."
            )
            requiresKpss && (p94 || p93 || p3) -> {
                val reqType = when {
                    p94 && profile.kpssScoreType == "P94" -> "P94"
                    p93 && profile.kpssScoreType == "P93" -> "P93"
                    p3 && profile.kpssScoreType == "P3" -> "P3"
                    p94 -> "P94"
                    p93 -> "P93"
                    else -> "P3"
                }
                if (reqType != profile.kpssScoreType && profile.educationLevel == "ortaogretim") {
                    EligibilityCriterionResult(
                        "kpss", "KPSS Puanı / Türü", CriterionState.NOT_MET,
                        "İlan $reqType puanı istiyor; profil ${profile.kpssScoreType}."
                    )
                } else if (minScore != null) {
                    val userScore = profile.kpssScore
                    when {
                        userScore == null -> EligibilityCriterionResult(
                            "kpss", "KPSS Puanı / Türü", CriterionState.PARTIAL,
                            "İlan $reqType için en az $minScore puan istiyor; CV'deki KPSS puanın doğrulanmalı."
                        )
                        userScore >= minScore -> EligibilityCriterionResult(
                            "kpss", "KPSS Puanı / Türü", CriterionState.MET,
                            "$reqType puanın ($userScore) ilanın $minScore asgari puan şartını karşılıyor."
                        )
                        else -> EligibilityCriterionResult(
                            "kpss", "KPSS Puanı / Türü", CriterionState.NOT_MET,
                            "İlan $reqType en az $minScore puan istiyor; kayıtlı puan ($userScore) altında kalıyor."
                        )
                    }
                } else {
                    EligibilityCriterionResult(
                        "kpss", "KPSS Puanı / Türü", CriterionState.MET,
                        "İlan $reqType ile uyumlu görünüyor; kesin puan sıralamasını kılavuzda kontrol et."
                    )
                }
            }
            requiresKpss -> EligibilityCriterionResult(
                "kpss", "KPSS Puanı / Türü", CriterionState.PARTIAL,
                "KPSS ifadesi geçiyor ancak puan türü ve alt sınır metinde net değil."
            )
            else -> EligibilityCriterionResult(
                "kpss", "KPSS Puanı / Türü", CriterionState.UNKNOWN,
                "İlan metninde KPSS şartı belirtilmemiş."
            )
        }

        // 2. Öğrenim düzeyi
        val isStudentProg = CareerSourceCatalog.isStudentProgram(title, snippet, url)
        val reqBachelor = !text.contains("on lisans") && !text.contains("onlisans") &&
            (text.contains("lisans mezunu") || text.contains("lisans diplom") || text.contains("fakulte mezunu"))
        val reqAssociate = hasExplicitAssociateRequirement(text) ||
            (p93 && !p94 && text.contains("on lisans"))
        val reqSecondary = text.contains("ortaogretim") || text.contains("orta ogretim") ||
            text.contains("lise mezunu") || text.contains("lise ve dengi") || p94
        val eduCriterion = when {
            isStudentProg -> EligibilityCriterionResult(
                "education", "Öğrenim Düzeyi", CriterionState.PARTIAL,
                "Öğrenci / staj programı; aktif öğrencilik şartını portalda doğrula."
            )
            reqBachelor && profile.educationLevel != "lisans" -> EligibilityCriterionResult(
                "education", "Öğrenim Düzeyi", CriterionState.NOT_MET,
                "İlan lisans mezuniyeti gerektiriyor."
            )
            reqAssociate && !profile.isAssociateGraduated && profile.educationLevel != "lisans" -> EligibilityCriterionResult(
                "education", "Öğrenim Düzeyi", CriterionState.NOT_MET,
                "İlan ön lisans mezuniyeti istiyor; ön lisans mezuniyeti henüz işaretli değil."
            )
            reqAssociate && profile.isAssociateGraduated -> EligibilityCriterionResult(
                "education", "Öğrenim Düzeyi", CriterionState.MET,
                "Ön lisans öğrenim şartı karşılanıyor."
            )
            reqSecondary -> EligibilityCriterionResult(
                "education", "Öğrenim Düzeyi", CriterionState.MET,
                "Ortaöğretim / lise düzeyi şartı profille uyumlu."
            )
            else -> EligibilityCriterionResult(
                "education", "Öğrenim Düzeyi", CriterionState.UNKNOWN,
                "Öğrenim düzeyi özet metinde açıkça belirtilmemiş."
            )
        }

        // 3. Mezuniyet / bölüm
        val explicitNonElectricalMajors = listOf(
            "hemsirelik", "ebelik", "tip fakultesi", "dis hekimligi", "veterinerlik",
            "hukuk fakultesi", "eczacilik", "mimarlik", "muhasebe ve finans", "insaat muhendisligi"
        ).filter(text::contains)
        val technicalMajorsInListing = listOf(
            "elektrik", "elektronik", "pano", "otomasyon", "bakim", "teknisyen", "tekniker"
        ).filter(text::contains)
        // Elektrik dışındaki meslekler: profildeki bölüm sözcükleri de ilanda aranır.
        val profileMajorsInListing = profile.majorKeywords.filter { it.length >= 4 && it !in genericMajorWords && text.contains(it) }
        val matchedMajors = (technicalMajorsInListing.filter { kw ->
            kw in profile.majorKeywords || (kw in listOf("teknisyen", "tekniker") && "elektrik" in profile.majorKeywords)
        } + profileMajorsInListing).distinct()
        val majorCriterion = when {
            explicitNonElectricalMajors.isNotEmpty() && profile.majorKeywords.none { mk ->
                explicitNonElectricalMajors.any { it.contains(mk) }
            } -> EligibilityCriterionResult(
                "major", "Mezuniyet / Bölüm", CriterionState.NOT_MET,
                "İlan farklı bir bölüm (${explicitNonElectricalMajors.first()}) istiyor."
            )
            matchedMajors.isNotEmpty() -> EligibilityCriterionResult(
                "major", "Mezuniyet / Bölüm", CriterionState.MET,
                "Profil alanıyla (${matchedMajors.distinct().joinToString(", ")}) örtüşüyor."
            )
            technicalMajorsInListing.isNotEmpty() -> EligibilityCriterionResult(
                "major", "Mezuniyet / Bölüm", CriterionState.PARTIAL,
                "İlanda teknik/bölüm ifadesi var; diploma dalını tam metinle karşılaştır."
            )
            else -> EligibilityCriterionResult(
                "major", "Mezuniyet / Bölüm", CriterionState.UNKNOWN,
                "Özel mezuniyet veya bölüm adı ilanda belirtilmemiş."
            )
        }

        // 4. Nitelik kodu
        val hasCodeContext = listOf("nitelik kod", "ozel sart kod", "aranan nitelik kod").any(text::contains)
        val codes = if (hasCodeContext) extractQualificationCodes(text) else emptySet()
        val codeCriterion = when {
            codes.isEmpty() -> EligibilityCriterionResult(
                "qualification_code", "Nitelik Kodu", CriterionState.UNKNOWN,
                "İlanda açık nitelik kodu (2001/2023/2086/3290) belirtilmemiş."
            )
            QUALIFICATION_CODE_ELECTRIC_ASSOCIATE in codes &&
                !profile.isAssociateGraduated &&
                QUALIFICATION_CODE_ELECTRIC_ASSOCIATE !in profile.confirmedQualificationCodes -> EligibilityCriterionResult(
                "qualification_code", "Nitelik Kodu", CriterionState.NOT_MET,
                "3290 kodu ön lisans Elektrik/Elektrik Teknolojisi mezuniyeti ister."
            )
            codes.all { it in profile.confirmedQualificationCodes } -> EligibilityCriterionResult(
                "qualification_code", "Nitelik Kodu", CriterionState.MET,
                "Belirtilen nitelik kodları (${codes.joinToString(", ")}) onaylı kodlarla uyumlu."
            )
            else -> EligibilityCriterionResult(
                "qualification_code", "Nitelik Kodu", CriterionState.PARTIAL,
                "Kodlar (${codes.joinToString(", ")}) ÖSYM kılavuzundaki dal şartıyla doğrulanmalı."
            )
        }

        // 5. Ehliyet
        val classMatches = licenseClassRegex
            .findAll(text).map { it.groupValues[1].uppercase(Locale.ROOT) }.toSet()
        val mentionsLicense = classMatches.isNotEmpty() || text.contains("ehliyet") || text.contains("surucu belgesi")
        val licenseCriterion = when {
            !mentionsLicense -> EligibilityCriterionResult(
                "license", "Ehliyet", CriterionState.UNKNOWN,
                "İlan özetinde ehliyet şartı belirtilmemiş."
            )
            classMatches.isNotEmpty() -> {
                if (profile.licenses.isEmpty()) {
                    EligibilityCriterionResult(
                        "license", "Ehliyet", CriterionState.PARTIAL,
                        "İlan ${classMatches.joinToString("/")} sınıfı ehliyet istiyor; CV'de ehliyet sınıfın kayıtlı değil."
                    )
                } else if (classMatches.any { it in profile.licenses }) {
                    EligibilityCriterionResult(
                        "license", "Ehliyet", CriterionState.MET,
                        "İstenen ehliyet sınıfı (${classMatches.joinToString("/")}) profilinle uyumlu."
                    )
                } else {
                    EligibilityCriterionResult(
                        "license", "Ehliyet", CriterionState.NOT_MET,
                        "İlan ${classMatches.joinToString("/")} sınıfı istiyor; profilde ${profile.licenses.joinToString(", ")} görünüyor."
                    )
                }
            }
            profile.licenses.isNotEmpty() -> EligibilityCriterionResult(
                "license", "Ehliyet", CriterionState.MET,
                "Sürücü belgesi şartı mevcut ehliyetinle (${profile.licenses.joinToString(", ")}) karşılanıyor."
            )
            else -> EligibilityCriterionResult(
                "license", "Ehliyet", CriterionState.PARTIAL,
                "İlanda ehliyet şartı geçiyor; CV'de ehliyet bilgin doğrulanmalı."
            )
        }

        // 6. Sertifika
        val certKeywordsInListing = listOf(
            "myk", "ustalik", "kalfalik", "ekat", "src", "psikoteknik", "hijyen", "forklift", "is guvenligi"
        ).filter(text::contains)
        val mentionsGenericCert = text.contains("sertifika") || text.contains("mesleki yeterlilik")
        val certCriterion = when {
            certKeywordsInListing.isEmpty() && !mentionsGenericCert -> EligibilityCriterionResult(
                "certificate", "Sertifika", CriterionState.UNKNOWN,
                "İlan özetinde özel sertifika şartı belirtilmemiş."
            )
            certKeywordsInListing.isNotEmpty() -> {
                val missing = certKeywordsInListing.filter { it !in profile.certificates }
                if (missing.isEmpty()) {
                    EligibilityCriterionResult(
                        "certificate", "Sertifika", CriterionState.MET,
                        "İstenen belgeler (${certKeywordsInListing.joinToString(", ")}) CV'de görünüyor."
                    )
                } else {
                    EligibilityCriterionResult(
                        "certificate", "Sertifika", CriterionState.PARTIAL,
                        "İlan ${certKeywordsInListing.joinToString(", ").uppercase(Locale.ROOT)} belgesi/sertifikası istiyor; CV'de doğrulanmalı."
                    )
                }
            }
            profile.certificates.isNotEmpty() -> EligibilityCriterionResult(
                "certificate", "Sertifika", CriterionState.PARTIAL,
                "İlanda sertifika şartı geçiyor; istenen belgenin türünü tam metinde doğrula."
            )
            else -> EligibilityCriterionResult(
                "certificate", "Sertifika", CriterionState.PARTIAL,
                "İlanda sertifika / belge şartı geçiyor; CV'de kayıtlı sertifika bulunamadı."
            )
        }

        val criteria = listOf(
            kpssCriterion,
            eduCriterion,
            majorCriterion,
            codeCriterion,
            licenseCriterion,
            certCriterion
        )

        val verdict = when {
            criteria.any { it.state == CriterionState.NOT_MET } -> EligibilityVerdict.NOT_ELIGIBLE
            criteria.any { it.state == CriterionState.PARTIAL } -> EligibilityVerdict.PARTIAL
            criteria.count { it.state == CriterionState.MET } >= 2 -> EligibilityVerdict.ELIGIBLE
            criteria.any { it.state == CriterionState.MET } -> EligibilityVerdict.PARTIAL
            else -> EligibilityVerdict.UNVERIFIED
        }

        val metCount = criteria.count { it.state == CriterionState.MET }
        val notMetCount = criteria.count { it.state == CriterionState.NOT_MET }
        val partialCount = criteria.count { it.state == CriterionState.PARTIAL }
        val summary = when (verdict) {
            EligibilityVerdict.ELIGIBLE -> "Uygun · $metCount şart karşılanıyor, çelişen zorunlu şart görülmedi."
            EligibilityVerdict.PARTIAL -> "Kısmen uygun · $metCount uyumlu, $partialCount şart kaynakta doğrulanmalı."
            EligibilityVerdict.NOT_ELIGIBLE -> "Uygun değil · $notMetCount zorunlu şart profille uyuşmuyor."
            EligibilityVerdict.UNVERIFIED -> "Uygunluk: Doğrulanamadı · Özet metin kesin şart kontrolü için yeterli değil."
        }
        return EligibilityReport(verdict, summary, criteria)
    }

    fun assess(
        title: String,
        snippet: String,
        url: String = "",
        isAssociateDegreeGraduate: Boolean = false
    ): String {
        val text = normalize("$title $snippet $url")

        val hasCodeContext = listOf("nitelik kod", "ozel sart kod", "aranan nitelik kod").any(text::contains)
        val codes = if (hasCodeContext) extractQualificationCodes(text) else emptySet()
        // A code can describe a required diploma field; it cannot prove the candidate's own field.
        // Keep the requirement visible until the diploma's exact field/branch has been confirmed.
        val qualificationNote = codes.takeIf { it.isNotEmpty() }
            ?.let { assessQualificationCodes(it, isAssociateDegreeGraduate) }

        val requiresKpss = text.contains("kpss")
        val p3 = p3Regex.containsMatchIn(text)
        val p93 = p93Regex.containsMatchIn(text)
        val p94 = p94Regex.containsMatchIn(text)
        if (requiresKpss && (p3 || p93) && !p94) {
            return "PUAN TÜRÜ UYUŞMUYOR · İlan P3/P93 istiyor; ortaöğretim P94 puanın bu puan türlerinin yerine geçmez."
        }

        if (CareerSourceCatalog.isStudentProgram(title, snippet, url)) {
            return "ÖĞRENCİ / STAJ PROGRAMI · Bu bir memur/işçi kadrosu değildir. Aktif öğrenci kaydı, öğrenim düzeyi, bölüm ve programın diğer kabul şartlarını resmî portalda doğrula."
        }

        if (QUALIFICATION_CODE_ELECTRIC_ASSOCIATE in codes && !isAssociateDegreeGraduate) {
            return "MEZUNİYET SONRASI · 3290 kodu Elektrik veya Elektrik Teknolojisi ön lisans programından mezuniyet ister. Ön lisans mezuniyetin yoksa bu şartı karşılamazsın."
        }

        if (hasExplicitAssociateRequirement(text)) {
            return "MEZUNİYET SONRASI · İlan ön lisans mezuniyeti istiyor. Henüz ön lisans mezunu değilsen bu şartı karşılamazsın."
        }

        if (requiresKpss) {
            val minScore = minP94ScoreRegex.find(text)?.groupValues?.getOrNull(1)?.replace(',', '.')?.toDoubleOrNull()
            if (p94 || text.contains("ortaogretim") || text.contains("orta ogretim")) {
                val base = if (minScore == null) {
                    "P94 İLE TERCİH DEĞERLENDİRMESİ · İlan ortaöğretim KPSS/P94 ifadesi içeriyor. Kullanıcı puanı uygulamada doğrulanmadığı için puan sıralaması veya yerleşme ihtimali hesaplanmadı; nitelik kodları ve diğer şartlar ayrıca kontrol edilmeli."
                } else {
                    "P94 PUAN ŞARTI VAR · İlanda açıkça en az $minScore puan şartı yazıyor. Kullanıcı KPSS puanı uygulama profilinde doğrulanmadığı için bu şartın karşılanıp karşılanmadığı belirlenemiyor; kendi sonuç belgenle karşılaştır."
                }
                return if (qualificationNote == null) base else "$base $qualificationNote"
            }
            return "KPSS ŞARTI BELİRSİZ · Puan türü ve varsa alt sınır ilanın tam metninden doğrulanmalı; uygunluk kesinleştirilmedi."
        }

        if (qualificationNote != null) return qualificationNote
        if (listOf("elektrik", "pano", "kablolama", "bakim", "teknisyen", "teknik lise")
                .any(text::contains)) {
            return "TEKNİK ALAN İFADESİ VAR · İlan başlık/özetinde elektrik veya teknik görev geçiyor. Diploma alanı/dalı, istenen öğrenim düzeyi, deneyim, vardiya, ehliyet ve sertifika şartlarını tam metinden karşılaştır."
        }
        return "ŞARTLARI DOĞRULA · Başlık/özet tek başına yeterli değil; eğitim, şehir, deneyim ve son başvuru tarihi kaynak sayfasında kontrol edilmeli."
    }

    fun assessQualificationCodes(
        codes: Set<Int>,
        isAssociateDegreeGraduate: Boolean = false
    ): String {
        val notes = mutableListOf<String>()
        if (QUALIFICATION_CODE_ELECTRIC_ASSOCIATE in codes) {
            notes += "3290 kodu Elektrik veya Elektrik Teknolojisi ön lisans programından mezuniyet ister; diploma program adını resmî nitelik koduyla karşılaştır."
        }
        if (QUALIFICATION_CODE_ELECTRIC_ELECTRONICS in codes) {
            notes += "2023 kodu için ÖSYM kılavuzunda yazan ortaöğretim alan/dal şartını lise diplomanla karşılaştır. Uygulama senin alanını doğrulamadı."
        }
        if (QUALIFICATION_CODE_RAIL_SYSTEMS in codes) {
            notes += "2086 kodunun güncel kılavuzdaki tanımını ve istediği alan/dalı ayrıca kontrol et; uygulama bu kodu otomatik ret sebebi saymaz."
        }
        if (QUALIFICATION_CODE_ANY_HIGH_SCHOOL in codes) {
            notes += "2001 kodu herhangi bir ortaöğretim alanından mezuniyet şartını ifade eder; mezuniyet belgen ve ilandaki diğer özel şartlar yine kontrol edilmeli."
        }
        return if (notes.isEmpty()) {
            "NİTELİK KODLARI KONTROL EDİLMELİ · Kodların tamamını güncel ÖSYM kılavuzundaki açıklamalarla ve diploma bilgilerinle karşılaştır."
        } else {
            val prefix = if (QUALIFICATION_CODE_ELECTRIC_ASSOCIATE in codes && !isAssociateDegreeGraduate) {
                "MEZUNİYET SONRASI · "
            } else {
                "NİTELİK KODU KONTROLÜ · "
            }
            prefix + notes.joinToString(" ")
        }
    }

    fun extractQualificationCodes(text: String): Set<Int> =
        qualCodeRegex.findAll(text).map { it.value.toInt() }.toSet()

    fun normalizeForFingerprint(value: String): String = normalize(value)
        .replace(nonAlnumSpaceRegex, " ")
        .replace(whitespaceRegex, " ")
        .trim()

    fun profileMatchScore(
        title: String,
        snippet: String,
        role: String,
        city: String,
        eligibility: String,
        profile: EligibilityProfile? = null,
        report: EligibilityReport? = null,
        targetMode: CareerTargetMode = CareerTargetMode.PROFILE
    ): Int {
        val text = normalize("$title $snippet")
        val roleTerms = role.split(',', ';', '/', '|')
            .map { normalize(it.trim()) }
            .filter { it.length >= 3 }
            .distinct()
        val roleMatches = roleTerms.count { phrase ->
            phrase in text || phrase.split(" ").any { it.length >= 4 && it in text }
        }.coerceAtMost(4)
        var score = roleMatches * 14

        val localities = city.split(',', ';')
            .map { normalize(it.trim()) }
            .filter { it.length >= 3 && !it.contains("servis") && !it.contains("konaklama") && it != "turkiye geneli" && it != "turkiye" }
        when {
            localities.any(text::contains) -> score += 22
            city.lowercase(Locale("tr", "TR")).contains("türkiye") ||
                text.contains("turkiye geneli") ||
                text.contains("81 il") -> score += 6
        }

        val majorKeywords = profile?.majorKeywords.orEmpty()
            .map(::normalize)
            .filter { it.length >= 3 }
            .ifEmpty {
                listOf("elektrik", "pano", "kablolama", "bakim", "teknisyen", "tekniker", "otomasyon")
            }
        val majorMatches = majorKeywords.count { it in text }.coerceAtMost(3)
        score += majorMatches * 6

        if (profile != null) {
            when (profile.educationLevel.lowercase(Locale("tr", "TR"))) {
                "ortaogretim", "lise" -> {
                    if (text.contains("ortaogretim") || text.contains("lise")) score += 10
                    if (text.contains("p94")) score += 12
                }
                "onlisans", "önlisans" -> {
                    if (text.contains("onlisans") || text.contains("on lisans")) score += 10
                    if (text.contains("p93")) score += 12
                }
                "lisans" -> {
                    if (text.contains("lisans") && !text.contains("on lisans") && !text.contains("onlisans")) score += 10
                    if (text.contains("p3")) score += 12
                }
                else -> {
                    if (text.contains("kpss")) score += 6
                }
            }
            if (text.contains("kpss siz") || text.contains("kpss sarti aranmaz") || text.contains("kura")) {
                score += 8
            }
        } else {
            if (text.contains("kpss") && (text.contains("p94") || text.contains("ortaogretim"))) score += 12
        }

        if (report != null) {
            val metCount = report.criteria.count { it.state == CriterionState.MET }.coerceAtMost(3)
            val partialCount = report.criteria.count { it.state == CriterionState.PARTIAL }.coerceAtMost(2)
            val notMetCount = report.criteria.count { it.state == CriterionState.NOT_MET }
            score += metCount * 8 + partialCount * 2 - notMetCount * 22
        }

        when (targetMode) {
            CareerTargetMode.KPSS -> if (text.contains("kpss") || p3Regex.containsMatchIn(text) || p93Regex.containsMatchIn(text) || p94Regex.containsMatchIn(text)) score += 10
            CareerTargetMode.EKPSS -> if (text.contains("ekpss") || text.contains("engelli")) score += 18
            CareerTargetMode.ACADEMIC -> if (text.contains("akademik") || text.contains("ogretim gorevlisi") || text.contains("arastirma gorevlisi") || text.contains("ales")) score += 18
            CareerTargetMode.PROFILE -> Unit
        }

        if (eligibility.startsWith("PUAN TÜRÜ UYUŞMUYOR") ||
            eligibility.startsWith("PUAN ŞARTI UYUŞMUYOR") ||
            eligibility.startsWith("MEZUNİYET SONRASI") ||
            eligibility.startsWith("ALAN KODU UYUŞMUYOR")
        ) {
            score -= 35
        }
        return score.coerceIn(0, 100)
    }

    fun profileMatchReason(title: String, snippet: String, role: String, city: String, eligibility: String): String {
        val text = normalize("$title $snippet")
        val reasons = mutableListOf<String>()
        val matchedRoles = role.split(',', ';', '/', '|').map { it.trim() }
            .filter { it.length >= 3 && normalize(it) in text }.take(3)
        if (matchedRoles.isNotEmpty()) reasons += "Pozisyon: " + matchedRoles.joinToString(", ")
        val matchedCity = city.split(',', ';').map { it.trim() }
            .firstOrNull { it.length >= 3 && normalize(it) in text }
        if (matchedCity != null) reasons += "Bölge: $matchedCity"
        if (text.contains("p94") || text.contains("ortaogretim")) reasons += "Ortaöğretim KPSS ifadesi bulundu"
        if (listOf("elektrik", "pano", "teknisyen", "bakim").any(text::contains)) reasons += "Elektrik/teknik alan eşleşmesi"
        if (eligibility.startsWith("PUAN") || eligibility.startsWith("MEZUNİYET")) {
            reasons += "Zorunlu şart uyuşmazlığı olabilir; tam kılavuzu kontrol et"
        } else if (eligibility.startsWith("NİTELİK KODU KONTROLÜ")) {
            reasons += "Diplomadaki alan/dal ile nitelik kodunu güncel kılavuzdan karşılaştır"
        }
        return if (reasons.isEmpty()) "Arama terimleriyle genel eşleşme; tam ilan metni incelenmeli" else reasons.joinToString(" · ")
    }

    fun relevance(title: String, snippet: String, city: String): Int {
        val text = normalize("$title $snippet")
        val terms = listOf(
            "elektrik", "pano", "kablolama", "bakim", "teknisyen", "tekniker",
            "otomasyon", "uretim", "isci", "personel", "memur", "operator",
            "depo", "satis", "kasiyer", "paketleme", "tekstil", "gida",
            "lojistik", "temizlik", "sofor", "guvenlik", "cagri merkezi"
        )
        var score = terms.count { text.contains(normalize(it)) } * 8
        val localities = city.split(',', ';').map { normalize(it.trim()) }
            .filter { it.isNotBlank() && !it.contains("servis") && !it.contains("konaklama") && it != "turkiye geneli" }
        if (localities.any(text::contains)) score += 20
        if (listOf("son basvuru", "basvuru tarihi", "personel alimi", "acik pozisyon", "is ilani")
                .any(text::contains)) score += 8
        return score.coerceAtMost(100)
    }
}

object CareerListingParser {
    private val deadlinePattern = Regex(
        """(?:son\s+başvuru(?:\s+tarihi)?|son\s+basvuru(?:\s+tarihi)?|son\s+müracaat(?:\s+tarihi)?|son\s+muracaat(?:\s+tarihi)?|başvuruların\s+son\s+günü|basvurularin\s+son\s+gunu|kayıtlarını|kayıtları|kayitlarini|kayitlari)[^0-9]{0,45}(\d{1,2}[./-]\d{1,2}[./-]\d{4}|\d{1,2}\s+[\p{L}]+\s+\d{4})""",
        RegexOption.IGNORE_CASE
    )
    private val deadlineYearlessPattern = Regex(
        """(?:son\s+başvuru(?:\s+tarihi)?|son\s+basvuru(?:\s+tarihi)?|son\s+müracaat(?:\s+tarihi)?|son\s+muracaat(?:\s+tarihi)?|başvuruların\s+son\s+günü|basvurularin\s+son\s+gunu)[^0-9]{0,45}(\d{1,2}\s+[\p{L}]{3,12})(?!\s*\d{4})""",
        RegexOption.IGNORE_CASE
    )
    private val numericRangePattern = Regex(
        """(\d{1,2}[./-]\d{1,2}[./-]\d{4})\s*[-–]\s*(\d{1,2}[./-]\d{1,2}[./-]\d{4})"""
    )
    private val turkishFullRangePattern = Regex(
        """(\d{1,2})\s+([\p{L}]{3,12})(?:\s+(\d{4}))?\s*[-–]\s*(\d{1,2})\s+([\p{L}]{3,12})(?:\s+(\d{4}))?""",
        RegexOption.IGNORE_CASE
    )
    private val turkishSharedMonthRangePattern = Regex(
        """(\d{1,2})\s*[-–]\s*(\d{1,2})\s+([\p{L}]{3,12})(?:\s+(\d{4}))?""",
        RegexOption.IGNORE_CASE
    )
    private val turkishMonthMap = mapOf(
        "ocak" to 1, "oca" to 1,
        "subat" to 2, "şubat" to 2, "sub" to 2, "şub" to 2,
        "mart" to 3, "mar" to 3,
        "nisan" to 4, "nis" to 4,
        "mayis" to 5, "mayıs" to 5, "may" to 5,
        "haziran" to 6, "haz" to 6,
        "temmuz" to 7, "tem" to 7,
        "agustos" to 8, "ağustos" to 8, "agu" to 8, "ağu" to 8,
        "eylul" to 9, "eylül" to 9, "eyl" to 9,
        "ekim" to 10, "eki" to 10,
        "kasim" to 11, "kasım" to 11, "kas" to 11,
        "aralik" to 12, "aralık" to 12, "ara" to 12
    )
    private val publicationDatePattern = Regex(
        """(?:ilan\s+tarihi|duyuru\s+tarihi|yayım\s+tarihi|yayim\s+tarihi|yayın\s+tarihi|yayin\s+tarihi|yayımlanma\s+tarihi|yayinlanma\s+tarihi|posted(?:\s+on)?|published(?:\s+on)?)\s*[:\-]?\s*(\d{1,2}[./-]\d{1,2}[./-]\d{4}|\d{1,2}\s+[\p{L}]+\s+\d{4})""",
        RegexOption.IGNORE_CASE
    )
    private val closedApplicationPhrases = listOf(
        "basvurular sona erdi", "basvurular sona ermistir",
        "basvuru sureci sona erdi", "basvuru sureci sona ermistir",
        "basvuru suresi doldu", "basvuru suresi dolmustur",
        "basvurular tamamlandi", "basvuru alimi tamamlandi",
        "basvuruya kapatildi", "basvuru kabul edilmiyor",
        "basvuru kabul edilmemektedir", "ilan kapatildi",
        "ilan yayindan kaldirildi", "pozisyon dolduruldu",
        "pozisyon kapandi", "son basvuru tarihi gecti"
    )
    // Yalnız ilanın kendisinin iptalini bildiren ifadeler. "Atamaların iptali yoluna gidilir" veya
    // "sınavı iptal edilmiş sayılır" gibi şart cümleleri aktif ilanı kapatmamalı.
    private val cancelledListingRegex = Regex(
        """^(?:duyuru\s+)?iptal\b|""" +
            """\biptal\s+(?:edildi|edilmistir|olmustur|ilani|duyurusu|karari|edilmis\s+ilan|edilmis$)\b|""" +
            """\biptali\s+(?:ilani|duyurusu|hakkinda)\b|""" +
            """\b(?:ilan|ilani|ilaninin|ilanimizin|alim|alimi|aliminin)\s+iptali(?:dir)?\b|""" +
            """\b(?:ilan|ilani|alim|alimi)\s+iptal\b(?!\s+(?:edil|etme|olun|olacak|olabil|sayil))"""
    )

    private const val MAX_NOTICE_CHARS = 20_000
    private val nonAlnumSpaceRegex = Regex("[^a-z0-9 ]")
    private val whitespaceRegex = Regex("\\s+")
    private val deadlineTimeRegex = Regex("""^\s*(?:[,;:–—-]\s*)?(?:saat\s*)?(\d{1,2})[:.](\d{2})""", RegexOption.IGNORE_CASE)

    fun noticeText(title: String, snippet: String): String {
        val joined = listOf(title.trim(), snippet.trim()).filter { it.isNotBlank() }.joinToString(" ")
        return if (joined.length > MAX_NOTICE_CHARS) joined.take(MAX_NOTICE_CHARS) else joined
    }

    private fun normalizeStatusText(value: String): String {
        val bounded = if (value.length > MAX_NOTICE_CHARS) value.take(MAX_NOTICE_CHARS) else value
        return bounded.lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(nonAlnumSpaceRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    private fun parseTurkishMonth(rawMonth: String): Int? =
        turkishMonthMap[rawMonth.trim().lowercase(Locale("tr", "TR"))]

    private fun formatValidatedDate(day: Int, month: Int, year: Int): String? {
        if (month !in 1..12 || day !in 1..31 || year !in 2000..2100) return null
        val candidate = String.format(Locale.ROOT, "%02d.%02d.%04d", day, month, year)
        val fmt = java.text.SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply { isLenient = false }
        return if (runCatching { fmt.parse(candidate) }.getOrNull() != null) candidate else null
    }

    fun parseDayMonthWithInferredYear(
        day: Int,
        rawMonth: String,
        explicitYear: Int? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): String? {
        val month = parseTurkishMonth(rawMonth) ?: return null
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Istanbul"), Locale("tr", "TR")).apply {
            timeInMillis = nowMillis
        }
        val curYear = cal.get(Calendar.YEAR)
        val curMonth = cal.get(Calendar.MONTH) + 1
        val year = explicitYear ?: when {
            curMonth - month > 6 -> curYear + 1
            month - curMonth > 9 -> curYear - 1
            else -> curYear
        }
        return formatValidatedDate(day, month, year)
    }

    fun extractDateRange(text: String, nowMillis: Long = System.currentTimeMillis()): Pair<String?, String?> {
        val bounded = if (text.length > MAX_NOTICE_CHARS) text.take(MAX_NOTICE_CHARS) else text
        val numMatch = numericRangePattern.find(bounded)
        if (numMatch != null) {
            val s = parseDate(numMatch.groupValues[1])
            val e = parseDate(numMatch.groupValues[2])
            if (s != null || e != null) return s to e
        }
        val pubYear = publicationDate(bounded)?.substringAfterLast('.')?.toIntOrNull()
        val fullRange = turkishFullRangePattern.findAll(bounded).firstOrNull { m ->
            parseTurkishMonth(m.groupValues[2]) != null && parseTurkishMonth(m.groupValues[5]) != null
        }
        if (fullRange != null) {
            val sDay = fullRange.groupValues[1].toIntOrNull()
            val sMonthName = fullRange.groupValues[2]
            val sMonthNum = parseTurkishMonth(sMonthName)
            val sYearExplicit = fullRange.groupValues[3].toIntOrNull()
            val eDay = fullRange.groupValues[4].toIntOrNull()
            val eMonthName = fullRange.groupValues[5]
            val eMonthNum = parseTurkishMonth(eMonthName)
            val eYearExplicit = fullRange.groupValues[6].toIntOrNull()
            if (sDay != null && eDay != null && sMonthNum != null && eMonthNum != null) {
                val baseStartYear = sYearExplicit ?: eYearExplicit ?: pubYear
                val startStr = parseDayMonthWithInferredYear(sDay, sMonthName, baseStartYear, nowMillis)
                val resolvedStartYear = startStr?.substringAfterLast('.')?.toIntOrNull()
                val endYear = eYearExplicit ?: if (resolvedStartYear != null) {
                    if (eMonthNum < sMonthNum) resolvedStartYear + 1 else resolvedStartYear
                } else null
                val endStr = parseDayMonthWithInferredYear(eDay, eMonthName, endYear, nowMillis)
                if (startStr != null || endStr != null) return startStr to endStr
            }
        }
        val sharedRange = turkishSharedMonthRangePattern.findAll(bounded).firstOrNull { m ->
            parseTurkishMonth(m.groupValues[3]) != null
        }
        if (sharedRange != null) {
            val sDay = sharedRange.groupValues[1].toIntOrNull()
            val eDay = sharedRange.groupValues[2].toIntOrNull()
            val monthName = sharedRange.groupValues[3]
            val explicitYear = sharedRange.groupValues[4].toIntOrNull() ?: pubYear
            if (sDay != null && eDay != null && eDay >= sDay) {
                val startStr = parseDayMonthWithInferredYear(sDay, monthName, explicitYear, nowMillis)
                val endStr = parseDayMonthWithInferredYear(eDay, monthName, explicitYear, nowMillis)
                if (startStr != null || endStr != null) return startStr to endStr
            }
        }
        return null to null
    }

    private fun parseDate(raw: String): String? {
        val normalized = raw.replace('/', '.').replace('-', '.').trim()
        val formats = if (normalized.any { it.isLetter() }) {
            listOf("d MMMM yyyy", "dd MMMM yyyy", "d MMM yyyy", "dd MMM yyyy")
        } else {
            listOf("dd.MM.yyyy", "d.M.yyyy")
        }
        for (format in formats) {
            val parser = java.text.SimpleDateFormat(format, Locale("tr", "TR")).apply { isLenient = false }
            val parsed = runCatching { parser.parse(normalized) }.getOrNull() ?: continue
            return java.text.SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(parsed)
        }
        return null
    }

    fun deadlineDate(text: String, nowMillis: Long = System.currentTimeMillis()): String? {
        deadlinePattern.find(text)?.groupValues?.getOrNull(1)?.let(::parseDate)?.let { return it }
        val yearlessExplicit = deadlineYearlessPattern.find(text)?.groupValues?.getOrNull(1)
        if (yearlessExplicit != null) {
            val parts = yearlessExplicit.trim().split(whitespaceRegex)
            val d = parts.getOrNull(0)?.toIntOrNull()
            val m = parts.getOrNull(1)
            if (d != null && m != null) {
                parseDayMonthWithInferredYear(d, m, null, nowMillis)?.let { return it }
            }
        }
        return extractDateRange(text, nowMillis).second
    }

    /** Publication date is intentionally separate from the application deadline. */
    fun publicationDate(text: String): String? =
        publicationDatePattern.find(text)?.groupValues?.getOrNull(1)?.let(::parseDate)

    /**
     * Returns a closing time only when it appears immediately after an explicitly labelled
     * application deadline. Unrelated exam/event times elsewhere in the snippet are ignored.
     */
    fun deadlineTime(text: String): String? {
        val match = deadlinePattern.find(text) ?: return null
        val tailStart = match.range.last + 1
        val tail = text.substring(tailStart, minOf(text.length, tailStart + 48))
        val timeMatch = deadlineTimeRegex.find(tail) ?: return null
        val hour = timeMatch.groupValues[1].toIntOrNull() ?: return null
        val minute = timeMatch.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return String.format(Locale.ROOT, "%02d:%02d", hour, minute)
    }

    fun isInactiveStatus(status: String?): Boolean =
        status?.startsWith("SÜRESİ GEÇMİŞ", true) == true ||
            status?.startsWith("ESKİ KAYIT", true) == true

    /** A future deadline is a useful search filter, but not proof the application page is open. */
    fun hasFutureDeadline(status: String?): Boolean =
        status?.startsWith("SON TARİH BİLGİSİ", true) == true ||
            status?.startsWith("SON GÜN", true) == true

    fun deadlineStatus(text: String, nowMillis: Long = System.currentTimeMillis()): String? {
        val normalizedText = normalizeStatusText(text)
        if (closedApplicationPhrases.any(normalizedText::contains) || cancelledListingRegex.containsMatchIn(normalizedText)) {
            return "SÜRESİ GEÇMİŞ · Kaynak metni başvurunun kapandığını, tamamlandığını veya İPTAL edildiğini söylüyor. Bu kayıt aktif ilan olarak gösterilmemeli."
        }

        val dateText = deadlineDate(text, nowMillis)
        if (dateText == null) {
            val publishedText = publicationDate(text) ?: return null
            val publishedDate = parseDate(publishedText) ?: return null
            val today = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val publishedDayParser = java.text.SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply { isLenient = false }
            val parsedPublished = runCatching { publishedDayParser.parse(publishedDate) }.getOrNull() ?: return null
            val publishedDay = Calendar.getInstance().apply {
                time = parsedPublished
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val ageDays = TimeUnit.MILLISECONDS.toDays(today.timeInMillis - publishedDay.timeInMillis)
            return if (ageDays > 180L) {
                "ESKİ KAYIT · Yayın/duyuru tarihi $publishedDate ve kayıt 180 günden eski. Başvuru süresi kaynakta bulunmadığı için aktifliği doğrulanamadı; yeni ilan gibi gösterilmemeli."
            } else null
        }

        val parser = java.text.SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).apply { isLenient = false }
        val deadline = runCatching { parser.parse(dateText) }.getOrNull() ?: return null
        val today = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val deadlineDay = Calendar.getInstance().apply {
            time = deadline
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val closingTime = deadlineTime(text)
        if (closingTime != null) {
            val parts = closingTime.split(":")
            val deadlineAt = Calendar.getInstance().apply {
                time = deadline
                set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                set(Calendar.MINUTE, parts[1].toInt())
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            return if (nowMillis >= deadlineAt) {
                "SÜRESİ GEÇMİŞ · Kaynakta son başvuru tarihi $dateText saat $closingTime yazıyor; kapanış zamanı geçmiş. Başvurunun kapandığını kurum sayfasında doğrula."
            } else {
                "SON TARİH BİLGİSİ · Kaynakta son başvuru tarihi $dateText saat $closingTime yazıyor; başvuru sayfasında teyit et."
            }
        }

        return when {
            deadlineDay.before(today) ->
                "SÜRESİ GEÇMİŞ · Kaynak metnindeki son başvuru tarihi $dateText geçmiş. Bu kaydı yeni ilanlarla karıştırma; kaynak sayfasında başvurunun kapandığını doğrula."
            deadlineDay.timeInMillis == today.timeInMillis ->
                "SON GÜN · Kaynakta son başvuru tarihi $dateText yazıyor ancak kapanış saati belirtilmemiş; saati kurum sayfasından doğrula."
            else ->
                "SON TARİH BİLGİSİ · Kaynak metninde son başvuru tarihi $dateText görünüyor; başvuru sayfasında teyit et."
        }
    }
}
data class CareerScanBatch(
    val hits: List<Net.Hit>,
    val successfulQueries: Int,
    val failedQueries: Int,
    val totalQueries: Int,
    val errorMessages: List<String> = emptyList(),
    val sourceHealth: List<CareerSourceHealth> = emptyList()
) {
    val hasAnySuccessfulQuery: Boolean get() = successfulQueries > 0
}

/** DuckDuckGo results are discovery only. Returned listings must be classified and checked. */

object CareerSearchEngine {
    internal fun queryList(category: Int, role: String, city: String): List<String> {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val r = role.ifBlank { "elektrik teknisyeni pano montaj bakım üretim depo operatör satış işçi personel" }
        val c = city.ifBlank { "Türkiye" }
        val publicKpss = listOf(
            "site:osym.gov.tr KPSS-$year/2 ortaöğretim P94 merkezi yerleştirme tercih kılavuzu",
            "site:osym.gov.tr KPSS ortaöğretim P94 $year/2 nitelik kodu 2023 2001",
            "site:kamuilan.sbb.gov.tr personel alımı lise ortaöğretim KPSS P94 $year $c",
            "site:kariyerkapisi.gov.tr kamu işe alım personel ilanı lise KPSS $year $c",
            "site:isealimkariyerkapisi.cbiko.gov.tr lise ortaöğretim personel alımı KPSS $year $c",
            "site:ilan.gov.tr personel alımı lise ortaöğretim KPSS $year $c",
            "site:resmigazete.gov.tr personel alımı atama ortaöğretim KPSS $year $c",
            "site:ilan.gov.tr OR site:kamuilan.sbb.gov.tr 4/B sözleşmeli personel alımı KPSS ortaöğretim $year",
            "site:icisleri.gov.tr OR site:personeltemin.msb.gov.tr OR site:jandarma.gov.tr OR site:sg.gov.tr personel temin memur işçi sınav kura sonuç $year",
            "site:personeltemin.jandarma.gov.tr uzman erbaş astsubay personel alımı başvuru son tarih $year",
            "site:memur365.com/kamu-personel-alimi kamu personel alımı başvuru tarihi şartlar son tarih $year",
            "site:memurlar.net kamu personel alımı başvuru başladı son başvuru tarihi $year",
            "site:csgb.gov.tr OR site:pgm.ktb.gov.tr OR site:ssb.gov.tr sözleşmeli personel alımı başvuru sınav yedek sonuç $year"
        )
        val publicNoKpss = listOf(
            "site:esube.iskur.gov.tr açık iş ilanı $r $c $year",
            "site:acikisharita.iskur.gov.tr $c elektrik teknisyen işçi açık iş $year",
            "site:yerelyonetimler.csb.gov.tr belediye işçi personel alımı $year $c",
            "site:bel.tr belediye personel işçi alımı başvuru $year $c",
            "site:iskur.gov.tr sürekli işçi personel alımı başvuru $year $c",
            "site:gov.tr personel alımı KPSS ortaöğretim lise P94 $year",
            "site:gov.tr sürekli işçi alımı İŞKUR kura noter kurası $year",
            "site:gov.tr sözleşmeli personel alım ilanı son başvuru $year",
            "site:gov.tr elektrik teknisyeni tekniker bakım onarım personel alımı $year",
            "site:gov.tr kura sonuçları asıl yedek sınav mülakat personel $year",
            "site:bel.tr belediye şirketi personel işçi alımı başvuru $year $c",
            "site:icisleri.gov.tr OR site:jandarma.gov.tr OR site:sg.gov.tr sözleşmeli destek personeli işçi alımı başvuru kura sonuç $year",
            "site:personeltemin.msb.gov.tr uzman erbaş teknik sınıf personel temin başvuru sonuç $year",
            "site:memur365.com/kamu-personel-alimi kamu personel alımı başvuru tarihi şartlar son tarih $year",
            "site:memur365.com/kamu-haberleri KPSS personel alımı kura sonuç başvuru duyuru $year",
            "site:memurlar.net kamu personel alımı başvuru başladı son başvuru tarihi $year"
        )
        val privateSector = listOf(
            "site:akariyer.aselsan.com teknisyen elektrik üretim açık pozisyon",
            "site:kariyer.tusas.com teknisyen elektrik bakım açık pozisyon $year",
            "site:kariyer.roketsan.com.tr/jobs teknisyen elektronik üretim bakım $year",
            "site:tupras.gethirex.com/o/tupras elektrik teknisyen bakım açık pozisyon",
            "site:sisecam.com/tr/kariyer elektrik bakım teknisyen üretim açık pozisyon",
            "site:turktelekomkariyer.com.tr teknisyen teknik personel açık pozisyon",
            "site:kockariyerim.com elektrik teknisyen üretim iş ilanı",
            "site:sabanci.com/en/career elektrik teknisyen personel iş ilanı",
            "site:careers.borusan.com teknisyen elektrik üretim bakım",
            "site:careers.eczacibasi.com teknisyen elektrik bakım üretim",
            "site:careers.anadolukariyerim.com teknisyen üretim depo personel",
            "site:careers.calik.com elektrik teknisyen iş ilanı",
            "site:vestelkariyer.com/is-ilanlari elektrik teknisyen üretim",
            "site:migroskurumsal.com/kariyer/simdi-basvurun/ilanlar depo mağaza personel",
            "site:careerscci.com elektrik üretim bakım teknisyen",
            "site:kariyerim.turkcell.com.tr/kariyer-firsatlari teknisyen mağaza depo satış",
            "site:jobs.vodafone.com Türkiye teknisyen satış mağaza personel",
            "site:pladis.wd3.myworkdayjobs.com Türkiye üretim operatör personel",
            "site:sutas.com.tr/tr/insan-kaynaklari elektrik teknisyen üretim",
            "site:tirsan.com.tr ailemize-katilin teknisyen üretim personel"
        )
        val platforms = listOf(
            "site:kariyer.net/is-ilani $r $c iş ilanı $year",
            "site:eleman.net/is-ilanlari $r $c iş ilanı $year",
            "site:secretcv.com/is-ilanlari $r $c iş ilanı $year",
            "site:yenibiris.com/is-ilanlari $r $c iş ilanı $year",
            "site:isbul.net $r $c iş ilanı $year"
        )
        val studentPrograms = listOf(
            "site:esube.iskur.gov.tr/Istihdam/IstIskurGenclikProgramArama.aspx İŞKUR Gençlik Programı üniversite öğrenci il kontenjan başvuru $year",
            "site:guc.iskur.gov.tr İŞKUR Gençlik Programı Ulusal Staj Programı öğrenci başvuru hizmetleri $year",
            "site:edb.adalet.gov.tr \"Ulusal Staj Programı\" üniversite yüksekokul öğrenci staj başvuru son tarihi $year",
            "site:guc.iskur.gov.tr \"Geleceğim Meslekte\" meslek yüksekokulu MYO son sınıf danışmanlık işveren $year",
            "site:ulusalstajprogrami.iskur.gov.tr OR site:staj.iskur.gov.tr OR site:stajportali.iskur.gov.tr üniversite öğrencisi lise ve üniversite Ulusal Staj Programı teknik staj $year",
            "site:esube.iskur.gov.tr/Istihdam/IstNeetIupArama.aspx NEET İşgücü Uyum Programı İUP ilçe başvuru $year",
            "elektrik öğrencisi zorunlu staj $c üniversite kurum işyeri başvurusu $year"
        )
        val postAssociate = listOf(
            "elektrik teknikeri ön lisans mezunu KPSS P93 personel alımı $year",
            "elektrik teknikeri MYO mezunu özel sektör açık pozisyon $year",
            "site:teias.gov.tr OR site:euas.gov.tr elektrik teknikeri ön lisans mezunu $year",
            "site:aselsan.com OR site:tusas.com elektrik teknikeri ön lisans mezunu $year"
        )
        val kuraQueries = listOf(
            "site:ogm.gov.tr noter kurası elektrikçi teknisyen işçi alımı $year",
            "site:kgm.gov.tr noter kurası işçi alımı kura sonuçları $year",
            "site:ant.gov.tr personel alımı noter kurası asıl yedek sonuç $year",
            "site:iskur.gov.tr kura ile işçi alımı başvuru kura sonuçları $year",
            "noter kurası işçi alımı elektrikçi teknisyen $c $year",
            "kamu işçi alımı evrak kontrol kuraya katılacaklar kura sonucu $year",
            "kamu personel alımı kura tarihi saat asıl yedek liste sonuçları $year",
            "işçi alımı sınav yeri sınav tarihi mülakat sonucu nihai liste $year"
        )
        val extra = "$r $c iş ilanı başvuru şartları son başvuru tarihi $year"
        // Balanced quick search: include nationwide placements, nearby universities, IŞKUR,
        // kura notices, one employer portal and one job board without exceeding the fast-search cap.
        val generalQuick = listOf(
            "$r $c güncel iş ilanı personel alımı başvuru $year",
            "site:esube.iskur.gov.tr $r $c açık iş ilanı $year",
            "site:iskur.gov.tr $r $c işçi alımı başvuru $year"
        ) + publicKpss.take(2) + publicKpss.drop(7).take(2) +
            publicNoKpss.take(2) + kuraQueries.take(1) +
            privateSector.take(1) + platforms.take(1)

        val dailyPrivate = privateSector + platforms + listOf(
            "günlük işçi alımı üretim paketleme depo vardiyalı personel $year $c",
            "servis yemek sigorta sunulan fabrika üretim iş ilanı $year $c"
        )
        val municipal = publicNoKpss.filter { it.contains("bel.tr") || it.contains("yerelyonetimler") } +
            listOf(
                "site:bel.tr belediye şirketi işçi personel alımı $year $c",
                "site:bel.tr zabıta destek personeli temizlik şoför alımı $year $c",
                "site:gov.tr belediye iştiraki personel alımı başvuru $year $c"
            )
        val selected = when (category) {
            1 -> publicKpss + kuraQueries + listOf(extra)
            2 -> publicNoKpss + kuraQueries + listOf(extra)
            3 -> privateSector.take(10) + platforms.take(5) + listOf(extra)
            4 -> privateSector.take(12) + kuraQueries + listOf(extra)
            5 -> postAssociate
            6 -> kuraQueries + publicKpss.take(3) + listOf(extra)
            7 -> dailyPrivate + listOf(extra)
            8 -> municipal + kuraQueries.take(3) + listOf(extra)
            9 -> studentPrograms
            else -> generalQuick
        }
        return selected.map { adaptQueryToRole(it, role) }.distinct()
    }

    private val electricWordRegex = Regex(
        """(?<![\p{L}])(?:elektrikçi|elektrik|elektronik|teknisyeni|teknisyen|teknikeri|tekniker|pano|montaj|bakım|onarım)(?![\p{L}])"""
    )

    /** Kullanıcı elektrik dışı bir meslek yazdıysa sorgulardaki sabit elektrik sözcükleri o meslekle değişir. */
    private fun adaptQueryToRole(query: String, role: String): String {
        val wanted = role.trim()
        if (wanted.isBlank() || wanted.contains("elektri", ignoreCase = true)) return query
        val rest = query.replace(wanted, " ")
        if (!electricWordRegex.containsMatchIn(rest)) return query
        return "${rest.replace(electricWordRegex, " ")} $wanted".replace(Regex("\\s+"), " ").trim()
    }

    internal fun normalizedUrl(url: String): String {
        return try {
            val uri = java.net.URI(url.trim())
            val host = (uri.host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
            val path = (uri.rawPath ?: "/").ifBlank { "/" }.trimEnd('/').ifBlank { "/" }
            val retained = (uri.rawQuery ?: "").split("&")
                .filter { it.isNotBlank() }
                .filterNot {
                    val key = it.substringBefore("=").lowercase(Locale.ROOT)
                    key.startsWith("utm_") || key in setOf(
                        "fbclid", "gclid", "ref", "source", "mc_cid", "mc_eid", "_ga", "tracking_id"
                    )
                }
                .sorted()
            "https://$host$path" + if (retained.isEmpty()) "" else "?" + retained.joinToString("&")
        } catch (_: Exception) {
            val noFragment = url.substringBefore("#").trim()
            val qIdx = noFragment.indexOf('?')
            if (qIdx >= 0) {
                noFragment.substring(0, qIdx).trimEnd('/').lowercase(Locale.ROOT) + noFragment.substring(qIdx)
            } else {
                noFragment.trimEnd('/').lowercase(Locale.ROOT)
            }
        }
    }

    private val duplicateNoise = setOf(
        "is", "ilan", "ilani", "ilanlari", "alimi", "alim", "personel",
        "basvuru", "duyuru", "acik", "pozisyon", "kariyer", "aday", "liste", "ise",
        "genel", "icin", "ve", "ile", "de", "da", "2026", "2025", "2027"
    )

    internal fun duplicateTitleKey(title: String): String =
        CareerEligibility.normalizeForFingerprint(title)
            .split(" ")
            .filter { it.length > 2 && it !in duplicateNoise }
            .distinct()
            .sorted()
            .joinToString("|")

    private fun duplicateTokens(hit: Net.Hit): Set<String> =
        CareerEligibility.normalizeForFingerprint(hit.title + " " + hit.snippet)
            .split(" ")
            .filter { it.length > 2 && it !in duplicateNoise }
            .toSet()

    private fun cleanHit(hit: Net.Hit): Net.Hit {
        val cleanTitle = CareerTextCleaner.cleanTitle(hit.title)
        val cleanSnippet = CareerTextCleaner.cleanSnippet(hit.snippet, cleanTitle)
        return Net.Hit(cleanTitle.ifBlank { hit.title.trim() }, hit.url, cleanSnippet)
    }

    private val genericOrgNames = setOf(
        "bilinmeyen kaynak", "kariyer.net", "eleman.net", "secretcv", "yenibiris",
        "isbul.net", "memur 365", "memurlar.net", "kamu ilan sistemi"
    )

    internal fun extractInstitutionKey(hit: Net.Hit): String {
        val explicitKurum = Regex("""(?:^|[·|])\s*Kurum:\s*([^·|]+)""", RegexOption.IGNORE_CASE)
            .find(hit.snippet)?.groupValues?.getOrNull(1)?.trim()
        val titlePrefix = CareerCardFieldExtractor.extractInstitutionFromTitle(hit.title)
            ?: if (hit.title.contains(" — ")) hit.title.substringBefore(" — ").trim() else null
        val sourceCandidate = CareerSourceCatalog.sourceName(hit.url)
            .substringBefore(" – ").trim()
            .takeIf { raw ->
                raw.isNotBlank() && genericOrgNames.none { raw.lowercase(Locale("tr", "TR")).contains(it) }
            }
        val chosen = explicitKurum?.takeIf { it.length >= 3 }
            ?: titlePrefix?.takeIf { it.length >= 3 }
            ?: sourceCandidate.orEmpty()
        return CareerEligibility.normalizeForFingerprint(chosen)
            .split(" ")
            .filter { it.length >= 2 && it !in duplicateNoise }
            .joinToString(" ")
    }

    private fun extractDateKey(hit: Net.Hit): String {
        val notice = CareerListingParser.noticeText(hit.title, hit.snippet)
        return CareerListingParser.deadlineDate(notice)
            ?: CareerListingParser.publicationDate(notice)
            ?: ""
    }

    internal fun titleWithoutInstitutionPrefix(title: String, orgKey: String): String {
        val sep = if (title.contains(" — ")) " — " else return title
        val prefix = title.substringBefore(sep).trim()
        val normPrefix = CareerEligibility.normalizeForFingerprint(prefix)
            .split(" ")
            .filter { it.length >= 2 && it !in duplicateNoise }
            .joinToString(" ")
        return if (orgKey.isNotBlank() && (normPrefix == orgKey || orgKey.contains(normPrefix))) {
            title.substringAfter(sep).trim().ifBlank { title }
        } else {
            title
        }
    }

    internal fun institutionTitleDateKey(hit: Net.Hit): String? {
        val org = extractInstitutionKey(hit)
        val coreTitle = titleWithoutInstitutionPrefix(hit.title, org)
        val titleKey = duplicateTitleKey(coreTitle)
        val date = extractDateKey(hit)
        if (org.isBlank() || titleKey.isBlank() || date.isBlank()) return null
        return "$org|$titleKey|$date"
    }

    /** True for same canonical URL, same institution+title+date, or strong title+content match. */
    fun areDuplicates(first: Net.Hit, second: Net.Hit): Boolean {
        if (normalizedUrl(first.url) == normalizedUrl(second.url)) return true
        val itd1 = institutionTitleDateKey(first)
        val itd2 = institutionTitleDateKey(second)
        if (itd1 != null && itd1 == itd2) return true
        val org1 = extractInstitutionKey(first)
        val org2 = extractInstitutionKey(second)
        val firstCore = duplicateTitleKey(titleWithoutInstitutionPrefix(first.title, org1))
        val secondCore = duplicateTitleKey(titleWithoutInstitutionPrefix(second.title, org2))
        if (firstCore.isNotBlank() && firstCore == secondCore && org1.isNotBlank() && org1 == org2) return true
        val firstTitle = duplicateTitleKey(first.title)
        val secondTitle = duplicateTitleKey(second.title)
        if (firstTitle.isBlank() || firstTitle != secondTitle) return false
        if (org1.isNotBlank() && org1 == org2) return true
        if (firstTitle.split("|").size < 3) return false
        val a = duplicateTokens(first)
        val b = duplicateTokens(second)
        if (a.size < 4 || b.size < 4) return false
        val union = (a + b).size
        val overlap = a.intersect(b).size.toDouble() / union.toDouble()
        return overlap >= 0.70
    }

    private fun resultQuality(hit: Net.Hit): Int =
        (if (CareerSourceCatalog.isSecondary(hit.url)) 0 else 1000) +
            hit.snippet.length.coerceAtMost(900) +
            hit.title.length.coerceAtMost(180)

    /** Deduplicates provider copies while preferring the original employer/institution page. */
    fun deduplicateHits(hits: Collection<Net.Hit>): List<Net.Hit> {
        val unique = ArrayList<Net.Hit>()
        val byUrl = HashMap<String, Int>()
        val byTitle = HashMap<String, MutableList<Int>>()
        val byItd = HashMap<String, Int>()
        hits.map(::cleanHit).forEach { candidate ->
            val urlKey = normalizedUrl(candidate.url)
            val titleKey = duplicateTitleKey(candidate.title)
            val itdKey = institutionTitleDateKey(candidate)
            var duplicateIndex = byUrl[urlKey] ?: itdKey?.let { byItd[it] }
            if (duplicateIndex == null && titleKey.isNotBlank()) {
                duplicateIndex = byTitle[titleKey].orEmpty().firstOrNull { index ->
                    areDuplicates(unique[index], candidate)
                }
            }
            if (duplicateIndex == null) {
                val index = unique.size
                unique.add(candidate)
                byUrl[urlKey] = index
                if (itdKey != null) byItd[itdKey] = index
                if (titleKey.isNotBlank()) {
                    byTitle.getOrPut(titleKey) { ArrayList() }.add(index)
                }
            } else {
                val current = unique[duplicateIndex]
                if (resultQuality(candidate) > resultQuality(current)) {
                    unique[duplicateIndex] = candidate
                    byUrl[urlKey] = duplicateIndex
                    if (itdKey != null) byItd[itdKey] = duplicateIndex
                }
            }
        }
        return unique
    }

    fun friendlyDiagnostics(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val value = raw.lowercase(Locale.ROOT)
        val issues = linkedSetOf<String>()
        if (value.contains("duckduckgo")) issues += "DuckDuckGo güvenlik kontrolü"
        if (value.contains("brave") && (value.contains("429") || value.contains("rate"))) {
            issues += "Brave geçici istek sınırı"
        } else if (value.contains("brave")) issues += "Brave geçici erişim sorunu"
        if (value.contains("bing") && (value.contains("okunamad") || value.contains("parse") || value.contains("sonuç bağlantıları"))) {
            issues += "Bing sonuç sayfası okunamadı"
        } else if (value.contains("bing")) issues += "Bing geçici erişim sorunu"
        if (issues.isEmpty()) issues += "bazı arama servisleri yanıt vermedi"
        return "Bazı arama servislerinde geçici sorun: " + issues.take(3).joinToString(", ") +
            ". Sonuçlar eksik olabilir; daha sonra yeniden tarama yap."
    }

    fun fingerprint(title: String, url: String): String {
        val normalizedTitle = CareerEligibility.normalizeForFingerprint(title)
        val payload = normalizedTitle + "|" + normalizedUrl(url)
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private data class QueryOutcome(
        val hits: List<Net.Hit>,
        val providerResponses: Int,
        val errors: List<String>
    )

    /**
     * A search provider is useful only when it yields at least one trusted, job-like result.
     * A trusted institution homepage alone must not suppress fallback providers.
     */
    internal fun isEligibleSearchResult(hit: Net.Hit): Boolean =
        (CareerSourceCatalog.isTrustedUrl(hit.url) ||
            CareerSourceCatalog.isSecondary(hit.url) ||
            CareerSourceCatalog.isNewsDiscoverySource(hit.url)) &&
            CareerSourceCatalog.isLikelyJobResult(hit.title, hit.snippet)

    internal fun containsUsableJobResult(hits: Collection<Net.Hit>): Boolean =
        hits.any(::isEligibleSearchResult)

    private val circuitBreaker = ProviderCircuitBreaker()
    private val queryCache = CareerSearchCache<CareerScanBatch>(ttlMs = 30L * 60_000L, maxEntries = 48)
    private val adapterCache = CareerSearchCache<CareerSourceAdapters.AdapterOutcome>(ttlMs = 30L * 60_000L, maxEntries = 4)

    internal fun providerFallbackChainOrder(): List<String> =
        listOf("official_adapters", "bulut", "duckduckgo", "bing", "brave")

    internal fun clearCachesForTests() {
        queryCache.clear()
        adapterCache.clear()
        circuitBreaker.reset()
        CareerHitProvenance.clear()
    }

    private fun isChallengeOrRateLimitError(error: Exception): Boolean {
        val msg = error.message.orEmpty().lowercase(Locale.ROOT)
        return msg.contains("güvenlik kontrol") ||
            msg.contains("captcha") ||
            msg.contains("429") ||
            msg.contains("403") ||
            msg.contains("security challenge") ||
            msg.contains("unusual traffic")
    }

    private fun tagProvenance(hits: Collection<Net.Hit>, fromSearchFallback: Boolean) {
        hits.forEach { hit ->
            val trustedOfficial = CareerSourceCatalog.isTrustedUrl(hit.url) &&
                !CareerSourceCatalog.isSecondary(hit.url) &&
                !CareerSourceCatalog.isNewsDiscoverySource(hit.url)
            val level = when {
                trustedOfficial && !fromSearchFallback -> CareerVerificationLevel.OFFICIAL_DIRECT
                trustedOfficial -> CareerVerificationLevel.TRUSTED_INDEXED
                else -> CareerVerificationLevel.SEARCH_UNVERIFIED
            }
            CareerHitProvenance.record(hit.title, hit.url, level)
        }
    }

    private fun fetchAdaptersCached(context: Context? = null): CareerSourceAdapters.AdapterOutcome {
        adapterCache.get("official")?.let { return it }
        val outcome = CareerSourceAdapters.collectPublicSources(circuitBreaker, context = context)
        // Hatalı/eksik tarama önbelleğe alınmaz: kullanıcı yeniden denediğinde gerçekten yeniden taransın.
        if (isCleanHealth(outcome.health)) adapterCache.put("official", outcome)
        return outcome
    }

    /** Geçici hata veren (kalıcı olarak kapalı/oturum gerektiren olmayan) kaynak yoksa true. */
    internal fun isCleanHealth(health: Collection<CareerSourceHealth>): Boolean =
        health.none { !it.ok && !it.disabled && !it.requiresOfficialBrowserOnly }

    private fun collect(
        queries: List<String>,
        timeoutSeconds: Long,
        city: String = "Türkiye",
        initialHits: Collection<Net.Hit> = emptyList(),
        initialErrors: List<String> = emptyList(),
        initialSuccessfulQueries: Int = 0,
        initialFailedQueries: Int = 0,
        initialTotalQueries: Int = 0,
        sourceHealth: List<CareerSourceHealth> = emptyList()
    ): CareerScanBatch {
        if (queries.isEmpty()) {
            val filtered = deduplicateHits(initialHits.filter(::isEligibleSearchResult))
                .sortedByDescending { CareerEligibility.relevance(it.title, it.snippet, city) }
            return CareerScanBatch(
                hits = filtered,
                successfulQueries = initialSuccessfulQueries,
                failedQueries = initialFailedQueries,
                totalQueries = initialTotalQueries,
                errorMessages = initialErrors,
                sourceHealth = sourceHealth
            )
        }
        // Bounded concurrency (max 2 workers) to avoid flooding search endpoints.
        val executor = Executors.newFixedThreadPool(minOf(2, queries.size))
        return try {
            val futures = executor.invokeAll(
                queries.mapIndexed { queryIndex, query ->
                    Callable {
                        val found = LinkedHashMap<String, Net.Hit>()
                        val errors = ArrayList<String>()
                        var providerResponses = 0

                        fun attempt(providerId: String, providerLabel: String, host: String, search: () -> List<Net.Hit>) {
                            if (!circuitBreaker.canAttempt(providerId)) {
                                val reason = circuitBreaker.reasonOf(providerId).ifBlank { "devre kesici beklemede" }
                                errors += "$providerLabel: $reason"
                                return
                            }
                            try {
                                HostRateLimiter.acquire(host, 900L)
                                val results = search()
                                if (results.isEmpty()) {
                                    errors += "$providerLabel: sonuçlar okunamadı veya boş yanıt döndü"
                                } else {
                                    circuitBreaker.recordSuccess(providerId)
                                    providerResponses++
                                    tagProvenance(results, fromSearchFallback = true)
                                    results.forEach { hit ->
                                        val key = fingerprint(hit.title, hit.url)
                                        if (key !in found) found[key] = hit
                                    }
                                }
                            } catch (error: Exception) {
                                val detail = error.message?.take(180).orEmpty().ifBlank { error.javaClass.simpleName }
                                circuitBreaker.recordFailure(
                                    providerId,
                                    detail,
                                    isSecurityChallengeOrRateLimit = isChallengeOrRateLimitError(error)
                                )
                                errors += "$providerLabel: $detail"
                            }
                        }

                        // Provider chain: DuckDuckGo -> Bing -> Brave (Google News RSS robots.txt kisiti nedeniyle kaldirildi)
                        var hasUsableJobResult = containsUsableJobResult(found.values)
                        if (!hasUsableJobResult) {
                            attempt("duckduckgo", "DuckDuckGo", "html.duckduckgo.com") {
                                Net.webSearch(query, 8)
                            }
                            hasUsableJobResult = containsUsableJobResult(found.values)
                        }
                        if (!hasUsableJobResult) {
                            attempt("bing", "Bing", "www.bing.com") {
                                Net.webSearchBing(query, 8)
                            }
                            hasUsableJobResult = containsUsableJobResult(found.values)
                        }
                        if (!hasUsableJobResult) {
                            attempt("brave", "Brave", "search.brave.com") {
                                Net.webSearchBrave(query, 6)
                            }
                        }

                        QueryOutcome(
                            found.values.toList(),
                            providerResponses,
                            errors.map { "Sorgu " + (queryIndex + 1).toString() + ": " + it }
                        )
                    }
                },
                timeoutSeconds,
                TimeUnit.SECONDS
            )

            val outcomes = ArrayList<QueryOutcome>()
            val errors = ArrayList<String>().apply { addAll(initialErrors) }
            var cancelled = 0
            futures.forEach { future ->
                if (future.isCancelled) {
                    cancelled++
                    errors += "Arama zaman sınırını aştı; bazı sorgular tamamlanamadı."
                } else {
                    try {
                        val outcome = future.get()
                        outcomes += outcome
                        errors += outcome.errors
                    } catch (error: Exception) {
                        errors += "Arama görevi tamamlanamadı: " +
                            (error.cause?.message ?: error.message ?: "bilinmeyen hata")
                    }
                }
            }

            val successful = outcomes.count { it.providerResponses > 0 } + initialSuccessfulQueries
            val failed = (queries.size - outcomes.count { it.providerResponses > 0 })
                .coerceAtLeast(cancelled) + initialFailedQueries
            val found = (initialHits + outcomes.flatMap { it.hits }).filter(::isEligibleSearchResult)
            val filtered = deduplicateHits(found).sortedByDescending {
                CareerEligibility.relevance(it.title, it.snippet, city)
            }

            CareerScanBatch(
                hits = filtered,
                successfulQueries = successful,
                failedQueries = failed,
                totalQueries = queries.size + initialTotalQueries,
                errorMessages = errors.distinct().take(12),
                sourceHealth = sourceHealth
            )
        } finally {
            executor.shutdownNow()
        }
    }

    /** Manuel aramada resmi kaynak adaptörleri + Aries Bulut (/kariyer-ara) + Google News RSS + HTML yedek zinciri uygulanır. */
    fun searchBatch(
        category: Int,
        role: String,
        city: String,
        cloudToken: String = "",
        context: Context? = null
    ): CareerScanBatch {
        val cacheKey = "search:$category|${role.lowercase(Locale.ROOT).trim()}|${city.lowercase(Locale.ROOT).trim()}"
        queryCache.get(cacheKey)?.let { return it }

        val adapterOutcome = fetchAdaptersCached(context)
        val adapterSuccess = if (adapterOutcome.health.any { it.ok && it.itemCount > 0 }) 1 else 0
        val adapterHits = adapterOutcome.hits.filter(::isEligibleSearchResult)

        var cloud: CareerScanBatch? = null
        var cloudErrors = emptyList<String>()
        if (cloudToken.isNotBlank() && circuitBreaker.canAttempt("bulut")) {
            try {
                cloud = Ai.kariyerAra(cloudToken, role, city, category, false)
                circuitBreaker.recordSuccess("bulut")
                tagProvenance(cloud.hits, fromSearchFallback = false)
            } catch (error: Exception) {
                val msg = error.message?.take(160) ?: error.javaClass.simpleName
                circuitBreaker.recordFailure("bulut", msg, isSecurityChallengeOrRateLimit = isChallengeOrRateLimitError(error))
                cloudErrors = listOf("Aries Bulut kariyer araması: $msg")
            }
        }
        val cloudHits = cloud?.hits.orEmpty().filter(::isEligibleSearchResult)
        val combinedInitial = deduplicateHits(adapterHits + cloudHits)
        val initialSuccess = adapterSuccess + (cloud?.successfulQueries ?: 0)
        val initialTotal = (if (adapterOutcome.health.isNotEmpty()) 1 else 0) + (cloud?.totalQueries ?: 0)
        val extraErrors = adapterOutcome.errors + cloudErrors + (cloud?.errorMessages.orEmpty())

        if (cloudHits.size >= 5) {
            val batch = CareerScanBatch(
                hits = combinedInitial.take(120),
                successfulQueries = initialSuccess.coerceAtLeast(1),
                failedQueries = cloud?.failedQueries ?: 0,
                totalQueries = initialTotal.coerceAtLeast(1),
                errorMessages = extraErrors.distinct().take(12),
                sourceHealth = adapterOutcome.health
            )
            if (isCleanHealth(batch.sourceHealth)) queryCache.put(cacheKey, batch)
            return batch
        }

        val result = collect(
            queryList(category, role, city).take(10),
            90,
            city,
            combinedInitial,
            extraErrors,
            initialSuccess,
            cloud?.failedQueries ?: 0,
            initialTotal,
            adapterOutcome.health
        )
        if (result.hasAnySuccessfulQuery && isCleanHealth(result.sourceHealth)) {
            queryCache.put(cacheKey, result)
        }
        return result
    }

    fun search(category: Int, role: String, city: String): List<Net.Hit> {
        val batch = searchBatch(category, role, city)
        if (!batch.hasAnySuccessfulQuery) {
            val reason = batch.errorMessages.take(3).joinToString(" | ")
            throw java.io.IOException("Arama sağlayıcılarının hiçbiri yanıt vermedi. " + reason)
        }
        return batch.hits
    }

    fun dailySearchBatch(
        role: String,
        city: String,
        cloudToken: String = "",
        context: Context? = null
    ): CareerScanBatch {
        val adapterOutcome = CareerSourceAdapters.collectPublicSources(circuitBreaker, context = context)
        adapterCache.put("official", adapterOutcome)
        val adapterSuccess = if (adapterOutcome.health.any { it.ok && it.itemCount > 0 }) 1 else 0
        val adapterHits = adapterOutcome.hits.filter(::isEligibleSearchResult)

        var cloud: CareerScanBatch? = null
        var cloudErrors = emptyList<String>()
        if (cloudToken.isNotBlank() && circuitBreaker.canAttempt("bulut")) {
            try {
                cloud = Ai.kariyerAra(cloudToken, role, city, 0, true)
                circuitBreaker.recordSuccess("bulut")
                tagProvenance(cloud.hits, fromSearchFallback = false)
            } catch (error: Exception) {
                val msg = error.message?.take(160) ?: error.javaClass.simpleName
                circuitBreaker.recordFailure("bulut", msg, isSecurityChallengeOrRateLimit = isChallengeOrRateLimitError(error))
                cloudErrors = listOf("Aries Bulut kariyer taraması: $msg")
            }
        }
        val cloudHits = cloud?.hits.orEmpty().filter(::isEligibleSearchResult)
        val combinedInitial = deduplicateHits(adapterHits + cloudHits)
        val initialSuccess = adapterSuccess + (cloud?.successfulQueries ?: 0)
        val initialTotal = (if (adapterOutcome.health.isNotEmpty()) 1 else 0) + (cloud?.totalQueries ?: 0)
        val extraErrors = adapterOutcome.errors + cloudErrors + (cloud?.errorMessages.orEmpty())

        if (cloudHits.size >= 5) {
            return CareerScanBatch(
                hits = combinedInitial,
                successfulQueries = initialSuccess.coerceAtLeast(1),
                failedQueries = cloud?.failedQueries ?: 0,
                totalQueries = initialTotal.coerceAtLeast(1),
                errorMessages = extraErrors.distinct().take(12),
                sourceHealth = adapterOutcome.health
            )
        }

        val year = Calendar.getInstance().get(Calendar.YEAR)
        val roleTerms = role.split(',', ';', '/', '|')
            .map { it.trim() }.filter { it.length >= 3 }.distinct().take(6)
        val preferredCities = city.split(',', ';')
            .map { it.trim() }
            .filter { it.length >= 3 && !it.contains("servis", true) && !it.contains("konaklama", true) }
        val primaryCity = preferredCities.firstOrNull() ?: "Türkiye"

        val profileQueries = roleTerms.map { term ->
            "$term $primaryCity iş ilanı başvuru $year"
        } + listOf(
            "$role $primaryCity personel işçi teknisyen iş ilanı $year",
            "$role Türkiye geneli iş ilanı başvuru $year"
        )
        val kpssQueries = listOf(
            "site:osym.gov.tr KPSS-2026/2 tercih kılavuzu ortaöğretim P94 TABLO-1 kadro kontenjan nitelik kodu",
            "site:osym.gov.tr KPSS-2026/2 tercih kılavuzu ön lisans P93 TABLO-2 kadro kontenjan nitelik kodu",
            "site:osym.gov.tr KPSS-$year/2 ortaöğretim P94 merkezi yerleştirme tercih kılavuzu",
            "site:osym.gov.tr KPSS ortaöğretim P94 lise $year tercih nitelik kodları",
            "site:guc.iskur.gov.tr OR site:esube.iskur.gov.tr/Istihdam/IstIskurGenclikProgramArama.aspx OR site:staj.iskur.gov.tr OR site:ulusalstajprogrami.iskur.gov.tr İŞKUR Gençlik Programı Ulusal Staj Programı öğrenci teknik staj İUP $year",
            "site:kamuilan.sbb.gov.tr ortaöğretim lise KPSS P94 personel alımı $year",
            "site:kariyerkapisi.gov.tr personel işe alım lise KPSS $year",
            "site:isealimkariyerkapisi.cbiko.gov.tr lise personel alımı ortaöğretim KPSS $year",
            "site:personeltemin.jandarma.gov.tr uzman erbaş astsubay personel temin başvuru son tarih $year",
            "site:memur365.com/kamu-personel-alimi kamu personel alımı başvuru tarihi şartlar son tarih $year",
            "site:memur365.com/kamu-haberleri KPSS personel alımı kura sonuç başvuru duyuru $year",
            "site:memurlar.net kamu personel alımı başvuru başladı son başvuru tarihi $year",
            "site:ilan.gov.tr personel alımı lise KPSS $year",
            "site:resmigazete.gov.tr atama personel alımı $year",
            "site:ilan.gov.tr OR site:kamuilan.sbb.gov.tr 4/B sözleşmeli personel alımı başvuru sınav kura $year"
        )
        val iskUrAndLocal = listOf(
            "site:esube.iskur.gov.tr $primaryCity açık iş elektrik teknisyen üretim depo işçi $year",
            "site:acikisharita.iskur.gov.tr $primaryCity açık iş ilanları elektrik üretim depo $year",
            "site:iskur.gov.tr açık iş ilanları personel işçi alımı $primaryCity $year",
            "site:bel.tr belediye personel işçi alımı başvuru $primaryCity $year",
            "site:yerelyonetimler.csb.gov.tr belediye personel işçi alımı $year",
            "site:icisleri.gov.tr OR site:csgb.gov.tr OR site:pgm.ktb.gov.tr OR site:ssb.gov.tr personel alım ilanı başvuru sınav sonuç yedek $year",
            "site:personeltemin.msb.gov.tr OR site:jandarma.gov.tr OR site:sg.gov.tr personel temin kura sınav sonuç duyuru $year"
        )
        val kuraQueries = listOf(
            "site:ogm.gov.tr noter kurası işçi alımı kuraya katılacaklar kura sonuçları $year",
            "site:kgm.gov.tr noter kurası işçi alımı kura sonuçları asıl yedek $year",
            "site:ant.gov.tr noter kurası personel alımı asıl yedek sınav sonuçları $year",
            "site:iskur.gov.tr kura çekimi işçi alımı kura tarihi sonuç listesi $year",
            "kamu işçi alımı noter kurası evrak kontrol kuraya katılacak aday listesi $year",
            "kamu personel alımı kura sonuçları asıl yedek aday sınav tarihi nihai sonuç $year",
            "$primaryCity kamu işçi alımı kura tarihi kura sonucu $year",
            "işçi alımı sözlü sınav tarihi sınav yeri sınav sonucu nihai liste $year"
        )
        val employerQueries = listOf(
            "site:akariyer.aselsan.com teknisyen elektrik açık pozisyon",
            "site:kariyer.tusas.com teknisyen elektrik bakım açık pozisyon $year",
            "site:kariyer.roketsan.com.tr/jobs elektronik üretim teknisyeni bakım $year",
            "site:teias.gov.tr OR site:euas.gov.tr OR site:botas.gov.tr personel alımı işçi teknisyen $year",
            "site:tcdd.gov.tr OR site:tcddtasimacilik.gov.tr personel alımı işçi teknisyen $year",
            "site:kariyer.mke.gov.tr OR site:etimaden.gov.tr OR site:kariyer.tubitak.gov.tr personel alımı teknisyen $year",
            "site:tupras.gethirex.com OR site:yetenek.tei.com.tr OR site:havelsan.com teknisyen kariyer açık pozisyon",
            "site:sisecam.com/tr/kariyer OR site:turktelekomkariyer.com.tr açık pozisyon üretim teknisyen $year",
            "site:kockariyerim.com OR site:sabanci.com/en/career elektrik teknisyen üretim iş ilanı",
            "site:careers.borusan.com OR site:careers.eczacibasi.com teknisyen elektrik bakım üretim",
            "site:careers.anadolukariyerim.com OR site:careers.calik.com personel teknisyen üretim ilan",
            "site:vestelkariyer.com OR site:migroskurumsal.com/kariyer elektrik teknisyen depo personel",
            "site:careerscci.com OR site:kariyerim.turkcell.com.tr OR site:jobs.vodafone.com Türkiye teknisyen üretim satış",
            "site:pladis.wd3.myworkdayjobs.com OR site:sutas.com.tr OR site:tirsan.com.tr Türkiye üretim teknisyen personel",
            "site:kiyiemniyeti.gov.tr OR site:dhmi.gov.tr OR site:dsi.gov.tr işçi personel alımı $year",
            "site:ptt.gov.tr OR site:ilbank.gov.tr OR site:dmo.gov.tr personel alımı kariyer $year",
            "site:afad.gov.tr OR site:sgk.gov.tr OR site:gib.gov.tr personel alımı $year",
            "site:tarimorman.gov.tr OR site:saglik.gov.tr OR site:adalet.gov.tr personel alımı $year"
        )
        val platformQueries = listOf(
            "site:kariyer.net/is-ilani $role $primaryCity",
            "site:eleman.net/is-ilanlari $role $primaryCity",
            "site:secretcv.com/is-ilanlari $role $primaryCity",
            "site:yenibiris.com/is-ilanlari $role $primaryCity",
            "site:isbul.net $role $primaryCity iş ilanı",
            "site:manpower.com.tr $role $primaryCity",
            "site:tr.jooble.org $role $primaryCity"
        )
        return collect(
            (profileQueries + kpssQueries + iskUrAndLocal + kuraQueries + employerQueries + platformQueries).distinct(),
            240,
            city,
            combinedInitial,
            extraErrors,
            initialSuccess,
            cloud?.failedQueries ?: 0,
            initialTotal,
            adapterOutcome.health
        )
    }

    fun dailySearch(role: String = "", city: String = "Türkiye"): List<Net.Hit> {
        val batch = dailySearchBatch(role, city)
        if (!batch.hasAnySuccessfulQuery) throw java.io.IOException("Günlük kaynak taramasında hiçbir arama sorgusu başarıyla tamamlanmadı.")
        return batch.hits
    }
}

data class CareerProcessEvent(
    val id: String,
    val title: String,
    val url: String,
    val snippet: String,
    val stage: String,
    val detectedAt: Long,
    val eventAt: Long?,
    val hasExplicitTime: Boolean
)

object CareerRecruitmentTracker {
    private val stageRules = listOf(
        "NİHAİ SONUÇ / YERLEŞTİRME" to listOf("nihai sonuc", "nihai liste", "yerlestirme sonucu", "ise baslama"),
        "SINAV SONUCU" to listOf(
            "sinav sonucu", "sinav sonuclari", "mulakat sonucu", "mulakat sonuclari",
            "sozlu sinav sonucu", "sozlu sinav sonuclari", "yazili sinav sonucu", "yazili sinav sonuclari"
        ),
        "NOTER KURASI SONUCU · ASIL / YEDEK" to listOf("noter kurasi sonuc", "kura sonucu", "kura sonuclari", "asil ve yedek", "asil aday", "yedek aday"),
        "SINAV / MÜLAKAT TARİHİ" to listOf("sinav tarihi", "sinava girecek", "sozlu sinav", "yazili sinav", "mulakat tarihi"),
        "KURA TARİHİ / KURAYA KATILACAKLAR" to listOf("kura cekimi", "kura cekilisi", "kura tarihi", "kuraya katilacak", "noter kurasi duyurusu", "noter kurasina katilacak", "kura listesi"),
        "EVRAK / BELGE KONTROLÜ" to listOf("evrak kontrol", "belge kontrol", "evrak teslim", "belgelerin teslim", "eksik evrak", "evrak inceleme"),
        "BAŞVURU / YENİ ALIM" to listOf(
            "personel alimi", "isci alimi", "iskur basvuru", "basvurular basladi",
            "son basvuru", "is ilani", "is ilanlari", "acik pozisyon",
            "kariyer firsati", "ise alim", "basvuruya acildi"
        )
    )

    private fun normalize(value: String): String = value.lowercase(Locale("tr", "TR"))
        .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
        .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')

    fun detectStages(title: String, snippet: String): List<String> {
        val text = normalize(title + " " + snippet)
        return stageRules.filter { rule -> rule.second.any(text::contains) }.map { it.first }
    }

    fun detectStage(title: String, snippet: String): String? =
        detectStages(title, snippet).firstOrNull()

    fun parseEventTime(title: String, snippet: String, stage: String? = null): Pair<Long, Boolean>? {
        val text = title + " " + snippet
        val isResultStage =
            stage?.startsWith("NOTER KURASI SONUCU") == true ||
                stage?.startsWith("SINAV SONUCU") == true ||
                stage?.startsWith("NİHAİ SONUÇ") == true
        val markerPattern = when {
            isResultStage -> Regex(
                """(?i)(?:kura(?:sı)?\s+sonuç(?:ları|lari|lar|u)?|sınav\s+sonuç(?:ları|lari|lar|u)?|sinav\s+sonuc(?:lari|lar|u)?|mülakat\s+sonuç(?:ları|lari|lar|u)?|mulakat\s+sonuc(?:lari|lar|u)?|nihai\s+sonuç(?:ları|lari|lar|u)?|yerleştirme\s+sonuç(?:ları|lari|lar|u)?|yerlestirme\s+sonuc(?:lari|lar|u)?|sonuçların\s+açıklanacağı|sonuclarin\s+aciklanacagi)"""
            )
            stage?.startsWith("BAŞVURU") == true ->
                Regex("""(?i)(?:son\s+başvuru(?:\s+tarihi)?|son\s+müracaat(?:\s+tarihi)?|başvuruların\s+son\s+günü|son\s+basvuru(?:\s+tarihi)?)""")
            stage?.startsWith("EVRAK") == true ->
                Regex("""(?i)(?:evrak\s+teslim|belge(?:lerin)?\s+teslim|evrak\s+kontrol|belge\s+kontrol)""")
            stage?.startsWith("KURA TARİHİ") == true ->
                Regex("""(?i)(?:kura\s+(?:çekimi|çekilişi|tarihi|cekimi|cekilisi)|kuraya\s+katılacak|kuraya\s+katilacak|noter\s+kurası|noter\s+kurasi|noter\s+huzurunda)""")
            stage?.startsWith("SINAV /") == true ->
                Regex("""(?i)(?:sınav(?:ın|a|i)?\s*(?:yeri|tarihi)?|sinav(?:in|a|i)?\s*(?:yeri|tarihi)?|mülakat(?:ın)?\s+tarihi|mulakat(?:in)?\s+tarihi)""")
            else -> Regex("""(?i)(?:kura\s+(?:çekimi|tarihi|cekimi)|son\s+başvuru|son\s+basvuru|sınav\s+tarihi|sinav\s+tarihi|evrak\s+teslim|belge\s+teslim)""")
        }
        val marker = markerPattern.find(text) ?: return null
        val tail = text.substring(marker.range.first).take(650)
        val numericDate = Regex("""(?i)(\d{1,2}[./-]\d{1,2}[./-]\d{4})""").find(tail)
        val monthDate = Regex(
            """(?i)(\d{1,2}\s+(?:ocak|şubat|subat|mart|nisan|mayıs|mayis|haziran|temmuz|ağustos|agustos|eylül|eylul|ekim|kasım|kasim|aralık|aralik)\s+\d{4})"""
        ).find(tail)
        val dateMatch = numericDate ?: monthDate ?: return null
        val dateText = dateMatch.groupValues[1]
        val dateFormat = if (numericDate != null) "dd.MM.yyyy" else "d MMMM yyyy"
        val normalizedDate = dateText.replace('/', '.').replace('-', '.')
        val dateParser = java.text.SimpleDateFormat(dateFormat, Locale("tr", "TR")).apply { isLenient = false }
        val parsedDate = runCatching { dateParser.parse(normalizedDate) }.getOrNull() ?: return null
        val afterDate = tail.substring(dateMatch.range.last + 1).take(180)
        val normalizedAfterDate = normalize(afterDate)
        val publicationIntent = listOf(
            "duyurulacak", "ilan edilecek", "aciklanacak", "yayimlanacak", "yayinlanacak",
            "aciklanmasi beklen", "duyurulmasi beklen", "belli olacak"
        ).any(normalizedAfterDate::contains)
        // For result stages, schedule a reminder only when the date is explicitly announced
        // as a future publication date. For other stages, that wording is an announcement
        // date, not the event date (for example, a later notice about a kura date).
        if (isResultStage && !publicationIntent) return null
        if (!isResultStage && publicationIntent) return null
        val timeText = Regex("""(?i)(?:saat\s*)?([01]?\d|2[0-3])[:.]([0-5]\d)""")
            .find(afterDate)
        val calendar = Calendar.getInstance().apply {
            time = parsedDate
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeText != null) {
                set(Calendar.HOUR_OF_DAY, timeText.groupValues[1].toInt())
                set(Calendar.MINUTE, timeText.groupValues[2].toInt())
            } else {
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
            }
        }
        return calendar.timeInMillis to (timeText != null)
    }

    fun read(prefs: android.content.SharedPreferences): List<CareerProcessEvent> {
        val json = runCatching { JSONArray(prefs.getString("career_process_events", "[]")) }
            .getOrDefault(JSONArray())
        return (0 until json.length()).mapNotNull { index ->
            val item = json.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id")
            val title = item.optString("title")
            val url = item.optString("url")
            val stage = item.optString("stage")
            if (id.isBlank() || title.isBlank() || url.isBlank() || stage.isBlank()) return@mapNotNull null
            CareerProcessEvent(
                id = id,
                title = title,
                url = url,
                snippet = item.optString("snippet"),
                stage = stage,
                detectedAt = item.optLong("detectedAt", 0L),
                eventAt = item.optLong("eventAt", 0L).takeIf { it > 0L },
                hasExplicitTime = item.optBoolean("hasExplicitTime", false)
            )
        }.sortedWith(
            compareBy<CareerProcessEvent> { event ->
                event.eventAt?.takeIf { it >= System.currentTimeMillis() } ?: Long.MAX_VALUE
            }.thenByDescending { it.detectedAt }
        )
    }

    fun recordNew(
        prefs: android.content.SharedPreferences,
        hits: List<Net.Hit>
    ): List<CareerProcessEvent> {
        val orderedSeen = LinkedHashSet<String>()
        val oldOrder = runCatching {
            JSONArray(prefs.getString("career_process_seen_order", "[]"))
        }.getOrDefault(JSONArray())
        for (i in 0 until oldOrder.length()) {
            val id = oldOrder.optString(i)
            if (id.isNotBlank()) orderedSeen.add(id)
        }
        prefs.getStringSet("career_process_seen", emptySet()).orEmpty().forEach { orderedSeen.add(it) }

        val events = read(prefs).toMutableList()
        val added = ArrayList<CareerProcessEvent>()
        val now = System.currentTimeMillis()

        hits.forEach hitLoop@ { hit ->
            val stages = detectStages(hit.title, hit.snippet)
            if (stages.isEmpty()) return@hitLoop
            val isJobListing = CareerContentClassifier.classify(hit.title, hit.snippet, hit.url).isJobListing
            val normalizedTitle = normalize(hit.title).replace(Regex("""\s+"""), " ").trim()
            stages.forEach stageLoop@ { stage ->
                // Job-opening announcements live in the listings feed; do not duplicate their
                // generic application stage in the news/process timeline. Other stages (lottery,
                // exam, interview, document check and final result) remain tracked separately.
                if (isJobListing && stage == "BAŞVURU / YENİ ALIM") return@stageLoop
                val parsed = parseEventTime(hit.title, hit.snippet, stage)
                val rawId = normalizedTitle + "|" + hit.url.substringBefore("#") + "|" + stage + "|" + (parsed?.first ?: 0L)
                val id = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(rawId.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
                if (!orderedSeen.add(id)) return@stageLoop
                val event = CareerProcessEvent(
                    id = id,
                    title = hit.title,
                    url = hit.url,
                    snippet = hit.snippet,
                    stage = stage,
                    detectedAt = now,
                    eventAt = parsed?.first,
                    hasExplicitTime = parsed?.second ?: false
                )
                added += event
                events.add(0, event)
            }
        }

        while (orderedSeen.size > 800) {
            val oldest = orderedSeen.firstOrNull() ?: break
            orderedSeen.remove(oldest)
        }
        val orderJson = JSONArray().apply { orderedSeen.forEach { put(it) } }
        val stored = JSONArray()
        events.distinctBy { it.id }.take(120).forEach { event ->
            stored.put(
                JSONObject()
                    .put("id", event.id)
                    .put("title", event.title)
                    .put("url", event.url)
                    .put("snippet", event.snippet)
                    .put("stage", event.stage)
                    .put("detectedAt", event.detectedAt)
                    .put("eventAt", event.eventAt ?: 0L)
                    .put("hasExplicitTime", event.hasExplicitTime)
            )
        }
        prefs.edit()
            .putStringSet("career_process_seen", orderedSeen.toSet())
            .putString("career_process_seen_order", orderJson.toString())
            .putString("career_process_events", stored.toString())
            .apply()
        return added
    }
}
object CareerQuietHours {
    const val PREF_PENDING_DIGEST = "career_pending_morning_digest_v1"
    private val istanbulTz: java.util.TimeZone = java.util.TimeZone.getTimeZone("Europe/Istanbul")

    data class PendingDigest(
        val newJobCount: Int = 0,
        val sampleTitles: List<String> = emptyList(),
        val watchedNames: List<String> = emptyList(),
        val processCount: Int = 0,
        val updatedAtMs: Long = 0L
    ) {
        val hasContent: Boolean get() = newJobCount > 0 || watchedNames.isNotEmpty() || processCount > 0
    }

    fun isQuietHours(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cal = java.util.Calendar.getInstance(istanbulTz).apply { timeInMillis = nowMillis }
        val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
        return hour >= 23 || hour < 7
    }

    fun read(prefs: android.content.SharedPreferences): PendingDigest? {
        val raw = prefs.getString(PREF_PENDING_DIGEST, null) ?: return null
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val titlesArr = obj.optJSONArray("titles") ?: JSONArray()
        val titles = (0 until titlesArr.length()).mapNotNull { titlesArr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
        val watchedArr = obj.optJSONArray("watched") ?: JSONArray()
        val watched = (0 until watchedArr.length()).mapNotNull { watchedArr.optString(it).trim().takeIf { s -> s.isNotBlank() } }
        val digest = PendingDigest(
            newJobCount = obj.optInt("newJobCount", 0),
            sampleTitles = titles,
            watchedNames = watched,
            processCount = obj.optInt("processCount", 0),
            updatedAtMs = obj.optLong("updatedAtMs", 0L)
        )
        return digest.takeIf { it.hasContent }
    }

    fun accumulate(
        prefs: android.content.SharedPreferences,
        newJobs: List<Net.Hit>,
        watched: List<WatchedInstitutionHit>,
        processEvents: List<CareerProcessEvent>,
        nowMillis: Long = System.currentTimeMillis()
    ): PendingDigest {
        val prev = read(prefs) ?: PendingDigest()
        val mergedTitles = (prev.sampleTitles + newJobs.map { it.title.trim() }.filter { it.isNotBlank() })
            .distinct()
            .take(6)
        val mergedWatched = (prev.watchedNames + watched.map { it.institution.displayName }.filter { it.isNotBlank() })
            .distinct()
            .take(8)
        val updated = PendingDigest(
            newJobCount = prev.newJobCount + newJobs.size,
            sampleTitles = mergedTitles,
            watchedNames = mergedWatched,
            processCount = prev.processCount + processEvents.size,
            updatedAtMs = nowMillis
        )
        val json = JSONObject()
            .put("newJobCount", updated.newJobCount)
            .put("processCount", updated.processCount)
            .put("updatedAtMs", updated.updatedAtMs)
            .put("titles", JSONArray().apply { updated.sampleTitles.forEach { put(it) } })
            .put("watched", JSONArray().apply { updated.watchedNames.forEach { put(it) } })
        prefs.edit().putString(PREF_PENDING_DIGEST, json.toString()).apply()
        return updated
    }

    fun clear(prefs: android.content.SharedPreferences) {
        prefs.edit().remove(PREF_PENDING_DIGEST).apply()
    }
}

object CareerMonitorScheduler {
    const val CHANNEL_ID = "aries_career_alerts"
    private const val UNIQUE_LEGACY = "aries_daily_career_scan"
    private const val UNIQUE_MORNING = "aries_career_morning_scan"
    private const val UNIQUE_EVENING = "aries_career_evening_scan"
    private const val UNIQUE_PERIODIC_6H = "aries_career_periodic_6h"
    private const val UNIQUE_PERIODIC_2H = "aries_career_periodic_2h"
    private const val UNIQUE_MANUAL = "aries_career_manual_scan"

    private fun constraints(requireBatteryNotLow: Boolean = false) = androidx.work.Constraints.Builder()
        .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(requireBatteryNotLow)
        .build()

    /** Runs every 2 hours under network + battery constraints; notifications pause 23:00-07:00 and batch into one morning digest. */
    fun schedule(context: Context) {
        val wm = androidx.work.WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(UNIQUE_LEGACY)
        wm.cancelUniqueWork(UNIQUE_MORNING)
        wm.cancelUniqueWork(UNIQUE_EVENING)
        wm.cancelUniqueWork(UNIQUE_PERIODIC_6H)
        val request = androidx.work.PeriodicWorkRequestBuilder<CareerDailyWorker>(2, TimeUnit.HOURS)
            .setConstraints(constraints(requireBatteryNotLow = true))
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(androidx.work.workDataOf("manual_run" to false, "scan_slot" to "2 saatlik"))
            .addTag(UNIQUE_PERIODIC_2H)
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_2H,
            androidx.work.ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Sabit/uydurma tarih kullanılmaz; yalnızca kullanıcının KPSS takip listesine eklediği
     * ve geçerli gelecek tarihi (eventAtMs > now) bulunan kayıtlar için hatırlatıcı kurulur.
     */
    fun schedulePreferenceReminders(context: Context) {
        val wm = androidx.work.WorkManager.getInstance(context)
        listOf(
            "aries_kpss_2026_2_start-day",
            "aries_kpss_2026_2_start-dayof",
            "aries_kpss_2026_2_end-day",
            "aries_kpss_2026_2_end-dayof",
            "aries-ada-university-internship-2026-day",
            "aries-ada-university-internship-2026-dayof"
        ).forEach { wm.cancelUniqueWork(it) }

        val prefs = context.getSharedPreferences("j", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        KpssWatchlistStore.read(prefs).forEach { item ->
            val eventMs = item.eventAtMs
            if (item.hasReminder && eventMs != null && eventMs > now) {
                scheduleProcessReminders(
                    context,
                    CareerProcessEvent(
                        id = item.id,
                        title = item.title,
                        url = item.url,
                        snippet = "KPSS takip listesi hatırlatıcısı",
                        stage = "KPSS TAKİP",
                        detectedAt = now,
                        eventAt = eventMs,
                        hasExplicitTime = false
                    )
                )
            }
        }
    }

    fun scheduleIfEnabled(context: Context) {
        val enabled = context.getSharedPreferences("j", Context.MODE_PRIVATE)
            .getBoolean("career_monitor_enabled", false)
        if (enabled) {
            schedule(context)
            CareerLocalSyncScheduler.scheduleAll(context)
        } else {
            cancel(context)
        }
    }

    /** Manual full-source scan works even when automatic monitoring is switched off. */
    fun runManualNow(context: Context): java.util.UUID {
        val request = androidx.work.OneTimeWorkRequestBuilder<CareerDailyWorker>()
            .setConstraints(constraints())
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(androidx.work.workDataOf("manual_run" to true, "scan_slot" to "Manuel"))
            .addTag(UNIQUE_MANUAL)
            .build()
        androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_MANUAL,
            androidx.work.ExistingWorkPolicy.REPLACE,
            request
        )
        return request.id
    }

    fun cancel(context: Context) {
        val wm = androidx.work.WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(UNIQUE_LEGACY)
        wm.cancelUniqueWork(UNIQUE_MORNING)
        wm.cancelUniqueWork(UNIQUE_EVENING)
        wm.cancelUniqueWork(UNIQUE_PERIODIC_6H)
        wm.cancelUniqueWork(UNIQUE_PERIODIC_2H)
        // KPSS-2026/2 takvim hatırlatmaları, ilan taraması kapalı olsa bile korunur.
    }

    fun scheduleProcessReminders(context: Context, event: CareerProcessEvent) {
        val normalized = event.title.lowercase(Locale("tr", "TR"))
            .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
            .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c')
            .replace(Regex("""\s+"""), " ").trim()
        val familyKey = normalized + "|" + event.url.substringBefore("#") + "|" + event.stage
        val familyId = java.security.MessageDigest.getInstance("SHA-256")
            .digest(familyKey.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(24)
        val baseName = "aries-process-" + familyId
        val workManager = androidx.work.WorkManager.getInstance(context)

        // Aynı duyurunun tarihi değişirse eski hatırlatma iptal edilip yenisi kurulur.
        workManager.cancelUniqueWork(baseName + "-day")
        workManager.cancelUniqueWork(baseName + "-hour")
        workManager.cancelUniqueWork(baseName + "-result")
        workManager.cancelUniqueWork(baseName + "-dayof")

        val eventAt = event.eventAt ?: return
        enqueueProcessReminder(context, event, baseName + "-day", eventAt - TimeUnit.DAYS.toMillis(1))
        val isResultStage = event.stage.startsWith("NOTER KURASI SONUCU") ||
            event.stage.startsWith("SINAV SONUCU") ||
            event.stage.startsWith("NİHAİ SONUÇ")
        if (isResultStage) {
            // Alert at the published result date; when no hour was supplied this is a
            // morning check-in, not a claim that the institution announced 09:00.
            enqueueProcessReminder(context, event, baseName + "-result", eventAt)
        } else if (event.hasExplicitTime) {
            enqueueProcessReminder(context, event, baseName + "-hour", eventAt - TimeUnit.HOURS.toMillis(1))
        } else {
            enqueueProcessReminder(context, event, baseName + "-dayof", eventAt)
        }
    }

    private fun enqueueProcessReminder(
        context: Context,
        event: CareerProcessEvent,
        uniqueName: String,
        reminderAt: Long,
        policy: androidx.work.ExistingWorkPolicy = androidx.work.ExistingWorkPolicy.REPLACE
    ) {
        val delay = reminderAt - System.currentTimeMillis()
        if (delay <= 0L) return
        val request = androidx.work.OneTimeWorkRequestBuilder<CareerProcessReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                androidx.work.workDataOf(
                    "event_title" to event.title,
                    "event_url" to event.url,
                    "event_stage" to event.stage,
                    "event_at" to (event.eventAt ?: 0L),
                    "has_explicit_time" to event.hasExplicitTime,
                    "reminder_kind" to uniqueName.substringAfterLast("-")
                )
            )
            .build()
        androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName,
            policy,
            request
        )
    }

    /** User-selected follow-up reminder for a saved application; no reminder is created automatically. */
    fun scheduleApplicationFollowUp(
        context: Context,
        title: String,
        url: String,
        status: String,
        reminderAt: Long
    ): Boolean {
        val delay = reminderAt - System.currentTimeMillis()
        if (title.isBlank() || !url.startsWith("https://") || delay <= 0L) return false
        val key = java.security.MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(24)
        val request = androidx.work.OneTimeWorkRequestBuilder<CareerApplicationFollowUpWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                androidx.work.workDataOf(
                    "application_title" to title,
                    "application_url" to url,
                    "application_status" to status,
                    "reminder_at" to reminderAt
                )
            )
            .build()
        androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
            "aries-application-follow-up-" + key,
            androidx.work.ExistingWorkPolicy.REPLACE,
            request
        )
        return true
    }

    fun cancelApplicationFollowUp(context: Context, url: String) {
        if (!url.startsWith("https://")) return
        val key = java.security.MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(24)
        androidx.work.WorkManager.getInstance(context)
            .cancelUniqueWork("aries-application-follow-up-" + key)
    }

    fun notifyProcessUpdates(context: Context, events: List<CareerProcessEvent>) {
        if (events.isEmpty()) return
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val first = events.first()
        val open = ExternalLinks.createSafeViewIntent(first.url)
            ?: Intent(context, CareerActivity::class.java)
        val requestCode = (first.id.hashCode() and 0x7fffffff).coerceAtLeast(1)
        val pending = PendingIntent.getActivity(
            context, requestCode, open,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val details = events.take(4).joinToString("\n") { "• " + it.stage + ": " + it.title }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL_ID)
            else @Suppress("DEPRECATION") Notification.Builder(context)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Aries: kura / işe alım süreci güncellendi")
            .setContentText(events.size.toString() + " yeni aşama duyurusu bulundu.")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setStyle(Notification.BigTextStyle().bigText(details + "\nKaynak sayfasını açıp tarihler ile aday listesini kontrol et."))
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(74025, builder.build())
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "İş ilanı bildirimleri", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    fun notifyNewJobs(context: Context, count: Int, first: Net.Hit?, slot: String) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val open = Intent(context, CareerActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, 74022, open,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL_ID)
            else @Suppress("DEPRECATION") Notification.Builder(context)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Aries: $slot taramasında yeni ilan bağlantıları")
            .setContentText("$count yeni iş ilanı adayı bulundu. Başvurunun açık olduğunu kaynakta doğrula.")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setStyle(Notification.BigTextStyle().bigText(
                (first?.title?.plus(" · ") ?: "") +
                    "$count yeni iş ilanı adayı bulundu. Başvuru durumu, işveren ve son başvuru tarihini kaynak sayfasında doğrula."
            ))
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(if (slot == "Akşam") 74024 else 74023, builder.build())
    }

    fun notifyWatchedInstitutions(context: Context, matches: List<WatchedInstitutionHit>) {
        if (matches.isEmpty()) return
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val first = matches.first()
        val open = ExternalLinks.createSafeViewIntent(first.hit.url)
            ?: Intent(context, CareerActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, 74026, open,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val names = matches.map { it.institution.displayName }.distinct().joinToString(", ")
        val lines = matches.take(4).joinToString("\n") { "• ${it.institution.displayName}: ${it.hit.title}" }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL_ID)
            else @Suppress("DEPRECATION") Notification.Builder(context)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Aries · Takip edilen kurumdan yeni ilan ($names)")
            .setContentText("${matches.size} yeni eşleşen ilan bulundu.")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setStyle(Notification.BigTextStyle().bigText("$lines\nAyrıntıları resmî sayfada kontrol et."))
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(74026, builder.build())
    }

    fun notifyDigestSummary(
        context: Context,
        digest: CareerQuietHours.PendingDigest,
        isMorningDigest: Boolean
    ) {
        if (!digest.hasContent) return
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val open = Intent(context, CareerActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, 74027, open,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val parts = ArrayList<String>()
        if (digest.newJobCount > 0) parts += "${digest.newJobCount} yeni ilan adayı"
        if (digest.watchedNames.isNotEmpty()) parts += "Takip: ${digest.watchedNames.joinToString(", ")}"
        if (digest.processCount > 0) parts += "${digest.processCount} süreç güncellemesi"
        val title = if (isMorningDigest) "Aries · Sabah kariyer özeti" else "Aries · Kariyer tarama özeti"
        val summaryLine = parts.joinToString(" · ")
        val detailBody = buildString {
            append(summaryLine)
            if (digest.sampleTitles.isNotEmpty()) {
                append("\n")
                append(digest.sampleTitles.take(4).joinToString("\n") { "• $it" })
            }
            append("\nBaşvuru ve son tarih ayrıntılarını resmî sayfada kontrol et.")
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(context, CHANNEL_ID)
            else @Suppress("DEPRECATION") Notification.Builder(context)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(summaryLine)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setStyle(Notification.BigTextStyle().bigText(detailBody))
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(74023)
        manager.cancel(74024)
        manager.cancel(74025)
        manager.cancel(74026)
        manager.notify(74027, builder.build())
    }
}

class CareerProcessReminderWorker(context: Context, params: androidx.work.WorkerParameters) :
    androidx.work.Worker(context, params) {

    override fun doWork(): androidx.work.ListenableWorker.Result {
        val title = inputData.getString("event_title").orEmpty()
        val url = inputData.getString("event_url").orEmpty()
        val stage = inputData.getString("event_stage").orEmpty()
        val eventAt = inputData.getLong("event_at", 0L)
        val hasExplicitTime = inputData.getBoolean("has_explicit_time", false)
        val reminderKind = inputData.getString("reminder_kind").orEmpty()
        if (title.isBlank() || url.isBlank() || stage.isBlank()) {
            return androidx.work.ListenableWorker.Result.failure()
        }
        CareerMonitorScheduler.ensureChannel(applicationContext)
        if (Build.VERSION.SDK_INT >= 33 &&
            applicationContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return androidx.work.ListenableWorker.Result.success()

        val time = if (eventAt > 0L) {
            val format = if (hasExplicitTime) "dd.MM.yyyy HH:mm" else "dd.MM.yyyy"
            java.text.SimpleDateFormat(format, Locale("tr", "TR")).format(java.util.Date(eventAt))
        } else "Tarih kaynak duyurusunda ayrıca kontrol edilmeli"
        val message = when (reminderKind) {
            "hour" -> "Etkinliğe yaklaşık 1 saat kaldı: " + time
            "result" -> "Bugün sonuç duyurusu bekleniyor: " + time +
                if (hasExplicitTime) "" else " · Kurum saat belirtmedi; bu yalnızca günlük kontrol hatırlatmasıdır."
            "dayof" -> "Bugün takip günü: " + time + " · Duyuruda saat belirtilmemiş."
            else -> "Yarın için takip hatırlatması: " + time +
                if (hasExplicitTime) "" else " · Duyuruda saat belirtilmemiş."
        }
        val intent = ExternalLinks.createSafeViewIntent(url)
            ?: Intent(applicationContext, CareerActivity::class.java)
        val requestCode = (url.hashCode() and 0x7fffffff).coerceAtLeast(1)
        val pending = PendingIntent.getActivity(
            applicationContext, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(applicationContext, CareerMonitorScheduler.CHANNEL_ID)
            else @Suppress("DEPRECATION") Notification.Builder(applicationContext)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Aries · " + stage)
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(title + "\n" + message + "\nKaynak: " + url))
            .setAutoCancel(true)
            .setContentIntent(pending)
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(requestCode, builder.build())
        return androidx.work.ListenableWorker.Result.success()
    }
}

class CareerApplicationFollowUpWorker(context: Context, params: androidx.work.WorkerParameters) :
    androidx.work.Worker(context, params) {

    override fun doWork(): androidx.work.ListenableWorker.Result {
        val title = inputData.getString("application_title").orEmpty()
        val url = inputData.getString("application_url").orEmpty()
        val status = inputData.getString("application_status").orEmpty()
        val reminderAt = inputData.getLong("reminder_at", 0L)
        if (title.isBlank() || !url.startsWith("https://") || reminderAt <= 0L) {
            return androidx.work.ListenableWorker.Result.failure()
        }
        CareerMonitorScheduler.ensureChannel(applicationContext)
        if (Build.VERSION.SDK_INT >= 33 &&
            applicationContext.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return androidx.work.ListenableWorker.Result.success()

        val date = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))
            .format(java.util.Date(reminderAt))
        val intent = ExternalLinks.createSafeViewIntent(url)
            ?: Intent(applicationContext, CareerActivity::class.java)
        val requestCode = (url.hashCode() and 0x7fffffff).coerceAtLeast(1)
        val pending = PendingIntent.getActivity(
            applicationContext, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        val message = "Kayıtlı başvuru durumunu kontrol et. Son durum: " +
            status.ifBlank { "Kaydedildi" } + " · Hatırlatma: " + date
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(applicationContext, CareerMonitorScheduler.CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(applicationContext)
        }
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Aries · Başvuru takip hatırlatması")
            .setContentText(title)
            .setStyle(Notification.BigTextStyle().bigText(message + "\nİlanı açıp başvuru/sonuç durumunu güncelle."))
            .setAutoCancel(true)
            .setContentIntent(pending)
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(requestCode, builder.build())
        return androidx.work.ListenableWorker.Result.success()
    }
}

class CareerDailyWorker(context: Context, params: androidx.work.WorkerParameters) :
    androidx.work.Worker(context, params) {

    override fun onStopped() {
        applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("career_monitor_is_running", false)
            .apply()
        super.onStopped()
    }

    override fun doWork(): androidx.work.ListenableWorker.Result {
        val prefs = applicationContext.getSharedPreferences("j", Context.MODE_PRIVATE)
        val manualRun = inputData.getBoolean("manual_run", false)
        val slot = inputData.getString("scan_slot").orEmpty().ifBlank { if (manualRun) "Manuel" else "Otomatik" }
        if (!manualRun && !prefs.getBoolean("career_monitor_enabled", false)) {
            return androidx.work.ListenableWorker.Result.success()
        }

        prefs.edit()
            .putLong("career_monitor_last_attempt", System.currentTimeMillis())
            .putString("career_monitor_running_slot", slot)
            .putBoolean("career_monitor_is_running", true)
            .apply()

        return try {
            val role = prefs.getString(
                "career_role",
                "elektrik teknisyeni, pano montajı, bakım-onarım, üretim, depo, operatör, satış, beden işçisi"
            ).orEmpty()
            val city = prefs.getString("career_place", "Türkiye").orEmpty().ifBlank { "Türkiye" }
            val batch = CareerSearchEngine.dailySearchBatch(
                role = role,
                city = city,
                cloudToken = SecureStore.read(applicationContext, "bulut"),
                context = applicationContext
            )
            if (!batch.hasAnySuccessfulQuery) {
                prefs.edit()
                    .putBoolean("career_monitor_is_running", false)
                    .putString("career_monitor_last_error",
                        "Kaynak taraması başarısız: hiçbir arama sorgusu tamamlanamadı. " +
                            batch.errorMessages.take(4).joinToString(" | ") +
                            " İnternet/arama servisi kontrol edilip yeniden denenecek.")
                    .apply()
                val shouldFail = isStopped || (manualRun && runAttemptCount >= 1) || runAttemptCount >= 3
                return if (shouldFail) androidx.work.ListenableWorker.Result.failure()
                else androidx.work.ListenableWorker.Result.retry()
            }

            val hits = batch.hits
            val discoveredTables = CareerCadreRadar.detect2026_2GuideTables(hits)
            prefs.edit().apply {
                discoveredTables.p94Url?.let { putString(CareerCadreRadar.P94_GUIDE_PREF_KEY, it) }
                discoveredTables.p93Url?.let { putString(CareerCadreRadar.P93_GUIDE_PREF_KEY, it) }
            }.apply()

            val orderedSeen = LinkedHashSet<String>()
            val oldOrder = runCatching {
                JSONArray(prefs.getString("career_monitor_seen_order", "[]"))
            }.getOrDefault(JSONArray())
            for (index in 0 until oldOrder.length()) {
                val fingerprint = oldOrder.optString(index)
                if (fingerprint.isNotBlank()) orderedSeen.add(fingerprint)
            }
            prefs.getStringSet("career_monitor_seen", emptySet()).orEmpty().forEach { orderedSeen.add(it) }
            val firstRun = !prefs.getBoolean("career_monitor_initialized", false)
            val fresh = if (firstRun) hits else hits.filter { hit ->
                val fingerprint = CareerSearchEngine.fingerprint(hit.title, hit.url)
                val isNew = fingerprint !in orderedSeen
                orderedSeen.add(fingerprint)
                isNew
            }
            hits.forEach { hit -> orderedSeen.add(CareerSearchEngine.fingerprint(hit.title, hit.url)) }
            while (orderedSeen.size > 3000) {
                val oldest = orderedSeen.firstOrNull() ?: break
                orderedSeen.remove(oldest)
            }
            val boundedSeen = orderedSeen.toSet()
            val seenOrderJson = JSONArray().apply { orderedSeen.forEach { put(it) } }

            val json = JSONArray()
            val ranked = hits.map { hit ->
                val eligibility = CareerEligibility.assess(
                    hit.title,
                    hit.snippet,
                    hit.url,
                    prefs.getBoolean("career_associate_graduated", false)
                )
                val score = CareerEligibility.profileMatchScore(hit.title, hit.snippet, role, city, eligibility)
                Triple(hit, eligibility, score)
            }.sortedByDescending { it.third }

            ranked.take(150).forEach { (hit, eligibility, score) ->
                val category = CareerSourceCatalog.categoryFor(hit.url)
                val listingStatus = if (CareerSourceCatalog.isLikelyJobResult(hit.title, hit.snippet)) {
                    "İlan adayı · açık olup olmadığı ve başvuru kabulü sayfada doğrulanmalı"
                } else {
                    "Kariyer/duyuru kaynağı · açık ilan olduğu doğrulanmadı"
                }
                val verification = CareerHitProvenance.levelFor(hit.title, hit.url)
                json.put(
                    JSONObject()
                        .put("title", hit.title)
                        .put("url", hit.url)
                        .put("snippet", hit.snippet)
                        .put("source", CareerSourceCatalog.sourceName(hit.url))
                        .put("category", category)
                        .put("isSecondary", CareerSourceCatalog.isSecondary(hit.url))
                        .put("verificationLevel", verification.name)
                        .put("verificationLabel", verification.badgeLabel)
                        .put("eligibility", eligibility)
                        .put("listingStatus", listingStatus)
                        .put("profileMatchScore", score)
                        .put("profileMatchReason", CareerEligibility.profileMatchReason(hit.title, hit.snippet, role, city, eligibility))
                        .put("deadlineDate", CareerListingParser.deadlineDate(CareerListingParser.noticeText(hit.title, hit.snippet)) ?: "")
                        .put("deadlineStatus", CareerListingParser.deadlineStatus(CareerListingParser.noticeText(hit.title, hit.snippet)) ?: "")
                        .put("fingerprint", CareerSearchEngine.fingerprint(hit.title, hit.url))
                        .put("lastSeenAt", System.currentTimeMillis())
                )
            }

            if (batch.sourceHealth.isNotEmpty()) {
                CareerSourceHealthStore.save(prefs, batch.sourceHealth)
                batch.sourceHealth.forEach { sh ->
                    when {
                        sh.disabled -> AppDiagnostics.recordDisabled(applicationContext, "İş ve Kariyer", sh.name, sh.statusText)
                        sh.ok -> AppDiagnostics.recordSuccess(applicationContext, "İş ve Kariyer", sh.name, 200, sh.itemCount, sh.statusText)
                        else -> AppDiagnostics.recordError(applicationContext, "İş ve Kariyer", sh.name, null, sh.statusText)
                    }
                }
            } else {
                AppDiagnostics.recordSuccess(applicationContext, "İş ve Kariyer", "Günlük Tarama", 200, hits.size, "Tarama tamamlandı")
            }

            val partialWarning = if (batch.failedQueries > 0) {
                "${batch.successfulQueries}/${batch.totalQueries} arama sorgusu tamamlandı; sonuçlar kısmi olabilir. " +
                    (CareerSearchEngine.friendlyDiagnostics(batch.errorMessages.joinToString(" | ")) ?: "Bazı arama sorguları sonuç döndürmedi.")
            } else null
            // Only verified job-listing candidates trigger the "new job" notification.
            // Lottery, exam, student-program and general notice updates use their own process/news area.
            val freshJobForAlerts = fresh.filter { hit ->
                val status = CareerListingParser.deadlineStatus(
                    CareerListingParser.noticeText(hit.title, hit.snippet)
                )
                CareerContentClassifier.classify(hit.title, hit.snippet, hit.url).isJobListing &&
                    CareerListingParser.hasFutureDeadline(status) &&
                    CareerSourceCatalog.isTrustedUrl(hit.url) &&
                    !CareerSourceCatalog.isSecondary(hit.url)
            }
            val processEvents = CareerRecruitmentTracker.recordNew(prefs, hits)
            processEvents.forEach { event ->
                CareerMonitorScheduler.scheduleProcessReminders(applicationContext, event)
            }
            val actionableProcessEvents = processEvents.filter { event ->
                event.stage != "BAŞVURU / YENİ ALIM" &&
                    !CareerListingParser.isInactiveStatus(
                        CareerListingParser.deadlineStatus(
                            CareerListingParser.noticeText(event.title, event.snippet)
                        )
                    )
            }
            val now = System.currentTimeMillis()

            prefs.edit()
                .putStringSet("career_monitor_seen", boundedSeen)
                .putString("career_monitor_seen_order", seenOrderJson.toString())
                .putString("career_monitor_results", json.toString())
                .putLong("career_monitor_last_scan", now)
                .putString("career_monitor_last_slot", slot)
                .putString("career_monitor_last_run_type", if (manualRun) "Manuel" else "Otomatik")
                .putInt("career_monitor_new_count", freshJobForAlerts.size)
                .putInt("career_monitor_result_count", hits.size)
                .putBoolean("career_monitor_initialized", true)
                .putInt("career_monitor_successful_queries", batch.successfulQueries)
                .putInt("career_monitor_total_queries", batch.totalQueries)
                .putBoolean("career_monitor_is_running", false)
                .putString("career_monitor_last_error", partialWarning)
                .putString("career_monitor_empty_reason",
                    if (hits.isEmpty()) "Arama sorguları çalıştı ancak bu turda eşleşen ilan bağlantısı bulunamadı. Bu, kaynaklarda ilan olmadığı anlamına gelmez."
                    else "")
                .apply()

            val watchedCompanyMatches = CareerCompanyWatchStore.matchingHits(prefs, fresh)
            if (!manualRun) {
                val hasUpdates = freshJobForAlerts.isNotEmpty() ||
                    watchedCompanyMatches.isNotEmpty() ||
                    actionableProcessEvents.isNotEmpty()
                if (CareerQuietHours.isQuietHours(now)) {
                    if (hasUpdates) {
                        CareerQuietHours.accumulate(
                            prefs, freshJobForAlerts, watchedCompanyMatches, actionableProcessEvents, now
                        )
                    }
                } else {
                    val pendingMorning = CareerQuietHours.read(prefs)
                    if (pendingMorning != null) {
                        val mergedDigest = CareerQuietHours.accumulate(
                            prefs, freshJobForAlerts, watchedCompanyMatches, actionableProcessEvents, now
                        )
                        CareerQuietHours.clear(prefs)
                        CareerMonitorScheduler.notifyDigestSummary(
                            applicationContext, mergedDigest, isMorningDigest = true
                        )
                    } else if (hasUpdates) {
                        val categoryCount = listOf(
                            freshJobForAlerts.isNotEmpty(),
                            watchedCompanyMatches.isNotEmpty(),
                            actionableProcessEvents.isNotEmpty()
                        ).count { it }
                        if (categoryCount > 1) {
                            val batchDigest = CareerQuietHours.PendingDigest(
                                newJobCount = freshJobForAlerts.size,
                                sampleTitles = freshJobForAlerts.take(5).map { it.title },
                                watchedNames = watchedCompanyMatches.map { it.institution.displayName }.distinct(),
                                processCount = actionableProcessEvents.size,
                                updatedAtMs = now
                            )
                            CareerMonitorScheduler.notifyDigestSummary(
                                applicationContext, batchDigest, isMorningDigest = false
                            )
                        } else {
                            if (freshJobForAlerts.isNotEmpty()) {
                                CareerMonitorScheduler.notifyNewJobs(
                                    applicationContext, freshJobForAlerts.size, freshJobForAlerts.first(), slot
                                )
                            }
                            if (watchedCompanyMatches.isNotEmpty()) {
                                CareerMonitorScheduler.notifyWatchedInstitutions(
                                    applicationContext, watchedCompanyMatches
                                )
                            }
                            if (actionableProcessEvents.isNotEmpty()) {
                                CareerMonitorScheduler.notifyProcessUpdates(
                                    applicationContext, actionableProcessEvents
                                )
                            }
                        }
                    }
                }
            }
            runCatching {
                CareerLocalStore.migrateFromPrefsIfNeeded(applicationContext, prefs)
                val diffs = CareerLocalStore.upsertListings(
                    context = applicationContext,
                    hits = hits,
                    savedUrls = emptySet(),
                    markAsNotified = !manualRun
                )
                if (!manualRun && diffs.isNotEmpty()) {
                    CareerLocalSyncScheduler.notifyDiffEvents(applicationContext, diffs)
                }
            }
            androidx.work.ListenableWorker.Result.success()
        } catch (e: Exception) {
            AppDiagnostics.recordError(
                applicationContext,
                "İş ve Kariyer",
                "Günlük Tarama",
                null,
                e.message ?: "Tarama tamamlanamadı"
            )
            prefs.edit()
                .putBoolean("career_monitor_is_running", false)
                .putString("career_monitor_last_error",
                    "Tarama tamamlanamadı: ${e.message ?: "bağlantı veya kaynak hatası"}")
                .apply()
            val shouldFail = isStopped || (manualRun && runAttemptCount >= 1) || runAttemptCount >= 3
            if (shouldFail) androidx.work.ListenableWorker.Result.failure()
            else androidx.work.ListenableWorker.Result.retry()
        }
    }
}

