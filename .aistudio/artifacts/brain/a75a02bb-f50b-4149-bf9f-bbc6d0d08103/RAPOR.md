# Aries (Jarvis) — Güncel Teslim Raporu

**Paket:** `com.cem.jarvis` · **Teslim ZIP (Yalnızca Değişenler / Delta):** `Aries_Guncel.zip` (30 dosya, 258.272 bayt, `ZipFile.testzip() == None`, ikon/görsel/`.aistudio` hariç)  
**Yerel Derleme & Test Doğrulaması:** `compile_applet` başarılı · `gradle :app:testDebugUnitTest --console=plain` **211/211 test geçti** (0 hata, 0 atlanan).  
**Cihaz Çalışma Zamanı:** Emülatör/ADB ortamda olmadığı için gerçek ağ istekleri, OSM karo yükleme ve `WorkManager` bildirimleri **DOĞRULANMADI — telefonda denenmeli**.

---

## Son Tur Tamamlama Düzeltmeleri ("Yarım Kalan Bütün İşler")

1. **Piyasa Merkezi & Etkileşimli BIST Grafiği (`BistChartView.kt`, `FinanceActivity.kt`):**
   - `BistChartView` içindeki sabit `" ₺"` etiketi dinamik `unitSuffix` (`" puan"` BIST 100 için, `" ₺"` BIST hisseleri için) ile değiştirildi; kısa aralıklarda (`5G`) saatli, uzun aralıklarda (`1Y`) yıllı eksen tarih biçimi eklendi.
   - `showBistChartSheet(...)` içine `5G / 1A / 3A / 1Y` zaman aralığı seçicisi eklendi; `1A` önbellekten anında açılırken `5G`, `3A` ve `1Y` serileri asenkron `FinanceData.fetchYahooChart(...)` üzerinden yüklenip pencere içi önbellekte tutulur.
   - `showFinanceInfoSheet()` metni güncel gerçek kaynaklarla (`TCMB XML`, `Truncgil v4`, `Frankfurter`, `Yahoo Finance 15 dk gecikmeli BIST`, `Finnhub`) uyumlu hâle getirildi.

2. **İş & Kariyer Yaşam Döngüsü, Kaynak Sağlığı & OSM Harita Temizliği (`CareerActivity.kt`, `CareerOsmMap.kt`):**
   - `showSaved(...)` içinde `"Geçmiş"` yaşam döngüsü çipine basıldığında boş dönmesine yol açan filtre hatası giderildi (`targetStage == CareerLifecycleStage.GECMIS` seçildiğinde tamamlanmış/geçmiş kayıtlar gösterilir ve şerit rengi görsel olarak ayrıştırılır).
   - `buildTrackingPage()` içindeki `healthSummaryLabel` referansı `refreshMonitorStatus()` ile bağlandı; manuel tarama tamamlandığında veya ekrana geri dönüldüğünde kaynak sağlık özeti artık anlık güncellenir.
   - `showOsmJobMapSheet()` içine güvenli `WebViewClient` (harici üst çerçeve gezinmelerini engeller) ve pencere kapanışında `WebView` temizliği (`stopLoading`, `removeJavascriptInterface`, `destroy`) eklendi. `CareerOsmMapEngine.buildOsmHtml(...)` içinde OpenStreetMap karoları çevrimdışıyken görünür durum bildirimi (`Harita karoları çevrimdışı · Konum pimleri aktif`) eklendi.

3. **Ana Ekran Kısayolları & Asistan Kartı (`MainActivity.kt`):**
   - `buildAssist()` içindeki Borsa bölümü `"Piyasa ve Borsa"` olarak güncellendi; Finnhub anahtarı ekli olmasa da anahtarsız çalışan `Piyasa Merkezi` doğrudan açılabilir hâle getirildi.
   - `localCommand(...)` ve `"yardım"` yanıtına yeni modüllerin doğrudan ses/metin komutları eklendi (`spor haberleri` / `futbol haberleri`, `iş ve kariyer` / `iş ilanları`, `kpss`, `piyasa` / `piyasa merkezi`, `film ve dizi`).

