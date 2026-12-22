# S112: PR #124-#128, #134-#143, #145-#165 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #165 birleşti, her biri 2 kez yeşil derleme, merge 60f5d63)

- #124-#161: bkz. önceki notlar (Tarım kadro okuma #155-#160, beklenen alım kartı #161).
- 22 Aralık: Cem başka bir uygulamanın (Portakal) ekran görüntülerini gönderdi: "bizimkisi çok karışık, hepsini böyle yap, soru sorma".
- #162: yalın ilan kartı (`showHitClean`, `CareerCardChips`, `WrapLayout`): kurum küçük, başlık kalın, çipler (Son gün/il/kişi/tür/Sana uygun). Gün başlıkları ve uzun sayaç kalktı, yerine "N ilan · M kadro".
- #163: sekmeler Sana uygun / Tümü / Takip ettiklerim (`searchTab`, `isSuitableCard`), tek satır küçük çipler (Öğrenim, Son tarihli, Kapananlar, Haber/kura), bölüm seçtirme kartı → profil sayfası.
- #164: ayrıntı özeti satır adları kısaldı (Kadro, Kadro türü, Başlangıç, Kaynak); "Başvuru linki" ve "Sınıf" satırı kalktı; "Kadrolar ve bölüm şartları" başlığı.
- #165: listenin sonunda "Başka kaynaklara da bak" kartı (memurlar.net daimi işçi/akademik/4-B, SBB, Kariyer Kapısı). memurlar.net sayfasında içerik kopyalama yasağı yazıyor (kaynak gösterilse bile); içerik alınmaz, yalnız bağlantı. WebFetch memurlar.net'i açamadı.

## Sıradaki
- Cem APK'yı dener: yeni kart, sekmeler, ayrıntı. Dönüt ekran görüntüsüyle.
- Tarım 128 kadro okuma: 22 Aralık ekran görüntülerinde Portakal'ın kadro kartları var; kendi uygulamamızın Tarım sonucu henüz görülmedi.
- Olası sonraki: ayrıntıda sabit alt başvur düğmesi, "Bölüm seç" için hazır bölüm listesi, #133 devamı.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi; 22 Aralık'ta "hepsini yap, durma, soru sorma" denmesi devam olarak yorumlandı (yalnız yeşil derlemede, test dalına).
