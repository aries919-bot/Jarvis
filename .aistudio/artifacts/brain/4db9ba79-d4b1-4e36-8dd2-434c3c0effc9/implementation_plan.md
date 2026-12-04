# Aries (Jarvis) — Gerçek Veri, Hız ve Rakip Seviyesi İyileştirme Planı

Bu plan, Aries Android uygulamasının (Kotlin + Jetpack Compose + Views, 0 TL bütçe) telefonda gözlemlenen 6 temel sorununu kalıcı olarak gidermek ve **Haberler, KPSS, İş İlanları, Borsa/Piyasa ve Film/Dizi** modüllerini rakip uygulamalarla rekabet edebilecek tek elli, çevrimdışı dayanıklı, hızlı bir ürün seviyesine çıkarmak için hazırlanmıştır.

> [!IMPORTANT]
> **Onay Bekleyen Kararlar (Kod yazmadan önce seçiminizi belirtin):**
> 1. **Kütüphane ekleme onayı:** Aşağıdaki tabloda önerilen ücretsiz, MIT / Apache-2.0 lisanslı 3 yeni kütüphane (`jsoup` [HTML/entity temizliği], `prof18/RSS-Parser` [sağlam RSS/Atom ayrıştırma] ve `Vico` [Compose BIST/Altın grafiği]) projeye eklensin mi, yoksa mevcut `XmlPullParser` + özel Compose `Canvas` ile sıfır yeni bağımlılıkla mı ilerleyelim? *(Önerilen: `jsoup` + `Vico` eklemek; RSS tarafında kendi hafif `XmlPullParser` motorumuzu düzeltmek veya `RSS-Parser` kullanmak).*
> 2. **Uygulama önceliği:** Önce **Faz 1 (Acil Hata Onarımı: Haberler + ÖSYM SSL + Canlı Piyasa)** ile mi başlayalım, yoksa tüm fazları sırayla onaylayıp ilerleyelim mi?
> 3. **BIST Veri Gecikmesi:** 0 TL bütçe kısıtı gereği Borsa İstanbul verileri **15 dakika gecikmeli** ücretsiz kaynaklardan (`Bigpara` + `Yahoo Finance`) çekilecektir; arayüzde `"15 dk gecikmeli"` etiketi gösterilmesi onaylanıyor mu?

---

## 1. Genel Bakış ve Telefondaki 6 Sorunun Kök Nedeni

Kod tabanı incelemesinde cihazda yaşanan 6 sorunun tamamı doğrudan tespit edilmiştir:

1. **Genel Haberler Boş (Google Haberler 403 + BBC Türkçe HTTP 200 / 0 haber):**
   - *Google Haberler 403:* Haber motoru her istek öncesi `robots.txt` sorgusu yapıyor; `news.google.com/robots.txt` `/rss` yolunu botlara kapattığı için istek daha ağa çıkmadan uygulama içinde sentetik 403 ile reddediliyor.
   - *BBC Türkçe 200 / 0 haber:* XML ayrıştırıcısı katı DOM (`DocumentBuilderFactory` + `disallow-doctype-decl`) ve yalnızca `https://` ile başlayan `<link>` zorunluluğu nedeniyle CDATA / ad alanı / `http://` bağlantı veya XML varlık karakteri gördüğünde istisnayı yutup sessizce `0` öğe döndürüyor.
2. **İş ve Kariyer Haberleri Çöp (`######`, `DuyuruDetay`, `Kurumsal Kimlik`, `&Uuml;`, Ekim 2026 eski kayıtlar):**
   - Yerel ilan tarama sonuçları doğrudan haber akışına karıştırılıyor; HTML bağlantı ayıklayıcısı navigasyon linklerini (`Kurumsal Kimlik`, `DuyuruDetay`) ve Markdown `######` kalıntılarını elemiyor, yalnızca 7 HTML varlığını (`&amp;` vb.) çözüp `&Uuml;`, `&ouml;`, `&rsquo;` gibi ifadeleri ham bırakıyor ve tarih tazeliği filtresi uygulamıyor.
3. **İlanlar Az, Çoğu `--` veya Geçmiş, `"Doğrulanmadı"`:**
   - İlan taraması büyük ölçüde DuckDuckGo/Bing/Brave HTML arama özetlerine dayanıyor (sık bot koruması ve 150 karakterlik tarih içermeyen özet). JS ile yüklenen `kamuilan.sbb.gov.tr` statik `<a>` kazımasından veri vermediği için sonuç sayısı düşük ve son tarihler `"--"` kalıyor.
