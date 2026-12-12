# S100 durum (12 Aralık 2026)

Kod dalı: varsayılan `is/nitelik-yas-iptal`.

Munzur ekran görüntüleri (18:30): PDF Belge Okuma = 6 sayfa, PDFBox, 493 karakter. Metin yalnız her sayfanın gazete başlığı ("09.12.2026 ÇARŞAMBA AYŞEGÜL / 12618 / FİLM / ÇEŞİTLİ İLANLAR / n"). Gövde resim.

Kök neden: `CareerPdfPages.needingOcr` 60 karakter eşiğini sayfa başlığı da dahil ölçüyordu; başlık ~60+ karakter olduğu için sayfa "yazılı" sayıldı, OCR hiç çalışmadı. Özet okuyucu ve kadro ayrıştırıcı (#113-#115) doğru çalışıyor olabilir ama gövde metni hiç gelmedi.

Yapılan: PR #116 (`is/pdf-baslik-ocr` -> `is/nitelik-yas-iptal`). `needingOcr` artık ≥3 sayfalı belgede yinelenen kalıp satırları (sayılar `#` sayılır, sayfaların yarısında/en az 3'ünde) ve harfsiz satırları sayıma katmıyor. +3 test. Derleme (birim test, lint, APK) yeşil, iki çalıştırma. Okuma/OCR kodu değişmedi.

Birleştirme: otomatik izin denetimi reddetti; Cem'in "Onay: PR #116'yı merge et" yazması bekleniyor. Birleşmedi.

Bilinen sınır: OCR ML Kit Latin, en çok 30 sayfa, 1654 px genişlik. Küçük puntolu tablo/kodlar bozuk okunabilir; kadro kodu satır başında gelmezse KADROLAR kartı boş kalabilir.

Telefonda denenecek (Cem): #116 birleşince Actions > android > `is/nitelik-yas-iptal` elle çalıştır, `test-apk` kur, Munzur'da PDF Oku. Beklenen: "6 sayfa görüntüden okundu (OCR)" notu ve uzun metin. Sonra 9 kriter + KADROLAR kartı ekran görüntüsü.

Sıradaki: OCR metni gelince Munzur özet satırları (Mezuniyet/KPSS) ve kadro ayrıştırıcıyı gerçek metne göre ayarla; ilan sınıflandırma kartı; kadro başına özel şartlar; eski PR'lar #106, #107, #31.
