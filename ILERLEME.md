# ILERLEME (en guncel durum; DEVIR_NOTU_4/5/6 ile oku)

## KESINLIKLE YAPILACAK
Devralan Claude buradan devam eder, her adimdan sonra bu dosyayi gunceller (kisisel bilgi yazma). Ayrintili plan: DEVIR_NOTU_6.md (sürüm 2, S1-S13; md dosya haritasi ve 'okundu/okunmadi' kaydi bolum 0 ve 0.1). AGENTS.md kurallari gecerli. Cem 5 Aralik'ta "Claude yapsin, bensiz devam et" dedi: kucuk adimlar, her adim buraya, az token, kucuk isler icin APK yok (adimlar birikince tek derleme). Push ve main'e birlesme icin Cem'in acik onayi gerekir.

## Calisma yontemi (token tasarrufu)
- GitHub araci dosyayi yalniz TAMAMEN yazabiliyor; buyuk .kt (MainActivity 113 KB, CareerActivity 386 KB) bu yolla degistirilmez. Yamalar: Termux'ta sed veya korumali python betigi (yamalar/ klasoru, durum dali), yerel commit.
- TERMUX'TA /tmp YOK: betikleri $HOME (~) altina yaz. Ornek: git show origin/durum:yamalar/s5_onbellek.py > ~/s5.py
- Kodu okumak icin Cem'in yukledigi ZIP (jarvis-dec-4...zip, MainActivity dalla ayni blob 0608b96; CareerActivity ZIP'te 369 KB, dalda 386 KB: satirlar KAYIK, yama betikleri tam metin esler ve tutmazsa dosyayi degistirmez). ZIP yoksa: yalniz GitHub'dan okunabilen kucuk dosyalar (manifest, themes.xml) ve Cem'in Termux grep/sed -n ciktilari.
- Derleme: Cem veya Claude oturumu gh workflow run "Android APK" --ref is/nitelik-yas-iptal. Termux'ta derleme yok.