4. **KPSS Tarafı Yok:**
   - Kod içinde statik unvan/kadro listeleri bulunsa da kullanıcıya özel bir **KPSS Merkezi** (takvim, atama/tercih/kontenjan takibi, 2026 Ortaöğretim P94 hazırlık ve izleme listesi) ekranı bulunmuyor.
5. **Piyasa Eski ve Borsa Zayıf:**
   - Altın/döviz üçüncü taraf CDN yansısına (`MehmetAkgul/currency-api-tr`) dayanıyor ve 2 saati geçen her kayıt `"eski"` işaretleniyor; TCMB XML günde tek kez (15:30) güncellendiğinden gün içinde sürekli `"eski"` görünüyor. Finnhub ücretsiz planı ise BIST hisselerini hiç desteklemiyor; grafik ve endeks (`XU100`) yok.
6. **ÖSYM `Trust anchor for certification path not found` Hatası:**
   - `osym.gov.tr` TLS el sıkışmasında Android sistem güven deposunun doğrudan zincirleyemediği ara/kamu sertifikası eksikliği oluşuyor (masaüstü tarayıcılar ara sertifikayı AIA ile otomatik tamamladığı için telefonda patlayıp bilgisayarda açılıyor).

---

## 2. Rakip Karşılaştırma Tablosu

### A. İş İlanı, Kariyer ve KPSS Rakipleri

| Özellik | Kariyer.net | Eleman.net | İŞKUR Mobil | Kamu İlan (SBB) | Memurlar.net | KPSS Cepte | **Aries (Mevcut)** | **Aries (Hedef)** |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| Konuma göre yakındaki ilanlar (Malatya) | Var | Var (Harita) | Var | İl filtresi | İl etiketi | Yok | Sadece metin | İl/ilçe puanlı eşleşme + hızlı çip |
| Profil / meslek eşleştirme yüzdesi | Var | Var | Kısmi | Yok | Yok | Yok | Temel skor | Nitelik kodu + meslek + şehir skoru |
| Son tarihi geçmişleri otomatik eleme | Var | Var | Var | Var | Kısmi | Yok | Yetersiz (`--` çok) | Otomatik eleme + `"Süresi Dolan"` |
| Son tarihe göre sıralama ("Bugün biten") | Var | Var | Var | Var | Yok | Yok | Yok | Tek dokunuşlu sıralama & acil rozeti |
| Resmî PDF / kurum kaynak bağlantısı | Yok | Yok | Kısmi | Var (1 tık) | Var | Yok | Bağlantı var | Doğrulanmış rozet + önbellekli özet |
| Anlık yeni ilan / son gün bildirimi | Var | Var | Kısmi | Push var | Kısmi | Yok | WorkManager taslak | Güvenilir WorkManager + son gün alarmı |
| KPSS Ortaöğretim P94 tercih & nitelik kodu | Yok | Yok | Yok | Puan/öğrenim | Var (Haber) | Puan hesap | Statik metin | Adanmış KPSS sekmesi + P94/2023 araçları |
| KPSS sınav/atama takvimi + izleme listesi | Yok | Yok | Yok | Favori | Takvim haber | Var | Sadece 1 tarih | Canlı geri sayım + `"İzlemek İstediklerim"` |
| Deneme / soru çözümü / bilgi kartı | Yok | Yok | Yok | Yok | Yok | Ana özellik | Yok | P94 mini bilgi kartı & net hesaplayıcı |
| Çevrimdışı son veriyi gösterme | Kısmi | Kısmi | Kısıtlı | Kısmi | Kısmi | Var | Kısmi | Tam çevrimdışı anlık görüntü + tarih |

### B. Haber, Film/Dizi ve Borsa Rakipleri

