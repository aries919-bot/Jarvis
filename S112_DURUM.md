# S112: PR #124-#128, #134-#143, #145-#155 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #155 birleşti, derleme 2 kez yeşil, merge b649da1)

- #124-#149: bkz. önceki notlar (kadro kartı, karşılaştırma tablosu, liste boşalma düzeltmesi #148, beklenen alım otomatik kalkma #149).
- #150: KPSS puan türü okunduysa "KPSS P94/P93/P3 · taban puan okunamadı".
- #151: `fromUnvanHeaders` + PDF Belge Okuma ekranında "N karakter okundu · PDF M sayfa".
- #152: kadro ayrıştırılamadıysa ve ilan "Özel Nitelik Tablosu"ndan söz ediyorsa kartta "Kadro tablosu bu PDF'te yok" notu + "Kariyer Kapısı'nda aç".
- #153 (#130): beklenen alımın resmî ilanı çıkınca bir kez bildirim (`CareerExpectedHires.published`).
- #154 (#133): öğrenim çip satırı tek çipe indi; tarihe bağlı test saati sabitlendi.
- #155: nota "Ek PDF adresini yapıştır" düğmesi. Adres okunur, metni `url#ek` anahtarıyla kaydedilir, ana belge metnine eklenir, ayrıntı yenilenir. `CareerPositionParser.fromNitelikRows` (No | Alt ilan adı | Sayı | Öğrenim; tek satır ya da hücre başına satır; en az 3 satır) zincirde ilk sırada. Gerçek PDF'in metin düzeni doğrulanmadı.

## Tarım 128
Kadro/özel nitelik tablosu ana ilan PDF'inde (3 sayfa) YOK; Kariyer Kapısı'nda AYRI PDF (isinolsa haberinden):
- https://kariyerkapisi.gov.tr/Ups/Evraklar/tob111226-nitelik.pdf (4 sayfa; 15 alt ilan)
- https://kariyerkapisi.gov.tr/Ups/Evraklar/tob111226-kontenjan.pdf
Kariyer Kapısı IlanDetay sayfası script ile çiziliyor, ek bağlantısı dışarıdan görünmüyor. Uygulama adresi kendi bulamıyor; Cem adresi yapıştırır (#155).

## Açık / sonraki iş
- Cem #155'i dener: pano boşsa/yanlışsa, PDF metin düzeni yüzünden `fromNitelikRows` çıkarmazsa "PDF Belge Okuma"daki ham ek metni istenir, parser ona göre düzeltilir.
- Otomatik adres bulma: SBB/Kariyer Kapısı sayfası kaynağında ek bağlantısı var mı bakılmalı.
- #129: Özel Sektör çipi (#138) + "Başvuru:" satırı (#135) ölçütü karşılıyor. Issue yorum/güncelleme 403.
- #133: daha fazla sadeleştirme Cem'in kararıyla. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
