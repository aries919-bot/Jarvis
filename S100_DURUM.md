# S100 durum (12 Aralık 2026)

Kod dalı: varsayılan `is/nitelik-yas-iptal`.

Munzur ekran görüntüleri (18:30): PDF Belge Okuma = 6 sayfa, PDFBox, 493 karakter. Metin yalnız her sayfanın gazete başlığı ("09.12.2026 ÇARŞAMBA AYŞEGÜL / 12618 / FİLM / ÇEŞİTLİ İLANLAR / n"). Gövde resim.

Kök neden: `CareerPdfPages.needingOcr` 60 karakter eşiğini sayfa başlığı da dahil ölçüyordu; başlık ~60+ karakter olduğu için sayfa "yazılı" sayıldı, OCR hiç çalışmadı.

Yapılan: PR #116 (`is/pdf-baslik-ocr` -> `is/nitelik-yas-iptal`) BİRLEŞTİ (6a35c2c). `needingOcr` artık ≥3 sayfalı belgede yinelenen kalıp satırları (sayılar `#`, sayfaların yarısında/en az 3'ünde) ve harfsiz satırları sayıma katmıyor. +3 test. Derleme (birim test, lint, APK) birleşmeden önce yeşildi. Cem merge'i 19:06'da açıkça devretti ve onayladı.

APK: `test-apk` sürümü hâlâ eski commit (e4756c8, 15:21 UTC). Birleşme otomatik APK yayınlamıyor; Cem'in Actions'ta android workflow'unu `is/nitelik-yas-iptal` dalında elle çalıştırması gerekiyor.

Bilinen sınır: OCR ML Kit Latin, en çok 30 sayfa, 1654 px genişlik. Küçük puntolu tablo/kodlar bozuk okunabilir; kadro kodu satır başında gelmezse KADROLAR kartı boş kalabilir.

Telefonda denenecek (Cem): APK kurulunca Munzur'da PDF Oku. Beklenen: "6 sayfa görüntüden okundu (OCR)" notu ve uzun metin. Sonra 9 kriter + KADROLAR kartı ekran görüntüsü.

Sıradaki: OCR metni gelince Munzur özet satırları (Mezuniyet/KPSS) ve kadro ayrıştırıcıyı gerçek metne göre ayarla; ilan sınıflandırma kartı; kadro başına özel şartlar; eski PR'lar #106, #107, #31.
