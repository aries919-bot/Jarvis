# DEVİR NOTU 6 (sürüm 2, 5 Aralık 2026): Aries Kariyer hız ve kullanım düzeltmeleri - herkese açık kopya, kişisel bilgi yok

## KESİNLİKLE YAPILACAK
- Notu alan Claude buradan devam eder. Önce bu not, sonra ILERLEME.md okunur. Kurallar için DEVIR_NOTU_4, örnek uygulama incelemesi için DEVIR_NOTU_5.
- Cem "başla" demeden kod yazılmaz, commit atılmaz.
- Her adım: (1) ilgili kodu oku, kod görmeden yama yok (2) küçük yama (3) saf Kotlin testi varsa çalıştır (4) commit (5) derle (6) Cem telefonda dener (7) ILERLEME.md güncelle.
- Her adımdan sonra, limit bitmeden, yapılanı ve sıradaki adımı ILERLEME.md'ye yaz.
- Depo herkese açık: ad, telefon, e-posta, CV metni, puan, anahtar hiçbir dosyaya yazılmaz.
- Dal is/nitelik-yas-iptal, HEAD 681f0c9. main ile birleştirme yok. git add -A yok, --force yok. Ai.kt, docs/, anahtarlar, Worker adresi değişmez.
- Cem kısa cevap ve Termux'ta tek tek komut ister; her komutun başında terminal adı yazılır. Bütçe 0 TL.

