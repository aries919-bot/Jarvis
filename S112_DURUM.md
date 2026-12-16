# S112: PR #124-#128, #134-#143, #145-#160 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #160 birleşti, derleme 2 kez yeşil, merge c66ec39)

- #124-#154: bkz. önceki notlar.
- #155 ek PDF + `fromNitelikRows`; #156 "Ek sayfa / PDF ekle" + `fromKariyerKapisiPage`; #157 Kariyer Kapısı listesinde otomatik arama; #158 liste eşleşmesi (kurum ≥%75 + sayı ya da gg.aa tarihi), kaydırma/sayfalama, teşhis.
- Telefon (16 Aralık 07:16): "İlan bulundu ama sayfa okunamadı" => liste araması ÇALIŞIYOR, eşleşme doğru; sorun ilan sayfasının içeriğinin okunması.
- #159: ilan sayfasına CSS enjekte edilir (collapse/accordion/hidden paneller görünür), 3. turda kapalı başlıklar tıklanır, bekleme ~40 sn, başarısızlıkta durum satırına teşhis (karakter sayısı, "Unvan (" / "Kontenjan (" var-yok, metnin başı).
- #160: sayfa metni okunamazsa sayfadaki PDF bağlantıları (nitelik/kontenjan, en fazla 3) toplanıp PDF okunur; teşhis satırına "PDF bağlantısı: N" eklenir.

## Sıradaki
- Cem son APK'yı Tarım 128'de dener (~1 dk bekler), durum satırının ekran görüntüsünü gönderir. Kadro kartları çıkarsa çözüldü; çıkmazsa teşhis metnine göre tarayıcı/ayrıştırıcı düzeltilir. PDF okunur ama `fromNitelikRows` düzeni çözemezse "PDF Belge Okuma" ham metninden ayrıştırıcı uyarlanır.
- #129: Özel Sektör çipi + "Başvuru:" satırı ölçütü karşılıyor. Issue yorum/güncelleme 403.
- #133: daha fazla sadeleştirme Cem'in kararıyla. Eski PR'lar #31/#106/#107'ye dokunulmadı.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
