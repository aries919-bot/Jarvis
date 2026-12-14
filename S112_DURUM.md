# S112: PR #124-#128, #134-#143, #145-#151 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #151 birleşti, derleme 2 kez yeşil, merge 4b30b8c)

- #124-#149: bkz. önceki notlar (kadro kartı, karşılaştırma tablosu, liste boşalma düzeltmesi #148, beklenen alım otomatik kalkma #149).
- #150: kadro kartında KPSS puan türü okunduysa "KPSS P94/P93/P3 · taban puan okunamadı" yazar.
- #151: `fromUnvanHeaders` ("Avukat – 8 personel" başlıklı tablo, en az 3 unvan) + PDF Belge Okuma ekranında "N karakter okundu · PDF M sayfa".

## Tarım 128 bulgusu (Cem'in 14 Aralık 08:54 ekran görüntüleri)
"PDF Belge Okuma": 12140 karakter okundu. Metin "İlan olunur. BİLGİ İÇİN ... Tarım ve Orman Bakanl" ile biter, son satır sayfa numarası "3". İlan "Özel Nitelik Tablosu ilanın sonundadır" diyor ama tablo okunan metinde YOK. Ayrıştırıcı hatası değil, veri eksik.
Olası nedenler: (a) indirilen PDF yalnız 3 sayfalık kılavuz, tablo SBB sayfasında ayrı ek; (b) tablo sayfaları görüntü ve OCR atlandı/başarısız; (c) okuma 3. sayfada durdu.

## Açık
- Cem yeni APK ile Tarım 128 > İlan Ayrıntısı > PDF Oku ekranında "PDF M sayfa" satırına bakacak. M=3 ise tablo ayrı ek (a); M>3 ise OCR/okuma sorunu (b/c) araştırılacak.
- #129 özel sektör ayrı sayfa; #130 yayımlandı bildirimi; #133 düzen kalanı. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