## Durum (5 Aralik 2026)
- Dal is/nitelik-yas-iptal. Uzak HEAD b4ea235 (S1). Cem'in yerel dali ondan ileride, PUSH YOK: S2 a7e7df9, S3 25c859f, S4 4b33c91, S5 2c7144d, S6 90d1440 + dac7e04 (yerel HEAD dac7e04). Derleme YOK, telefon testi YOK. Merge YOK.
- ADIM 3a 61c939a CareerPositionParser (9 test); gercek ilan metninde 20 kadro ayrildi.
- ADIM 3b 4b7e893 ayrinti ekraninda kadro karti (profile gore gruplu).
- Derleme 47406563186 YESIL: testler, Lint, APK.
- APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk
- Yerel test: android SDK yok; saf Kotlin dosyalari gradle icindeki kotlin derleyicisiyle sinanir.
- Telefon (22:29): kadro karti calisti, 27 pozisyon; Cem ornek uygulama gibi kisa satir + dokununca sart istedi.
- ADIM 3c a1b7999, derleme 47409471972 YESIL. Telefonda dogrulandi (22:47).
- ADIM 3d 93da1c8 + PDF duzeltmesi 03efbd5 (12.000 karakter gosterim siniri kaldirildi). Derleme 47412378550 YESIL.
- 391f9cc: ozet alanlari tum belge (120k), AI iki bolum. Uygunluk motoru bilerek hala 20k. Derleme 47414811626 YESIL.
- 23:07 telefon: PDF 9 sayfa, 31116 karakter okundu (dogrulandi).
- R1+R2 gonderildi (41595a8). Derleme 47416558274 HATALI (silinen fonksiyon); duzeltme 681f0c9.
- 5 Aralik: derleme 47417768847 YESIL. R3 TAMAM.
- 5 Aralik 00:12 telefon: PDF Oku calisti (Adli Tip ilani, 6 sayfa, PDFBox, 15937 karakter). Taranmis PDF/OCR denenmedi (R4 acik).
- 5 Aralik 00:41 Cem 13 sikayet gonderdi. DEVIR_NOTU_6 yazildi, sonra koddan dogrulanarak v2'ye guncellendi.
- Koddan dogrulananlar: SBB yonlendirmesi ExternalLinks'te tek satir + SbbWebActivity hata ayiklama etkinligi; gun seridi yalniz ileriye 7 gun; sure dolan ilanlar seritten atiliyor; yayin tarihi yoksa ilk gorulme 'Yayimlandi' diye gosteriliyor (AGENTS.md ile celisir); ozet secili hedef moduna gore suzuluyor (ekrandaki secili cip EKPSS modu); CV icin 9 kriter ve profil alanlari CareerExpandedEligibility'de (ExtendedCandidateProfile); varsayilan kpssYear 2024 riski.
- Okunmadi (ilgili adimda okunacak): CareerMonitor.kt, CareerSearchInfrastructure.kt, CareerFeatureSheets.kt; CareerActivity.kt yalniz ilgili bolumler.
- AI Studio: kota doldu, KOD_HARITASI.md / CareerCvForm.kt / DayStrip.kt depoya EKLENMEDI (derlenmedi, testsiz).
- Harita 4 yerde 681f0c9 kodunda sinandi, DOGRU. CareerActivity.kt 7556 satir; Kariyer Kapisi katalogda VAR ama adaptoru kapali (CareerSearchInfrastructure.kt 737-756); katalogda Yerel Yonetimler de var.
- S1 YAPILDI (26e65a8 ExternalLinks.kt: SBB ilanDetay yerine https://kamuilan.sbb.gov.tr/ ana giris disarida acilir; b4ea235 SbbWebActivity.kt + manifest satiri silindi). S1'de YAPILMADI: madde 10 (girisli sitelere yonlendirme) ve 12 ('Resmi ilan' dugmesi); ayrinti dugmeleri CareerActivity 5143/5175 civari.
- S2 YAPILDI (yerel a7e7df9): MainActivity.renderConv (1731) removeAllViews + chatScroll.fullScroll(FOCUS_DOWN) odagi ScrollView'a alip composer'dan klavyeyi dusurebilir; 3 yerde (1738, 1757, 1784) scrollTo(0, child.bottom). Aries AI kutusu ana ekrandaki sohbet. Kariyer ekraninda fullScroll yok; 462 addTextChangedListener temiz. TELEFONDA: sohbet acikken cevap gelince klavye kapanmamali.
- S3 YAPILDI (yerel 25c859f): ikinci cip satirinda "EKPSS" ve "Akademik" cipleri portal sayfasi aciyor (showEkpssPortalSheet / showAcademicPortalSheet), hedef modu degil; adlari "EKPSS Portali" ve "Akademik Portali" yapildi. Islev silinmedi. "Detaylı Profil (9)" (showExtendedProfileSheet) ve "Profilim/Profili kur" (sihirbaz) DOKUNULMADI; tek satir cip duzeni S5-S7 sonrasi. 9'un anlami dogrulanmadi.
- S4 YAPILDI (yerel 4b33c91): CareerCancelNotice.kt (basliktaki "iptal" kaniti, saf Kotlin) + 2 JUnit testi; ilan kartinda (showHitPrepared, ZIP 4376/4383) iptal ilanda "Son Basvuru" yerine "Iptal edildi: eski son tarih: X" (gri) ve Kadro Sayisi gizli. Kapsam disi: gun seridi ve ayrinti ekrani tarih satiri (S8/S7), kirmizi IPTAL rozeti, ozet suzgec rozeti, "Yeni ilan" tanimi. Derleme riski dusuk (muted Int), derlenmedi.
- S5 YAPILDI (yerel 2c7144d, Cem'in Termux'ta daha once uyguladigi yama dosyada 6/6 parca mevcut: warmKey/warmHits/warmSnap, warmKeyNow, warmOk; betigi tekrar calistirmaya GEREK YOK, "1. parca 0 kez" hatasi bu yuzden). restoreCachedListingsAsync ayni surecte ayni anahtarla JSON cozmeyi ve ozet hesabini atlar; ekranda "Onbellekten yuklendi (N kayit) · hizli". Derlenmedi.
- S6 YAPILDI (yerel 90d1440 + dac7e04): 90d1440 acilista Keystore okumasi arka plana alindi (baska oturum/Cem, MainActivity); dac7e04 values-v31/themes.xml (windowSplashScreenBackground #0A0714, Android 12+ sistem acilis ekrani). values/themes.xml'de windowBackground zaten koyuydu. Derlenmedi. TELEFONDA: soguk acilista siyah kare olmamali; olursa MainActivity.onCreate okunacak.

## Siradaki
1. S7 ayrinti titremesi (uygunluk onbellegi: CareerExpandedEligibility.kt onbellek anahtari + CareerActivity), S8 gun seridi, S9 CV formu, S10 kaynaklar, S11 OCR testi, S12 kadro bazinda uygunluk + sabit alt cubuk, S13 AI Studio metni.
2. S1-S6 icin TEK derleme + push (Cem onayiyla), sonra telefon testi: SBB ilaninda beyaz ekran yok; sohbette klavye kapanmiyor; iptal ilan kartinda "Iptal edildi"; ikinci cip satiri adlari; Kariyer ikinci giriste "hizli"; soguk acilista siyah kare yok.
- Acik: "Tarih yok" grubu kontrol; gorev yeri tek il gorunuyor; il bazli kontenjan tablosu okunmuyor; uygunluk motoru 20.000 karakter.

## Güncel (5 Aralık 23:00)
- Güncel plan ve işaretler: gorevler/plan_s29_s32.md. Adım kayıtları: gorevler/sNN_kayit.md.
- 5 Aralık gece: S29-S36 push edildi, derlenmedi. Devam: gorevler/devam_s36.md

## 6 Aralik: S58
- S57 derleme hatasi duzeltildi (b4be981), CI 47594521745 YESIL. Ayrinti: gorevler/s58_kayit.md. Acik sorun listesi: sorunlar dali SORUNLAR.md.
- S59 filtre duzeltmesi (4d657cb), CI 47595303995 YESIL. Ayrinti: gorevler/s59_kayit.md.
- S60 belgelerin arka planda okunmasi (7b17d18), CI 47595985800 YESIL. Ayrinti: gorevler/s60_kayit.md.
- S61 (6adb75c) Ilani ac ve basvuru yonlendirmesi. DERLENMEDI. Ayrinti: gorevler/s61_kayit.md.
- S62 (b3b5cad) S-25, S-26, S-04. DERLENMEDI. Ayrinti: gorevler/s62_kayit.md.
- S63 (0ef6405) Araclar bolumu. DERLENMEDI. Ayrinti: gorevler/s63_kayit.md.
