# S112: PR #124-#128, #134-#139 birleşti, issue #129-#133 ele alındı

Kod dalı: is/nitelik-yas-iptal (son birleşme 5fbd967)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): Genel ve özel şartlar kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklı.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): ilan sınıflandırma özette "Sınıf" satırı.
- #128 (33901fa): "1lisans" bitişik yazımı Lisans sayılır.
- #134 (4f78031): Takip kartlarında "Şartlar ve ayrıntılar" düğmesi (#131).
- #135 (06e332d): İlan kartında "Başvuru: ..." satırı (#129).
- #136 (03a0c1d): Üst sekmeler İlanlar / Takip / KPSS / CV'im / Diğer (#133).
- #137 (a23c52f): Takip kartından iki ilan karşılaştırma, özel şartlarla (#132).
- #138 (ec81fa3): Kategori çipleri 5'e: Tümü, KPSS'li Kamu, KPSS'siz Kamu, Özel Sektör, Diğer (#129, #133).
- #139 (5fbd967): "Beklenen alım" kartı: İlanlar ekranının üstünde, resmî ilanı çıkmamış alımlar için etiketli kart (CareerExpectedHires.kt). İlk kayıt: Sağlık Bakanlığı ~38 bin hekim dışı personel (resmî ilan 7 Aralık itibarıyla yok, 31 Aralık'a kadar planlı). 31 Ocak 2027'de kendiliğinden kalkar (#130).
Hepsinde derleme 2 kez yeşil. #134-#139 telefonda denenmedi. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok. Worker (jarvis-cloud) hiç değişmedi, canlı deploy yok.

Telefon denemesi (13 Aralık 03:45, APK 72d1e24): #124-#127 doğru çalıştı.

## DÜZELTME
13 Aralık 03:53'teki ekran görüntüleri KadromuBul uygulamasından, ÖRNEK. Issue #132 metnindeki "başlık üst üste biniyor" KadromuBul hatası, Aries ile ilgisiz.

## Telefonda bak (yeni APK, açıklamada 5fbd967)
1. Üst sekmeler: İlanlar, Takip, KPSS, CV'im, Diğer (Aramalarım, Süresi Dolan).
2. Kategori çipleri Tümü / KPSS'li Kamu / KPSS'siz Kamu / Özel Sektör / Diğer; Diğer'den seçim çalışıyor.
3. İlan kartında "Başvuru: ..." satırı.
4. Takip kartında "Şartlar ve ayrıntılar".
5. İki Takip kartında ⋯ > Karşılaştırmaya ekle; ikincisinde karşılaştırma sayfası.
6. İlanlar ekranının üstünde "BEKLENEN ALIM" kartı; Haberi aç ve Resmî site düğmeleri.

## Kalan (hepsi isteğe bağlı)
- Beklenen alım kartına yeni kayıt: CareerExpectedHires.all listesine eklenir. Sağlık Bakanlığı resmî ilanı çıkınca kartı kaldırıp gerçek ilanı göster (otomatik değil; ilan çıkınca bildirim bağlama ayrı iş).
- Beklenen alım için "ilan yayımlandı" bildirimi (Bana Uygun) bağlanmadı.
- Özel sektör ilanlarının tamamen ayrı sayfada gösterilmesi yapılmadı; şimdilik ana çipte "Özel Sektör".
- Telefon denemesinden çıkacak düzeltmeler.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
