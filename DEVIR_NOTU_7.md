# DEVİR NOTU 7 (6 Aralık 2026): Aries Kariyer, S16-S39 özeti, açık işler, yeni istekler

Bu not DEVIR_NOTU_6'nın devamıdır. Herkese açık depoda durur: ad, telefon, e-posta, CV metni, puan, anahtar, token YAZILMAZ. Kullanıcıya "Cem" denir.

Okuma sırası (yeni oturum): (1) Cem'in son talimatı (2) bu not (3) gorevler/devam_s36.md (kısa özet) (4) gorevler/yeni_istekler_6_aralik.md (5) DEVIR_NOTU_4 kuralları (6) AGENTS.md.
Güven düzeyi: Her maddede "DOĞRULANDI" (bu oturumda koddan/araçtan görüldü), "ÖNCEKİ OTURUM RAPORU" (kayıtlarda yazıyor, bu oturumda görülmedi), "CEM SÖYLEDİ" (telefonda denedi/istedi) veya "BİLİNMİYOR" yazılır. Uydurma yok.

---

## 1. Kurallar (özet, çiğnenmez)

1. Proje: ARIES (Jarvis), Android sesli asistan, paket com.cem.jarvis, Kotlin + Compose, Xiaomi Mi 11T. Repo aries919-bot/Jarvis (herkese açık). Bütçe 0 TL: ücretli API/servis yok.
2. Kod dalı: is/nitelik-yas-iptal. Kayıt dalı: durum (görev kayıtları, devir notları, HARITA, docs). main ile birleştirme YOK. git add -A yok. --force (ve --force-with-lease) YOK. main'e doğrudan yazılmaz. Başka dallara (özellikle workflow'un push listesindeki dallara) derleme tetiklemek için push yapılmaz.
3. Ai.kt, docs/ (kod dalında), anahtarlar, Worker adresi değişmez. Gizli değer sohbete, koda, loga, commit'e girmez.
4. AGENTS.md bağlayıcı kuralları: yayın ve son başvuru tarihi TAHMİN edilmez, kanıt yoksa null; robots.txt'e uyulur; giriş veya CAPTCHA aşılmaz; tarayıcı taklidi (User-Agent) yok; CV, KPSS, e-Devlet verisi kodda, logda, yapay zekâ isteminde ve dış kontrol yüklerinde yer almaz; film/oynatıcı ve tema modüllerine (ThemeSystem.kt) dokunulmaz; denetle.py çalıştırılmaz (Groq'a diff gönderiyor); CI sonucu uydurulmaz.
5. Test edilmemiş şey test edilmiş gibi sunulmaz: "derlendi", "birim testi geçti", "telefonda denenmedi" ayrı yazılır. Derleme yalnız GitHub Actions'ta (Termux'ta derleme yok).
6. Çalışma tarzı: kısa cevap, küçük planlı adımlar, az token, her işten sonra durum dalına kayıt (gorevler/sNN_kayit.md), başlangıçta durum dalı kontrolü, yalnız ilgili koda bak. Cem uzun süre yokken "durma, yap" dedi ve genel izin verdi; bu izin kural 2-4'ü genişletmez.
7. Kullanılan skill'ler: aries-jarvis (proje rehberi; içindeki dal adı eski, kayıtlardaki is/nitelik-yas-iptal esas), writing-plans. Skill'deki "başla demeden başlama" kuralı Cem'in genel iznine rağmen yeni büyük özellikte planı yazıp onay almayı gerektirir.

---

## 2. Dal ve commit durumu

Kod dalı is/nitelik-yas-iptal, sırayla (kısa SHA):
- 52087cb: S20 (önceki APK; ölçüm yazısı vardı)
- d9d9c00: S23 ölçüm yazısı kaldırıldı
- e7a23d7: S24 kişisel CV metinleri koddan çıkarıldı
- f10c624: S25 kadro sayısı başlıktan
- 73e5545: S26 bölümlü CV formu
- 27337b3: S27 CV PDF yükleme
- 58276e0: S28 (derleme yeşil)
- bad541b: S36 (S29-S36 toplu; derleme 47563669479 yeşil)
- 00ad42f: S37 CV PDF başlığı sayfa sonunda tek kalmaz
- f534ac7: S38 e-Devlet notu (ExternalLinks.kt)
- 88eafc4: S38 ExternalLinksTest.kt
- 239f12a, 689d5d2: S39 CareerApplyRoute.kt + CareerApplyRouteTest.kt (son commit 689d5d2)

