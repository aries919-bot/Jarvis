# Aries (Jarvis) — Güncel Teslim Raporu

**Paket:** `com.cem.jarvis` · **Teslim ZIP (Yalnızca Değişenler / Delta):** `Aries_Guncel.zip` (29 dosya, 253.919 bayt, `ZipFile.testzip() == None`, ikon/görsel/`.aistudio` hariç)  
**Derleme & Test:** `compile_applet` başarılı · `gradle :app:testDebugUnitTest --console=plain` **210/210 test geçti** (0 hata, 0 atlanan).

---

## Yeni Sürüm — İş & Kariyer Modülü Geliştirmeleri (1–6)

**Lisans ve Mimari Notu:** Kurum takibi ve 7 aşamalı ilan yaşam döngüsü modellemesinde **FreeHire** ve **OpenRoles (MIT Lisansı)** açık kaynak mimarisi uyarlanmıştır (`CareerFeatures.kt`). AGPL lisanslı hiçbir kod kullanılmamıştır. İŞKUR ve Kariyer Kapısı için otomatik kazıma, CAPTCHA/bot korumasını aşma veya gizlenmiş tarayıcı tekniği yoktur. Bütçe **0 TL**.

1. **Uygunluk Motoru (`CareerMonitor.kt` — `CareerEligibility.evaluateDetailed` & `profileFromCvAndPrefs`):**
   - **6 bağımsız eksen:** KPSS puanı/türü (`P94`/`P93`/`P3` + asgari puan), öğrenim düzeyi (`Ortaöğretim` / `Ön Lisans` / `Lisans` / `Öğrenci-Staj`), mezuniyet/bölüm, nitelik kodu (`2001`, `2023`, `2086`, `3290`), ehliyet sınıfı ve sertifika (`MYK`, `SRC`, `EKAT`, `Ustalık` vb.).
   - **4 sonuç:** `Uygun`, `Kısmen uygun`, `Uygun değil`, `Doğrulanamadı`. Mevcut `CareerEligibility.assess(...)` geriye dönük uyumluluk için korundu.
   - `CareerActivity.kt` ilan kartı özetinde sonuç rozeti, detay sayfasında (`showHitDetailSheet`) ise 6 satırlı kriter dökümü gösterilir.

2. **Kaynak Kontrol Paneli (`CareerSearchInfrastructure.kt` & `CareerActivity.kt`):**
   - `CareerSourceHealth` ve `CareerSourceHealthStore` üzerinden her kaynak için **son başarılı tarama**, **son hata zamanı**, **açık ilan sayısı** (`openListingCount`), **eski veri durumu** (`>3 sa` eşiği ile `Eski veri (>3 sa)` / `Güncel` / `Henüz taranmadı`) ve **kaynak türü** (`Kariyer Kapısı / e-Devlet`, `ÖSYM`, `İŞKUR`, `Belediye`, `Resmî Kurum`, `İlan Platformu` vb.) kalıcı olarak birleştirilir ve `showSourceHealthSheet()` panelinde listelenir.

3. **Gelişmiş Filtreler (`CareerListingIntelligence.kt`, `CareerUiDomain.kt`, `CareerActivity.kt`):**
   - **Maaşı açıklananlar** (`extractSalaryText`, yalnızca açık parasal tutar/`TL`/`₺` varsa ayrıştırılır; yıl veya KPSS puanı maaş sanılmaz; `"32.500 TL net"` gibi son ekli ifadeler desteklenir), **Malatya ve ilçeleri** (`Battalgazi`, `Yeşilyurt`, `Akçadağ`, `Arapgir`, `Arguvan`, `Darende`, `Doğanşehir`, `Doğanyol`, `Hekimhan`, `Kale`, `Kuluncak`, `Pütürge`, `Yazıhan`), **vardiya / çalışma biçimi** (`Vardiyalı`, `Tam zamanlı`, `Uzaktan / Hibrit`, `Sözleşmeli`), **KPSS puan türü** (`P94`, `P93`, `P3`, `KPSS'siz`, kesme işaretli `"KPSS'siz"` dahil) ve **son başvuru tarihine göre sıralama**.
   - İlanlar sekmesi ve Günlük Takip akışı için `showAdvancedFilterSheet(...)` açılır penceresi eklendi.

