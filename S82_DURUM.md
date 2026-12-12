# S82 durum (10 Aralık 2026)

- `is/pdf-sartlar` (tabanı is/nitelik-yas-iptal f44f2fb) derlendi: run 48670034725 success. "Birim testleri" yeşil, yani CareerOfficialTermsTest (6 test) geçti. Lint ve APK temiz.
- S82 (`0c5febb`, dal `is/pdf-sartlar`, `CareerActivity.kt` +3 satır): ilan ayrıntı ekranında Mezuniyet şartı ve KPSS, eski okumalar (meta, uygunluk raporu, facts) boş dönünce `CareerOfficialTermsReader` sonucuyla dolar (`officialTerms.education` / `officialTerms.kpss`, ~4903, ~4922, ~4952). `mergeKpss` ve AI doldurma mantığına dokunulmadı; son çare yine "Belgede bulunamadı".
- Derlenmedi (S82 commit'i). Telefonda denenmedi. Beklenen: Munzur ilanında KPSS "en az 60 puan" çıkması, Mezuniyet için öğrenim düzeyi.
- Dikkat: okuyucu gerçek belge metniyle denenmedi; yanlış eşleşme olabilir (örn. "lisans" kelimesi başka bağlamda). Telefon testinde Munzur ve bir lise/ortaöğretim ilanı kontrol edilecek.
- Ölçüm kodu (CareerPerf) `is/nitelik-yas-iptal`'de duruyor, bu dalda da var (tabanı aynı).
- Sıradaki: derle, Munzur ilanını aç, Mezuniyet/KPSS satırlarını yaz; sonra ölçüm kodu silme, Takip "Şartlar", "Başvuru yeri".