Derleme kayıtları (ÖNCEKİ OTURUM RAPORU): 47531436496, 47528351203, 47528017874 (S16-S20 dönemi, yeşil); 47545791250 (S21-S24, e7a23d7, yeşil); 47548600903 (S25, yeşil); 47563669479 (S29-S36, bad541b, yeşil). APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk (her workflow_dispatch koşusunda yeniden yayınlanır, önceki silinir).

ÖNEMLİ: S37, S38, S39 push edildi ama DERLENMEDİ ve telefonda DENENMEDİ.

---

## 3. Tamamlanan işler (S16-S36), kanıt düzeyiyle

ÖNCEKİ OTURUM RAPORU + CEM SÖYLEDİ (telefonda denendi, beğenildi):
- S16-S20: açılış yaklaşık 0,5 sn, sayfalama ve araçlar menüsü çalışıyor.
- S21 sayfa yazısı hizası, S22 kadro sayısı (rozete göre), S23 geçici ölçüm yazısı kaldırıldı: Cem telefonda doğruladı (ölçüm yazısı yok, "Sayfa 1/4" hizalı; kadro sayısı o an bulunamadı).
- S24: CareerActivity.kt içindeki kişisel eğitim/CV metinleri çıkarıldı. UYARI: eski commit'lerde ve muhtemelen yamalar/ dosyalarında bu metinler hâlâ görünebilir; geçmiş temizliği --force gerektirir, yapılmadı. Telefonda kayıtlı CV değişmedi.
- S25: kartta kadro boş ise başlıktaki sayı yazılır ("20 uzman yardımcısı" -> 20; "7 engelli ve 6 eski hükümlü" -> 13). CareerTitleQuota.kt (DOĞRULANDI, okundu).
- S26: CV bölüm bölüm (CareerCvSections.kt, DOĞRULANDI).
- S27: CV PDF yükleme (telefonda okunur; buluta gitmez).
- S28: AI ile bölümlere yerleştirme (CareerCvAi.kt, DOĞRULANDI): AI yalnız "satır=bölüm" numarası döndürür; ad, telefon, e-posta, adres, bağlantı satırları ve adın geçtiği satırlar gönderilmez. KARAR (Cem onayıyla, durum dalına yazıldı): CV ekranındaki "yalnızca sen onay verdiğinde gönderilir" ilkesine göre ilerlendi; AGENTS.md'nin "CV yapay zekâ istemine girmez" kuralıyla çelişir. Kalan metinde okul, iş yeri gibi bilgiler yine gider. Kullanılan servis mevcut ücretsiz servis olmalı.
- S29-S36 (CEM SÖYLEDİ: "Hepsi güzel beğendim"): CV bölümleri açılır-kapanır (✓/Eksik, sayaç), Önizle ve PDF indir (S30), sohbet alanı (dalga şeridi boşta gizli, tam genişlik, S31), kısa ilan kartı dokununca açılır (S32), genel bilgi soruları web aramasına gitmez ("Osmanlıyı anlat", S33), sabit alt çubuk (S34), Kaynak Kontrol listesi (tarama raporunda olmayan kaynaklar, S35), "Tamamlaman gereken bilgiler" paneli kaldırıldı. Ayrı kod incelemesi (okuyarak) derleme hatası bulmadı. Kararlar: genel bilgi cevapları kaynaksız ve hatalı olabilir, güncel bilgi yine aranır.

DOĞRULANDI (bu oturumda):
- Madde 11 (SBB beyaz ekran) TAMAM: SbbWebActivity.kt dizinde yok, AndroidManifest.xml'de kaydı yok, ExternalLinks.kt SBB ilanDetay adresini ana girişe (https://kamuilan.sbb.gov.tr/) çevirir (Referer olmadan sahte 404).

---

## 4. Bu oturumun işleri (S37-S39), hepsi derlenmedi

