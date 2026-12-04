# DEVİR NOTU 6: Aries Kariyer ve hız/kullanım düzeltmeleri (5 Aralık 2026) - herkese açık kopya, kişisel bilgi yok

## KESİNLİKLE YAPILACAK
- Notu alan Claude buradan devam eder. DEVIR_NOTU_4 (kurallar), DEVIR_NOTU_5 (örnek uygulama incelemesi) ve ILERLEME.md ile birlikte okunur. Çelişki olursa en yeni tarihli kayıt geçerli.
- Cem "başla" demeden kod yazılmaz, commit atılmaz. Bu not yalnız plandır.
- Her adım aynı sırayla yürür: (1) ilgili kodu oku (kod görmeden yama yok) (2) küçük yama (3) saf Kotlin testi varsa çalıştır (4) commit (5) derle (6) Cem telefonda dener (7) ILERLEME.md güncellenir.
- Her adımdan sonra, limit bitmeden, yapılanı ve sıradaki adımı ILERLEME.md'ye yaz.
- Depo herkese açık: ad, telefon, e-posta, CV metni, puan, anahtar hiçbir dosyaya yazılmaz. Ekran görüntüsünde kişisel bilgi varsa dosyaya taşınmaz.
- Dal is/nitelik-yas-iptal, HEAD 681f0c9. main ile birleştirme yok. git add -A yok, --force yok. Ai.kt, docs/, anahtarlar, Worker adresi değişmez.
- Cem kısa cevap ve tek tek Termux komutu ister; her komutun başında hangi terminal olduğu yazılır. Bütçe 0 TL, ücretli hiçbir şey yok.

## Durum
- Derleme 47417768847 YEŞİL (build + indirme-linki). APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk
- PDF okuyucu: ML Kit cihaz içi yazı tanıma eklendi (41595a8), silinen recognizeBitmap geri geldi (681f0c9).
- Açık eski işler: uygunluk motoru ve belge özeti ilk 20.000 karaktere bakıyor; görev yeri tek il; kadro bazında uygunluk; sabit alt çubuk.

## 1. Telefon testi (5 Aralık, 00:12-00:41, 681f0c9 APK)
- PDF Oku çalıştı: Adli Tıp 181 sözleşmeli personel ilanı, 6 sayfa, PDFBox, 15.937 karakter, Türkçe karakterler tam. Bu metin tabanlı PDF; taranmış (resimli) PDF ile OCR henüz denenmedi. R4 açık.
- İş & Kariyer ana ekranı: 79/85 ilan okundu, Yayında 53, 7 günde kapanan 18, Yeni ilan 57 (2/3 kaynak). Profil filtresi açılınca aynı alanlar Yayında 3 ve kapanan 2 oluyor; ekran filtrenin açık olduğunu söylemiyor.
- Günlere göre ilanlar şeridi yalnız bugünden ileriye 7 gün gösteriyor (Cmt 5 - Cum 11). Geçmiş gün yok.
- Süresi Dolan sekmesinde İptal ilanı (üniversite) "Son Başvuru: 17 Aralık 2026" yazıyor; başlıkta 14 kadro, satırda Kadro Sayısı "--".
- CV'im: tek büyük metin kutusu, "Tamamlaman gereken bilgiler" listesi altta; kutuda kaydırma yok.
- SBB ilan bağlantısı SbbWebActivity'de beyaz sayfa; üstte sarı hata ayıklama çubuğu "BASLADI: ..." görünüyor.

## 2. Cem'in şikâyetleri: tespit, karar, kabul ölçütü
Not: "Tespit" satırlarındaki neden tahminleri kod okunarak doğrulanacak; doğrulanmadan yama yok.

1. Açılışta siyah ekran, uygulama geç açılıyor.
   - Tespit: tema arka planı ilk karede yok veya MainActivity açılışında ana iş parçacığında ağır iş var (SecureStore, AppDiagnostics, ThemeSystem, veritabanı).
   - Karar: windowBackground koyu tema renginde olsun; ağır başlatmalar arka plana alınsın; önce süre ölçülsün.
   - Kabul: soğuk açılışta siyah kare yok, ilk ekran 2 saniyeden kısa.

