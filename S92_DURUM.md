# S92 durum (12 Aralık 2026)

Munzur Üniversitesi 10 sözleşmeli personel ilanı (telefon testi, yeni APK):
- Özet: Mezuniyet ve KPSS "Belgede bulunamadı"; 9 kriter "Şart Okunamadı", Eğitim ve KPSS "Belirsiz". Liste kartı "Engel Şart Var" derken ayrıntı "Şart Okunamadı" diyor (iki farklı değerlendirici).
- Kodda bulgu: 9 kriter belge metnini `CareerBodyTextCache` -> `CareerLocalStore.getListingBodyText` ile alıyor. Metin yalnız `CareerPdfOcrEngine` (PDF Oku / otomatik uzak belge okuma) kaydedince doluyor. Bu ilan için kayıtlı belge metni yok gibi; sonuç "gevşek başlık+özet" değerlendirmesi.
- Gerçek ilan (memurlar.net özeti): üç düzey (lisans P3, önlisans P93, ortaoğretim P94), tablo yok, düz metin ve a) b) c) maddeleri; taban puan sayısı yok, her kadroda "en az 60 puan".
- DOGRULANMADI: PDF Oku'ya basılınca metnin yüklenip yüklenmediği. Kod bu yüzden değiştirilmedi; tahminle regex yazılmadı.

Siradaki:
1. Cem: Munzur ilanında "PDF Oku"ya basar, sonra "Genel ve özel başvuru şartları" ve 9 kriter ekran görüntüsünü gönderir.
2. Metin yüklendiyse: çok düzeyli ilanlarda (lisans/önlisans/ortaoğretim) eğitim ve KPSS okuma kalibi + test.
3. Yüklenmediyse: `CareerPdfOcrEngine.extractFromHttpsUrl` ilan sayfasından PDF bağlantısını bulmalı mı incele.
4. Liste kartı "Engel Şart Var" ile ayrıntı çelişkisi: liste, belge metni yokken "Doğrulanamadı" göstermeli.
5. Takip "Şartlar", "Başvuru yeri"; eski PR'lar #106, #107, #4.

Cem'e soru: Munzur'da PDF Oku sonrası ne gösteriyor?
