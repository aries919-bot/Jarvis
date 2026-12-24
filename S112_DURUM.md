# S112: PR #124-#128, #134-#143, #145-#174 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #174 birleşti, 2 kez yeşil derleme, merge a3abfd3)

- #124-#161: bkz. önceki notlar (Tarım kadro okuma #155-#160, beklenen alım kartı #161).
- 22 Aralık: Cem başka bir uygulamanın (Portakal) ekran görüntülerini gönderdi: "bizimkisi çok karışık, hepsini böyle yap, soru sorma".
- #162-#169: yalın kart, sekmeler (Sana uygun / Tümü / Takip), dış kaynaklar kartı, katlanır araç paneli (ayrıntı için git geçmişi).
- #170: SBB ilanları süreç kelimeleriyle Haber/kura'ya ayrılıyordu; düzeltildi, süzgeç özeti satırı eklendi.
- #171: ÖSYM okuma sınırı 2 MB; SBB hedefi 90 ilan.
- #172: "Sana uygun" tüm konuma uyan açık ilanlardan ayıklar (`suitablePoolCards`).
- #173: belge okuma turları arka arkaya sürer (önceden dokunuş başına 10 belge).
- #174: 24 Aralık 07:09 görüntüsü: Sana uygun 2 içinde lisans düzeyi ilan (müfettiş yardımcısı) vardı. `CareerExpandedEligibility`: ilanda geçen en düşük öğrenim düzeyi (ilköğretim 0 / lise 1 / ön lisans 2 / lisans 3) profil düzeyini aşarsa Eğitim NOT_MET ve ilan uygun değil; çok kadrolu belgede lise/ilkokul kadrosu varsa açık kalır. "Aktif örgün eğitim öğrencisi olmamak" şartı + CV'de öğrencilik sürüyorsa (öğrencisiyim / devam ediyor) engel. Test: `CareerEducationGateTest` (5).

## Telefon doğrulaması (24 Aralık 07:09, #173 sonrası)
- Sana uygun 2 (Devlet Arşivleri 30 sözleşmeli İzmir "Kısmen uygun"; Sağlık Bakanlığı 35 müfettiş yardımcısı); 61 ilanın belgesi hâlâ okunuyordu. Cem: "tam çalışmıyor; örgün öğretim şartına da baksın; temizlik/güvenlik gibi puanım tutan ilanlar da var".
- #174 telefonda DENENMEDİ.

## Bilinen sınırlar / dikkat
- Profil düzeyi CV/tercihlerden gelir (`career_profile_education`, `career_associate_graduated`); Cem'in CV'sinde ön lisans devam ediyor, mezun değil. Tercihte "ön lisans mezunu" işaretliyse ön lisans ilanları açık kalır (kontrol edilmedi).
- CV'de KPSS puanı yok; puan profilde (KPSS sekmesi) girili değilse puan şartlı ilanlar "Kısmen uygun" kalır.
- Belge okuma oturumda en çok 120 belge; her belge süreçte bir kez denenir. Belge okunmadan ilan Sana uygun'a girmez.
- Temizlik/güvenlik gibi düşük düzey ilanların neden görünmediği doğrulanmadı (belge okunmamış olabilir, ya da hedef/sınıflandırma).

## Sıradaki
- Cem APK'yı dener; Sana uygun'u açık bırakıp görüntü atar.
- Temizlik/güvenlik ilanlarının Tümü'nde olup olmadığına bak; yoksa kaynak/sınıflandırma incele.
- Olası: ayrıntıda sabit alt başvur düğmesi, hazır bölüm listesi, #133 devamı, rol alanından bağımsız akış.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-24 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
