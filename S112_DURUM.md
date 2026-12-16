# S112: PR #124-#128, #134-#143, #145-#157 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #157 birleşti, derleme 2 kez yeşil, merge f5953df)

- #124-#154: bkz. önceki notlar (kadro kartı, karşılaştırma, liste düzeltmesi #148, beklenen alım #149/#153, öğrenim çipi #154).
- #155: ek PDF adresi yapıştırma + `fromNitelikRows`.
- #156: "Ek sayfa / PDF ekle" düğmesi (pano metni / IlanDetay adresi / PDF adresi) + `fromKariyerKapisiPage`.
- #157: OTOMATİK. Kadro notu çıkınca uygulama kendiliğinden Kariyer Kapısı listesini (kariyerkapisi.gov.tr/isealim) görünmez WebView'da açar, IlanDetay bağlantılarını toplar, "Sonraki" ile sayfaları ileri sarar, başlığa uyanı bulur (`matchKariyerKapisiListing`: başlık sözcükleri ≥%60 + ilandaki 3+ haneli sayı birebir), sayfasını okur (başlıklar tıklanıp innerText). Durum notta yazar ("N ilan görüldü, eşleşme yok"). ÖNEMLİ DÜZELTME: `fromKariyerKapisiPage` artık `parse()`'tan önce denenir; önceki sürümde eski ayrıştırıcı sayfa metninde yanlış pozitif verip zinciri kesmiş olabilir (Cem "denedim olmadı" dedi, nedeni doğrulanmadı).

## Doğrulanmayanlar (telefonda görülecek)
- Kariyer Kapısı listesinin DOM yapısı varsayım: `a[href*=IlanDetay]`, kart = en yakın li/tr/article/.card, sayfalama "Sonraki/›/»".
- Başlıkların tıklanıp içeriğin okunması (aria-expanded=false, .accordion-button.collapsed).
- Başarısızlıkta nottaki durum satırı ve ekran görüntüsü teşhis için kullanılır.

## Tarım 128 bulgusu
Tablo ana ilan PDF'inde değil; Kariyer Kapısı IlanDetay sayfasında 15 açılır başlık (alt ilan). Her birinde şartlar + "Unvan (X)" + "… Kontenjan (n)" satırları (Ziraat Mühendisi 18, KPSSP3 asgari 50). Haberde ek PDF'ler: kariyerkapisi.gov.tr/Ups/Evraklar/tob111226-nitelik.pdf ve -kontenjan.pdf.

## Açık / sonraki iş
- Cem #157'yi dener; nottaki durum satırını/ekran görüntüsünü yollar.
- #129: Özel Sektör çipi + "Başvuru:" satırı ölçütü karşılıyor. Issue yorum/güncelleme 403.
- #133: daha fazla sadeleştirme Cem'in kararıyla. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
