# S88 durum (12 Aralık 2026)

Kod dalı: `is/pdf-sartlar` (`ee347ae`, #108 + #111 birleşti).

- Merge edildi (Cem onaylı): #108 (`29e6c8d`), #111 (`ee347ae`, 9 kriter eğitim düzeltmesi). #111'in tabanı önce `is/devir-duzeni` idi, Cem `is/pdf-sartlar`a çevirdi.
- #110 (ölçüm kodu silme): #108 sonrası dal güncellendi, build BAŞARILI (iki çalışma: 48913668124, 48913673838). Merge onayı bekliyor.
- #109 (`is/pdf-sartlar` -> `is/nitelik-yas-iptal`): açık, önceki build başarılı. #111 birleştiği için kapsamı genişledi (devir düzeni + eğitim düzeltmesi dahil). Build yenilenmeli.
- Telefon testi engeli: `test-apk` sürümü hâlâ eski commit'ten (`0ec4fcd`, 00:37). `indirme-linki` işi PR/push derlemelerinde atlanıyor; yeni APK için `is/pdf-sartlar` üzerinde Actions'tan elle çalıştırma gerekiyor.

Siradaki:
1. Cem: Actions > android > Run workflow > dal `is/pdf-sartlar`; bitince `test-apk` APK'sını kurup Tarım ve Orman ve Munzur'da 9 kriteri dener.
2. Cem: "Onay: PR #110'u merge et", sonra #109 için ayrı onay.
3. Sonra Takip "Şartlar", "Başvuru yeri".

Cem'e soru: Yok.
