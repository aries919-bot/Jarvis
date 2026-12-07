# S77 durum (7 Aralık 2026)

- S76 ölçümü (run 47728235383 APK'sı): toplam 34590 ms, `dash`=31071 ms, `filt`=1702 ms. Yani açılış yavaşlığının ~%90'ı pano hesabında; kart hazırlama ~1.8 sn.
- Neden (koddan çıkarım, ayrıca ölçülmedi): `CareerDashboardEngine.collectRichListings` (CareerDashboardComponents.kt) her kayıtlı tarama sonucunu o ana kadar birleşmiş tüm ilanlarla `merged.indexOfFirst { areDuplicates }` ile karşılaştırıyordu (n*n), ve `areDuplicates` her çağrıda adres/anahtarları baştan hesaplıyor.
- S77 (`3937455` yeni dosya, `2cce7f4` bağlama): `CareerDuplicateIndex.kt` adres, kurum+başlık+tarih, kurum+çekirdek başlık ve başlık anahtarıyla aday bulur, `areDuplicates` ile doğrular, en küçük indeksi döner (sonuç indexOfFirst ile aynı olmalı). `CareerMonitor.kt` içinde 5 yardımcı `private` -> `internal`.
- Risk: dizin mantığı `areDuplicates` anahtar kümesine dayanıyor; o fonksiyon değişirse dizin güncellenmeli. Eski ve yeni sonucun aynı olduğunu birim testle doğrulamadım.
- Ölçüm kodu (S75/S76 Toast, `tCalcStart`, `tS0/1/2`, `dbgStages`) hâlâ içinde; yeni süre ondan okunacak, iş bitince geri alınacak.
- Sıradaki: derle, uygulamayı kapatıp aç, Toast'taki ms/dash/filt değerlerini yaz. Ayrıca ilan sayılarının eskisiyle aynı çıktığını kontrol et (Son Günler 24, Kaydedilenler 8 gibi).
