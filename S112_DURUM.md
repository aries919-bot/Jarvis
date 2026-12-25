# S112: PR #124-#128, #134-#143, #145-#186 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #186 birleşti, merge 0d9a079; test APK bu committen)

- #124-#179: önceki notlar ve git geçmişi.
- #180: belgeler 2 paralel okunur, liste tur içinde yenilenir, okunamama nedeni görünür.
- #181: bildirim kod gizleme.
- #182: "ilkokul/lise ... mezun" yazımı Kısmen uygun.
- #183: tek "Araçlar ▾" menüsü. #184: kadro sayısı başlıktan.
- #185: Halk Eğitim kursları uygulama içinde (CareerCourses.kt, jsoup ile e-Yaygın), il seçimi, günde bir yeni kurs bildirimi; menüde "memurlar.net'te ara".
- #186: eleme dökümünde "uygun değil" ve "öğrenim şartı okunamadı" ayrı.

## Telefon doğrulaması
- 25 Aralık 17:55 (#179 APK): Tümü 70, Sana uygun 1. 26 Aralık 00:07: Cem "Sana uygun 0" dedi (hangi APK belli değil, görüntü yok).
- #180-#186 telefonda DENENMEDİ. #185 gerçek e-Yaygın sayfasında da DENENMEDİ (yalnız örnek HTML testleri).

## Kararlar
- memurlar.net içeriği uygulamaya çekilmez / AI ile okutulmaz (arama robots'ta kapalı; site izinsiz alıntıyı yasaklıyor). Yalnız tarayıcıda arama bağlantısı.

## Sıradaki
- Cem'in "N ilan elendi…" görüntüsüne göre Sana uygun 0'ın nedeni.
- Cem'in Halk Eğitim ekranı görüntüsü; hata yazarsa ayrıştırıcıyı düzelt.
- Uygulama geneli denetim, Tarım 128 kadro sonucu, #133 devamı.

Gereksiz dallar (silmeyi Cem SHA doğrulayarak Termux'ta yapar): is/ilan-siniflandirma, is/belge-paralel (fe63d6c).
Not: Cem 25 Aralık 22:54'te "Merge sende" dedi (yalnız yeşil derlemede, test dalına).
