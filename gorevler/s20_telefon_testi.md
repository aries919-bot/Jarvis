# Telefon testi: derleme 47531436496 (APK, HEAD 52087cb), 5 Aralık 2026 17:45-17:50

Derleme: yeşil (Birim testleri, Android Lint, APK derle). Log'da bir "exit code 1" satırı var (build: .github#110), koşu yine de success; sebebi bakılmadı.

Telefonda görülenler (ekran görüntüsü):
- Açılış ölçümü (4 açılış): süreç 452-511 ms, önce 344-393, kayıt 6-8 (önceden ~8500), arayüz 148-188, j 2920-2922 KB. Kabul ölçütü (<2 sn) karşılandı. Geçici ölçüm toast'ı hâlâ görünüyor, ileride kaldırılacak.
- Kariyer ilan listesi: "Sayfa 1 / 3", "‹ Önceki" pasif, "Sonraki ›" aktif. Sayfa değişimi ve başa kayma denenmedi. Kusur: "Sayfa 1 / 3" yazısı dikey ortalı değil (S21 yaması hazır).
- Araçlar menüsü: Gelişmiş Filtre, Haritada Ara (OSM), Kaynak Kontrol Paneli açılıyor.
- Gün şeridi: geçmiş günler var; Son gün, Başlıyor, İlk görüldü etiketleri görünüyor.
- Aries cevabı: serif, geniş satır aralığı, kelime kesilmesi yok.
- Klavye: Cem sohbet yazarken klavyenin kapanmadığını bildirdi. Kod doğrulaması: S2 (a7e7df9) MainActivity'de 3 yerde fullScroll(FOCUS_DOWN) yerine scrollTo(0, bottom) kullanıyor. Kariyer içindeki Aries AI kutusu doğrulanmadı.

DÜZELTME (önceki sürümde yanlıştı): Devir notundaki S1-S8 kod dalında zaten var ve push edilmiş: S1 SBB (26e65a8, b4ea235), S2 klavye (a7e7df9), S3 çip adları (25c859f), S4 iptal ilanı (4b33c9d), S5 önbellek (2c7144d), S6 siyah ekran (90d1440, dac7e04), S7 titreme (60ec880), S8a-d ilk görüldü + geçmiş günler (8ead349..8cbfa70), S9 ilk görülme kalıcı (299f5d3). Commit geçmişindeki S10-S15 ayrı bir oturum numaralamasıdır. Gerçekten açık kalanlar: devir notu madde 8 (CV formu), 9-10 (Kaynak Kontrolü ekranı, girişli sitelere yönlendirme), sabit alt çubuk.

Gözlemler / açık:
- Sohbette kullanıcı mesajı "osmanlı'yı anlat" iki kez görünüyor (iki kez mi gönderildi, çift gösterim mi, bilinmiyor).
- Kariyer kartında üstte "18 kadro", başlıkta "9 ÖĞRETİM ÜYESİ", satırda "Kadro Sayısı: --".
- Çip satırları: S3 adları ayırmış; kalan tekrarın olup olmadığı ekran görüntüsünden net değil.
- Dün/önceki gün liste başlıkları (c60e1a6 "Bugün/Dün/tarih") bu testte doğrulanmadı.
