# S112: PR #124 (81c607d) ve PR #125 (4e4c4f6) birleşti

Kod dalı: is/nitelik-yas-iptal

#124: derleme 2 kez yeşil. "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz. Telefonda denenmedi.

#125 (is/genel-sartlar-gruplama): derleme 2 kez yeşil, testler geçti. "Genel ve özel başvuru şartları" kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklarıyla gruplanıyor.
- Yeni: CareerCondGroups.kt, test CareerCondGroupsTest.kt (2 test). CareerActivity.kt renderConds içinde 10 satır ekleme.
- Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.
- Sınıflandırma anahtar kelimeyle; yanlış başlığa düşen madde olursa CareerCondGroups.category düzeltilir.

Telefonda bak (yeni APK, açıklamada 4e4c4f6): Munzur ilan kartında şartlar başlıklar altında, numara sürekli, "Tüm maddeleri göster" çalışıyor; özette "AI kontenjanı farklı okudu" satırı çok kadrolu ilanda yok.

Kalan:
1. Özet KPSS "✓" anlamı yanıltıcı (kural+AI aynı okudu).
2. S104 ilan sınıflandırma (is/ilan-siniflandirma) ekrana bağlanmadı.

Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
