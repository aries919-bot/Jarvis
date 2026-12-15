# S112: PR #124-#128, #134-#143, #145-#156 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #156 birleşti, derleme 2 kez yeşil, merge 7f220fa)

- #124-#149: bkz. önceki notlar (kadro kartı, karşılaştırma tablosu, liste boşalma düzeltmesi #148, beklenen alım otomatik kalkma #149).
- #150: KPSS puan türü okunduysa "KPSS P94/P93/P3 · taban puan okunamadı".
- #151: `fromUnvanHeaders` + PDF Belge Okuma ekranında "N karakter okundu · PDF M sayfa".
- #152: kadro ayrıştırılamadıysa ve ilan "Özel Nitelik Tablosu"ndan söz ediyorsa kartta "Kadro tablosu bu PDF'te yok" notu.
- #153 (#130): beklenen alımın resmî ilanı çıkınca bir kez bildirim.
- #154 (#133): öğrenim çipleri tek çipe indi; tarihe bağlı test saati sabitlendi.
- #155: ek PDF adresi yapıştırma + `fromNitelikRows`.
- #156: "Ek sayfa / PDF ekle" düğmesi: (a) panodaki Kariyer Kapısı sayfa metni, (b) IlanDetay adresi (görünmez WebView, kapalı başlıklar açılıp innerText okunur; telefonda doğrulanmadı), (c) PDF adresi. Metin `url#ek` anahtarıyla ana belgeye eklenir. `CareerPositionParser.fromKariyerKapisiPage`: "Unvan (X)" + "… Kontenjan (n)" satırlarından unvan, toplam kontenjan, iller, öğrenim, KPSS türü/asgari puan, madde şartları; zincirde ilk.

## Tarım 128 bulgusu
Tablo ana ilan PDF'inde değil. Kariyer Kapısı IlanDetay sayfasında 15 açılır başlık (alt ilan) var; her birinde şartlar + "Unvan (X)" + "… Kontenjan (n)" satırları (Ziraat Mühendisi: 18 satır x1 = 18, KPSSP3 asgari 50). Cem'in tek başlığı açık kopyaladığı metin test örneğinde kullanıldı. Ayrıca haberde ek PDF'ler: kariyerkapisi.gov.tr/Ups/Evraklar/tob111226-nitelik.pdf ve -kontenjan.pdf.

## Açık / sonraki iş
- Cem #156'yı dener. WebView yolu çalışmazsa: sayfayı tarayıcıda açıp tüm başlıkları açıp "tümünü seç, kopyala" ile pano yolu. Başlıklar kapalıyken innerText gizli içeriği vermez.
- Uygulama IlanDetay adresini kendi bulamıyor (SBB ilan PDF'inde yok); şimdilik Cem yapıştırır.
- #129: Özel Sektör çipi + "Başvuru:" satırı ölçütü karşılıyor. Issue yorum/güncelleme 403.
- #133: daha fazla sadeleştirme Cem'in kararıyla. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
