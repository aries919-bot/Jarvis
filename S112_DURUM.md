# S112: PR #124-#128, #134-#143, #145-#178 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #178 birleşti, 2 kez yeşil derleme, merge 267d337)

- #124-#161: bkz. önceki notlar.
- #162-#175: yalın kart, sekmeler, Sana uygun havuzu, belge okuma zinciri/önceliği, öğrenim ve aktif öğrenci elemesi (ayrıntı için git geçmişi ve önceki notlar).
- #176 (25 Aralık denetim 1): sorgu sayacı satırı yalnız tamamlanamayan sorgu varsa görünür, panel düğmesi küçük çip; dolu profilde Sana uygun boş durum metni + "Tüm ilanlara bak"; aktif öğrenci algısı daraltıldı (iş deneyimi "devam ediyor" sayılmaz). Test eklendi.
- #177: Tümü sekmesi Sana uygun'daki ek ilanları da kapsar; huni satırı yalnız liste 10'dan kısaysa görünür.
- #178 (KÖK NEDEN, 67/14/1 hep aynı): `CareerSearchEngine` adaptör sonucunu ve sorgu sonucunu 30 dk önbelleğe alıyordu; bir kaynak (SBB vb.) geçici hata verse bile bozuk sonuç saklanıyor, her yenileme aynı sonucu dönüyordu. Artık `isCleanHealth` false ise önbelleğe alınmaz. Devre kesici güvenlik/oturum engeli bekleme süresi 15 → 5 dk. Test: `degradedSourceHealthIsNotCached`.

## Denetim bulguları (kod okuma, telefonda doğrulanmadı)
- Belge okuma: SBB `ilanDetay` bağlantıları PDF döndürür; taranmış PDF'lerde OCR yavaş, seri okunur. #175 sayacı "okunamadı"yı ayırır.
- Belge okuma zinciri yalnız Sana uygun sekmesi açıkken sürer (pil/veri için bilerek).
- Liste küçülmesi: carry sorgu değişince yalnız resmî-aktif ilanları taşır. Ekranda VPN açıktı; gov.tr kaynakları VPN'de engellenmiş olabilir. Önbellek hatası #178'de giderildi; VPN etkisi doğrulanmadı.
- Ayrıntıda "Kadro: Belgede bulunamadı" ve "(AI)" eki küçük tutarsızlıklar; ele alınmadı.
- Eski açık PR'lar #31, #106, #107 dokunulmadı (Cem kararı).

## Telefon doğrulaması
- Son görüntü 25 Aralık 03:22 (#176 APK). #177 ve #178 telefonda DENENMEDİ.

## Bilinen sınırlar / dikkat
- Düzey profilden gelir (`career_profile_education`, `career_associate_graduated`, CV); "ön lisans mezunu" işaretliyse ön lisans ilanları açık kalır (kontrol edilmedi).
- CV'de KPSS puanı yok; puanlı ilanlar "Kısmen uygun".
- ilan.gov.tr (JS SPA) okunamıyor; Kariyer Kapısı e-Devlet ister.

## Sıradaki
- Cem yeni APK'da VPN kapalı yeniden tarar; Sana uygun + Tümü + Kaynak Kontrol Paneli görüntüsü atar.
- Genişletilmiş "Hedef, araçlar ve özet" paneli hâlâ kalabalık; sadeleştirme.
- Olası: kadro satırı başlıktan türetme, (AI) ekini sadeleştirme, sabit alt başvur düğmesi, #133 devamı, başarısız kaynakta önceki iyi ilanları taşıma.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-25 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