| Modül & Rakip | Rakiplerde Öne Çıkan Özellikler | Aries Mevcut Durumu | Aries Hedefi |
| :--- | :--- | :--- | :--- |
| **Haberler** *(Bundle / Haberler)* | Doğrudan güvenilir RSS kaynakları, temiz özet, görselli kart, kategori filtresi, çevrimdışı okuma, tek elle alt/üst gezinti | Google RSS 403, BBC 0 haber, Kariyer haberinde çöp başlıklar & HTML entity | Direct RSS (`TRT`, `AA`, `NTV`, `BBC`), temiz özet, 30 gün tazelik, sıfır çöp |
| **Film/Dizi** *(JustWatch, Trakt, TV Time)* | Nerede izlenir (TR), izleme listesi (`Watchlist`), sezon/bölüm ilerleme çubuğu (`İzledim`), yeni bölüm takvimi & bildirimi, benzer/öneri akışı | TMDB keşif, TR platformu gösterimi, sonraki bölüm hatırlatıcısı var; **İzleme Listesi, Bölüm Takibi (İzledim) ve Öneriler zayıf/eksik** | Kalıcı `İzlemek İstediklerim` + `İzledim` ilerlemesi, yeni bölüm takvimi kartı, TMDB `/recommendations` öneri satırı |
| **Borsa/Piyasa** *(Foreks, Investing, Paratic, Matriks, Midas, Fintables)* | Canlı/gecikmeli BIST + XU100 endeksi, döviz/altın (Kapalıçarşı + TCMB), mum/çizgi grafik, % değişim rozetleri, favori listesi, fiyat alarmı, temel rasyolar (Fintables) | Döviz/Altın sürekli `"eski"`, BIST yok (Finnhub desteklemiyor), grafik yok, endeks yok | BIST (`Bigpara` + `Yahoo .IS`) + `XU100`, canlı `Truncgil v4` + `TCMB`, `Vico` grafik, % değişim, favori & alarm |

---

## 3. Bulunan Açık Kaynak GitHub Depoları Listesi

> [!NOTE]
> Lisans uyumluluğu kritiktir: **MIT** ve **Apache-2.0** lisanslı projeler/kütüphaneler doğrudan projeye dahil edilebilir. **GPL-3.0** lisanslı uygulamalar yalnızca UX ve mimari referans olarak incelenir; kod kopyalanmaz.

| Depo Adı (GitHub) | Ne İşe Yarar? | Lisans | Aries'e Uygunluk ve Kullanım Şekli |
| :--- | :--- | :---: | :--- |
| **`patrykandpatrick/vico`** | Jetpack Compose ve Views uyumlu modern çizgi/alan grafik kütüphanesi | **Apache-2.0** | **Tam uyumlu (Önerilen):** BIST hisseleri, `XU100` ve Altın/Döviz 7G/1A/3A fiyat grafikleri için doğrudan Gradle bağımlılığı olarak kullanılır. |
| **`PhilJay/MPAndroidChart`** | Klasik Android View tabanlı çok gelişmiş borsa/mum grafiği kütüphanesi | **Apache-2.0** | **Uyumlu (Alternatif):** `FinanceActivity` View tabanlı kalırsa yedek grafik seçeneğidir; Compose geçişinde `Vico` daha moderndir. |
| **`jhy/jsoup`** | Güvenli HTML5 ayrıştırıcı, seçici (`select`), eksiksiz HTML entity çözücü | **MIT** | **Tam uyumlu (Önerilen):** `&Uuml;`, `&rsquo;` hatalarını ve çöp menü/Markdown kalıntılarını sıfır hatayla temizlemek, resmî duyuru sayfalarından tarih/başlık ayıklamak için kullanılır. |
| **`prof18/RSS-Parser`** | Kotlin için hafif, Coroutine destekli RSS 2.0 & Atom XML ayrıştırıcı (CDATA/namespace uyumlu) | **Apache-2.0** | **Tam uyumlu (Önerilen):** BBC Türkçe ve tüm Türk haber RSS'lerindeki ayrıştırma hatalarını kökten çözer (veya hafif `XmlPullParser` iyileştirmesiyle ikame edilebilir). |
| **`chrisbanes/tivi`** | Google geliştiricisinin TMDB + Trakt tabanlı örnek Compose dizi takip uygulaması | **Apache-2.0** | **Uyumlu (Mimari Referans):** Film/Dizi ekranındaki bölüm takibi ("Sıradaki Bölüm") ve öneri/izleme listesi veri modeli için referans alınır. |
| **`ChrisKruegerDev/tmdb-kotlin`** (`app.moviebase:tmdb-api`) | Kotlin Coroutines tabanlı TMDB v3 istemcisi | **Apache-2.0** | **Uyumlu (İsteğe bağlı):** Mevcut Retrofit `Tmdb` arayüzümüz zaten çalışıyor; eksik `/recommendations` ve `/tv/airing_today` uç noktaları doğrudan eklenebilir. |
| **`saidsurucu/borsapy`** | BIST, döviz, fon, altın için ücretsiz veri uç noktalarını toplayan Python kütüphanesi | **Apache-2.0** | **Dolaylı Uygun (Uç Nokta Referansı):** Python olduğu için doğrudan eklenmez; ancak kullandığı ücretsiz uç noktaların (`Yahoo Finance`, `Bigpara` vb.) Kotlin istemcisini yazmak için referans alınır. |
| **`bahattinercan/tercihpusula`** | ÖSYM KPSS tercih kılavuzu ve kadro verilerini sıfır bağımlılıkla işleyen araç | **Açık Kaynak (GitHub)** | **Mimari Referans:** KPSS kadro/nitelik kodu (`2001`, `2023`, `3290`) filtreleme ve tercih listesi UX mantığı için referans alınır. |
| **`spacecowboy/Feeder`**, **`ReadYouApp/ReadYou`**, **`msasikanth/twine`** | Android için tam özellikli Material 3 RSS okuyucu uygulamaları | **GPL-3.0** | **Yalnız Görsel/UX Referans:** GPL-3.0 nedeniyle kod kopyalanmaz; yalnızca kart düzeni, okunmamış/önbellek deneyimi ve çevrimdışı okuma akışı örnek alınır. |