---

## Önceki Fazlar Özeti (İş & Kariyer 1–6 + Debug Log + 2. Tur)

**Lisans ve Mimari Notu:** Kurum takibi ve 7 aşamalı ilan yaşam döngüsü modellemesinde **FreeHire** ve **OpenRoles (MIT Lisansı)** açık kaynak mimarisi uyarlanmıştır (`CareerFeatures.kt`). AGPL lisanslı hiçbir kod kullanılmamıştır. İŞKUR ve Kariyer Kapısı için otomatik kazıma, CAPTCHA/bot korumasını aşma veya gizlenmiş tarayıcı tekniği yoktur. Bütçe **0 TL**.

1. **Uygunluk Motoru (`CareerMonitor.kt`):** KPSS puanı/türü, öğrenim düzeyi, mezuniyet/bölüm, nitelik kodu, ehliyet ve sertifika kriterleriyle 4 sonuç (`Uygun / Kısmen uygun / Uygun değil / Doğrulanamadı`).
2. **Kaynak Kontrol Paneli (`CareerSearchInfrastructure.kt` & `CareerActivity.kt`):** Son başarılı tarama, son hata zamanı, açık ilan sayısı, eski veri etiketi (`>3 sa`) ve kaynak türü.
3. **Gelişmiş Filtreler (`CareerListingIntelligence.kt`, `CareerUiDomain.kt`, `CareerActivity.kt`):** Maaşı açıklananlar, Malatya ve 13 ilçesi, vardiya/çalışma biçimi, KPSS puan türü, son başvuru tarihine göre sıralama.
4. **Kurum / Şirket Takibi (`CareerFeatures.kt`, `CareerMonitor.kt`, `CareerActivity.kt`):** ASELSAN, TCDD, TÜBİTAK, TUSAŞ ve Belediyeler (`.bel.tr`) için yalnızca gerçek iş ilanlarında bildirim.
5. **7 Aşamalı İlan Yaşam Döngüsü (`CareerFeatures.kt` & `CareerActivity.kt`):** `Yeni → Başvuru açıldı → Başvuru yapıldı → Sınav → Kura → Sonuç → Geçmiş` (haberler iş ilanına karıştırılmaz).
6. **Harita ile İş Arama — 0 TL / OpenStreetMap (`CareerOsmMap.kt` & `CareerActivity.kt`):** Ücretli SDK veya konum izni gerektirmeyen `WebView` + HTML5 Canvas OSM karo görüntüleyici ve yerel konum çipleri.
7. **Canlı WorkManager 'Debug Log' Ekranı (`app/src/debug/AndroidManifest.xml`, `DebugLogActivity.kt`, `DebugLogRepository.kt`, `AppDiagnostics.kt`):** Yalnızca `BuildConfig.DEBUG` altında görünür; son 24 saatlik senkronizasyon hatalarını listeler.
8. **Haberler, KPSS, Futbol & Önbellek (`NewsEngine.kt`, `KpssEngine.kt`, `FootballEngine.kt`):** Doğrulanmış RSS kaynakları (`TRT`, `NTV`, `BBC Türkçe`, `AA`), `Spor / Futbol` ayrımı, Süper Lig maç günü bildirimi, `3 saat` önbellek + `6 saat` `WorkManager`.

---

## İzinler, Manifest ve Korunan Dosyalar

- **Ana Manifest (`app/src/main/AndroidManifest.xml`):** **Dokunulmadı.** (`POST_NOTIFICATIONS` izni gerekiyorsa mevcut manifest/çalışma zamanı izin akışına bağlıdır.)
- **Debug Manifest (`app/src/debug/AndroidManifest.xml`):** Yalnızca `DebugLogActivity` için debug derlemeye eklendi.
- **StreamResolver & MediaSourceBrowser:** **Dokunulmadı.**

