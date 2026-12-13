# S112: PR #124-#127 birleşti, S111 listesi bitti

Kod dalı: is/nitelik-yas-iptal (son birleşme 72d1e24)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): "Genel ve özel başvuru şartları" kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklarıyla gruplu. CareerCondGroups.kt + 2 test. Sınıflandırma anahtar kelimeyle; yanlış başlığa düşen madde olursa CareerCondGroups.category düzeltilir.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)" (CareerAiDocumentCheck.kt satır 124).
- #127 (72d1e24): S104 ilan sınıflandırma (CareerListingClass) ilan özetine "Sınıf" satırı olarak bağlandı (tür · düzey · kurum grubu; boşsa satır yok).
Hepsinde derleme 2 kez yeşil. Hiçbiri telefonda denenmedi. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.

Telefonda bak (yeni APK, açıklamada 72d1e24):
1. Munzur ilan kartında şartlar başlıklar altında, "Tüm maddeleri göster" çalışıyor.
2. Özette "Sınıf" satırı (ör. Memur · Lisans · Belediye) görünüyor.
3. KPSS satırında ✓ yok; kural+AI aynıysa "(AI de aynı okudu)".
4. Çok kadrolu ilanda "AI kontenjanı farklı okudu" satırı yok.
5. MÜ-2/5/6 kadro kartında Eğitim satırında belge/sertifika uyarısı (S111'den).

Kalan: S111 listesinde iş kalmadı. Telefon denemesinden çıkan hatalar sıradaki iş.
Eski dal is/ilan-siniflandirma artık gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.

Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
