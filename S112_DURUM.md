# S112: PR #124-#128, #134-#143, #145-#173 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #173 birleşti, 2 kez yeşil derleme, merge 751b33e)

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
- #172: "Sana uygun" tüm konuma uyan açık ilanlardan ayıklar (`suitablePoolCards`).
- #173: KÖK NEDEN: `startDocumentPrefetch` sekmeye her dokunuşta yalnız bir tur (10 belge) çalışıyordu; 24 Aralık 03:49 görüntüsünde 68 belge bekliyor, Sana uygun 0. Artık "Sana uygun" açıkken turlar arka arkaya sürer (oturum sınırı 120). Okunmamış sayacı havuzdan sayılır.

## Telefon doğrulaması (24 Aralık 03:49)
- 120 kayıt → 82 ilan → 81 açık → 81 konuma uygun → 69 hedefe uygun → 69 gösterilen; 54511 kadro.
- CV dolu (Malatya Turgut Özal Ü. Elektrik Programı önlisans, Elektrik Tesisatları ve Pano Montörlüğü meslek lisesi). Profil CV'den okunur (`CareerExpandedEligibility.loadProfile`).
- #173 telefonda DENENMEDİ; Sana uygun'un dolup dolmadığı bir sonraki görüntüden anlaşılacak.

## Bilinen sınırlar
- Belge okuma oturumda en çok 120 belge; her belge süreçte bir kez denenir.
- ilan.gov.tr (JS SPA) okunamıyor; Kariyer Kapısı e-Devlet ister.
- Arama rol alanına bağlı.

## Sıradaki
- Cem APK'yı dener; Sana uygun sekmesini birkaç dakika açık bırakır, görüntü atar.
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı, rol alanından bağımsız akış.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-23 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
