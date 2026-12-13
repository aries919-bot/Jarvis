# S111: PR #123 birleşti (2e2c676), PR #124 derleme bekliyor

#123: derleme yeşil (2 kez), testler geçti, telefonda denenmedi.
- Kadro kartı: kadro metni ehliyet/sürücü belgesi/kepçe/ateşçi/aşçılık/sertifika/MYK isterse ve profilde yoksa uyarı (CareerKadroRules.missingCertificates). Uyarı Eğitim satırına da yazılır (kart yalnız Eğitim ve KPSS gösteriyor).
- Test: CareerKadroCertTest.kt (3 test).

#124 (is/kontenjan-satiri, a2913b4): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz (CareerActivity.kt, 1 satır: && CareerKadroParser.parse(summaryDocText).isEmpty()). Derleme sonucu görülmedi, birleşmedi.

Telefonda bak: Munzur MÜ-2/5/6 kadro kartı Eğitim satırında belge uyarısı; özette "AI kontenjanı farklı okudu" satırı yok.

Kalan:
1. "Genel ve özel başvuru şartları" kartı düz liste (CareerActivity.kt satır ~5336, renderConds). Öneri: Öğrenim / KPSS-Puan / Belge / Diğer başlıkları; Cem'in onayı bekleniyor.
2. Özet KPSS "✓" anlamı yanıltıcı (kural+AI aynı okudu).
3. S104 ilan sınıflandırma (is/ilan-siniflandirma) ekrana bağlanmadı.

Not: büyük dosya (CareerActivity.kt 428 KB) GitHub bağlantısından okunamıyor. Ücretsiz yol: Termux'ta grep/sed çıktısı üzerinden küçük yamalar.
