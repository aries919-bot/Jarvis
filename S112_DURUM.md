# S112: PR #124-#128, #134-#143, #145-#172 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #172 birleşti, 2 kez yeşil derleme, merge 81f0844)

- #124-#161: bkz. önceki notlar (Tarım kadro okuma #155-#160, beklenen alım kartı #161).
- 22 Aralık: Cem başka bir uygulamanın (Portakal) ekran görüntülerini gönderdi: "bizimkisi çok karışık, hepsini böyle yap, soru sorma".
- #162: yalın ilan kartı (`showHitClean`, `CareerCardChips`, `WrapLayout`).
- #163: sekmeler Sana uygun / Tümü / Takip ettiklerim (`searchTab`), tek satır küçük çipler, bölüm seçtirme kartı → profil sayfası.
- #164: ayrıntı özeti satır adları kısaldı; "Kadrolar ve bölüm şartları".
- #165: "Başka kaynaklara da bak" kartı.
- #166: "Sana uygun" = `suitabilityLevel` (2 uygun / 1 kısmen uygun); sekme açılınca belgeler sırayla okunur (oturumda 120), liste okundukça yenilenir.
- #167: kartta arama kutusu; memurlar.net için Google `site:ilan.memurlar.net` araması (`CareerExternalSearch`). Uygulama memurlar.net'i okumaz.
- #168: boş liste mesajı "Son tarihli" çipine çevrildi.
- #169: İlanlar sayfası: liste arama çubuğunun altında; hedef, araçlar, özet katlanır (`toolsPanelOpen`).
- #170: SBB ilan sayfaları gövdedeki süreç kelimeleriyle Haber/kura'ya ayrılıyordu; düzeltildi. Süzgeç özeti satırı eklendi.
- #171: ÖSYM okuma sınırı 2 MB; SBB hedefi 90 ilan.
- #172: "Sana uygun" artık hedef/sektör/öğrenim süzgecinden bağımsız, konuma uyan tüm açık ilanlardan ayıklar (`suitablePoolCards`, en çok 300 ek kart). Tümü/Takip aynı.

## Telefon doğrulaması (24 Aralık 03:16)
- #170/#171 sonrası: 118 kayıt okundu → 86 ilan → 83 açık → 83 konuma uygun → 62 hedefe uygun (KPSS hedefi) → 62 gösterilen; 18728 kadro. Düzeltme çalıştı.
- Sana uygun 0: profilde bölüm/öğrenim boş, belgeler okunmadı.
- #172 telefonda DENENMEDİ.

## Bilinen sınırlar
- Profil boşsa çoğu ilan "doğrulanamadı" kalır, Sana uygun boş çıkar; kart profil sayfasını açar.
- ilan.gov.tr (JS SPA) okunamıyor; Kariyer Kapısı e-Devlet ister.
- Arama rol alanına bağlı.

## Sıradaki
- Cem APK'yı dener (Sana uygun, profil doldurunca).
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı, rol alanından bağımsız akış.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-23 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
