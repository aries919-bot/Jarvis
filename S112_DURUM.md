# S112: PR #124 birleşti (81c607d), PR #125 derleme bekliyor

Kod dalı: is/nitelik-yas-iptal

#124: derleme 2 kez yeşil, birleşti. "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz. Telefonda denenmedi.

#125 (is/genel-sartlar-gruplama): "Genel ve özel başvuru şartları" kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklarıyla gruplanıyor.
- Yeni: CareerCondGroups.kt, test CareerCondGroupsTest.kt (2 test). CareerActivity.kt renderConds içinde 10 satır ekleme.
- Derleme sonucu görülmedi, birleşmedi. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.
- Sınıflandırma anahtar kelimeyle; yanlış başlığa düşen madde olursa CareerCondGroups.category düzeltilir.

Telefonda bak: Munzur ilan kartında şartlar başlıklar altında, numara sürekli, "Tüm maddeleri göster" çalışıyor.

Kalan:
1. Özet KPSS "✓" anlamı yanıltıcı (kural+AI aynı okudu).
2. S104 ilan sınıflandırma (is/ilan-siniflandirma) ekrana bağlanmadı.

Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depoyu klonlayıp sed/grep ile yalnız ilgili aralık okunuyor (gh bağlantısı bu oturumda dosyayı okuyamadı).
