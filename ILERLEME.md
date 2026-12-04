# ILERLEME (en guncel durum; DEVIR_NOTU_4/5/6 ile oku)

## KESINLIKLE YAPILACAK
Devralan Claude buradan devam eder, her adimdan sonra bu dosyayi gunceller (kisisel bilgi yazma). Ayrintili plan: DEVIR_NOTU_6.md (S1-S13). Cem 'basla' demeden kod yok.

## Durum (5 Aralik 2026)
Cem: isi Claude yapsin, kucuk adimlar, her adim buraya, az token.
- Dal is/nitelik-yas-iptal, HEAD 681f0c9. Merge YOK.
- ADIM 3a 61c939a CareerPositionParser (9 test); gercek ilan metninde 20 kadro ayrildi.
- ADIM 3b 4b7e893 ayrinti ekraninda kadro karti (profile gore gruplu).
- Derleme 47406563186 YESIL: testler, Lint, APK.
- APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk
- Derleme Claude oturumundan: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal
- Yerel test: android SDK yok; saf Kotlin dosyalari gradle icindeki kotlin derleyicisiyle sinanir.

- Telefon (22:29): kadro karti calisti, 27 pozisyon; Cem ornek uygulama gibi kisa satir + dokununca sart istedi.
- ADIM 3c a1b7999 gonderildi, derleme 47409471972 YESIL (test, Lint, APK). Telefonda dogrulandi (22:47): kisa satir, acilip sartlar, Teknisyen E-E 1 kisi, Guvenlik 36.
- ADIM 3d 93da1c8 + PDF duzeltmesi 03efbd5 (12.000 karakter gosterim siniri kaldirildi). Derleme 47412378550 YESIL.
- 391f9cc: ozet alanlari tum belge (120k), AI iki bolum. Uygunluk motoru bilerek hala 20k. Derleme 47414811626 YESIL.
- 23:07 telefon: PDF 9 sayfa, 31116 karakter okundu (dogrulandi).
- R1+R2 gonderildi (41595a8). Derleme 47416558274 HATALI (silinen fonksiyon); duzeltme 681f0c9.
- 5 Aralik: derleme 47417768847 YESIL. R3 TAMAM.
- 5 Aralik 00:12 telefon: PDF Oku calisti (Adli Tip ilani, 6 sayfa, PDFBox, 15937 karakter). Taranmis PDF/OCR denenmedi (R4 acik).
- 5 Aralik 00:41 Cem 13 sikayet gonderdi (acilis siyah ekran, Kariyer her giriste yukleniyor, ayrinti titremesi, gecmis gunler yok, sayfa uzun, yinelenen cipler, Iptal ilani 'Son 17 Aralik', CV duz metin, kaynak dogrulama, SBB beyaz ekran, Aries AI klavye). DEVIR_NOTU_6.md yazildi: tespit + S1-S13 plani. Kod yazilmadi; Cem'in talimati bekleniyor.
- Cem AI Studio veya Codex'e is atmayi dusunuyor (karar yok). Plan: AI Studio'ya yalniz tek dosyalik isler (S8 gun seridi, S9 CV formu); depoya ekleme, test, derleme Claude'da.

## Siradaki
1. Cem 'basla' deyince S1: SBB beyaz ekrani kaldir (SbbWebActivity sil, manifest, ExternalLinks), dis giris duzeni.
2. S2 klavye, S3 cip tekrarlari, S4 Iptal gosterimi, S5 onbellek, S6 acilis, S7 ayrinti titremesi, S8 gun seridi, S9 CV formu, S10 kaynaklar, S11 OCR testi, S12 kadro bazinda uygunluk + sabit alt cubuk, S13 AI Studio metni.
- Acik: "Tarih yok" grubu kontrol; gorev yeri tek il gorunuyor; il bazli kontenjan tablosu okunmuyor; uygunluk motoru 20.000 karakter.