## 0. Depodaki md ve plan dosyaları (hepsi durum dalında)
- Kök: DEVIR_NOTU_4.md (kurallar), DEVIR_NOTU_5.md (örnek uygulama incelemesi), DEVIR_NOTU_6.md (bu dosya), ILERLEME.md (güncel kayıt), DURUM.md (26 Kasım, ChatGPT dönemi, H1 haber ve C1 Worker kapıları), AGENTS.md (çalışma ve güvenlik kuralları).
- docs/: HARITA.md (190 KB, Kasım görev sırası), NOT_C1.md (96 KB), TALIMAT.md, CHATGPT_KURALLARI.md, HABER_SEMA.md, GENEL_DUZELTME_PLANI.md (arşiv, doğrulanmamış tarama notu), EK_BULGULAR.md, DAL_TEMIZLIGI.md, JARVIS_GIZLILIK_ANALIZI.md, arastirma/.
- career/: kaynak_kayit.json, calisan_kaynaklar.json (24 Kasım kaynak denemesi), esube_kamu_ilanlari.json. gorevler/: görev kayıtları.
- DEVIR_NOTU_4/5/6 is/nitelik-yas-iptal dalında yok, yalnız durum dalında.
- Geçerlilik sırası: (1) Cem'in son talimatı (2) bu not ve ILERLEME.md (3) DEVIR_NOTU_4 kuralları (4) AGENTS.md. DURUM.md, HARITA.md, NOT_C1.md Kasım dönemi H1 (haber doğrulama, PR #71) ve C1 (Worker kamu feed, PR #12) işlerini anlatır; bu işin kapsamı dışındadır, o PR'lara ve dosyalara dokunulmaz.
- AGENTS.md'den bu işi bağlayan kurallar: yayın ve son başvuru tarihi tahmin edilmez, kanıt yoksa null kalır; robots.txt'e uyulur, giriş veya CAPTCHA aşılmaz, tarayıcı taklidi yok; CV, KPSS, e-Devlet verisi kodda, logda, yapay zekâ isteminde ve dış kontrol yüklerinde yer almaz; film/oynatıcı ve tema modüllerine dokunulmaz; denetle.py çalıştırılmaz (Groq'a diff gönderiyor); CI sonucu uydurulmaz.

## 0.1 Doğrulama kaydı: bu not nelere bakılarak yazıldı
- Okundu (tam): DEVIR_NOTU_4, ILERLEME, AGENTS.md, DURUM.md, GENEL_DUZELTME_PLANI.md, career/kaynak_kayit.json, career/calisan_kaynaklar.json; kod: AndroidManifest.xml, SbbWebActivity.kt, ExternalLinks.kt, CareerDashboardComponents.kt, CareerExpandedEligibility.kt (hepsi is/nitelik-yas-iptal dalı).
- Kod aramasıyla kısmen görüldü (yalnız varsayılan dal kopyası, eski olabilir): CareerSourceCatalog (CareerMonitor.kt), CV ekranı "Tamamlaman gereken bilgiler" metni (CareerActivity.kt).
- OKUNMADI, ilgili adımın başında okunacak: CareerActivity.kt (yaklaşık 2.800 satır, ekran düzeni, çipler, CV ekranı, klavye), MainActivity.kt (sohbet kutusu), CareerMonitor.kt (kaynak sağlığı, çekim), CareerSearchInfrastructure.kt, CareerFeatureSheets.kt, CareerLocalDbHelper.kt, CareerSyncWorkers.kt, HARITA.md, NOT_C1.md, TALIMAT.md, gorevler/.
- Bu yüzden aşağıdaki maddelerde "Doğrulandı" yazanlar koddan okunmuştur; "Hipotez" yazanlar okunmadan çıkarılmıştır ve yama için yetmez.

## 1. Durum
- Derleme 47417768847 YEŞİL. APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk
- Açık eski işler: uygunluk motoru ve belge özeti ilk 20.000 karaktere bakıyor; görev yeri tek il; kadro bazında uygunluk; sabit alt çubuk.

## 2. Telefon testi (5 Aralık, 00:12-00:41, 681f0c9 APK)
- PDF Oku çalıştı: Adli Tıp 181 sözleşmeli personel ilanı, 6 sayfa, PDFBox, 15.937 karakter, Türkçe karakterler tam. Metin tabanlı PDF; taranmış PDF ile OCR denenmedi (R4 açık).
- Ana ekran: 79/85 ilan okundu, Yayında 53, 7 günde kapanan 18, Yeni ilan 57 (2/3 kaynak). Üstteki çip satırında "Engelli memur adayı (EKPSS)" seçili görünüyor; bu seçiliyken Yayında 3 ve kapanan 2 oluyor.
- Günlere göre ilanlar şeridi bugünden ileriye 7 gün (Cmt 5 - Cum 11). Geçmiş gün yok. 5 Aralık için bir ekranda "1 hareket", diğerinde "0 hareket".
- Süresi Dolan'da İptal ilanı (üniversite) "Son Başvuru: 17 Aralık 2026"; başlıkta 14 kadro, satırda Kadro Sayısı "--".
- CV'im: tek büyük metin kutusu, altında "Tamamlaman gereken bilgiler".
- SBB ilan bağlantısı SbbWebActivity'de beyaz sayfa, üstte sarı hata ayıklama çubuğu "BASLADI: ...".

## 3. Koddan doğrulanan bulgular
- K1 (SBB). ExternalLinks.openExternalHttpsUrl içinde kamuilan.sbb.gov.tr alan adı için tek satır SbbWebActivity'ye yönlendiriyor. SbbWebActivity hata ayıklama etkinliği (sarı çubuk, Referer ile loadUrl); AndroidManifest'te ".SbbWebActivity" kayıtlı. Kök neden (4 Aralık, curl): Referer olmadan ilanDetay sahte 404 döner; dış tarayıcı Referer göndermez, yani ilanDetay (kod parametreli) bağlantı dış tarayıcıda da açılmaz.
- K2 (gün şeridi). CareerDashboardEngine.buildDayBuckets yalnız bugünden ileriye bakar (offset 0 until dayCount, varsayılan 7); geçmiş yok. Olay türleri: Son gün, Başlıyor, Yayımlandı.
- K3 (süresi dolanlar şeritte yok). collectRichListings süresi dolmuş ilanları atlar (deadlineSummary.isExpired ise continue); bu yüzden geçmiş günlerde Son gün olayı hiç oluşmaz.
- K4 (yayın tarihi karışıklığı). CareerRichListing.publishDayMs, yayın tarihi okunamazsa "ilk görüldüğü gün"e düşer (seenAt) ve olay yine "Yayımlandı" etiketiyle gösterilir. AGENTS.md "yayın tarihi tahmin edilmez" der; ilk görülme gerçek yayın tarihi gibi sunuluyor. Düzeltme: ayrı bayrak ve ayrı etiket "İlk görüldü".
- K5 (liste ve özet kaynağı). Veri SharedPreferences içinde: "career_monitor_results" JSON dizisi ve CareerListingDetailStore. collectRichListings her çağrıda JSON'u çözer, ilanları ikili karşılaştırarak tekilleştirir (areDuplicates, ikinci dereceden), her ilanı sınıflandırır ve analiz eder. Önbellek yok; her ekran kurulumunda yeniden hesaplanıyor olabilir (hangi iş parçacığında olduğu CareerActivity okunarak doğrulanacak). CareerLocalDbHelper'ın bu akıştaki rolü doğrulanmadı.
- K6 (özet sayıları). "Yeni ilan" değeri: bugün yayımlanan sayı sıfırsa kalıcı sayaç career_monitor_new_count kullanılır; bu yüzden 57 görünürken şeritte bugün 0 hareket olabilir. "2/3 kaynak": CareerSourceHealthStore'daki devre dışı olmayan kaynaklardan sağlıklı olan / toplam (toplam 3). "79/85 ilan okundu": kaynak sağlığındaki toplam okunan / aday sayısı. Özet, seçili hedef moduna göre süzülmüş listeden hesaplanıyor ve ekranda süzgeç belirtilmiyor.
- K7 (çipler). Hedef modları: Profilime göre, Memur adayı (KPSS), Engelli memur adayı (EKPSS), Akademik (CareerTargetMode; tercih anahtarı career_target_mode_v1). İkinci çip satırı (Profil (9), İŞKUR / İUP, EKPSS, Akademik) aynı adları tekrar ediyor. "Profil (9)" içindeki 9'un anlamı doğrulanmadı.
- K8 (9 kriter). CareerExpandedEligibility 9 kriter değerlendirir ve profil alanlarını CareerExpandedEligibility.loadProfile/saveProfile ile "career_extended_profile_v1" anahtarında tutar:
  1. Eğitim: educationLevel (ortaöğretim, ön lisans, lisans), formalEducation (örgün), bölüm anahtar kelimeleri ve CV metni
  2. KPSS: kpssYear, kpssType (P94, P93, P3), kpssScores (üç türün puanı)
  3. Sertifika / Belge: certificatesText (ehliyet sınıfı, SRC, MYK, bilgisayar vb.)
  4. Yaş: birthYear
  5. İkamet / Görev Yeri: residenceCity (il)
  6. Cinsiyet: gender
  7. Boy / Kilo: heightCm, weightKg
  8. Askerlik: military (Yaptı, Tecilli, Muaf, Belirtilmedi)
  9. Nitelik Kodları ve Özel Koşullar: ilandaki ÖSYM nitelik kodları, bölüm ve CV metni ile eşleştirilir
  Risk: ExtendedCandidateProfile varsayılanları kpssYear = 2024 ve educationLevel = ön lisans; kullanıcı girmediyse bu değerler sessizce kullanılır. 2027'de kpssYear 2024 olan profil "geçerlilik aşıldı" sonucu verir. Form bu alanları açıkça sormalı.
  Uygunluk taraması MAX_SCAN_CHARS = 20.000; özet çıkarımı da 20.000 (CareerDashboardEngine.MAX_EXTRACT_CHARS).
- K9 (CV ekranı metni, eski kopya). "Tamamlaman gereken bilgiler" 5 maddedir: ad-soyad ve iletişim; lise adı ve mezuniyet yılı; staj / iş deneyimi; sertifika, ehliyet, ek belgeler; projeler. Bunlar CV içeriği ipuçlarıdır; 9 uygunluk kriterinin girdileri değildir.
- K10 (kaynaklar). CareerSourceCatalog (CareerMonitor.kt, varsayılan dal kopyası) şunları listeler: ÖSYM duyuruları, Kamu İlan Sistemi (SBB), İŞKUR e-Şube, İŞKUR Açık İş Haritası, ilan.gov.tr, Resmî Gazete ve diğerleri. Yerel Yönetimler Portalı ve Kariyer Kapısı bu kopyada bulunmadı. 24 Kasım kaynak denemesi (career/): iskur.gov.tr/duyurular sitemap ile 159 sayfa çalıştı; esube.iskur.gov.tr AcikIsIlanAra 0 ilan; resmigazete.gov.tr 0 ilan; csb.gov.tr ve osym.gov.tr robots belirsiz; euraxess çalıştı. Uygulamada ekranda yalnız 3 sağlık kaydı var (2/3).
- K11 (klavye). MainActivity windowSoftInputMode adjustResize; CareerActivity için tanım yok. Neden doğrulanmadı.

## 4. Şikâyetler: karar ve kabul ölçütü
1. Açılışta siyah ekran. Hipotez: tema arka planı ilk karede yok veya MainActivity açılışında ana iş parçacığında ağır iş var. Karar: styles.xml içinde windowBackground koyu renk (tema modülü dosyalarına dokunulmaz); ağır başlatma arka plana; önce süre ölçümü. Kabul: siyah kare yok, ilk ekran 2 saniyeden kısa.
2. Kariyer her girişte yükleniyor. Doğrulandı (K5): önbellek yok. Karar: hesaplanmış CareerRichListing listesi bellekte ve sonuç sürümüne (career_monitor_results değişim damgası) bağlı tutulur, ekran açılışında anında çizilir; hesaplama arka iş parçacığında; ağ yenilemesi yalnız Yenile düğmesi veya son başarılı çekimden 6 saat sonra. Son güncelleme saati ekranda kalır. Kabul: ikinci ve sonraki girişlerde liste 1 saniyeden kısa sürede görünür.
3. Ayrıntı ekranı titremesi. Hipotez: uygunluk asenkron hesaplanıp ekran yeniden kuruluyor. Karar: sonuç ilan kimliği + metin özeti + profil sürümü anahtarıyla saklanır; hesap sürerken sabit yükseklikli yer tutucu, bitince yalnız o kart güncellenir. Kabul: açılışta kayma yok.
4. Geçmiş günler. Doğrulandı (K2, K3, K4). Karar: şerit yatay kaydırılır, 14 gün geri ve 14 gün ileri, açılışta bugün. Geçmiş günlere son 14 günde süresi dolan ilanlar yalnız Son gün olayıyla ("Süresi doldu" etiketi) eklenir; Süresi Dolan sekmesi ayrı kalır. Yayın tarihi okunamayanlar ilk görüldüğü günde "İlk görüldü" etiketiyle gösterilir, "Yayımlandı" denmez; yayın tarihi alanına ilk görülme yazılmaz. Dün ve eski günler seçilince o günün olayları listelenir; olay yoksa "Bu gün için kayıt yok". Geçmiş 90 gün tutulur. Kabul: 14 gün öncesine kadar her günün listesi açılır.
5. Sayfa uzunluğu ve Yeni ilanlar. Karar: ana ekran sırası: başlık, konum, tek satır sekmeler, tek satır çipler, gün şeridi, seçili günün listesi. Bugünün özeti tek satır ve süzgeç rozeti taşır (K6). "Yeni ilan" yalnız bugün yayımlananı sayar; kalıcı sayaç "son yenilemede yeni" adıyla ayrı yazılır. Yeni ilanlar ve Son başvurular grafikleri katlanır "İstatistik" kartına taşınır; çubuğa dokununca o günün ilanları açılır. Liste ilk 20 kayıt, "Daha fazla". Gelişmiş Filtre, Haritada Ara, Kaynak Kontrolü menüye. Kabul: ilk ekranda içerik kaydırmadan başlar.
6. Yinelenen çipler. Doğrulandı (K7). Karar: tek çip satırı; hedef modu (Profilime göre, KPSS, EKPSS, Akademik) bir kez; ikinci satırdaki yinelenenler ve "Profilim" kaldırılır; hangisinin silineceği her çipin tıklama koduna bakılarak seçilir; "Profil (9)" çipinin anlamı kodda doğrulanmadan dokunulmaz. Seçili mod ekranda her zaman görünür kalır (seçili çip ekran dışına kaymaz). Kabul: her ad bir kez.
7. İptal ilanı "Son 17 Aralık". Karar: İptal ilanında kırmızı "İPTAL" rozeti; "Son Başvuru" yerine "İptal edildi", eski tarih gri küçük "eski son tarih: 17 Aralık"; kadro sayısı ve uygunluk satırı gizlenir. Kabul: Süresi Dolan'da gelecek tarih gösteren satır yok.
8. CV formu. Doğrulandı (K8, K9). Karar: CV'im iki parça olur. (A) "Uygunluk için 9 kritik bilgi": doğum yılı, cinsiyet, boy, kilo, ikamet ili, askerlik, örgün öğrenci, öğrenim düzeyi, KPSS yılı, KPSS puan türü ve puanları (P94, P93, P3), sertifika ve ehliyet, bölüm; her alan ayrı kutu veya seçim, üstte "N/9 tamam". Mevcut ExtendedCandidateProfile ve loadProfile/saveProfile yeniden kullanılır, yeni saklama yok; var olan "Detaylı Profil" sayfası (Cem butonu göremedi) bu forma taşınır. Varsayılanlar (kpssYear 2024, öğrenim düzeyi) boş başlar ve açıkça sorulur. (B) "CV metni": 5 başlıklı serbest alan (iletişim, lise ve yıl, staj/deneyim, sertifika/ehliyet, projeler), her biri ayrı kutu; eski tek metin kutusu "Gelişmiş: yapıştır" altında katlı, kendi kaydırmasıyla. Kişisel alanlar buluta ve yapay zekâ istemine gitmez (AGENTS.md; Privacy.sanitizeCloudText korunur). Uygunluk ayarı yalnız burada yapılır; ilan ayrıntısında yalnız "Profili düzenle" kısayolu olur. Kabul: tüm alanlar formda, ekran kaydırılır, kaydedince çip güncellenir.
9. Kaynaklar gerçekten çekiliyor mu. Kısmen doğrulandı (K10). Karar: kodda kaynak listesi ve sağlık kaydı çıkarılır; her kaynak Termux'ta curl ile denenir (SBB için Referer başlığıyla; kullanıcı-aracı taklidi yok); sonuç docs/KAYNAKLAR.md'ye yazılır. Kaynak Kontrolü ekranı her kaynak için ad, son başarılı çekim saati, ilan sayısı, hata gösterir. Yerel Yönetimler Portalı ve Kariyer Kapısı katalogda yoksa "takip edilmiyor" yazılır; girişli kaynaklar çekilmez, yalnız yönlendirilir (AGENTS.md).
10. Girişli sitelere yönlendirme. Karar: "Başvur" düğmesi kaynağa göre: Kariyer Kapısı için kariyerkapisi.gov.tr, İŞKUR için iskur.gov.tr, e-Devlet gerektirenlerde not "e-Devlet ile giriş gerekir". Dış tarayıcıda açılır; uygulama içi tarayıcı yok. Adresler kodlanmadan önce curl ile doğrulanır.
11. SBB beyaz ekran. Doğrulandı (K1). Karar: SbbWebActivity.kt silinir, manifest satırı silinir, ExternalLinks.kt'deki SBB yönlendirme satırı silinir. SBB ilanında dış bağlantı ana giriş https://kamuilan.sbb.gov.tr olur; ilan bilgileri uygulamadaki PDF/OCR özetinden okunur. Kabul: beyaz ekran ve sarı çubuk yok.
12. PDF'e gitmek şart değil. Karar: "Resmî ilan" düğmesi yalnız dış kaynağı açar; kadro, şart, tarih, belge bilgisi uygulamadaki PDF özetinden gelir. 4 Aralık kararı geçerli: PDF seçici otomatik çalışacak, elle seçim yalnız yedek.
13. Aries AI klavye. Hipotez (K11): yazı kutusu her değişiklikte yeniden kuruluyor veya ekran periyodik yenilemeyle baştan çiziliyor; odak kayboluyor. Hem ana sohbet kutusu hem Kariyer içindeki Aries AI kutusu bakılır. Aranacak desenler (Termux grep, tek tek): addTextChangedListener, removeAllViews, setContentView, clearFocus, hideSoftInputFromWindow, requestFocus, windowSoftInputMode. Kabul: 10 ardışık mesaj klavye kapanmadan yazılır.

## 5. Adım planı (her biri ayrı commit ve derleme)
- S1 SBB beyaz ekranı kaldır, dış girişleri düzenle (madde 10, 11, 12). Dosyalar: ExternalLinks.kt, SbbWebActivity.kt (sil), AndroidManifest.xml, ilan ayrıntısı düğmeleri.
- S2 Aries AI klavye (madde 13). Dosyalar: MainActivity.kt, CareerActivity.kt.
- S3 Çip tekrarları ve menü sadeleştirme (madde 6). Dosyalar: CareerActivity.kt, CareerDashboardComponents.kt.
- S4 İptal ilanı gösterimi, özet süzgeç rozeti, "Yeni ilan" tanımı (madde 7, 5). Dosyalar: CareerListingIntelligence.kt, CareerUiDomain.kt, CareerDashboardComponents.kt (buildTodayOverview).
- S5 Önbellek ve anında açılış (madde 2). Dosyalar: CareerDashboardComponents.kt (collectRichListings), CareerActivity.kt, CareerSyncWorkers.kt. Önce süre ölçümü.
- S6 Soğuk açılış siyah ekranı (madde 1). Dosyalar: styles.xml, MainActivity.kt. ThemeSystem.kt'ye dokunulmaz.
- S7 Ayrıntı ekranı titremesi, uygunluk önbelleği (madde 3). Dosyalar: CareerExpandedEligibility.kt (önbellek anahtarı), CareerActivity.kt.
- S8 Gün şeridi geçmiş günler, ilk görüldü etiketi, kısa sayfa, istatistik katlama (madde 4, 5). Dosyalar: CareerDashboardComponents.kt (buildDayBuckets, collectRichListings, CareerRichListing), CareerActivity.kt.
- S9 CV formu (madde 8). Dosyalar: CareerActivity.kt, CareerFeatureSheets.kt, CareerExpandedEligibility.kt (yalnız varsayılanlar); yeni CareerCvForm.kt.
- S10 Kaynak doğrulama ve Kaynak Kontrolü ekranı (madde 9). Dosyalar: CareerMonitor.kt, CareerSearchInfrastructure.kt; yeni docs/KAYNAKLAR.md.
- S11 Taranmış PDF telefon testi (R4); Cem uygun PDF seçince, diğerlerinden bağımsız.
- S12 Eski plan: uygunluk sonucu kadro bazına bağlanır, 20.000 karakter sınırları (MAX_SCAN_CHARS, MAX_EXTRACT_CHARS) kalkar; ayrıntı ekranı sade + sabit alt çubuk Resmî ilan | Uygun muyum | Başvur (DEVIR_NOTU_5 sırası 1-2).
- S13 AI Studio görev metni, yalnız Cem isteyince. AI Studio'ya yalnız tek dosyalık işler: CareerCvForm.kt (S9) ve gün şeridi bileşeni (S8). Ekleme, test, derleme Claude'da. AI Studio çıktısı kod okunmadan eklenmez; ZIP'teki eski dosyalar yamalı dosyaların üstüne yazılmaz.

## 6. Test yöntemi
- Saf Kotlin dosyaları (gün kovası, İptal ayrımı, önbellek anahtarı, ilk görüldü etiketi) gradle içindeki kotlin derleyicisiyle yerelde sınanır; Android SDK yok.
- Derleme: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal; üç BUILD SUCCESSFUL aranır.
- Telefon: Cem APK'yı kurar, kabul ölçütüne bakar, ekran görüntüsü veya kısa not gönderir.

## 7. Çalışma düzeni
- Her adım bitince tek satır sonuç; Cem "başla" veya "push" demeden sonraki adıma geçilmez.
- Kota tasarrufu: uzun açıklama yok; gerekçe yalnız Cem isterse.
