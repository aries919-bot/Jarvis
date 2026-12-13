# S112: PR #124-#128, #134-#140 birleşti, issue #129-#133 ele alındı

Kod dalı: is/nitelik-yas-iptal (son birleşme 329bff7)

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
- #139 (5fbd967): "Beklenen alım" kartı (CareerExpectedHires.kt), ilk kayıt Sağlık Bakanlığı ~38 bin; 31 Ocak 2027'de kalkar (#130).
- #140 (329bff7): Doğa Koruma'daki gruplu "Kadrolar · N pozisyon okundu" kartı Munzur gibi kodlu (MÜ-1) çok kadrolu ilanlarda da çıkar (CareerPositionParser.fromKadros). Uzun biçimli kadro kartı yerinde duruyor, bilgi kaybı yok.
Hepsinde derleme 2 kez yeşil. #134-#140 telefonda denenmedi. Worker (jarvis-cloud) değişmedi, canlı deploy yok.

Telefon denemesi (13 Aralık 03:45, APK 72d1e24): #124-#127 doğru çalıştı.

## DÜZELTME
13 Aralık 03:53'teki ekran görüntüleri KadromuBul uygulamasından, ÖRNEK. Issue #132 metnindeki "başlık üst üste biniyor" KadromuBul hatası, Aries ile ilgisiz.

## Telefonda bak (yeni APK, açıklamada 329bff7)
1. Munzur ilanında artık "Kadrolar · N pozisyon okundu" gruplu kart var; satırlar açılır.
2. Üst sekmeler: İlanlar, Takip, KPSS, CV'im, Diğer.
3. Kategori çipleri; Diğer'den seçim.
4. İlan kartında "Başvuru: ..." satırı.
5. Takip kartında "Şartlar ve ayrıntılar" ve Karşılaştırmaya ekle.
6. İlanlar ekranının üstünde "BEKLENEN ALIM" kartı (önceki ekran görüntülerinde görünmedi, kontrol et).

## Kalan (isteğe bağlı)
- Munzur'da kompakt kart ile uzun kadro listesi birlikte görünebilir; telefonda bakıp uzun olanı kaldırmak gerekebilir.
- Beklenen alım için "ilan yayımlandı" bildirimi.
- Özel sektör için ayrı sayfa.
- Telefon denemesinden çıkacak düzeltmeler.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
