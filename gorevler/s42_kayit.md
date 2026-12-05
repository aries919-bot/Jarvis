# S42 kayıt (6 Aralık 2026)

Kod: is/nitelik-yas-iptal, commit ab093e0.
Yapılan: CareerCvPdf.writeToFile(blocks, target: File): önce target.name+".tmp" dosyasına yazar, başarıyla bitince hedefi silip yeniden adlandırır; hata olursa tmp silinir, eski hedefe dokunulmaz. write(blocks, OutputStream) değişmedi.
DERLENMEDİ. BAĞLANMADI: CareerActivity.kt'de CV PDF'i yazan yer (CareerCvPdf.write çağrısı) kabuklu oturumda writeToFile'a çevrilecek (grep -n "CareerCvPdf.write" app/src/main/java/com/cem/jarvis/CareerActivity.kt). Eğer çıktı Uri/ContentResolver ise (File değil) bu yardımcı uymaz; o durumda önce bellekte ByteArrayOutputStream'e yazıp sonra tek seferde kopyala.
