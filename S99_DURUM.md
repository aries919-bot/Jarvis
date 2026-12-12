# S99 durum (12 Aralık 2026)

Kod dalı: varsayılan `is/nitelik-yas-iptal`. Cem tüm merge'ler için açık onay verdi; her PR build yeşil olunca birleştirildi.

Birleşenler:
- #113: `anyBranchSecondaryRegex`e "herhangi bir ortaoğretim kurumundan mezun" eklendi (Munzur kadro maddesi). 2 test: lise profilinde Eğitim okunur, KPSS taban 60 MET.
- #114: `CareerKadroParser` (kod satırıyla başlayan kadro blokları, özet tablo + ayrıntı birleştirme, <2 kod = tek kadro) + `evaluateAll` (kadro başına 9 kriter). Testli.
- #115: `CareerFeatureSheets.renderExpandedEligibilityAndPdfActions` sonuna KADROLAR kartı: kod · unvan · kişi, sonuç, Eğitim ve KPSS satırı, engel şartlar. Tek kadrolu ilanda kart yok.

Cem'in isteği (16:51): her ilanda kadrolar, kadro şartları, 9 kriter ve özel şartlar, sınıflandırma. Yapılan: kadro ve kadro başına 9 kriter. Yapılmayan: ilan sınıflandırması kartı (tür/düzey/kurum grubu), kadro başına özel şart listesi (sadece engeller gösteriliyor).

Açık sorun: Munzur'da "Genel ve özel başvuru şartları" ve özet "Belgede bulunamadı" gösteriyor; "Bilgiler resmî belgeden okundu" yazıyor yani belge metni dolu ama özet okuyucusu (`CareerOfficialTermsReader`) bulamıyor. Gerçek belge metni görülmedi; metin bozuk/kesik olabilir. PDF Oku sonuç penceresi ekran görüntüsü gerekli.

Siradaki:
1. Cem: Actions > android > Run workflow (dal `is/nitelik-yas-iptal`), `test-apk` kur, Munzur'da KADROLAR kartını ve PDF Oku sonucunu dene.
2. Kart boş ise PDF metni kod satırı biçimini taşımıyor demektir; gerçek metne göre ayrıştırıcıyı ayarla.
3. İlan sınıflandırma kartı, kadro başına özel şart listesi.
4. Açık eski PR'lar: #106, #107 (medya), #31 (haber).

Cem'e soru: Yok.
