# S112: PR #124-#128, #134-#143, #145-#179, #181 birleşti · #180 AÇIK

Kod dalı: is/nitelik-yas-iptal (#181 birleşti, merge 13dae93)

- #124-#161: bkz. önceki notlar.
- #162-#175: yalın kart, sekmeler, Sana uygun havuzu, belge okuma zinciri/önceliği, öğrenim ve aktif öğrenci elemesi (ayrıntı için git geçmişi ve önceki notlar).
- #176 (25 Aralık denetim 1): sorgu sayacı satırı yalnız tamamlanamayan sorgu varsa görünür; Sana uygun boş durum metni + "Tüm ilanlara bak"; aktif öğrenci algısı daraltıldı.
- #177: Tümü sekmesi Sana uygun'daki ek ilanları da kapsar; huni satırı yalnız liste 10'dan kısaysa görünür.
- #178 (KÖK NEDEN, 67/14/1): hatalı kaynak sonucu artık önbelleğe alınmaz; engel bekleme 15 → 5 dk.
- #179: Sana uygun boşken kart eleme dökümünü gösterir.
- #181: bildirim kod gizleme (başka oturum).

## Açık: PR #180 (belge okuma hızı, madde 1)
- Head b85a37e, iki `build` yeşil, 13dae93 ile çakışma yok. BİRLEŞMEDİ: otomatik mod merge'i engelledi, Cem onayı bekliyor.
- İçerik: 2 paralel okuma, tur içinde de yenileme, kapalı ilan okunmaz, okunamama nedeni görünür.
- is/belge-paralel (fe63d6c) aynı işin kopyası; PR açılmadı, gereksiz. Silmeyi Cem yapar.

## Telefon doğrulaması
- 25 Aralık 17:55 (#179 APK): Tümü 70 ilan, Sana uygun 1 (TCDD, Kısmen uygun), "63 ilanın belgesi okunuyor".
- #180 telefonda DENENMEDİ.

## Bilinen sınırlar / dikkat
- Düzey profilden gelir (`career_profile_education`, `career_associate_graduated`, CV); kontrol edilmedi.
- CV'de KPSS puanı yok; puanlı ilanlar "Kısmen uygun".
- Belge okuma zinciri yalnız Sana uygun sekmesi açıkken sürer.
- ilan.gov.tr (JS SPA) okunamıyor; Kariyer Kapısı e-Devlet ister.

## Sıradaki
- #180 merge (Cem onayı), sonra telefonda Sana uygun'u dene.
- Temizlik/güvenlik ilanları neden Sana uygun'a girmiyor.
- "Hedef, araçlar ve özet" paneli sadeleştirme; kadro satırı başlıktan türetme, (AI) eki, sabit başvur düğmesi, #133 devamı.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-25 Aralık'ta yenilendi (yalnız yeşil derlemede, test dalına).
