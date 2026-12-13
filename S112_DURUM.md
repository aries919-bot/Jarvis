# S112: PR #124-#128, #134-#138 birleşti

Kod dalı: is/nitelik-yas-iptal (son birleşme ec81fa3)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): Genel ve özel şartlar kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklı.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): ilan sınıflandırma özette "Sınıf" satırı.
- #128 (33901fa): "1lisans" bitişik yazımı Lisans sayılır.
- #134 (4f78031): Takip kartlarında "Şartlar ve ayrıntılar" düğmesi (#131).
- #135 (06e332d): İlan kartında "Başvuru: ..." satırı (#129 1. adım).
- #136 (03a0c1d): Üst sekmeler İlanlar / Takip / KPSS / CV'im / Diğer (#133 1. adım).
- #137 (a23c52f): Takip kartından iki ilan karşılaştırma, özel şartlarla (#132).
- #138 (ec81fa3): Kategori çipleri 10'dan 5'e: Tümü, KPSS'li Kamu, KPSS'siz Kamu, Özel Sektör, Diğer (#129, #133 2. adım).
Hepsinde derleme 2 kez yeşil. #134-#138 telefonda denenmedi. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.

Telefon denemesi (13 Aralık 03:45, APK 72d1e24): #124-#127 doğru çalıştı.

## DÜZELTME
13 Aralık 03:53'teki ekran görüntüleri KadromuBul uygulamasından, ÖRNEK. Issue #132 metnindeki "başlık üst üste biniyor" KadromuBul hatası, Aries ile ilgisiz.

## Telefonda bak (yeni APK, açıklamada ec81fa3)
1. Üst sekmeler: İlanlar, Takip, KPSS, CV'im, Diğer (Aramalarım, Süresi Dolan).
2. Kategori çipleri Tümü / KPSS'li Kamu / KPSS'siz Kamu / Özel Sektör / Diğer.
3. İlan kartında "Başvuru: ..." satırı.
4. Takip kartında "Şartlar ve ayrıntılar".
5. İki Takip kartında ⋯ > Karşılaştırmaya ekle; ikincisinde karşılaştırma sayfası.

## #130 araştırması (13 Aralık 18:40)
- Haber: Sağlık Bakanlığı 38 bin hekim dışı personel alımı (sürekli işçi + KPSS ile). Haberlere göre 7-28 Kasım/Aralık itibarıyla resmî ilan, kılavuz ve İŞKUR sürekli işçi ilanı YAYIMLANMADI; ilan 31 Aralık 2026'ya kadar planlı; KPSS-2026/2 tercih 17-24 Aralık. KPSS'siz kadro sayısı belli değil. Yani uygulamada gösterilecek resmî ilan henüz yok; uydurma ilan konmaz.
- Uygulamada Sağlık Bakanlığı kaynağı zaten izleniyor (CareerMonitor, saglik.gov.tr). İŞKUR sürekli işçi ilanı kaynağı ve Worker değişikliği gerekirse canlı deploy ister (jarvis-cloud main birleşmesi otomatik deploy eder; AGENTS.md bulutlara yasak).
- Öneri (Cem kararı): "Beklenen alım" duyuru kartı: kaynak haberlerden elle/küratörlü eklenir, "resmî ilan yok, takip et" etiketli, ilan yayımlanınca Bana Uygun bildirimi. Önce yalnız uygulama içi, Worker'a dokunmadan yapılabilir.

## Kalan
- #130: yukarıdaki öneri onaylanırsa uygulama içi "Beklenen alım" kartı.
- Telefon denemesinden çıkacak düzeltmeler.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
