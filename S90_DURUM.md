# S90 durum (12 Aralık 2026)

Güncel kod artık varsayılan dalda: `is/nitelik-yas-iptal` (merge `89d1eb6`). Cem tüm merge'ler için açık onay verdi ("merge et, senin yapman için onaylıyorum").

Birleşenler (hepsinde Actions build BAŞARILI önce kontrol edildi):
- #108 devir düzeni, #111 9 kriter eğitim düzeltmesi, #110 ölçüm kodu silme, #112 KPSS açıklama (taban puan okunmadıysa söyler), #109 `is/pdf-sartlar` -> varsayılan dal (merge commit, geçmiş korundu).
- Telefon testi: Tarım ve Orman ilanında 9 kriter "Kısmen Uygun %89", "Şart Okunamadı" yok.

Açık kalanlar:
1. AGENTS.md ve is.sh hâlâ `is/pdf-sartlar`ı "güncel kod dalı" diye gösteriyor olabilir; varsayılan dal artık `is/nitelik-yas-iptal`. Kontrol et, güncelle (küçük PR).
2. Eski açık PR'lar (#4, #17, #31, #106, #107; taban `is/nitelik-yas-iptal`) Cem karar vermedi, dokunulmadı. Eskimiş olabilir, sonra tek tek bak.
3. jarvis-cloud #18 (kural dosyası + workflow) merge EDILMEDI: main'e push canlı Worker'a deploy eder, check sonucu görülemedi (token 403).
4. Telefonda yeni APK: `test-apk` hâlâ eski commit; Actions'ta android workflow'u elle çalıştırılmalı (dal `is/nitelik-yas-iptal`). Munzur ilanı hâlâ denenmedi.
5. Sonra Takip "Şartlar", "Başvuru yeri"; gerçek ilan metinleriyle test.

Cem'e soru: jarvis-cloud #18'i canlıya almamı ister mi?