2. İş & Kariyer her girişte baştan yükleniyor; ilanlar sabit, her an değişmez.
   - Tespit: ekran açılırken ağdan okuma ve yeniden hesaplama çalışıyor; CareerLocalDbHelper var ama liste ondan anında çizilmiyor olabilir.
   - Karar: açılışta liste yerel veritabanından anında çizilir. Ağ yenilemesi yalnız Yenile düğmesiyle veya son başarılı çekimden 6 saat sonra arka planda yapılır. Ekranda "son güncelleme saati" kalır.
   - Kabul: ikinci ve sonraki girişlerde liste 1 saniyeden kısa sürede görünür, dönen yükleme yok.

3. İlk ayrıntı açılışında ekran bir gidip geliyor, uygunluk sonradan geliyor.
   - Tespit: uygunluk sonucu asenkron hesaplanıp tüm ekran yeniden kuruluyor.
   - Karar: sonuç ilan kimliği + metin özeti + profil sürümü anahtarıyla saklanır; profil değişmedikçe yeniden hesaplanmaz. Hesap sürerken sabit yükseklikli "hesaplanıyor" yer tutucusu görünür, bitince yalnız o kart güncellenir; ekran baştan kurulmaz.
   - Kabul: ayrıntı ekranı açılışında kayma ve titreme yok.

4. Geçmiş günler görünmüyor; günlere göre ilanlar, dün ve eski günler olmalıydı.
   - Karar: gün şeridi yatay kaydırılır, 14 gün geri ve 14 gün ileri. Açılışta bugün seçili. Dün ve eski günler seçilince o gün yayınlanan, başlayan ve kapanan ilanlar etiketli listelenir. Yayın tarihi okunamazsa "ilk görüldüğü gün" kullanılır ve kartta "ilk görüldü" yazar. Geçmiş 90 gün yerelde tutulur.
   - Kabul: dünkü ve 14 gün öncesine kadar her günün listesi açılır; kayıt yoksa "Bu gün için kayıt yok" yazar.

5. Sayfa aşağıya uzayıp gidiyor; Yeni ilanlar alanı yalnız gün sayısını gösteriyor.
   - Karar: ana ekran sırası: başlık, konum, tek satır sekmeler, tek satır profil çipleri, gün şeridi, seçili günün listesi. Bugünün özeti tek satır olur. Yeni ilanlar ve Son başvurular grafikleri katlanır "İstatistik" kartına taşınır; çubuğa dokununca o günün ilanları açılır. Liste ilk 20 kayıtla gelir, "Daha fazla" ile devam eder. Gelişmiş Filtre, Haritada Ara, Kaynak Kontrolü menüye alınır.
   - Kabul: ilk ekranda içerik kaydırmadan başlar; liste ilan satırlarıyla uzar, kontrol düğmeleriyle uzamaz.

6. Aynı çipler iki kez var (Akademik iki tane; EKPSS ve Profil de iki yerde).
   - Karar: tek profil çip satırı: Profil (9), İŞKUR / İUP, EKPSS, Akademik. "Profilim" ve yinelenen çipler kaldırılır. Profil (9) çipine dokununca CV'im açılır. Hangi çipin silineceği kodda her birinin ne yaptığına bakılarak seçilir.
   - Kabul: her ad ekranda bir kez.

7. Süresi Dolan'da İptal ilanı "Son 17 Aralık" yazıyor.
   - Tespit: İptal kuralı ilanı süresi geçmişe taşıyor (doğru), ama ilanın eski son tarihi satırda olduğu gibi duruyor ve kadro sayısı İptal ilanında anlamsız.
   - Karar: İptal ilanında kırmızı "İPTAL" rozeti; "Son Başvuru" satırı yerine "İptal edildi" ve eski tarih gri küçük yazıyla "eski son tarih: 17 Aralık"; kadro sayısı ve uygunluk satırı gizlenir.
   - Ek: Bugünün özeti, filtre açıkken "Profil filtresi açık" rozeti taşır.
   - Kabul: Süresi Dolan listesinde gelecekte tarih gösteren hiçbir satır yok.

