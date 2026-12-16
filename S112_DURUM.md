# S112: PR #124-#128, #134-#143, #145-#158 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #158 birleşti, derleme 2 kez yeşil, merge 9d5e4c3)

- #124-#154: bkz. önceki notlar.
- #155: ek PDF adresi + `fromNitelikRows`. #156: "Ek sayfa / PDF ekle" + `fromKariyerKapisiPage`.
- #157: kadro notu çıkınca uygulama Kariyer Kapısı listesini (kariyerkapisi.gov.tr/isealim) görünmez WebView'da açıp ilanı aramaya başlar; `fromKariyerKapisiPage` artık `parse()`'tan önce.
- #158: Telefon çıktısı (16 Aralık 03:17): "Kariyer Kapısı'nda aranıyor… (36 ilan görüldü, sayfa 1)" => liste okunuyor (36 IlanDetay bağlantısı) ama eşleşme/sayfalama olmadı. Düzeltmeler: kart metni için bağlantıdan yukarı 60–700 karakterlik üst öğe; eşleşme = kurum sözcükleri ≥%75 + (ilan sayısı kartta VEYA başlıktaki tarih gg.aa kartta, `dateHints`); sayfalama: önce sayfa sonuna kaydırma, sonra geniş sonraki/›/»/daha fazla seçicileri; 40 deneme sonunda teşhis metni: görülen ilan sayısı, kurum adı geçen sayısı, ilk kart metni, sayfalama sonucu (`none:` + sayfalama kutusu metinleri).

## Sıradaki
- Cem #158'i dener; nottaki durum/teşhis satırını yollar. Beklenen: ya otomatik kadro çıkar ya da teşhis metni ile seçici/eşleşme ayarlanır.
- Kariyer Kapısı listesinin gerçek DOM'u hâlâ görülmedi; teşhis metni bunun için.
- #129: Özel Sektör çipi + "Başvuru:" satırı ölçütü karşılıyor. Issue yorum/güncelleme 403.
- #133: daha fazla sadeleştirme Cem'in kararıyla. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
