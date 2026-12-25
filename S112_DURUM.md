# S112: PR #124-#128, #134-#143, #145-#179 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #179 birleşti, 2 kez yeşil derleme, merge 45dab54)

- #124-#161: bkz. önceki notlar.
- #162-#175: yalın kart, sekmeler, Sana uygun havuzu, belge okuma zinciri/önceliği, öğrenim ve aktif öğrenci elemesi (ayrıntı için git geçmişi ve önceki notlar).
- #176 (25 Aralık denetim 1): sorgu sayacı satırı yalnız tamamlanamayan sorgu varsa görünür, panel düğmesi küçük çip; dolu profilde Sana uygun boş durum metni + "Tüm ilanlara bak"; aktif öğrenci algısı daraltıldı. Test eklendi.
- #177: Tümü sekmesi Sana uygun'daki ek ilanları da kapsar; huni satırı yalnız liste 10'dan kısaysa görünür.
- #178 (KÖK NEDEN, 67/14/1 hep aynı): adaptör ve sorgu sonucu 30 dk önbelleğe alınıyordu; kaynak hatalıyken bozuk sonuç saklanıyordu. Artık `isCleanHealth` false ise önbelleğe alınmaz. Engel bekleme süresi 15 → 5 dk. Test eklendi.
- #179: Sana uygun boşken kart "N ilan elendi: belgeye göre uygun değil · özet engeli (neden) · profil/bölüm uyumsuz · kapalı" dökümünü gösterir (`suitableEliminationSummary`).

## Telefon doğrulaması
- 25 Aralık 04:02 görüntüsü (#178 APK): 5/5 kaynak okundu, Tümü 68 ilan, Sana uygun 0 ("74 ilanın belgesi okunuyor"); yenilemeden önce önbellekte Sana uygun 2 idi. Tümü'ndeki ilk kartlar öğretim elemanı/sözleşmeli personel; Sana uygun 0 doğru olabilir, nedeni #179 dökümüyle görülecek. #179 telefonda DENENMEDİ.
- Takip sayfasında "Tarama sonuçları hazırlanıyor…" iskeleti görüntüde görüldü; kod incelendi, hesap bitince doluyor (geçici), değişiklik yapılmadı.

## Bilinen sınırlar / dikkat
- Düzey profilden gelir (`career_profile_education`, `career_associate_graduated`, CV); kontrol edilmedi.
- CV'de KPSS puanı yok; puanlı ilanlar "Kısmen uygun".
- Belge okuma seri/yavaş (OCR); zincir yalnız Sana uygun sekmesi açıkken sürer.
- ilan.gov.tr (JS SPA) okunamıyor; Kariyer Kapısı e-Devlet ister.

## Sıradaki
- Cem Sana uygun boş kartındaki "N ilan elendi…" satırının görüntüsünü atar; buna göre ayar.
- "Hedef, araçlar ve özet" paneli sadeleştirme; kadro satırı başlıktan türetme, (AI) eki, sabit başvur düğmesi, #133 devamı.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-25 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