S37 (00ad42f), CareerCvPdf.kt: bölüm başlığı için sayfa sonunda en az 60 pt yer şartı (HEADING_MIN_ROOM); yoksa başlık yeni sayfaya geçer. Telefonda denenecek: uzun CV PDF'inde başlık sayfa sonunda tek kalmıyor mu, Türkçe harfler.

S38 (f534ac7, 88eafc4), ExternalLinks.kt: kariyerkapisi.gov.tr, kariyerkapisi.cbiko.gov.tr, isealimkariyerkapisi.cbiko.gov.tr, turkiye.gov.tr, esube.iskur.gov.tr (ve alt alanları) açılırken "Başvuru için e-Devlet ile giriş gerekir." notu (needsEDevletLogin). Giriş aşılmaz, dış tarayıcıda açılır. ExternalLinksTest: benzer alan adları (evilturkiye.gov.tr, turkiye.gov.tr.example.com) not almaz. Adres doğrulaması (web araması, Kasım 2026 haberleri): https://kariyerkapisi.gov.tr/isealim güncel başvuru adresi, e-Devlet girişi gerekir; eski adres isealimkariyerkapisi.cbiko.gov.tr eski haberlerde geçer. iskur.gov.tr bu oturumda ayrıca açılmadı (24 Kasım denemesinde iskur.gov.tr/duyurular çalıştı).

