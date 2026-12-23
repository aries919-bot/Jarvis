# S112: PR #124-#128, #134-#143, #145-#166 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #166 birleşti, 2 kez yeşil derleme, merge 304a283)

- #124-#161: bkz. önceki notlar (Tarım kadro okuma #155-#160, beklenen alım kartı #161).
- 22 Aralık: Cem başka bir uygulamanın (Portakal) ekran görüntülerini gönderdi: "bizimkisi çok karışık, hepsini böyle yap, soru sorma".
- #162: yalın ilan kartı (`showHitClean`, `CareerCardChips`, `WrapLayout`).
- #163: sekmeler Sana uygun / Tümü / Takip ettiklerim (`searchTab`), tek satır küçük çipler, bölüm seçtirme kartı → profil sayfası.
- #164: ayrıntı özeti satır adları kısaldı; "Kadrolar ve bölüm şartları".
- #165: "Başka kaynaklara da bak" kartı (memurlar.net içerik kopyalama yasağı → yalnız bağlantı).
- #166 (23 Aralık): "Sana uygun" = `suitabilityLevel` 2 uygun / 1 kısmen uygun (belge okunduysa `ExpandedVerdict`, okunmadıysa `EligibilityVerdict`); uygun olanlar üstte; sekme açılınca `startDocumentPrefetch` okunmamış belgeleri sırayla okur (oturum sınırı 40→120, robots.txt + hız sınırı korunur), okundukça liste yenilenir; "N ilanın belgesi okunuyor" satırı.

## Bilinen sınırlar
- Sana uygun, mevcut sektör/öğrenim süzgecinden geçmiş listeyi ayıklar (`snap.visibleCards`).
- Profil boşsa (bölüm, öğrenim, KPSS) çoğu ilan "doğrulanamadı" kalır ve sekme boş çıkar; kart profil sayfasını açar.
- Oturumda en çok 120 belge okunur; kalanı uygulama yeniden açılınca devam eder.
- Hiçbiri telefonda denenmedi.

## Sıradaki
- Cem APK'yı dener, ekran görüntüsüyle dönüt verir.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-23 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