8. CV ekranı düz metin; yapıştırınca kaydırma yok. Gerçek doldurulacak alanlar olmalı, 9 kritik bilgi buradan girilmeli, ilana girip ayar yapmak gerekmemeli.
   - Karar: CV'im form olur. 9 kritik alan, mevcut "Tamamlaman gereken bilgiler" listesinden kodda okunarak alınır (ekran görüntüsünde ilk ikisi: ad-soyad ve iletişim; lise adı ve mezuniyet yılı; kalanlar kod okununca yazılır, uydurulmaz). Her alan ayrı kutu, doldurulunca yeşil işaret, üstte "N/9 tamam" ilerleme. Eski büyük CV metni "Gelişmiş: CV metni" başlığı altında katlı kalır; kendi kaydırması vardır. Kişisel alanlar buluta gitmez (Privacy.sanitizeCloudText kuralı korunur).
   - Uygunluk ayarı (öğrenim, KPSS puan türü ve puanı, bölüm, il) yalnız burada yapılır; ilan ayrıntısında yalnız "Profili düzenle" kısayolu olur.
   - Kabul: tüm alanlar formda; ekran kaydırılır; kaydedince Profil (9) çipi güncellenir.

9. Takip edilen kaynaklar gerçekten çekiliyor mu.
   - Hedef kaynak listesi (Cem'in gönderdiği görsel): Kamu İlan Sistemi (kamuilan.sbb.gov.tr), Yerel Yönetimler Portalı (yerelyonetimler.csb.gov.tr), ilan.gov.tr, Kariyer Kapısı (kariyerkapisi.gov.tr), İŞKUR (iskur.gov.tr), Resmî Gazete (resmigazete.gov.tr).
   - Durum: hangilerinin kodda gerçekten çekildiği ve her birinin kaç ilan getirdiği doğrulanmadı; ekranda "2/3 kaynak" yazıyor.
   - Karar: kodda kaynak listesi çıkarılır; her kaynak Termux'ta curl ile (SBB için Referer başlığıyla) denenir; sonuç docs/KAYNAKLAR.md'ye yazılır. Kaynak Kontrolü ekranı her kaynak için: ad, son başarılı çekim saati, ilan sayısı, hata. Girişli kaynaklar (Kariyer Kapısı, İŞKUR başvuru kısmı) çekilmez, yalnız yönlendirilir.

10. Girişli sitelere yönlendirme: İŞKUR ve Kariyer Kapısı girişli, e-Devlet ile giriliyorsa oraya girişe uygulama yönlendirsin.
   - Karar: ilan kaynağına göre "Başvur" düğmesi: Kariyer Kapısı ilanında kariyerkapisi.gov.tr, İŞKUR ilanında iskur.gov.tr, e-Devlet gerektirenlerde kısa not "e-Devlet ile giriş gerekir". Hepsi dış tarayıcıda açılır; uygulama içi tarayıcı yok.

11. SBB beyaz ekran; sitenin normal girişi açılsın.
   - Kök neden (4 Aralık, curl ile doğrulandı): Referer olmadan kamuilan.sbb.gov.tr/ilanDetay.aspx sahte 404 sayfası döndürüyor; dış tarayıcı bu başlığı göndermez. Bu yüzden ilanDetay (kod parametreli) bağlantı dış tarayıcıda da açılmaz.
   - Karar: SbbWebActivity silinir, manifestteki satırı silinir, ExternalLinks.kt içindeki kamuilan.sbb.gov.tr yönlendirme satırı silinir. SBB ilanlarında dış bağlantı ilan ayrıntısı değil ana giriş https://kamuilan.sbb.gov.tr olur; ilanın bilgileri uygulamada PDF/OCR özetinden okunur.
   - Kabul: SBB ilanında beyaz ekran ve sarı hata çubuğu yok; düğme tarayıcıda SBB ana sayfasını açar.

12. PDF'e gitmek şart değil; PDF'i zaten uygulama okuyor.
   - Karar: ayrıntıda "Resmî ilan" düğmesi yalnız dış kaynağı açar; asıl bilgi (kadro, şart, tarih, belge) uygulama içindeki PDF özetinden gelir. PDF yoksa kullanıcıya PDF seçtirmek zorunlu olmaz; 4 Aralık kararı geçerli: PDF seçici otomatik çalışacak, elle seçim yalnız yedek.

13. Aries AI yazarken klavye durmadan kapanıyor; her harften sonra kutuya yeniden dokunmak gerekiyor.
   - Tespit (hipotez): yazı kutusu her değişiklikte yeniden kuruluyor veya ekran periyodik yenilemeyle baştan çiziliyor; odak kayboluyor. AndroidManifest'te MainActivity adjustResize; CareerActivity için windowSoftInputMode tanımı yok. Hem ana sohbet kutusu (MainActivity.kt) hem Kariyer içindeki Aries AI kutusu (CareerActivity.kt) kontrol edilir.
   - Aranacaklar: addTextChangedListener içinden yapılan yeniden çizim, removeAllViews, setContentView, clearFocus, hideSoftInputFromWindow, requestFocus çağrıları.
   - Kabul: 10 ardışık mesaj klavye kapanmadan yazılır.

## 3. Adım planı (sıra ve gerekçe)
Sıra: önce küçük ve risksiz olanlar, sonra hız, sonra ekran düzeni, sonra CV formu, sonra kaynaklar, en sonda eski plan. Her satır ayrı commit ve ayrı derleme.

- S1 SBB beyaz ekranı kaldır ve dış girişleri düzenle (madde 10, 11, 12). Dosyalar: ExternalLinks.kt, SbbWebActivity.kt (sil), AndroidManifest.xml, ilan ayrıntısı düğmeleri.
- S2 Aries AI klavye (madde 13). Dosyalar: MainActivity.kt, CareerActivity.kt.
- S3 Çip tekrarları ve menü sadeleştirme (madde 6). Dosya: CareerActivity.kt, CareerDashboardComponents.kt.
- S4 İptal ilanı gösterimi ve özet filtre rozeti (madde 7). Dosyalar: CareerListingIntelligence.kt, CareerUiDomain.kt, CareerDashboardComponents.kt.
- S5 Yerel önbellek, anında açılış (madde 2). Dosyalar: CareerLocalDbHelper.kt, CareerMonitor.kt, CareerActivity.kt, CareerSyncWorkers.kt.
- S6 Soğuk açılış siyah ekranı (madde 1). Dosyalar: tema/stil, MainActivity.kt, ThemeSystem.kt. Önce süre ölçümü (AppDiagnostics).
- S7 Ayrıntı ekranı titremesi, uygunluk önbelleği (madde 3). Dosyalar: CareerExpandedEligibility.kt, CareerActivity.kt.
- S8 Gün şeridi, geçmiş günler, kısa sayfa, istatistik katlama (madde 4, 5). Dosyalar: CareerDashboardComponents.kt, CareerUiComponents.kt, CareerLocalDbHelper.kt.
- S9 CV formu, 9 alan (madde 8). Dosyalar: CareerFeatureSheets.kt, CareerActivity.kt, CareerFeatures.kt; yeni dosya CareerCvForm.kt.
- S10 Kaynak doğrulama ve Kaynak Kontrolü ekranı (madde 9). Dosyalar: CareerMonitor.kt, CareerSearchInfrastructure.kt; yeni docs/KAYNAKLAR.md.
- S11 Taranmış PDF telefon testi (R4). Cem uygun PDF seçince; S1-S10'dan bağımsız.
- S12 Eski plan: uygunluk sonucu kadro bazına bağlanır (20.000 karakter sınırı kalkar); ayrıntı ekranı sade + sabit alt çubuk Resmî ilan | Uygun muyum | Başvur (DEVIR_NOTU_5 ekleme sırası 1-2).
- S13 AI Studio görev metni (yalnız Cem isteyince). AI Studio'ya yalnız tek dosyalık işler verilir: yeni CareerCvForm.kt bileşeni (S9) ve gün şeridi bileşeni (S8). Depoya ekleme, test, derleme Claude'da kalır. Kural: AI Studio çıktısı kod okunmadan eklenmez; ZIP'teki eski dosyalar mevcut yamalı dosyaların üstüne yazılmaz.

## 4. Test yöntemi
- Saf Kotlin dosyaları (tarih/gün mantığı, İptal ayrımı, önbellek anahtarı) gradle içindeki kotlin derleyicisiyle yerelde sınanır; Android SDK yerelde yok.
- Derleme: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal; üç BUILD SUCCESSFUL aranır.
- Telefon: Cem APK'yı kurar, ilgili adımın kabul ölçütüne bakar, ekran görüntüsü veya kısa not gönderir.

## 5. Cem'in çalışma düzeni
- Her adım bitince tek satır sonuç; Cem "başla" veya "push" demeden sonraki adıma geçilmez.
- Kota tasarrufu: uzun açıklama yok; gerekçe yalnız Cem isterse.
