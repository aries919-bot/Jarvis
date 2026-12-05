# HARITA eki: S21-S38 (5 Aralık 2026)

Not: harita.sh bu oturumda çalıştırılamadı (kabuk yok); docs/HARITA.md (190 KB) yeniden üretilmedi. Bu ek, el ile yazıldı. Repo ile çelişirse repo doğrudur. Dal: is/nitelik-yas-iptal (son kod commit'i 88eafc4).

## CV modülü (app/src/main/java/com/cem/jarvis/)
Bu oturumda dosyalar okunarak doğrulandı:
- CareerCvSections.kt (2,9 KB): CV düz metnini 9 bölüme ayırır (split) ve geri birleştirir (join). Bölüm: Ad soyad ve iletişim, Profil özeti, Eğitim, İş/staj, Beceriler, Sertifika/belge/ehliyet, Projeler, KPSS, İş hedefi. Başlık takma adları tanınır; tanınmayan satır bulunduğu bölümde kalır. isFilled: [yer tutucu] ve etiket dışında yazı varsa bölüm dolu.
- CareerCvDocument.kt (2,4 KB): CV'yi önizleme ve PDF için Block(TITLE/HEADING/BODY) listesine çevirir; doldurulmamış [yer tutucu] çıkmaz. wrap: kelime kaydırma, sığmayan tek kelime harflerden bölünür.
- CareerCvPdf.kt (2,6 KB): A4 PDF'i yalnız cihazda üretir (PdfDocument). S37: başlık için sayfa sonunda en az 60 pt yer şartı.
- CareerCvAi.kt (3,0 KB): Boş bölümlere satır dağıtmak için AI istemi. AI yalnız "satır=bölüm" numarası döndürür, metin yazmaz. Ad, iletişim, adres, e-posta, telefon, bağlantı içeren satırlar ve adın geçtiği satırlar gönderilmez. apply: yalnız ayrılmamış satırlar veya boş bölüme gidecek satırlar taşınır, metin değişmez.
- Testler: CareerCvSectionsTest, CareerCvDocumentTest, CareerCvAiTest, CareerPdfPagesTest.

Yalnız dosya adı ve boyutu görüldü, içerik bu oturumda okunmadı: CareerPdfPages.kt (1,1 KB), CareerCancelNotice.kt (0,5 KB), CareerRefreshCarry.kt (0,5 KB), CareerFirstSeenStore.kt (2,5 KB), CareerSourceGaps.kt (0,8 KB), CareerTitleQuota.kt (1,4 KB).

## Dış bağlantılar
- ExternalLinks.kt (2,5 KB): tüm dış https adresleri UrlSafety'den geçer. SBB ilanDetay adresi ana girişe çevrilir (Referer olmadan sahte 404). S38: kariyerkapisi.gov.tr, kariyerkapisi.cbiko.gov.tr, isealimkariyerkapisi.cbiko.gov.tr, turkiye.gov.tr, esube.iskur.gov.tr için "e-Devlet ile giriş gerekir" notu (needsEDevletLogin). Test: ExternalLinksTest.
- Güncel başvuru adresi (Kasım 2026 haberleri): https://kariyerkapisi.gov.tr/isealim.

## Uygunluk motoru
- CareerExpandedEligibility.kt (36,5 KB): 9 kriter (eğitim, KPSS, sertifika, yaş, ikamet, cinsiyet, boy/kilo, askerlik, nitelik kodları). MAX_SCAN_CHARS = 20_000 (belgenin sonu taranmaz). Sonuç önbelleği: 96 kayıt, anahtar ilan + profil + yıl. Profil varsayılanları: kpssYear = 2024, educationLevel = ön lisans (kullanıcı girmediyse sessizce kullanılır).

## Büyük dosya uyarısı
- CareerActivity.kt 405 KB, CareerMonitor.kt 173 KB, MainActivity.kt 114 KB. API ile tamamı yazılmadan düzenlenemez; kabuklu oturumda grep -n ile aralık okuyup yama yapın.

## Önceki oturum raporlarından (bu oturumda doğrulanmadı)
S29-S36 CareerActivity/MainActivity tarafında: CV bölümleri açılır-kapanır, Önizle ve PDF indir, sohbet alanı, kısa ilan kartı, sabit alt çubuk, Kaynak Kontrol listesi, genel bilgi sorularının web aramasına gitmemesi. Ayrıntı: gorevler/s29_kayit.md ... s36_kayit.md.

## CI
- Bkz. gorevler/derleme_bulgusu.md: test ve lint adımları continue-on-error, tetikleyiciler.
