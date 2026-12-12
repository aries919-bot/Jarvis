# S93 durum (12 Aralık 2026)

- Munzur ilanı: `kamuilan.sbb.gov.tr/ilanDetay` bağlantıları için uygulama belgeyi ilan açılınca kendisi okuyor (`CareerActivity` ~5314, `isRemoteDocument`). Ekran görüntüsü okuma bitmeden alınmış olabilir; hata olursa "Resmî belge okunamadı" durum satırı çıkar. DOGRULANMADI. Kod değiştirilmedi.
- #106 (medya adayini dogrula): dal `is/pdf-sartlar` değil tabanı güncellendi, build BAŞARILI (runs 48976503924, 48976506550). Diff incelendi: `validateAriesMediaCandidate` + SSRF kontrolü (`isAriesPublicMediaUrl`), yardımcı fonksiyonlar mevcut. DAVRANIŞ DEĞİŞTİRİR: doğrulanamayan video akışları elenir, telefonda denenmedi. MERGE EDILMEDI; Cem telefonda deneyene kadar bekliyor.
- #107, #4, #17, #31: dokunulmadı.

Siradaki:
1. Cem: Munzur ilanını kapat/aç, 30 sn bekle, 9 kriter ve durum satırı ekran görüntüsü.
2. Cem: #106'yı denemek isterse APK (Actions elle çalıştır, dal `is/aries-media-validation`); bir video sitesinde oynatma dene.
3. Sonra #107 ve diğerleri.

Cem'e soru: #106'yı telefonda denemek ister misin?