4. **Kurum / Şirket Takibi (`CareerFeatures.kt`, `CareerMonitor.kt`, `CareerActivity.kt`):**
   - **ASELSAN**, **TCDD / TCDD Taşımacılık**, **TÜBİTAK**, **TUSAŞ / TAI** ve **Belediyeler (`.bel.tr`)** için `CareerCompanyWatchStore` eklendi.
   - Takip sekmesine (`buildTrackingPage`) anahtar kartı konuldu; `CareerDailyWorker.doWork()` içinde yalnızca `CareerContentClassifier.classify(...).isJobListing == true` olan gerçek iş ilanları eşleştiğinde `notifyWatchedInstitutions(...)` (bildirim kanalı mevcut `POST_NOTIFICATIONS` denetimiyle) uyarı üretir.

5. **İlan Yaşam Döngüsü (`CareerFeatures.kt` & `CareerActivity.kt`):**
   - 7 standart aşama: **Yeni → Başvuru açıldı → Başvuru yapıldı → Sınav → Kura → Sonuç → Geçmiş**.
   - `CareerLifecycleMapper.inferStageForListing` yalnızca `isJobListing == true` kayıtlar için aşama döndürür; haberler/duyurular asla iş ilanı yaşam döngüsüne karıştırılmaz (`saveJob(hit)` içinde de reddedilir). Kaydedilen başvurular ekranında (`showSaved`), `buildApplicationsPage`, `updateJobStatus` ve `showFinishedApplications` içinde `"Geçmiş"` dahil tüm aşamalar tutarlı biçimde desteklenir.

6. **Harita ile İş Arama — 0 TL / OpenStreetMap (`CareerOsmMap.kt` & `CareerActivity.kt`):**
   - Ücretli harita SDK'sı, harici JS CDN bağımlılığı veya `ACCESS_FINE_LOCATION` izni olmadan `WebView` + saf HTML5 Canvas OpenStreetMap karo görüntüleyici (`https://tile.openstreetmap.org/...`, `© OpenStreetMap contributors`) ve yerleşik Türkiye il + 13 Malatya ilçe merkez koordinatlarıyla kümeleme (`CareerOsmMapEngine`).
   - Harita pimi seçildiğinde `AriesMapBridge.selectLocation(...)` ile ilan araması o il/ilçeye filtrelenir; ayrıca web yüklenemezse yerel konum butonları yedek olarak çalışır.

---

## Canlı WorkManager 'Debug Log' Ekranı (Yalnızca Debug Derlemeler)

- **Eklenen / Değişen Dosyalar:** `app/src/debug/AndroidManifest.xml`, `DebugLogRepository.kt`, `DebugLogActivity.kt`, `AppDiagnostics.kt`, `MainActivity.kt`, `NewsEngine.kt`, `FootballEngine.kt`, `FinanceActivity.kt`, `DebugLogTest.kt`
- **Özet:** Yalnızca `BuildConfig.DEBUG` altında görünür; `WorkManager` akışlarını ve son 24 saatlik senkronizasyon hatalarını canlı izleyip `RAPOR.md` biçiminde dışa aktarır.

---

## 2. Tur Düzeltmeler (Özet)

- **Haber Kategorileri & Tarih:** `KPSS & Kamu` tam kelime eşleşmesi, `Spor / Futbol` izolasyonu, statik kurum tabloları ve tarihsiz duyuruların elenmesi.
- **3 Saatlik Önbellek & 6 Saatlik WorkManager:** `ConditionalHttpCache` (`ETag` / `Last-Modified` / `304`), tüm modüllerde 3 saat TTL + çek-yenile.
- **Futbol & Piyasa:** TFF + TheSportsDB Süper Lig fikstürü; BIST günlük `%` değişimi ve önbellekleme.

