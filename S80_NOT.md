# S80 not: İş & Kariyer şart okuma ve düzen (10 Aralık 2026)

Cem'in ekran görüntülerinden bulgular (telefon testi, S79 APK):

1. Munzur Üniversitesi ilanı (SBB, "Bilgiler resmî belgeden okundu"): Mezuniyet şartı ve KPSS "Belgede bulunamadı". Oysa resmî ilan 60 KPSS puanı istiyor (haber kaynakları "60 KPSS puanıyla" diyor). Kontenjan, alım türü, tarihler, görev yeri doğru okunmuş; yalnız öğrenim ve KPSS boş.
2. Kütahya ilanı (Uygun muyum? kartı): Eğitim "Belirsiz", KPSS "Doğrulanmalı/Belirsiz", İkamet/Görev yeri "Doğrulanmalı".
3. Takip kartı: yalnız "Durumu değiştir / İlanı aç / …"; şartları yeniden gösteren düğme yok.
4. Başvuru yeri ayrıntıda genel ("kurumun kendi duyurusu, yöntem ilanda belirtilir"), kartta başvuru düğmesi yok.
5. Karşılaştırma: Aries'te ekran görülmedi; Cem KadromuBul'un karşılaştırmasını örnek gösterdi (Kadro/Kontenjan/Öğrenim/KPSS). İstenen: özel şartlar da yan yana.
6. Haber → ilan: resmî kaynaktan çıkan alım haberi (örnek: Sağlık Bakanlığı KPSS'siz alım) ilan olarak eklenmedi, bildirim gelmedi.
7. Ekran çok kalabalık (mod çipleri, Detaylı Profil, İŞKUR/İUP, EKPSS, Son Günler/Kaydedilenler/Sınavlar/Tercih, Araçlar, Günlere göre ilanlar).

Kod bulguları:
- SBB HTML ayrıntısı `CareerSearchInfrastructure.kt` içinde `findKv("toplam kontenjan", …)` ile okunuyor. Gerçek ilan metninde öğrenim çoğu zaman anahtar:değer değil tablo satırı (Kadro | Kontenjan | Öğrenim) ve KPSS cümle içinde ("60 KPSS puanıyla", "en az 60 puan"). Bu yüzden anahtar tabanlı okuma boş dönüyor.
- Belge metni yerel veri tabanında (`CareerLocalStore.getListingBodyText`, önbellekli: `CareerBodyTextCache.get`).
- `CareerAiDocumentCheck.fill` yalnız "Belgede bulunamadı" alanlarını AI ile doldurur; kural tabanlı okuma önce çalışmalı.

Yapılan: `is/pdf-sartlar` dalında `CareerOfficialTermsReader` (genel kurallı okuyucu) + 6 birim test. Derlenmedi, bağlanmadı (bkz. durum S80_DURUM.md).

Tuzaklar:
- Bu okuyucu gerçek PDF metniyle denenmedi; regex'ler duyulan ifadelere göre yazıldı. Gerçek bir Munzur belge metni (getListingBodyText çıktısı) alınıp teste eklenmeli.
- "Örgün/açıköğretim" yorumlanmıyor, yalnız ifade geçtiği söyleniyor (yanlış yorum riski yüzünden).
