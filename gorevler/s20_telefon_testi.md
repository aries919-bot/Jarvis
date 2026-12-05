# Telefon testi: derleme 47531436496 (APK, HEAD 52087cb), 5 Aralık 2026 17:45-17:50

Derleme: yeşil (Birim testleri, Android Lint, APK derle). Log'da bir "exit code 1" satırı var (build: .github#110), koşu yine de success; sebebi bakılmadı.

Telefonda görülenler (ekran görüntüsü):
- Açılış ölçümü (4 açılış): süreç 452-511 ms, önce 344-393, kayıt 6-8 (önceden ~8500), arayüz 148-188, j 2920-2922 KB. Kabul ölçütü (<2 sn) karşılandı. Geçici ölçüm toast'ı hâlâ görünüyor, ileride kaldırılacak. j hâlâ ~2,9 MB; kayıt süresi artık düşük olduğu için acil değil.
- Kariyer ilan listesi: "Sayfa 1 / 3", "‹ Önceki" pasif, "Sonraki ›" aktif. Sayfa değişimi ve başa kayma bu testte denenmedi. Görsel kusur: "Sayfa 1 / 3" yazısı düğmelere göre dikey ortalı değil.
- Araçlar menüsü: açılıyor; Gelişmiş Filtre, Haritada Ara (OSM), Kaynak Kontrol Paneli.
- Gün şeridi: geçmiş günler (Cum 4 ve solu) var; olay etiketleri Son gün, Başlıyor, İlk görüldü görünüyor.
- Aries cevabı: serif, geniş satır aralığı, kenar boşluğu uygun; kelime kesilmesi yok.

Gözlemler / açık:
- Sohbette kullanıcı mesajı "osmanlı'yı anlat" iki kez görünüyor (iki kez mi gönderildi, çift gösterim hatası mı, bilinmiyor).
- Kariyer kartında üstte "18 kadro", başlıkta "9 ÖĞRETİM ÜYESİ", satırda "Kadro Sayısı: --".
- İkinci çip satırı hâlâ yinelenen adlar içeriyor (devir notu madde 6 / S3 yapılmadı).
- Dün/önceki gün liste başlıkları bu testte doğrulanmadı.
