# S101 durum (12 Aralık 2026)

Kod dalı: varsayılan `is/nitelik-yas-iptal`.

Telefon testi (19:24, APK #116 sonrası): Munzur PDF Oku = 6 sayfa, 5'i OCR, 13684 karakter. İlan özeti: Mezuniyet Ortaöğretim/Lise, KPSS P94/P93/P3 en az 60, Başvuru şekli e-Devlet/Kariyer Kapısı. 9 kriter Kısmen Uygun %89: Eğitim ve KPSS Karşılanıyor (P94 63.23), Sertifika ve İkamet Doğrulanmalı. #116 düzeltmesi çalışıyor.

Yapılan: PR #117 BİRLEŞTİ (49cb3cc). `CareerDocumentFacts.applicationMethod`: belgede "Aday Başvuru Bilgileri" çıktısının şahsen teslimi geçiyorsa Başvuru şekline " · başvuru çıktısı şahsen teslim (en geç 25.12.2026)" eklenir. +2 test, derleme yeşil. Cem merge'i devretti (19:06).

Telefonda denenecek: Actions > android > `is/nitelik-yas-iptal` elle çalıştır, `test-apk` kur, Munzur özetinde Başvuru şekli satırı.

Açık sorunlar:
1. "Genel ve özel başvuru şartları" tüm kadroların şartlarını tek düz liste yapıyor (P3, ortaöğretim, P94, ehliyet karışık). Çok kadrolu ilanda kadro bazlı gösterilmeli. KADROLAR kartı bu ekran görüntülerinde görünmedi; kontrol edilmedi.
2. OCR küçük hataları (perSonel, sistemn, tesis edilen...) beklenen; sayı/kodlar resmî ilandan teyit.
3. Sayfa başlığı damgası ("09.12.2026 ÇARŞAMBA AYŞEGÜL / 12618 / FİLM / ÇEŞİTLİ İLANLAR") metne karışıyor; zararsız, istenirse temizlenir.
4. Çalışma ortamı git push için repoyu yetkilendirdi (add_repo, push); MCP ile de yazılabiliyor.

Sıradaki: düz şart listesini kadro bazlı yap; ilan sınıflandırma kartı; kadro başına özel şartlar; eski PR'lar #106, #107, #31.
