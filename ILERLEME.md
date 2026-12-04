# ILERLEME (en guncel durum; DEVIR_NOTU_4/5 ile oku)

## KESINLIKLE YAPILACAK
Devralan Claude buradan devam eder, her adimdan sonra bu dosyayi gunceller (kisisel bilgi yazma).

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
- ONERILEN 3d (Cem 'basla' bekliyor): 'sayi yok' yerine 'toplam 16 icinde'; uzun sartlari kisaltip 'devamini goster'. Sonra ADIM 4 sabit alt 3 dugme.
- Eksik: il bazli dagilim tablosu elde yok (SBB sayfasi okunamadi); Cem'den istenecek.

- Cem 22:48 'basla'; 'PDF okuyucu duzgun calismiyor gibi' dedi.
- ADIM 3d 93da1c8 + PDF duzeltmesi 03efbd5 (12.000 karakter gosterim siniri kaldirildi). Derleme 47412378550 YESIL; telefon denemesi bekliyor.
- PDF acik: ML Kit yok, taranmis PDF okunamaz; ozet/uygunluk ilk 20.000 karakter.

- 23:03 Cem: 'iki defa kontrol, kaldigi yerden tetikle'. 391f9cc: ozet alanlari tum belge (120k), AI iki bolum. Uygunluk motoru bilerek hala 20k. Derleme 47414811626 YESIL (test, Lint, APK). Telefon: 'iki bolumde kontrol etti' yazisi ve Basvuru sekli bakilacak.

- 23:07 telefon: PDF 9 sayfa, 31116 karakter okundu (dogrulandi).
- PLAN resimli PDF: (R1) ML Kit cihaz ici yazi tanima; (R2) sayfa bazinda OCR, 30 sayfa, 25 MB; (R3) derle; (R4) deneme PDF'i ile telefon testi.

- R1+R2 gonderildi (41595a8). Derleme 47416558274 HATALI (silinen fonksiyon); duzeltme 681f0c9.
- 5 Aralik: derleme 47417768847 YESIL (build + indirme-linki). Fonksiyon karsilastirmasi temiz (eski reflection fonksiyonlari bilerek readPagesViaPdfBox ve recognizeBitmap ile degisti). R3 TAMAM; R4 telefon testi bekliyor.
- Cem AI Studio veya Codex'e is atmayi dusunuyor (karar yok). Claude onerisi: AI Studio'ya yalniz tek dosyalik net isler; depoya ekleme, test, derleme Claude'da.

## Siradaki
1. Telefon denemesi (R4): yeni APK kur, resimli/taranmis PDF ile PDF Oku; sonucu yaz (kac sayfa, kac karakter).
2. Uygunluk motoru ve belge ozeti hala ilk 20.000 karakter (normalizeTurkish siniri); kadro sonucuna baglanacak.
3. ADIM 4 ayrinti ekrani sade + sabit alt 3 dugme; sonra basvuru rehberi.
4. AI Studio icin gorev metni (en son, Cem 'basla' deyince).
- Acik: "Tarih yok" grubu kontrol; gorev yeri tek il gorunuyor; il bazli kontenjan tablosu okunmuyor.