---

## 4. Önerilen Mimari ve 0 TL Çalışan Veri Kaynakları

### Sistem Mimarisi Diyagramı

```text
┌────────────────────────────────────────────────────────────────────────────┐
│                        ARIES ANDROID SUNUM KATMANI                         │
│   [Haberler]        [KPSS Merkezi]       [İlanlar]       [Borsa & Film]    │
└───────┬───────────────────┬──────────────────┬─────────────────┬───────────┘
        │                   │                  │                 │
┌───────▼───────────────────▼──────────────────▼─────────────────▼───────────┐
│               ORTAK DAYANIKLILIK VE ÇEVRİMDIŞI KATMANI                     │
│  • İlk Açılış: Anında Yerel Önbellekten Çizim (Son Bilinen Veri + Zaman)   │
│  • Ağ Katmanı: OkHttp / HttpURLConnection + Güvenli Kamu CA Config (.xml)  │
│  • Temizlik: Jsoup HTML & Entity Çözücü + Tarih & Tekilleştirme Filtresi   │
│  • Arka Plan: WorkManager (Haber 4s / Piyasa Alarm 30dk / KPSS & İlan 12s)  │
└───────┬───────────────────┬──────────────────┬─────────────────┬───────────┘
        │                   │                  │                 │
┌───────▼───────┐   ┌───────▼────────┐   ┌─────▼───────┐   ┌─────▼───────────┐
│ HABER MOTORU  │   │  KPSS MOTORU   │   │ İLAN MOTORU │   │ PİYASA & FİLM   │
│ 1.TRT Haber   │   │ 1.ÖSYM (+CA)   │   │ 1.Kamu İlan │   │ 1.Truncgil v4   │
│ 2.AA Gündem   │   │ 2.TRT/NTV KPSS │   │ 2.İŞKUR/Resmî│  │ 2.TCMB XML      │
│ 3.NTV / BBC   │   │ 3.Yerel Kılavuz│   │ 3.Kurum/Bld. │  │ 3.Bigpara JSON  │
│ (Yedek Zincir)│   │ 4.İzleme/Alarm │   │ 4.Malatya   │   │ 4.Yahoo .IS     │
└───────────────┘   └────────────────┘   └─────────────┘   └─────────────────┘
```

### Modül Bazlı Doğrulanmış Veri Kaynakları ve Çalışma Kanıtı (0 TL)

