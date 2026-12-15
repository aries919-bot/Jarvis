# S112: PR #124-#128, #134-#143, #145-#154 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #154 birleşti, derleme 2 kez yeşil, merge 428d26d)

- #124-#149: bkz. önceki notlar (kadro kartı, karşılaştırma tablosu, liste boşalma düzeltmesi #148, beklenen alım otomatik kalkma #149).
- #150: kadro kartında KPSS puan türü okunduysa "KPSS P94/P93/P3 · taban puan okunamadı" yazar.
- #151: `fromUnvanHeaders` ("Avukat – 8 personel" başlıklı tablo, en az 3 unvan) + PDF Belge Okuma ekranında "N karakter okundu · PDF M sayfa".
- #152: ilan metni "Özel Nitelik Tablosu"ndan söz ediyor ama kadro ayrıştırılamadıysa kartta "Kadro tablosu bu PDF'te yok" notu + "Kariyer Kapısı'nda aç" düğmesi (`mentionsSeparateTable`).
- #153 (#130): beklenen alımın resmî ilanı çıkınca bir kez "Beklenen ilan yayımlandı" bildirimi (`CareerExpectedHires.published`, prefs `career_expected_notified_v1`). Sınır: arka plan taraması yok, uygulama ilanları yenileyince çıkar.
- #154 (#133): İlanlar ekranında öğrenim çip satırı tek "Öğrenim: X ▾" çipine indi. İlk derleme, tarihe bağlı bir test yüzünden kırmızıydı (staj ilanı testi 14.12.2026 geçince "SÜRESİ GEÇMİŞ" veriyordu); test saati 13.12.2026 18:00'a sabitlendi, sonra yeşil.

## Tarım 128 KESİN BULGU (15 Aralık 02:14)
Kadro/özel nitelik tablosu ana ilan PDF'inde (3 sayfa) YOK; Kariyer Kapısı'nda AYRI PDF olarak yayımlı (haber sitesi isinolsa bağlantıları):
- https://kariyerkapisi.gov.tr/Ups/Evraklar/tob111226-nitelik.pdf (özel nitelik tablosu, 4 sayfa; sütunlar: Alt İlan No | Alt İlan Adı | Aday Sayısı | Öğrenim Düzeyi | Aranan Nitelikler; 15 alt ilan)
- https://kariyerkapisi.gov.tr/Ups/Evraklar/tob111226-kontenjan.pdf (il/ilçe/pozisyon kontenjanı)
Ad deseni "tob" + ddmmyy; ana ilan PDF'inden türetilemiyor. IlanDetay?i=GUID sayfası JS ile çiziliyor, PDF bağlantısı HTML'de yok. kamuilan.sbb.gov.tr bu ortamdan açılmadı (client_error).
Uygulama bu ek PDF'in adresini şu an bilmiyor => kadro ayrımı yapılamıyor.

## Açık / sonraki iş
- Ek PDF adresini uygulama nereden bulur? SBB ilan sayfası HTML'inde ek bağlantısı var mı (telefondan/Termux'ta SBB sayfa kaynağına bakılmalı). Varsa: ek PDF'i de okuyup fromTable/fromUnvanHeaders ile kadro çıkar.
- #129: "Özel Sektör" çipi (#138) + liste kartında "Başvuru:" satırı (#135) kabul ölçütünü karşılıyor; ayrı sayfa Cem isterse. Issue yorum/güncelleme 403 olduğu için kapatılamadı.
- #133: Cem "en mantıklısını yap" dedi; öğrenim çipi tek çipe indi (#154). Daha fazla sadeleştirme Cem'in kararıyla.
- Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
