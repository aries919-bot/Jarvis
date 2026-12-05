# Yeni istekler (6 Aralık 2026, Cem): özel sektör, çalışan tuşlar, uygunluk, İŞKUR, başvuru yönlendirmesi

Durum: YALNIZ NOT. Kod değişmedi, "başla" bekleniyor. Aşağıda "Cem söyledi" = kullanıcının sözleri; "Kod" = bu oturumda okunan kodla doğrulanan; "Öneri" = Claude'un planı, onaylanmadı.

## ÖS-1. Özel sektör ve büyük şirketler
- Cem söyledi: Şirket/kurum takibi çalışmıyor gibi; tuşlara basınca çoğu işe yaramıyor. KPSS dışı iş alımları da olmalı. Kurum/şirket sayfasına bakılıp ilan var mı yok mu kontrol edilmeli.
- Kod (CareerEmployerResearcher.kt, okundu): Bu sınıf verilen tek bir ilan sayfasını inceler (başlık, JSON-LD hiringOrganization, görünen metin, web araştırması). Şirket kariyer sayfalarını düzenli tarayan, "ilan var/yok" diyen bir parça BU DOSYADA YOK. Katalogda (CareerSourceCatalog, CareerMonitor.kt 173 KB) hangi şirketlerin olduğu okunmadı: bilinmiyor.
- Kod, KURAL ÇATIŞMASI: readPage Chrome/Mobile taklidi User-Agent gönderiyor; AGENTS.md "tarayıcı taklidi yok" der. Ayrıca robots.txt kontrolü bu dosyada görülmedi. Yeni şirket taraması yapılmadan önce düzeltilmeli.
- Öneri: (a) Önce hangi şirket tuşlarının çalışmadığını tek tek listele (Cem hangi tuşları denedi: ekran görüntüsü/ad); (b) kurum listesi: ad, kısa ad, kariyer sayfası adresi, tür (kamu / özel); (c) her kurum için robots.txt'e uyan düz HTTPS GET, sayfada JobPosting JSON-LD veya ilan başlığı sayısı aranır; giriş, CAPTCHA, yalnız JavaScript ile dolan sayfa → "takip edilemiyor" yazılır, aşılmaz, sayfaya yönlendirilir; (d) sonuç "X ilan bulundu / bulunamadı / takip edilemiyor" + son kontrol saati; (e) bütçe 0 TL, ücretli servis yok, arama kotası görev başına ~20.

## ÖS-2. KPSS / KPSS'siz ve diğer tuşlar
- Cem söyledi: Tuşların gerçekten çalışıp doğru sonuç verdiği kontrol edilsin.
- Kod: Hedef modları Profilime göre, Memur adayı (KPSS), Engelli memur adayı (EKPSS), Akademik (CareerTargetMode, tercih anahtarı career_target_mode_v1; devir notu K7). "KPSS'siz" adında ayrı mod bu oturumda görülmedi: bilinmiyor.
- Öneri: Her tuş için kabul ölçütü yazılır (örn. KPSS'siz: başlık/metinde "KPSS şartı aranmaz" veya kura alımı olanlar; CareerExpandedEligibility.kpssExempt bunu zaten okuyor). Sonra kabuklu oturumda süzgeç fonksiyonları birim testle sınanır; telefonda her tuşa basılan sonuç sayısı beklenenle karşılaştırılır.

## ÖS-3. "Sana uygun ilanlar" bölümü
- Cem söyledi: Uygunluk çok önemli; uygun ilanlar seçilip özel bir yerde gösterilsin; menüde de olabilir.
- Kod: CareerExpandedEligibility.evaluate (9 kriter, yüzde, verdict) ve orderLowMatchLast/rankScore var. Engel şart varken yüzde gösterilmez.
- Öneri: Ana ekranda katlı "Sana uygun" kartı + menüde aynı liste. Yalnız verdict Uygun veya Kısmen Uygun olanlar, yüzdeye göre sıralı; Engel Şart ve Şart Okunamadı gelmez. Profil eksikse (doğum yılı, KPSS yılı vb.) "profilini tamamla" notu. Dikkat: 20.000 karakter sınırı ve kadro karışması sorunu (devir6_tarama.md) bu listenin güvenilirliğini sınırlar.

## ÖS-4. İŞKUR kamu ilanları ve kamu ilan alt siteleri
- Cem söyledi: İŞKUR'dan gelen kamu ilanları nasıl görülür; kamu ilanları veren 6-7 alt site vardı, oradan gerçekten bilgi alınıyor mu?
- Kayıtlı bilgi (devir notu K10, 24 Kasım denemesi): iskur.gov.tr/duyurular sitemap ile 159 sayfa çaldı; esube.iskur.gov.tr AcikIsIlanAra 0 ilan verdi; resmigazete.gov.tr 0 ilan; csb.gov.tr ve osym.gov.tr satırı devir notunda kesik. Yerel Yönetimler Portalı ve Kariyer Kapısı katalogda bulunmadı. Kaynak Kontrol ekranı (S35) tarama raporunda olmayan kaynakları listeler.
- Hangi 6-7 alt site olduğu bu oturumda DOĞRULANMADI (Cem'in hatırladığı bir liste; adı/adresi gerekir).
- Öneri: Kaynak Kontrol ekranı + docs/KAYNAKLAR.md: her kaynak için son başarılı çekim, ilan sayısı, hata. Kabuklu oturumda her kaynak robots.txt'e uyarak curl ile denenir. Girişli kaynaklar çekilmez, yalnız yönlendirilir.

## ÖS-5. Başvuru yönlendirmesi (ilanın başvuru yolu neyse oraya)
- Cem söyledi: "Başvuru"ya basınca ilan e-Devlet diyorsa e-Devlet'e, İŞKUR diyorsa İŞKUR'a yönlendirsin.
- Kod: S38 ile yalnız e-Devlet notu eklendi (ExternalLinks.kt); düğme hedefini ilana göre seçen kod yok (düğme CareerActivity.kt içinde, okunmadı). Adres kaydı: kariyerkapisi.gov.tr/isealim web araştırmasıyla doğrulandı; iskur.gov.tr doğrulanmadı.
- Öneri: Başvuru yolu ilan metninden KANITLA çıkarılır (tahmin yok): "e-Devlet"/"Kariyer Kapısı" geçiyorsa kariyerkapisi.gov.tr/isealim; "İŞKUR" geçiyorsa iskur.gov.tr; kurumun kendi adresi geçiyorsa o adres; hiçbiri yoksa Resmî ilan sayfası. Düğme üzerinde nereye gideceği kısa yazılır ("e-Devlet ile başvur", "İŞKUR'a git"). Saf Kotlin fonksiyon + birim test; sonra CareerActivity'ye bağlanır.

## Sıra önerisi (kabuklu oturum)
1. Derleme + test sıfırlama (continue-on-error bulgusu).
2. ÖS-5 (küçük, saf fonksiyon).
3. ÖS-2 tuş denetimi + ÖS-3 "Sana uygun".
4. ÖS-4 kaynak denemesi + KAYNAKLAR.md.
5. ÖS-1 şirket sayfası takibi (User-Agent ve robots.txt düzeltmesinden sonra).