---

### `Aries_Guncel.zip` İçeriği (29 Delta Dosya)
- **Debug Manifest (1):** `app/src/debug/AndroidManifest.xml`
- **Uygulama Kodu (20):** `Ai.kt`, `AppDiagnostics.kt`, `CareerActivity.kt`, `CareerContentClassifier.kt`, `CareerFeatures.kt`, `CareerListingIntelligence.kt`, `CareerMonitor.kt`, `CareerOsmMap.kt`, `CareerSearchInfrastructure.kt`, `CareerUiDomain.kt`, `DebugLogActivity.kt`, `DebugLogRepository.kt`, `FinanceActivity.kt`, `FinanceData.kt`, `FootballEngine.kt`, `KpssEngine.kt`, `MainActivity.kt`, `NewsActivity.kt`, `NewsEngine.kt`, `Store.kt` (`app/src/main/java/com/cem/jarvis/` altında)
- **Birim Testleri (8):** `CareerContentClassifierTest.kt`, `CareerModuleFeaturesTest.kt`, `CareerSearchInfrastructureTest.kt`, `CareerUiDomainTest.kt`, `DebugLogTest.kt`, `FinanceDataTest.kt`, `FootballEngineTest.kt`, `NewsEngineTest.kt` (`app/src/test/java/com/cem/jarvis/` altında)

---

### Korunan Dosyalar Kontrolü

| Korunan Dosya / Alan | Durum |
| :--- | :--- |
| `app/src/main/AndroidManifest.xml` | **Dokunulmadı** |
| `app/src/main/java/com/cem/jarvis/media/StreamResolver.kt` | **Dokunulmadı** |
| `app/src/main/java/com/cem/jarvis/media/MediaSourceBrowser.kt` | **Dokunulmadı** |
| `app/src/main/java/com/cem/jarvis/SecureStore.kt` | **Dokunulmadı** |
| `app/src/main/res/xml/network_security_config.xml` | **Dokunulmadı** |
| `debug.keystore*`, `signingConfigs`, `.pre-*` / `.v6yedek` dosyaları | **Dokunulmadı** |

---

### Telefonda (Xiaomi 11T) Denenecekler Listesi
1. **Uygunluk Motoru & Detay Dökümü:** `İş & Kariyer > İlanlar` altında bir ilanı açıp `Uygun / Kısmen uygun / Uygun değil / Doğrulanamadı` rozetini ve 6 eksenli kriter satırlarını kontrol edin.
2. **Kaynak Kontrol Paneli:** `Kaynak Kontrol Paneli` butonundan son başarılı tarama, son hata zamanı, açık ilan sayısı, eski veri etiketi ve kaynak türünü doğrulayın.
3. **Gelişmiş Filtreler:** `Gelişmiş Filtre` sayfasında `Yalnızca maaşı açıklananlar`, Malatya ilçesi (`Battalgazi`, `Yeşilyurt` vb.), vardiya/çalışma biçimi, `KPSS'siz`/puan türü ve son tarih sıralamasını test edin.
4. **Kurum Takibi & Bildirim:** `Günlük Takip > Kurum / Şirket Takibi` kartından ASELSAN/TCDD/TÜBİTAK/TUSAŞ/Belediyeler anahtarlarını açın (`POST_NOTIFICATIONS` izni verilmişken gerçek ilan eşleşmesinde bildirim gelir).
5. **7 Aşamalı Yaşam Döngüsü:** `Başvurular` ekranında aşama çiplerini (`Yeni → Başvuru açıldı → Başvuru yapıldı → Sınav → Kura → Sonuç → Geçmiş`) ve haber kayıtlarının kaydedilmesinin engellendiğini doğrulayın.
6. **OSM İş Haritası:** `Haritada Ara (OSM)` ile OpenStreetMap karolarının yüklendiğini ve bir il/ilçe pimine tıklanınca aramanın filtrelendiğini doğrulayın.
