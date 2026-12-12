# S83 durum (12 Aralık 2026)

- S82 APK'sı (run 48905005030, dal is/pdf-sartlar) telefonda denendi: Tarım ve Orman 128 personel ilanında özet "Mezuniyet: Ortaöğretim / Lise" ve "KPSS: P94/P93/P3" gösteriyor, "Genel ve özel başvuru şartları" da dolu. AMA "Genişletilmiş uygunluk (9 kriter)" aynı ilanda "Şart Okunamadı", Eğitim "Belirsiz", KPSS "teyit edin" diyor. İki bölüm çelişiyor. Munzur ilanı bu denemede görülmedi, bu ilanın özetini S82 okuyucusunun mu eski kodun mu doldurduğu belli değil.
- Neden: `CareerFeatureSheets.kt` içindeki 9 kriter bloğu (~862) `CareerExpandedEligibility.evaluate(..., fullBodyText)` ile yalnız ilan metnine bakıyor; fonksiyona gelen `educationText`/`kpssText` (özet satırları) kullanılmıyordu.
- S83 (`ffcde5f`, `d7671cd` yeni dosya + test, `0ec4fcd` bağlama; dal `is/pdf-sartlar`): `CareerSummaryTerms.merge` özetteki öğrenim ve KPSS'yi (yer tutucular hariç) `fullBodyText`'e ekler; `CareerFeatureSheets.kt` 866. satır tek satır. 3 birim test.
- Derlenmedi (S83). Beklenen: aynı ilanda 9 kriter Eğitim "Karşılanıyor/…", KPSS puan türü okunmuş çıkar, üstte "Şart Okunamadı" kalkar.
- Risk: evaluator "Öğrenim: Ortaöğretim / Lise. KPSS: P94/P93/P3." biçimini tanımazsa değişiklik etkisiz kalır. Telefonda Tarım ve Orman ilanı kontrol edilecek.
- Sıradaki: derle, Tarım ve Orman ve Munzur ilanında 9 kriteri kontrol et; sonra ölçüm kodu silme, Takip "Şartlar", "Başvuru yeri".
