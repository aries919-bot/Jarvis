# S85 durum (12 Aralık 2026)

Kod dalı: `is/pdf-sartlar` (S83, `0ec4fcd`).

- DÜZELTME (S84): S83 kodu derlenmiş. Elle başlatılan run 48906589713 (dal `is/pdf-sartlar`, `0ec4fcd`): build ve indirme-linki başarılı. `test-apk` sürümü bu commit'ten: https://github.com/aries919-bot/Jarvis/releases/tag/test-apk. S84'teki "derlenmedi" ifadesi yanlıştı.
- PR'lar açıldı, merge bekliyor: Jarvis #108 (`is/devir-duzeni` → `is/pdf-sartlar`), Jarvis #109 (`is/pdf-sartlar` → `is/nitelik-yas-iptal`), jarvis-cloud #18 (`is/devir-duzeni` → `main`).
- Actions: `is/devir-duzeni` push derlemesi (`50e95b3`) başarılı; #108 ve #109'un kendi derlemeleri sürüyordu. #18 için sonuç görülemedi (token jarvis-cloud'da check-runs için 403).

Siradaki:
1. Telefonda `test-apk` APK'sını kur. Tarım ve Orman ve Munzur ilanında 9 kriteri kontrol et (S83 beklentisi: "Şart Okunamadı" kalkar, Eğitim ve KPSS dolu).
2. Çelişki sürerse değerlendirici "Öğrenim: Ortaöğretim / Lise. KPSS: P94/P93/P3." biçimini tanımıyor olabilir (S83 riski).
3. Sonra ölçüm kodu silme, Takip "Şartlar", "Başvuru yeri".
4. PR'lar yeşilse Cem merge onayı verir; sıra: #108, sonra #109. #18 ayrı.

Cem'e soru: Yok. Merge için "Onay: PR #N'yi merge et".
