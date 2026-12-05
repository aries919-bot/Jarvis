# ILERLEME (en guncel durum; DEVIR_NOTU_4/5/6 ile oku)

## KESINLIKLE YAPILACAK
Devralan Claude buradan devam eder, her adimdan sonra bu dosyayi gunceller (kisisel bilgi yazma). Ayrintili plan: DEVIR_NOTU_6.md (sürüm 2, S1-S13; md dosya haritasi ve 'okundu/okunmadi' kaydi bolum 0 ve 0.1). Cem 'basla' demeden kod yok. AGENTS.md kurallari gecerli.

## Durum (5 Aralik 2026)
Cem: isi Claude yapsin, kucuk adimlar, her adim buraya, az token. Kucuk isler icin APK verme: birkac adim biriksin, tek derleme.
- Dal is/nitelik-yas-iptal, yerel HEAD a7e7df9 (S2, push yok). Merge YOK.
- ADIM 3a 61c939a CareerPositionParser (9 test); gercek ilan metninde 20 kadro ayrildi.
- ADIM 3b 4b7e893 ayrinti ekraninda kadro karti (profile gore gruplu).
- Derleme 47406563186 YESIL: testler, Lint, APK.
- APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk
- Derleme Claude oturumundan: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal
- Yerel test: android SDK yok; saf Kotlin dosyalari gradle icindeki kotlin derleyicisiyle sinanir.

- Telefon (22:29): kadro karti calisti, 27 pozisyon; Cem ornek uygulama gibi kisa satir + dokununca sart istedi.
- ADIM 3c a1b7999, derleme 47409471972 YESIL. Telefonda dogrulandi (22:47).
- ADIM 3d 93da1c8 + PDF duzeltmesi 03efbd5 (12.000 karakter gosterim siniri kaldirildi). Derleme 47412378550 YESIL.
- 391f9cc: ozet alanlari tum belge (120k), AI iki bolum. Uygunluk motoru bilerek hala 20k. Derleme 47414811626 YESIL.
- 23:07 telefon: PDF 9 sayfa, 31116 karakter okundu (dogrulandi).
- R1+R2 gonderildi (41595a8). Derleme 47416558274 HATALI (silinen fonksiyon); duzeltme 681f0c9.
- 5 Aralik: derleme 47417768847 YESIL. R3 TAMAM.
- 5 Aralik 00:12 telefon: PDF Oku calisti (Adli Tip ilani, 6 sayfa, PDFBox, 15937 karakter). Taranmis PDF/OCR denenmedi (R4 acik).
- 5 Aralik 00:41 Cem 13 sikayet gonderdi. DEVIR_NOTU_6 yazildi, sonra koddan dogrulanarak v2'ye guncellendi. Kod yazilmadi; Cem'in talimati bekleniyor.
- Koddan dogrulananlar: SBB yonlendirmesi ExternalLinks'te tek satir + SbbWebActivity hata ayiklama etkinligi; gun seridi yalniz ileriye 7 gun; sure dolan ilanlar seritten atiliyor; yayin tarihi yoksa ilk gorulme 'Yayimlandi' diye gosteriliyor (AGENTS.md ile celisir); liste/ozet SharedPreferences JSON'dan her seferinde hesaplaniyor, onbellek yok; ozet secili hedef moduna gore suzuluyor (ekrandaki secili cip EKPSS modu); CV icin 9 kriter ve profil alanlari CareerExpandedEligibility'de (ExtendedCandidateProfile); varsayilan kpssYear 2024 riski; katalogda Yerel Yonetimler ve Kariyer Kapisi yok.
- Okunmadi (ilgili adimda okunacak): CareerActivity.kt (UI, cipler, CV), CareerMonitor.kt, CareerSearchInfrastructure.kt, CareerFeatureSheets.kt.
- Cem AI Studio veya Codex'e is atmayi dusunuyor (karar yok). Plan: AI Studio'ya yalniz tek dosyalik isler (S8 gun seridi, S9 CV formu); depoya ekleme, test, derleme Claude'da.

- 5 Aralik 02:30: AI Studio gunluk kotasi doldu, S1-S12 paketi uretilmedi; model degistirme olmadi. Gelenler: KOD_HARITASI.md, CareerCvForm.kt, DayStrip.kt (derlenmedi, testler calistirilamadi: kotlinc yok). Bu 3 dosya depoya EKLENMEDI. AI Studio web (React) onizlemesi Android'e girmez; yalniz tasarim fikri (Film ve Dizi ekrani, kure).
- Harita 4 yerde 681f0c9 kodunda sinandi, DOGRU: ExternalLinks.kt:25, AndroidManifest:74, buildDayBuckets:276, buildCvPage:3068, adjustResize:45. DUZELTME: CareerActivity.kt 7556 satir (notta ~2800 yazmisti); Kariyer Kapisi katalogda VAR (CareerMonitor.kt 40, 53-54) ama adaptoru kapali (CareerSearchInfrastructure.kt 737-756); katalogda Yerel Yonetimler de var (98).
- 5 Aralik 02:45 S1 (madde 11) YAPILDI: 26e65a8 ExternalLinks.kt (SBB ilanDetay yerine https://kamuilan.sbb.gov.tr/ ana giris disarida acilir, kisa toast) + AndroidManifest SbbWebActivity satiri silindi; b4ea235 SbbWebActivity.kt silindi. Derleme henuz baslatilmadi, telefon testi yok.
- S1'de YAPILMADI: madde 10 (girisli sitelere yonlendirme) ve 12 ('Resmi ilan' dugmesi); ayrinti ekrani dugmeleri CareerActivity.kt 5143 ve 5175 civari, ayri adimda okunacak. openCareerListingUrl (CareerActivity 7528) hala ag cozumlemesi yapiyor; sonuc ExternalLinks'te ana girise doner (zarari yok, sonra sadelesir).
- 5 Aralik S2 YAPILDI (yerel commit a7e7df9, push YOK, derleme YOK, telefon testi YOK): MainActivity.kt renderConv (1731) chatBox.removeAllViews + chatScroll.fullScroll(FOCUS_DOWN) odagi ScrollView'a alip composer'dan klavyeyi dusurebilir; 3 yerde (1738, 1757, 1784) scrollTo(0, child.bottom) yapildi. Zip/dal MainActivity blob 0608b96 ayniydi. Kariyer ekraninda fullScroll yok; 462 addTextChangedListener yalniz konum listesini suzuyor (temiz). Aries AI kutusu ana ekrandaki sohbet (MainActivity). Telefonda dene: sohbet acikken cevap gelince klavye kapanmamali.

## Siradaki
1. S2 push + S1/S2 icin tek derleme (S3-S4 ile birlikte) + telefon testi: SBB ilaninda beyaz ekran yok; sohbette klavye kapanmiyor.
2. S3 cip tekrarlari ("Profil (9)" cipi), S4 Iptal gosterimi + 'Yeni ilan' tanimi, S5 onbellek, S6 acilis (styles.xml; ThemeSystem.kt'ye dokunma), S7 ayrinti titremesi, S8 gun seridi, S9 CV formu, S10 kaynaklar, S11 OCR testi, S12 kadro bazinda uygunluk + sabit alt cubuk, S13 AI Studio metni.
- Acik: "Tarih yok" grubu kontrol; gorev yeri tek il gorunuyor; il bazli kontenjan tablosu okunmuyor; uygunluk motoru 20.000 karakter.
