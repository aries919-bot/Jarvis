# S112: PR #124-#128, #134-#143, #145-#177 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #177 birleşti, 2 kez yeşil derleme, merge fe43bd7)

- #124-#161: bkz. önceki notlar.
- #162-#175: yalın kart, sekmeler, Sana uygun havuzu, belge okuma zinciri/önceliği, öğrenim ve aktif öğrenci elemesi (ayrıntı için git geçmişi ve önceki notlar).
- #176 (25 Aralık denetim 1): sorgu sayacı satırı yalnız tamamlanamayan sorgu varsa görünür, panel düğmesi küçük çip; dolu profilde Sana uygun boş durum metni "CV'nle eşleşen açık ilan şu an yok" + "Tüm ilanlara bak"; aktif öğrenci algısı yalnız "öğrencisiyim" ya da öğrenim ifadesinden hemen sonra gelen "devam ediyor" (araya "mezun" girmemiş) — iş deneyimi "devam ediyor" sayılmaz. Test eklendi.
- #177 (25 Aralık denetim 2): Tümü sekmesi Sana uygun'daki ek ilanları da kapsar (Sana uygun ⊄ Tümü tutarsızlığı giderildi); "N kayıt okundu → …" huni satırı yalnız liste 10'dan kısaysa görünür.

## Denetim bulguları (kod okuma, telefonda doğrulanmadı)
- Kart önbellek anahtarı belge/meta/profil değişimini kapsıyor; sorun yok.
- Belge okuma: SBB `ilanDetay` bağlantıları PDF döndürür; metin yalnız `CareerPdfOcrEngine` ile `CareerLocalStore.saveListingBodyText`'e yazılır. Taranmış PDF'lerde OCR yavaş olabilir; tek tek seri okunur. "72 okunuyor" sabit kalması büyük olasılıkla bu yavaşlık/başarısızlık; #175 sayacı "okunamadı"yı ayırır.
- Belge okuma zinciri yalnız Sana uygun sekmesi açıkken sürer (pil/veri için bilerek).
- Liste 82 → 14 küçülmesi: carry (`CareerRefreshCarry.keep`) sorgu değişince yalnız resmî-aktif ilanları taşır; özel sektör ilanları düşer. Ekranda VPN açıktı; gov.tr kaynakları VPN'de başarısız olmuş olabilir (doğrulanmadı). Önce VPN kapatıp yeniden tarama önerilir.
- Ayrıntıda "Kadro: Belgede bulunamadı" ve görev yerinde "(AI)" eki küçük tutarsızlıklar; ele alınmadı.
- Eski açık PR'lar #31, #106, #107 dokunulmadı (Cem kararı).

## Telefon doğrulaması
- Son görüntü 25 Aralık 03:22 (#176 APK). #177 telefonda DENENMEDİ.

## Bilinen sınırlar / dikkat
- Düzey profilden gelir (`career_profile_education`, `career_associate_graduated`, CV); tercihte "ön lisans mezunu" işaretliyse ön lisans ilanları açık kalır (kontrol edilmedi).
- CV'de KPSS puanı yok; girilmediyse puanlı ilanlar "Kısmen uygun".
- Belge okunmamış ilan, özet değerlendirmesi ELIGIBLE/PARTIAL ise ve özet engeli yoksa Sana uygun'a girebilir.
- ilan.gov.tr (JS SPA) okunamıyor; Kariyer Kapısı e-Devlet ister.

## Sıradaki
- Cem VPN'i kapatıp yeniden tarar; Sana uygun + Tümü görüntüsü atar.
- Genişletilmiş "Hedef, araçlar ve özet" paneli hâlâ kalabalık; sadeleştirme.
- Olası: ayrıntıda kadro satırı başlıktan türetme, (AI) ekini sadeleştirme, sabit alt başvur düğmesi, #133 devamı, başarısız kaynakta önceki iyi ilanları taşıma.
- Tarım 128 kadro okuma sonucu henüz görülmedi.
- #129/#130 ölçütleri karşılandı; issue yorum/kapatma 403.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık için verildi; 22-25 Aralık'ta "hepsini yap, merge yetkisi sende" denerek yenilendi (yalnız yeşil derlemede, test dalına).
