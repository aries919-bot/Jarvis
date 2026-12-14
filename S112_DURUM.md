# S112: PR #124-#128, #134-#143, #145-#150 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #150 birleşti, derleme 2 kez yeşil)

- #124-#149: bkz. önceki notlar (kadro kartı, karşılaştırma tablosu, liste boşalma düzeltmesi #148, beklenen alım otomatik kalkma #149).
- #150: kadro kartında KPSS puan türü okunduysa "KPSS P94/P93/P3 · taban puan okunamadı" yazar.

## Tarım 128 bulgusu (Cem'in 14 Aralık 08:54 ekran görüntüleri)
"PDF Belge Okuma": 12140 karakter okundu. Metin genel şartlar, başvuru, yerleştirme ve "IV- DİĞER HUSUSLAR" ile biter; sonu "İlan olunur. BİLGİ İÇİN ... Tarım ve Orman Bakanl" diye kesik. İlan "Özel Nitelik Tablosu ilanın sonundadır" diyor: kadro/unvan tablosu bu metinde GÖRÜNMÜYOR (PDF son sayfaları okunmamış, ya da tablo metin değil görüntü, ya da ekran 'Metnin devamını göster' ile devam ediyor). Bu yüzden kadro ayrımı yapılamıyor; ayrıştırıcı hatası değil, veri eksik.

## Açık
- Cem 'Metnin devamını göster' ile tablonun görünüp görünmediğine bakacak.
- Görünmüyorsa: PDF okuyucuda sayfa/karakter sınırı ya da tablo (görüntü) sorunu araştırılacak (CareerBodyTextCache / PDF okuma).
- #129 özel sektör ayrı sayfa; #133 düzen kalanı. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
