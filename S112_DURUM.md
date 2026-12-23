# S112: PR #124-#128, #134-#143, #145-#171 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #171 birleşti, 2 kez yeşil derleme, merge 7c466af)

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
- #170: SBB ilan sayfaları gövdedeki "evrak teslim / sözlü sınav / sınav yeri" cümleleri yüzünden `CareerContentClassifier` tarafından süreç duyurusu sayılıp Haber/kura'ya ayrılıyordu (43 okunan, 30 ayrılan, 1 görünen). Artık SBB sayfası yalnız başlık süreç/sonuç diyorsa veya ilk cümle kesin sonuç ifadesi içeriyorsa ayrılır. İki yeni test. Sekme/çip satırı altına süzgeç özeti: okunan → ilan → açık → konuma uygun → hedefe uygun → gösterilen.
- #171: Kaynak Kontrol Paneli (24 Aralık 00:54) görüntüsüne göre: ÖSYM Duyurular "Yanıt boyutu 1 MB sınırını aşıyor" hatası (genel okuyucu 512 KB) → 2 MB. SBB tek sayfada 65 ilanda duruyordu (`targetListings`) → 90.

## Kaynak Kontrol Paneli (24 Aralık 00:54)
- 4/5 kaynak okundu, 113 ilan; hatalı 1 (ÖSYM, #171 ile düzeltildi); devre dışı 2 (ilan.gov.tr: JS SPA, sunucu HTML'inde ilan yok; Kariyer Kapısı: e-Devlet gerekir).
- SBB: 65 ilan okundu (1 sayfa), güncel.
- Panelin altındaki "Tarama raporunda olmayan kaynaklar (99)" yalnız "Tarayıcıda aç" bağlantısı.

## Gözden geçirme
- Birim testleri CI'da geçti; ekran davranışı telefonda DENENMEDİ. #170'in listeyi gerçekten doldurup doldurmadığı süzgeç özeti satırından görülecek (Cem görüntü atacak; paneldeki görüntü o satırı göstermiyordu).

## Bilinen sınırlar
- Sana uygun, mevcut sektör/öğrenim süzgecinden geçmiş listeyi ayıklar (`snap.visibleCards`).
- Profil boşsa çoğu ilan "doğrulanamadı" kalır, sekme boş çıkar; kart profil sayfasını açar.
- ilan.gov.tr (JS SPA) okunamıyor; çözüm için kaynak API'si araştırılabilir.
- Arama rol alanına bağlı.

## Sıradaki
- Cem APK'yı dener; İlanlar sayfasındaki süzgeç özeti satırının görüntüsü.
- Gerekirse rol alanından bağımsız tüm ilan akışı.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-23 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