1. **Haberler Altyapısı (Google Haberler 403 & BBC 0 Haber Çözümü):**
   - **Birincil Doğrudan Yayıncı RSS'leri (Anahtarsız, robots.txt uyumlu):**
     - **TRT Haber:** `https://www.trthaber.com/sondakika.rss`, `gundem_articles.rss`, `turkiye_articles.rss`, `ekonomi_articles.rss` *(Standart RSS 2.0, doğrudan XML).*
     - **Anadolu Ajansı (AA):** `https://www.aa.com.tr/tr/rss/default?cat=guncel` *(Resmî kategori RSS beslemesi).*
     - **NTV:** `https://www.ntv.com.tr/turkiye.rss`, `gundem.rss`, `ekonomi.rss`, `teknoloji.rss` *(Standart RSS 2.0).*
     - **BBC Türkçe:** `https://feeds.bbci.co.uk/turkce/rss.xml` *(RSS 2.0 + `CDATA` + `<media:thumbnail>`).*
   - **Neden Şimdi Çalışacak? (Kanıt & Teknik Düzeltme):** Mevcut DOM ayrıştırıcısı yerine `RSS-Parser` / akış dostu `XmlPullParser` kullanılacak; `http://` ile gelen RSS `<link>` alanları güvenli biçimde `https://` ile normalize edilip kabul edilecek; `CDATA` düğümleri doğrudan okunacak. Böylece Google Haberler'in `robots.txt` engeline takılmadan 4 bağımsız Türk/uluslararası kaynaktan veri akacak.
   - **Kariyer Haberleri Temizliği:** İş ve Kariyer haberleri artık ham iş arama sonuçlarından beslenmeyecek; özel anahtar kelime filtresiyle (`KPSS`, `memur`, `kamu personel`, `İŞKUR`, `atama`, `sözleşmeli`, `belediye`) yukarıdaki temiz RSS akışlarından + doğrulanmış kamu duyurularından süzülecek. `Jsoup.parse(text).text()` ile `&Uuml;` gibi tüm HTML karakterleri, `######` Markdown izleri ve `"DuyuruDetay"`, `"Kurumsal Kimlik"` gibi navigasyon başlıkları elenecek; **30 günden eski veya geçersiz tarihli kayıtlar akışa girmeyecek**.

2. **ÖSYM TLS Hatası & KPSS Modülü:**
   - **TLS Sertifika Çözümü:** `res/xml/network_security_config.xml` tanımlanarak yalnızca `.gov.tr` / `osym.gov.tr` alan adları için sistem depolarına ek olarak doğrulanmış güncel ara/kamu sertifikaları (`res/raw/...`) güvenli güven çapası (`trust-anchors`) olarak eklenecek. *Asla tüm sertifikaları körü körüne kabul eden güvensiz TrustManager yazılmayacak.* Ek olarak sertifika hatası veren nadir durumlarda tarayıcıda açma kısayolu ve resmi PDF/takvim yerel yedeği gösterilecek.
   - **KPSS Kaynakları:** ÖSYM Duyurular + ÖSYM Sınav Takvimi (`osym.gov.tr`), Resmi Gazete / SBB Kamu İlan KPSS duyuruları, TRT/AA/NTV RSS içindeki `"KPSS / ÖSYM / P94 / Tercih"` süzgeci ve uygulama içi doğrulanmış **2026 KPSS Ortaöğretim (P94) Nitelik Kodları (`2001`, `2023`, `2086`) & Net/Puan Rehberi**.

3. **İş İlanları Altyapısı (Gerçek Tarihli ve Malatya Odaklı):**
   - **Kaynak Katmanı (Öncelik Sırasıyla):**
     1. *Resmî Kurum & Belediye Doğrudan Adaptörleri (Jsoup ile temiz ayrıştırma):* Malatya Turgut Özal Ünv., İnönü Ünv., Malatya Büyükşehir / Battalgazi / Yeşilyurt Belediyeleri, `ilan.gov.tr` kamu ilanları, `iskur.gov.tr/duyurular`, `kamuilan.sbb.gov.tr` (JSON/sayfa yapısı + tarayıcı derin link), `resmigazete.gov.tr`.
     2. *Güvenilir İş Platformu Keşif Bağlantıları:* İŞKUR e-Şube / Açık İş Haritası, Kariyer.net / Eleman.net (Malatya + Elektrik/Teknik filtreli tek dokunuşlu derin bağlantılar — bot koruması çıkarsa sahte veri yerine `"Resmî sitede canlı listeyi aç"` eylemi).
   - **Sıralama ve Eleme Kuralı:** `sonTarih < bugün` veya metinde `"başvurular sona erdi"` geçen tüm ilanlar aktif listeden otomatik çıkarılıp **Süresi Dolan** sekmesine taşınır. Aktif sekme varsayılan olarak **"Son Tarihi Yaklaşanlar (ve Malatya + Profil Uyumu)"** sırasıyla açılır; son tarihi bulunamayan ilanlar `"Tarih ilanda"` etiketiyle en alta alınır, uydurma tarih asla yazılmaz.