| Korunan Dosya / Alan | Durum |
| :--- | :--- |
| `app/src/main/AndroidManifest.xml` | **Dokunulmadı** |
| `app/src/main/java/com/cem/jarvis/media/StreamResolver.kt` | **Dokunulmadı** |
| `app/src/main/java/com/cem/jarvis/media/MediaSourceBrowser.kt` | **Dokunulmadı** |
| `app/src/main/java/com/cem/jarvis/SecureStore.kt` | **Dokunulmadı** |
| `app/src/main/res/xml/network_security_config.xml` | **Dokunulmadı** |
| `debug.keystore*`, `signingConfigs`, `.pre-*` / `.v6yedek` dosyaları | **Dokunulmadı** |

---

## `Aries_Guncel.zip` İçeriği (30 Delta Dosya)

- **Debug Manifest (1):** `app/src/debug/AndroidManifest.xml`
- **Uygulama Kodu (21):** `Ai.kt`, `AppDiagnostics.kt`, `BistChartView.kt`, `CareerActivity.kt`, `CareerContentClassifier.kt`, `CareerFeatures.kt`, `CareerListingIntelligence.kt`, `CareerMonitor.kt`, `CareerOsmMap.kt`, `CareerSearchInfrastructure.kt`, `CareerUiDomain.kt`, `DebugLogActivity.kt`, `DebugLogRepository.kt`, `FinanceActivity.kt`, `FinanceData.kt`, `FootballEngine.kt`, `KpssEngine.kt`, `MainActivity.kt`, `NewsActivity.kt`, `NewsEngine.kt`, `Store.kt` (`app/src/main/java/com/cem/jarvis/` altında)
- **Birim Testleri (8):** `CareerContentClassifierTest.kt`, `CareerModuleFeaturesTest.kt`, `CareerSearchInfrastructureTest.kt`, `CareerUiDomainTest.kt`, `DebugLogTest.kt`, `FinanceDataTest.kt`, `FootballEngineTest.kt`, `NewsEngineTest.kt` (`app/src/test/java/com/cem/jarvis/` altında)

---

## Telefonda (Xiaomi 11T) Denenecekler Listesi
1. **BIST Grafiği & Zaman Aralığı:** `Piyasa Merkezi` içinde `XU100` (`puan` birimi) ve `THYAO` (`₺` birimi) kartlarına dokunup `5G / 1A / 3A / 1Y` grafik geçişlerini ve sürükleyerek fiyat okumasını kontrol edin.
2. **Asistan & Sesli/Metin Komutlar:** Ana ekrandan `"spor haberleri"`, `"iş ve kariyer"`, `"kpss"`, `"piyasa merkezi"`, `"film ve dizi"` komutlarını ve Asistan sekmesindeki `Piyasa Merkezi` butonunu deneyin.
3. **Yaşam Döngüsü (`Geçmiş` Çipi) & Kaynak Sağlığı:** `İş & Kariyer > Başvurular` altında `Geçmiş` çipinin tamamlanmış/olumsuz/geçmiş kayıtları listelediğini, `Takip` sekmesinde tarama sonrası kaynak sağlığı satırının güncellendiğini doğrulayın.
4. **OSM İş Haritası:** `Haritada Ara (OSM)` penceresini çevrimiçi ve uçak modunda açıp pim seçimini, çevrimdışı durum bildirimini ve kapatmada sorunsuz temizliği kontrol edin.
5. **Haberler, Futbol & Debug Log:** `Haberler` sekmesinde `Genel / KPSS & Kamu / Spor & Futbol` ayrımını, Ayarlar'dan Süper Lig takım seçimini ve `Debug Log` ekranındaki 24 saatlik senkronizasyon kayıtlarını kontrol edin.
