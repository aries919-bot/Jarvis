# S112: PR #124-#128, #134-#143, #145-#184 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #184 birleşti, merge ea25a29; test APK bu committen)

- #124-#161: bkz. önceki notlar.
- #162-#175: yalın kart, sekmeler, Sana uygun havuzu, belge okuma zinciri, öğrenim ve aktif öğrenci elemesi.
- #176-#179: sadeleştirme, Tümü kapsamı, hatalı kaynağı önbelleğe almama, eleme dökümü.
- #180: belgeler 2 paralel okunur, liste tur içinde yenilenir, kapalı ilan okunmaz, okunamama nedeni görünür.
- #181: bildirim kod gizleme (başka oturum).
- #182: "ilkokul/lise ... mezun" yazımı artık Doğrulanamadı değil, Kısmen uygun.
- #183: panelde tek "Araçlar ▾" menüsü; yinelenen ızgara ve radar kartları kalktı.
- #184: ayrıntıda kadro sayısı başlıktan da okunur.

## Telefon doğrulaması
- 25 Aralık 17:55 (#179 APK): Tümü 70 ilan, Sana uygun 1.
- #180-#184 telefonda DENENMEDİ.

## Bilinen sınırlar / dikkat
- Düzey profilden gelir (`career_profile_education`, `career_associate_graduated`, CV).
- CV'de KPSS puanı yok; puanlı ilanlar "Kısmen uygun".
- Belge okuma zinciri yalnız Sana uygun sekmesi açıkken sürer.
- ilan.gov.tr (JS SPA) okunamıyor; Kariyer Kapısı e-Devlet ister.
- Madde 5 (önceki ilanları taşıma) kodda zaten var (CareerRefreshCarry).

## Sıradaki
- Cem'in telefon sonucu: Sana uygun sayısı, "okunamadı" nedeni, sade panel.
- Uygulama geneli tasarım/işlev denetimi (rakip karşılaştırması), Tarım 128 kadro sonucu.
- #133 devamı. #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Gereksiz dallar (silmeyi Cem SHA doğrulayarak Termux'ta yapar): is/ilan-siniflandirma, is/belge-paralel (fe63d6c).
Not: merge yetkisi Cem'de değil, Claude'da (25 Aralık 22:54 "Merge sende"); yalnız yeşil derlemede, test dalına.