4. **Piyasa & Borsa (0 TL Canlı/Gecikmeli Zincir):**
   - **Döviz & Altın (Birincil + 2 Yedek):**
     - *Birincil (Canlı Serbest Piyasa Altın + Döviz):* `https://finans.truncgil.com/v4/today.json` (veya `/today.json`) — Anahtarsız JSON, `Alış`, `Satış`, `% Değişim`, `Tür` alanları ve anlık güncelleme zamanı içerir.
     - *İkincil (Resmî Döviz Referansı):* `https://www.tcmb.gov.tr/kurlar/today.xml` — İş günleri 15:30 resmi TCMB kuru; haftasonu ve sabah saatlerinde `"TCMB son iş günü kuru"` olarak şeffaf etiketlenir (haksız yere `"eski"` hatası verilmez!).
     - *Üçüncül (Küresel Döviz Yedeği):* `https://api.frankfurter.dev/v1/latest?base=USD&symbols=TRY,EUR,GBP` — ECB tabanlı anahtarsız JSON yedek.
   - **Borsa İstanbul (BIST & XU100 + Grafik):**
     - *BIST Anlık/15dk Gecikmeli Liste & Detay:* `https://bigpara.hurriyet.com.tr/api/v1/hisse/list` ve `.../api/v1/borsa/hisseyuzeysel/{KOD}` — BIST hisseleri, fiyat, günlük `%` değişim ve hacim verir (API anahtarı gerekmez).
     - *BIST Grafik & Endeks (`XU100.IS`, `THYAO.IS`):* `https://query1.finance.yahoo.com/v8/finance/chart/{KOD}.IS?interval=1d&range=1mo` (uygun `User-Agent` ile) — Zaman damgalı kapanış dizisi döndürür; `Vico` ile 1G / 1H / 1A / 3A grafik çizilir.
     - *ABD / Küresel Hisseler (İsteğe Bağlı):* Mevcut `Finnhub` (kullanıcı Ayarlar'dan anahtar girdiyse) korunur; ancak **Borsa ekranı artık Finnhub anahtarı olmasa da BIST + Döviz + Altın ile tam çalışır!**

5. **Önbellek, Hata Durumu ve WorkManager Stratejisi:**
   - **Önbellek-İlk (Cache-First):** Her ekran açılışta 0 ms'de yerel son veriyi çizer, arka planda taze veriyi ister; ağ yoksa üstte ince uyarı bandı (`"Çevrimdışı · Son güncelleme: 29.11 14:20"`) gösterilir.
   - **Hata Yönetimi:** Bir kaynak düşerse yalnızca o kaynak yedek kaynağa düşer ve `Ayarlar > Tanılama`ya yazılır; ekrandaki çalışan veriler silinmez.
   - **WorkManager Periyodik Yenileme:**
     - Fiyat Alarmları: 30 dakikada bir (pil/ağ kısıtlı).
     - Haberler & KPSS Duyuruları: 4–6 saatte bir arka plan yenilemesi + yeni KPSS atama/tercih ilanı varsa bildirim.
     - İlan & Son Başvuru Takibi: 12 saatte bir yenileme + izlenen ilana/KPSS tercihine 1 gün kala yerel hatırlatma.

---

## 5. Aşamalı Yol Haritası ve İş Yükü

| Faz | Kapsam | Öncelik | Tahmini İş Yükü | Çıktı / Doğrulama Kriteri |
| :---: | :--- | :---: | :---: | :--- |
| **Faz 1** | **Acil Kurtarma: Haberler + ÖSYM TLS + Canlı Döviz/Altın** | Kritik (1.) | Orta (1–2 oturum) | BBC & TRT/AA/NTV RSS çalışır; Kariyer haberinde 0 çöp/HTML hatası; Truncgil v4 + TCMB tazelik mantığı; `osym.gov.tr` TLS config. |
| **Faz 2** | **Borsa İstanbul (BIST) + Grafik + Alarm Yükseltmesi** | Yüksek (2.) | Orta (2 oturum) | `XU100` + BIST hisse listesi/arama (`Bigpara` + `Yahoo`), `Vico` 1H/1A grafik, favori listesi, % değişim ve fiyat alarmı. |
| **Faz 3** | **Adanmış KPSS Modülü (2026 P94 + Takvim + İzleme)** | Yüksek (3.) | Orta–Yüksek (2 oturum) | KPSS merkezi ekranı: sınav/tercih takvimi, 2026 P94 nitelik kodu & puan/net aracı, atama akışı ve `"İzlemek İstediklerim"` hatırlatıcıları. |
| **Faz 4** | **İş İlanları Yenileme (Tarih Eleme + Malatya Eşleşme)** | Yüksek (4.) | Orta (1–2 oturum) | Geçmiş ilanların otomatik elenmesi, son tarih sıralaması, Malatya öncelikli eşleşme rozetleri ve kaynak sağlığı kartı. |
| **Faz 5** | **Film/Dizi Geliştirme (İzleme Listesi + Bölüm Takibi)** | Orta (5.) | Küçük–Orta (1 oturum) | Kalıcı `İzlemek İstediklerim`, `İzledim` sezon/bölüm ilerlemesi, TMDB öneriler satırı. |
| **Faz 6** | **WorkManager Arka Plan Senkronu & Uçtan Uca Test** | Orta (6.) | Küçük–Orta (1 oturum) | Arka plan tazeleme işçileri, çevrimdışı senaryo birim testleri, Xiaomi 11T performans doğrulaması. |

---

## 6. Mobil Ekran Taslakları (Tek Elle Kullanım Odaklı)

### 1) Haberler Ekranı
```text
┌──────────────────────────────────────┐
│ ←  Haberler                  (i) [↻] │
│ [ Genel Haberler ] [ İş ve Kariyer ] │
│ Son güncelleme: 14:32 · TRT, AA, BBC │
│ [Tümü] [Gündem] [Ekonomi] [KPSS]     │  ← Yatay hızlı çipler
├──────────────────────────────────────┤
│ ┌──────────────────────────────────┐ │
│ │ TRT Haber · 12 dk önce           │ │
│ │ Merkez Bankası faiz kararını...  │ │
│ │ Kısa temiz özet (en fazla 2 sat) │ │
│ └──────────────────────────────────┘ │
│ ┌──────────────────────────────────┐ │
│ │ AA Gündem · 38 dk önce           │ │
│ │ 2026 KPSS tercih takvimi yayım.. │ │
│ └──────────────────────────────────┘ │
│         ↓ Kaydırarak 20'li yükle     │
└──────────────────────────────────────┘
```

### 2) KPSS Ekranı (Yeni / Ayrıştırılmış Merkez)
```text
┌──────────────────────────────────────┐
│ ←  KPSS 2026 Merkezi         (i) [↻] │
│ ┌──────────────────────────────────┐ │
│ │ YAKLAŞAN: KPSS-2026/2 Tercih     │ │
│ │ 17–24 Aralık 2026 · Kalan: 18g   │ │
│ │ [ÖSYM Takvim]    [+ Hatırlat]    │ │
│ └──────────────────────────────────┘ │
│ [Atamalar] [P94 Rehber] [İzlediklerim│
├──────────────────────────────────────┤
│ • Ortaöğretim P94 Hedef: [63.23]     │
│ • Alan Kodları: [2023 Elektrik] [2001]│
│ ┌──────────────────────────────────┐ │
│ │ [RESMÎ] ÖSYM · 2026/2 Duyurusu   │ │
│ │ Kontenjan ve nitelik özeti...    │ │
│ │ Son: 24.12.2026      [★ İzle]    │ │
│ └──────────────────────────────────┘ │
└──────────────────────────────────────┘
```

### 3) İlanlar Ekranı (İş ve Kariyer)
```text
┌──────────────────────────────────────┐
│ ←  İş ve Kariyer      [Malatya ▾][↻] │
│ [İlanlar][Aramalarım][Takip][CV][Biten]│
│ Sırala: [Son Tarih ▾]  [Resmî] [P94] │
├──────────────────────────────────────┤
│ ┌──────────────────────────────────┐ │
│ │ %88 Uyum · [RESMÎ DOĞRULANDI]    │ │
│ │ Turgut Özal Ünv. Elektrik Teks.  │ │
│ │ Malatya · Son Tarih: 12.12.2026  │ │
│ │ ⏳ 13 gün kaldı    [Başvur][★]   │ │
│ └──────────────────────────────────┘ │
│ ┌──────────────────────────────────┐ │
│ │ %74 Uyum · [İŞKUR Açık İş]       │ │
│ │ Malatya 1. OSB Bakım Teknisyeni  │ │
│ │ Son Tarih: İlanda doğrula        │ │
│ └──────────────────────────────────┘ │
└──────────────────────────────────────┘
```

### 4) Borsa ve Piyasa Ekranı
```text
┌──────────────────────────────────────┐
│ ←  Piyasa Merkezi            (i) [↻] │
│ Canlı (Altın/Döviz) · BIST 15dk gec. │
│ [Tümü] [BIST] [Döviz & Altın] [Alarm]│
├──────────────────────────────────────┤
│ ┌─ BIST 100 (XU100) ────────────────┐│
│ │ 9.845,20          ▲ +1.42% (Gün)  ││
│ │ ╱╲  ╱╲   ╱  [1G][1H][1A][3A]      ││  ← Vico Etkileşimli Grafik
│ │╱  ╲╱  ╲_╱   (Son 30 gün kapanış)  ││
│ └───────────────────────────────────┘│
│ HİSSE ARA: [THYAO, ASELS...        ] │
│ ┌──────────────────────────────────┐ │
│ │ ★ THYAO.IS · Türk Hava Yolları   │ │
│ │ 298,50 ₺    ▲ +1,85%   [🔔 Alarm] │ │
│ └──────────────────────────────────┘ │
│ ALTIN & DÖVİZ (Truncgil + TCMB)      │
│ • Gram Altın  Alış: --   Satış: --   │
│ • USD / TRY   Alış: --   Satış: --   │
└──────────────────────────────────────┘
```
*(Not: Taslaktaki rakamlar yalnızca yerleşim örneğidir; gerçek uygulamada tüm fiyatlar yalnızca canlı/önbellekli API'den okunur, veri yoksa `--` gösterilir.)*

---

## 7. Riskler ve 0 TL Kısıtı Nedeniyle Yapılamayanlar

1. **BIST Anlık (0 saniye) Emir Defteri / Derinlik Verisi:** Borsa İstanbul L1/L2 canlı lisansları ücretlidir (0 TL bütçeyle yasal olarak sağlanamaz). Bu nedenle BIST verileri **Bigpara + Yahoo Finance üzerinden ~15 dakika gecikmeli** sunulacak ve ekranda gecikme bilgisi açıkça belirtilecektir.
2. **e-Devlet / Kariyer Kapısı / İŞKUR e-Şube Giriş Duvarı:** Kullanıcının kendi e-Devlet oturumunu gerektiren kapalı sayfalardan otomatik veri çekmek güvenlik ve kullanım şartları gereği yapılamaz; bu kaynaklar uygulama içinden tek dokunuşla resmî sayfada/tarayıcıda açılır.
3. **Kamu Sitelerinde Yapısal HTML/TLS Değişiklikleri:** `kamuilan.sbb.gov.tr`, `osym.gov.tr` veya belediye siteleri tasarım ya da sertifika değiştirdiğinde adaptörler etkilenebilir. Risk, devre kesici (`ProviderCircuitBreaker`), çoklu kaynak yedeği ve `Ayarlar > Tanılama` üzerinden izlenerek azaltılır.
4. **Google Haberler RSS `robots.txt` Kısıtı:** Uygulama `robots.txt` kurallarına saygılı kaldığı sürece `news.google.com/rss` yolu kapalı kalacaktır; bunun yerine doğrudan **TRT Haber, Anadolu Ajansı, NTV ve BBC Türkçe** RSS akışları kullanıldığı için kullanıcı deneyimi olumsuz etkilenmez, aksine doğrudan kaynağa hızlı erişim sağlanır.
5. **Üçüncü Taraf Ücretsiz API Limitleri:** `Bigpara`, `Truncgil` ve `Yahoo Finance` resmî olmayan veya hız limitli ücretsiz uç noktalardır; dakikada aşırı istek atılırsa geçici 429/engelleme oluşabilir. Bu yüzden her modülde minimum yenileme aralığı, ETag/önbellek ve yedek kaynak zinciri zorunlu tutulacaktır.
