# S112: PR #124-#128, #134-#143, #145-#168 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #168 birleşti, 2 kez yeşil derleme, merge 9cf4131)

- #124-#161: bkz. önceki notlar (Tarım kadro okuma #155-#160, beklenen alım kartı #161).
- 22 Aralık: Cem başka bir uygulamanın (Portakal) ekran görüntülerini gönderdi: "bizimkisi çok karışık, hepsini böyle yap, soru sorma".
- #162: yalın ilan kartı (`showHitClean`, `CareerCardChips`, `WrapLayout`).
- #163: sekmeler Sana uygun / Tümü / Takip ettiklerim (`searchTab`), tek satır küçük çipler, bölüm seçtirme kartı → profil sayfası.
- #164: ayrıntı özeti satır adları kısaldı; "Kadrolar ve bölüm şartları".
- #165: "Başka kaynaklara da bak" kartı.
- #166: "Sana uygun" = `suitabilityLevel` (2 uygun / 1 kısmen uygun); sekme açılınca belgeler sırayla okunur (oturumda 120), liste okundukça yenilenir.
- #167: kartta arama kutusu; memurlar.net için Google `site:ilan.memurlar.net` araması (`CareerExternalSearch`). Uygulama memurlar.net'i okumaz (robots + içerik kopyalama yasağı).
- #168: gözden geçirmede bulundu: İlanlar ekranındaki boş liste mesajı kalkan "Tümü (Aktif)" sekmesini gösteriyordu, "Son tarihli" çipine çevrildi. Günlük ekranındaki ayraç (satır ~6491) yerinde.

## Gözden geçirme (23 Aralık, kod okuma + CI)
- Testlerde kaldırılan metinlere (Tümü (Aktif), Alım yapılacak kadrolar, Toplam kontenjan, Başvuru linki) başvuru yok.
- Birim testleri CI'da geçti; ekran davranışı (kart, sekmeler, Sana uygun, dış arama) telefonda DENENMEDİ.

## Bilinen sınırlar
- Sana uygun, mevcut sektör/öğrenim süzgecinden geçmiş listeyi ayıklar (`snap.visibleCards`).
- Profil boşsa çoğu ilan "doğrulanamadı" kalır, sekme boş çıkar; kart profil sayfasını açar.

## Sıradaki
- Cem APK'yı dener, ekran görüntüsüyle dönüt verir.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-23 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
