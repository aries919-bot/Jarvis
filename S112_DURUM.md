# S112: PR #124-#128, #134-#143, #145-#175 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #175 birleşti, 2 kez yeşil derleme, merge 0f36689)

- #124-#161: bkz. önceki notlar (Tarım kadro okuma #155-#160, beklenen alım kartı #161).
- 22 Aralık: Cem başka bir uygulamanın (Portakal) ekran görüntülerini gönderdi: "bizimkisi çok karışık, hepsini böyle yap, soru sorma".
- #162-#169: yalın kart, sekmeler (Sana uygun / Tümü / Takip), dış kaynaklar kartı, katlanır araç paneli.
- #170: SBB ilanları süreç kelimeleriyle Haber/kura'ya ayrılıyordu; düzeltildi, süzgeç özeti satırı eklendi.
- #171: ÖSYM okuma sınırı 2 MB; SBB hedefi 90 ilan.
- #172: "Sana uygun" tüm konuma uyan açık ilanlardan ayıklar (`suitablePoolCards`).
- #173: belge okuma turları arka arkaya sürer.
- #174: `CareerExpandedEligibility`: ilandaki en düşük öğrenim düzeyi profili aşarsa / aktif öğrenci engeli varsa belge okununca uygun değil. `CareerEducationGateTest`.
- #175: 24 Aralık 07:40 görüntüsü: Sana uygun 1 = Din İşleri Yüksek Kurulu uzman yardımcısı (Mezuniyet Lisans, KPSS P3 en az 70) "Kısmen uygun" çıkıyordu; "72 ilanın belgesi okunuyor" sabit kalıyordu.
  - Belge okunmamış kartlar için `listingBlockReason` (başlık, özet, `parsedMeta.education`, `kpssRequirement`): düzey + P94/P93/P3 türü + aktif öğrenci. Karta `summaryBlockReason` konur, `suitabilityLevel` 0 döner.
  - `startDocumentPrefetch` önce `suitablePoolCards` hitlerini okur (kapanmış/haber kayıtları oturum hakkını yemesin), oturum hakkı 120 → 250, `CareerDocumentPrefetch.isAttempted`.
  - Sayaç: "N ilanın belgesi okunuyor" (denenmemiş) / "M ilanın belgesi okunamadı" (denenmiş ama metin yok).

## Telefon doğrulaması (24 Aralık 07:40, #174 sonrası APK)
- 120 kayıt → 82 ilan → 81 açık → 81 konuma uygun → 69 hedefe uygun → 69 gösterilen. Sana uygun 1 (lisans ilanı, hatalı), 72 belge "okunuyor" (sabit).
- Ayrıntıda "Kadro: Belgede bulunamadı", Görev yeri "Merkez Teşkilatı (AI)".
- #175 telefonda DENENMEDİ.

## Bilinen sınırlar / dikkat
- Düzey profilden gelir (`career_profile_education`, `career_associate_graduated`, CV). Cem'in CV'sinde ön lisans devam ediyor; tercihte "ön lisans mezunu" işaretliyse ön lisans ilanları açık kalır (kontrol edilmedi).
- CV'de KPSS puanı yok; KPSS sekmesine girilmediyse puanlı ilanlar "Kısmen uygun".
- Belge okunmamış ilan, özet değerlendirmesi ELIGIBLE/PARTIAL ise ve #175 engeli yoksa Sana uygun'a girebilir (önceki notta "girmez" yazılması yanlıştı).
- Belge okuma neden çoğunda başarısız (72 okunamayan olabilir): `prefetchDocument` → `CareerPdfOcrEngine.extractFromHttpsUrl` boş metin dönüyor olabilir; incelenmedi. Yeni sayaç bunu görünür kılar.

## Sıradaki
- Cem APK'yı dener; "okunamadı" sayısını bildirir.
- Belge okuma başarısızlığı nedeni (SBB ilanDetay → metin) incele.
- Temizlik/güvenlik ilanlarının Tümü'nde olup olmadığı.
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı, rol alanından bağımsız akış.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-24 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