S39 (689d5d2), CareerApplyRoute.kt + CareerApplyRouteTest.kt (ÖS-5'in ilk parçası): from(ilanMetni, resmîAdres) -> Route(kind, url, label). e-Devlet/Kariyer Kapısı geçiyorsa https://kariyerkapisi.gov.tr/isealim ("e-Devlet ile başvur"); İŞKUR geçiyorsa https://iskur.gov.tr/ ("İŞKUR'a git"); ikisi birden ya da hiçbiri yoksa resmî ilan adresi ("Resmî ilanı aç"). Resmî adres aynı sitedeyse korunur. "ile devlet" gibi sözcük sonları e-Devlet sayılmaz (\be ile başlar). DÜĞMEYE BAĞLANMADI: "Başvur" düğmesi CareerActivity.kt içinde; kabuklu oturumda onClick bulunup CareerApplyRoute.from(başlık + özet + belge metni, resmî adres) çağrılacak, url null ise düğme gizlenecek, açma ExternalLinks.openExternalHttpsUrl ile (e-Devlet notu orada).

Durum dalına yazılanlar: s37_kayit.md, s38_kayit.md, s39_kayit.md, derleme_bulgusu.md, devir6_tarama.md, yeni_istekler_6_aralik.md, devam_s36.md (güncel kısa özet), docs/HARITA_EK_S21_S38.md.

---

## 5. CI bulgusu (önemli)

.github/workflows/android.yml (DOĞRULANDI, okundu):
- "Birim testleri" (gradle testDebugUnitTest) ve "Android Lint kontrolu" adımlarında continue-on-error: true var. Test veya lint kırılsa da koşu YEŞİL görünür. Loglardaki "X Process completed with exit code 1" satırı büyük olasılıkla bundan; hangi adımın kırdığı BİLİNMİYOR.
- Tetikleyiciler: workflow_dispatch; pull_request yalnız taban kariyer-modulu; push yalnız listedeki dallar (is/nitelik-yas-iptal YOK). Yani bu dala push derleme başlatmaz.
- Taslak PR yoluyla derleme sonucu okuma denendi: create_pull_request aracı onay formu açtı, Cem göndermedi, PR açılmadı. Başka dallara push yapılmadı.
- Yapılacak: gh run view <id> --repo aries919-bot/Jarvis --log | grep -E "FAILED|tests completed|What went wrong" | head -30; kırık test/lint düzelince continue-on-error kaldırılmalı (CI sonucu uydurulmaz).
- Uyarılar: Node.js 20 deprecation, setup-java v4 deprecation (actions v5'e geçiş).
- indirme-linki işi yalnız workflow_dispatch'te APK'yı test-apk prerelease'ine yayınlar.

---

## 6. Açık işler (öncelik sırasıyla, kabuklu oturum)

0. Derleme: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal ; gh run watch <id> --exit-status ; ExternalLinksTest ve CareerApplyRouteTest sonuçlarını log'dan oku.
1. CI testlerini görünür yap (bölüm 5).
2. ÖS-5'i düğmeye bağla (bölüm 4, S39).
3. Yarım CV.pdf: PDF yazımı hata verirse yarım dosya kalabilir (çağıran kod CareerActivity.kt içinde). Çözüm: önce geçici dosyaya yaz, başarıyla bitince yeniden adlandır.
4. Kadro bazında uygunluk + 20.000 karakter sınırları: CareerExpandedEligibility.MAX_SCAN_CHARS = 20_000 ve CareerDashboardEngine.MAX_EXTRACT_CHARS = 20.000 (CareerDashboardComponents.kt). SAKIN yalnız sayıyı büyütme: çok kadrolu belgede başka kadronun şartı (yaş, cinsiyet, ikamet) karışıp yanlış "Engel Şart Var" üretir. Doğrusu: belgeyi kadro bölümlerine ayır, her kadro için ayrı değerlendir (devir notu 6, S12 eski plan). Görev yeri tek il sorunu aynı işle ilgili.
5. ExtendedCandidateProfile varsayılanları: kpssYear = 2024, educationLevel = ön lisans (kullanıcı girmediyse sessizce kullanılır; 2027'de "geçerlilik aşıldı" çıkar). Devir notu 6 madde 8: varsayılanlar boş başlamalı ve açıkça sorulmalı. Mevcut testler (CareerEligibilityRulesTest vb.) etkilenebilir; testle birlikte yap.
6. Klavye (K11, madde 13): AndroidManifest.xml'de adjustResize yalnız MainActivity'de; CareerActivity için tanım yok. Önceki oturum "koddan doğrulandı" demişti, telefon testi kaydı yok. Telefonda 10 ardışık mesaj klavye kapanmadan yazılıyor mu denenmeli.
7. docs/KAYNAKLAR.md: her kaynak robots.txt'e uyarak curl ile denenir (SBB için Referer; kullanıcı-aracı taklidi yok), sonuç yazılır. Yerel Yönetimler Portalı ve Kariyer Kapısı katalogda yok; "takip edilmiyor" yazılır, girişli kaynaklar çekilmez, yalnız yönlendirilir.
8. Taranmış (resim) PDF / OCR telefon testi (S11, R4): CareerPdfOcrEngine.kt ve CareerPdfPages.kt var (MAX_OCR_PAGES = 30, sayfa başına 60 karakterden az yazı -> OCR). Cem uygun PDF seçince.
9. Küçük bulgular: kısa ilan ayrıntısı pinFooter sonrası %82 sınırını aşabilir; CareerSourceGaps.kt içinde giriş isteyen site listesi ExternalLinks.needsEDevletLogin ile ikinci kopya (esube.iskur.gov.tr yalnız ExternalLinks'te; birleştirme CareerSourceGapsTest'i etkileyebilir).
10. Telefonda doğrulanmamış devir notu 6 maddeleri: 3 (ayrıntı titremesi), 4-5 (gün şeridi geçmiş günler, "Dün" başlığı), 6 (çip tekrarları), 7 (İptal rozeti ekranı), 12 (PDF'e gitmek şart değil). Ayrıntı: gorevler/devir6_tarama.md.
11. Depo gizliliği: eski commit'lerde kişisel CV metni olabilir (S24 uyarısı); ekran görüntüleri telefon ve e-posta gösterebilir, başka yerde paylaşırken kapatılmalı.

---

## 7. Cem'in yeni istekleri (6 Aralık), ayrıntı gorevler/yeni_istekler_6_aralik.md

- ÖS-1 Özel sektör ve büyük şirketler: kurum/şirket sayfalarına bakıp "ilan var / yok / takip edilemiyor" demek; KPSS dışı alımlar. Cem şirket tuşlarının çoğunun işe yaramadığını söyledi. DOĞRULANDI: CareerEmployerResearcher.kt yalnız verilen tek ilan sayfasını inceler (başlık, JSON-LD hiringOrganization, görünen metin, web araması); şirket kariyer sayfalarını düzenli tarayan kod bu dosyada YOK. Katalog (CareerSourceCatalog, CareerMonitor.kt 173 KB) okunmadı. KURAL ÇATIŞMASI: readPage Chrome taklidi User-Agent gönderiyor (AGENTS.md yasak); robots.txt kontrolü görülmedi. Yeni tarama öncesi düzeltilmeli. Öneri: kurum listesi (ad, kariyer adresi, tür), robots.txt'e uyan düz HTTPS GET, JobPosting JSON-LD veya ilan başlığı sayısı; giriş/CAPTCHA/yalnız JavaScript sayfa -> "takip edilemiyor" + yönlendirme; sonuç + son kontrol saati; ~20 arama/görev.
- ÖS-2 KPSS / KPSS'siz ve diğer tuşların doğru çalışması: hedef modları Profilime göre, Memur adayı (KPSS), Engelli memur adayı (EKPSS), Akademik (career_target_mode_v1). "KPSS'siz" adında ayrı mod görülmedi (BİLİNMİYOR); CareerExpandedEligibility.kpssExempt "KPSS şartı aranmaz" ifadelerini okur. Her tuş için kabuk ve telefon testiyle kabul ölçütü yazılacak.
- ÖS-3 "Sana uygun ilanlar": ana ekranda katlı kart + menüde aynı liste; yalnız Uygun ve Kısmen Uygun, yüzdeye göre; Engel Şart Var ve Şart Okunamadı gelmez; profil eksikse "profilini tamamla" notu. Güvenilirlik 4. açık işe (20.000 sınırı, kadro karışması) bağlı.
- ÖS-4 İŞKUR ve kamu ilan alt siteleri (Cem 6-7 alt site hatırlıyor; adları DOĞRULANMADI, Cem'den istenecek): kayıtlı bilgi (24 Kasım denemesi): iskur.gov.tr/duyurular sitemap 159 sayfa çalıştı; esube.iskur.gov.tr AcikIsIlanAra 0 ilan; resmigazete.gov.tr 0 ilan. Kaynak Kontrol ekranı (S35) + KAYNAKLAR.md.
- ÖS-5 Başvuru yönlendirmesi: S39 ile fonksiyon hazır, düğmeye bağlanacak (bölüm 4).

Önerilen sıra: derleme ve test görünürlüğü -> ÖS-5 bağlama -> ÖS-2 tuş denetimi + ÖS-3 "Sana uygun" -> ÖS-4 kaynak denemesi + KAYNAKLAR.md -> ÖS-1 (User-Agent ve robots.txt düzeltmesinden sonra).

---

## 8. Kod haritası (özet; ayrıntı docs/HARITA_EK_S21_S38.md)

Büyük dosyalar (API ile tam yazılmadan düzenlenemez, kabukta grep -n ile aralık okunur): CareerActivity.kt 405 KB, CareerMonitor.kt 173 KB, MainActivity.kt 114 KB, CareerSearchInfrastructure.kt 76 KB, FinanceActivity.kt 72 KB, NewsEngine.kt 57 KB, CareerFeatureSheets.kt 53 KB.
CV: CareerCvSections.kt (bölüm ayırma), CareerCvDocument.kt (önizleme/PDF blokları, wrap), CareerCvPdf.kt (A4 PDF, cihazda), CareerCvAi.kt (AI dağıtım istemi), CareerPdfOcrEngine.kt, CareerPdfPages.kt, CareerPdfExporter.kt.
İlan: CareerTitleQuota.kt (başlıktan kadro sayısı), CareerCancelNotice.kt (başlıkta "iptal"), CareerRefreshCarry.kt (yenilemede eski ilan 30 gün), CareerFirstSeenStore.kt (okunmadı), CareerSourceGaps.kt, CareerListingIntelligence.kt, CareerDashboardComponents.kt (collectRichListings, buildDayBuckets, MAX_EXTRACT_CHARS).
Uygunluk: CareerExpandedEligibility.kt (9 kriter, MAX_SCAN_CHARS, 96 kayıtlık önbellek), CareerUiDomain.kt, CareerEligibility (profileFromCvAndPrefs).
Dış bağlantılar: ExternalLinks.kt, UrlSafety.kt, CareerApplyRoute.kt (yeni).
Şirket/işveren: CareerEmployerResearcher.kt (tek ilan incelemesi; User-Agent sorunu).
Mimari notu: veri SharedPreferences (career_monitor_results JSON, career_extended_profile_v1, career_cv, career_place) ve CareerListingDetailStore; CareerLocalDbHelper rolü doğrulanmadı.
Testler: app/src/test/java/com/cem/jarvis/ altında 46 dosya + ExternalLinksTest + CareerApplyRouteTest.
HARITA.md (190 KB) yeniden üretilmedi (harita.sh kabukta çalışır: sh harita.sh); iş sonunda üretilmeli.

---

## 9. Bu oturumun sınırları (neden bazı işler yapılmadı)

- Oturumda yalnız GitHub API vardı: bash ağsız (curl yok), Actions tetiklenemez, derleme/test yok, kod araması yalnız varsayılan dalı indeksler (is/nitelik-yas-iptal'da çalışmaz), get_file_contents/push_files dosyanın tamamını okur/yazar. Bu yüzden CareerActivity.kt, CareerMonitor.kt, CareerEmployerResearcher.kt gibi büyük dosyalara dokunulmadı; körlemesine tam dosya yazımı derlemeyi ve telefondaki çalışan sürümü bozabilir.
- Yapılan: S37, S38, S39, devir6_tarama, derleme_bulgusu, HARITA eki, yeni istekler notu, bu devir notu.
- Yapılmayan: ÖS-1..4 uygulaması, Başvur düğmesi bağlama, yarım CV.pdf, kadro bazlı uygunluk, varsayılan düzeltmesi, KAYNAKLAR.md, OCR testi, HARITA yenileme, kırık testi bulma.

---

## 10. Telefon test listesi (sonraki APK sonrası)

1. Uzun bir CV PDF'inde bölüm başlığı sayfa sonunda tek kalmıyor mu; Türkçe harfler düzgün mü (S37).
2. Kariyer Kapısı / e-Devlet / turkiye.gov.tr bağlantısı açılırken "e-Devlet ile giriş gerekir" notu çıkıyor mu (S38).
3. "Başvur" düğmesi ilana göre doğru yere gidiyor mu (ÖS-5 bağlanınca).
4. CV bölümleri aç/kapat, metin korunuyor, PDF yükle, AI doldur, önizle, PDF indir (S26-S30).
5. Sohbet: boş durumda dalga şeridi yok, "Osmanlıyı anlat" cevap veriyor, klavye 10 mesaj boyunca kapanmıyor.
6. İlan kartı aç/kapat, ayrıntıda sabit alt çubuk, Eti Maden gibi başlığında sayı olan kartta Kadro Sayısı dolu.
7. "Dün" ve önceki gün başlıkları, İptal rozeti, çip tekrarları.
8. Taranmış PDF ile OCR.
Sonuçlar ekran görüntüsüyle gelirse telefon, e-posta ve CV bilgileri kapatılmalı.

---

## 11. Komutlar (Termux, her komutun başında terminal adı yazılır)

- Derleme: gh workflow run "Android APK" --repo aries919-bot/Jarvis --ref is/nitelik-yas-iptal
- Son koşular: gh run list --repo aries919-bot/Jarvis --workflow=android.yml --limit 3
- İzleme: gh run watch <id> --repo aries919-bot/Jarvis --exit-status
- Kırık adım: gh run view <id> --repo aries919-bot/Jarvis --log | grep -E "FAILED|tests completed|What went wrong" | head -30
- APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk (yeşil olmadan indirme; kurduktan sonra indirilen dosyayı silmek telefonda yer açar).
- Kod değişirse iş sonunda: sh harita.sh

---

## 12. Yeni oturuma başlarken kopyalanacak istem

"Durum dalındaki DEVIR_NOTU_7.md ve gorevler/devam_s36.md'den devam et. Önce durum dalını kontrol et, sonra bölüm 6'daki sıradan en küçük işi yap, her adımdan sonra durum dalına kayıt yaz."
