# S112: PR #124-#128, #134-#138 birleşti

Kod dalı: is/nitelik-yas-iptal (son birleşme #138)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): Genel ve özel şartlar kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklı.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): ilan sınıflandırma özette "Sınıf" satırı.
- #128 (33901fa): "1lisans" bitişik yazımı Lisans sayılır.
- #134 (4f78031): Takip kartlarında "Şartlar ve ayrıntılar" düğmesi (#131).
- #135 (06e332d): İlan kartında "Başvuru: ..." satırı (#129 1. adım).
- #136 (03a0c1d): Üst sekmeler İlanlar / Takip / KPSS / CV'im / Diğer (#133 1. adım).
- #137 (a23c52f): Takip kartından iki ilan karşılaştırma, özel şartlarla (#132).
- #138: Kategori çipleri 10'dan 5'e: Tümü, KPSS'li Kamu, KPSS'siz Kamu, Özel Sektör, Diğer (Belediye, Kurum, Büyük Şirket, Staj, Kura, Sınıflandırılamadı). Kamu ve Özel ana çipte (#129 ve #133 2. adım). CareerActivity.addSectorFilterRow.
Hepsinde derleme 2 kez yeşil. #134-#138 telefonda denenmedi. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.

Telefon denemesi (13 Aralık 03:45, APK 72d1e24): #124-#127 doğru çalıştı.

## DÜZELTME
13 Aralık 03:53'teki ekran görüntüleri KadromuBul uygulamasından, ÖRNEK. Issue #132 metnindeki "başlık üst üste biniyor" KadromuBul hatası, Aries ile ilgisiz (token issue yazmaya izin vermiyor).

## Telefonda bak (yeni APK)
1. Üst sekmeler: İlanlar, Takip, KPSS, CV'im, Diğer (Aramalarım, Süresi Dolan).
2. İlanlar: kategori çipleri Tümü / KPSS'li Kamu / KPSS'siz Kamu / Özel Sektör / Diğer; Diğer'den Belediye vb. seçince çip "Diğer: Belediye" olur, liste doğru süzülür.
3. İlan kartında "Başvuru: ..." satırı.
4. Takip kartında "Şartlar ve ayrıntılar".
5. İki Takip kartında ⋯ > Karşılaştırmaya ekle; ikincisinde karşılaştırma sayfası (Munzur: örgün öğrenci olmama şartı).

## Kalan
- #130 Haber kaynaklı alımlar (Sağlık Bakanlığı KPSS'siz): jarvis-cloud Worker değişikliği ve canlı deploy gerektirir. AGENTS.md bulutlara canlı deploy'u yasaklıyor; Cem açıkça "canlıya al" demeden yapılmadı. Plan: kurum duyuru sayfaları + SBB duyuruları + İŞKUR taranır, resmî ilan açılana kadar "duyuru" etiketiyle listelenir, Bana Uygun bildirimine düşer.
- Telefon denemesinden çıkacak düzeltmeler.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
