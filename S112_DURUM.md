# S112: PR #124-#128, #134-#143, #145-#170 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #170 birleşti, 2 kez yeşil derleme, merge 195cb91)

- #124-#161: bkz. önceki notlar (Tarım kadro okuma #155-#160, beklenen alım kartı #161).
- 22 Aralık: Cem başka bir uygulamanın (Portakal) ekran görüntülerini gönderdi: "bizimkisi çok karışık, hepsini böyle yap, soru sorma".
- #162: yalın ilan kartı (`showHitClean`, `CareerCardChips`, `WrapLayout`).
- #163: sekmeler Sana uygun / Tümü / Takip ettiklerim (`searchTab`), tek satır küçük çipler, bölüm seçtirme kartı → profil sayfası.
- #164: ayrıntı özeti satır adları kısaldı; "Kadrolar ve bölüm şartları".
- #165: "Başka kaynaklara da bak" kartı.
- #166: "Sana uygun" = `suitabilityLevel` (2 uygun / 1 kısmen uygun); sekme açılınca belgeler sırayla okunur (oturumda 120), liste okundukça yenilenir.
- #167: kartta arama kutusu; memurlar.net için Google `site:ilan.memurlar.net` araması (`CareerExternalSearch`). Uygulama memurlar.net'i okumaz (robots + içerik kopyalama yasağı).
- #168: İlanlar ekranındaki boş liste mesajı kalkan "Tümü (Aktif)" sekmesini gösteriyordu, "Son tarihli" çipine çevrildi.
- #169: İlanlar sayfası: liste arama çubuğunun hemen altında; hedef, araçlar, özet "Hedef, araçlar ve özet ▾" düğmesinin arkasında katlanır (`toolsPanelOpen`).
- #170: KÖK NEDEN ADAYI: SBB ilan sayfaları (kamuilan.sbb.gov.tr/ilanDetay) gövdedeki "evrak teslim / sözlü sınav / sınav yeri" cümleleri yüzünden `CareerContentClassifier` tarafından süreç duyurusu sayılıp Haber/kura'ya ayrılıyordu (telefonda 43 okunan, 30 ayrılan, 1 görünen). Artık SBB sayfası yalnız başlık süreç/sonuç diyorsa veya ilk cümle kesin sonuç ifadesi içeriyorsa ayrılır. İki yeni test. Sekme/çip satırı altına süzgeç özeti: okunan → ilan → açık → konuma uygun → hedefe uygun → gösterilen.

## Gözden geçirme
- Birim testleri CI'da geçti; ekran davranışı telefonda DENENMEDİ. #170'in gerçekten 1 ilanı çoğaltıp çoğaltmadığı telefondaki süzgeç özeti satırından görülecek.

## Bilinen sınırlar / bulgu
- Sana uygun, mevcut sektör/öğrenim süzgecinden geçmiş listeyi ayıklar (`snap.visibleCards`).
- Profil boşsa çoğu ilan "doğrulanamadı" kalır, sekme boş çıkar; kart profil sayfasını açar.
- 23 Aralık 23:03 görüntüsü: Tümü 1 / Sana uygun 0; "2/5 kaynak", "39/43 ilan okundu", Haber/kura 30. Nedenin #170 olduğu varsayım, telefonda doğrulanmadı. Arama hâlâ rol alanına bağlı; 5 kaynaktan 3'ü neden cevap vermedi bilinmiyor (Kaynak Kontrol Paneli görüntüsü lazım).

## Sıradaki
- Cem APK'yı dener; süzgeç özeti satırı ve Kaynak Kontrol Paneli görüntüsüyle dönüt verir.
- Rol alanından bağımsız tüm ilan akışı (gerekirse).
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-23 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
