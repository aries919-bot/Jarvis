# S112: PR #124-#128, #134-#143, #145-#159 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #159 birleşti, derleme 2 kez yeşil, merge c78098d)

- #124-#154: bkz. önceki notlar.
- #155 ek PDF + `fromNitelikRows`; #156 "Ek sayfa / PDF ekle" + `fromKariyerKapisiPage`; #157 Kariyer Kapısı listesinde otomatik arama; #158 liste eşleşmesi (kurum ≥%75 + sayı ya da gg.aa tarihi), kaydırma/sayfalama, teşhis.
- Telefon (16 Aralık 07:16): "İlan bulundu ama sayfa okunamadı" => liste araması ÇALIŞIYOR, eşleşme doğru; sorun ilan sayfasının içeriğinin okunması (kapalı başlık içerikleri innerText'e girmiyordu).
- #159: ilan sayfasına CSS enjekte edilir (collapse/accordion/hidden paneller display:block, yükseklik sınırı yok), 3. turda kapalı başlıklar bir kez tıklanır, bekleme ~40 sn, başarısızlıkta durum satırına teşhis: karakter sayısı, "Unvan (" / "Kontenjan (" var-yok, metnin başı.

## Sıradaki
- Cem #159'u dener. Ya kadrolar çıkar ya da nottaki teşhis ("N karakter; Unvan(: yok; başı: …") ile gerçek sayfa metni görülür (giriş sayfasına düşme, farklı DOM vb.) ve düzeltilir.
- #129: Özel Sektör çipi + "Başvuru:" satırı ölçütü karşılıyor. Issue yorum/güncelleme 403.
- #133: daha fazla sadeleştirme Cem'in kararıyla. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
