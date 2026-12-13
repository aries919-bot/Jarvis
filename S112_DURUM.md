# S112: PR #124-#128, #134-#143 birleşti, issue #129-#133 ele alındı

Kod dalı: is/nitelik-yas-iptal (son birleşme b279d1b)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): Genel ve özel şartlar kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklı.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): ilan sınıflandırma özette "Sınıf" satırı.
- #128 (33901fa): "1lisans" bitişik yazımı Lisans sayılır.
- #134 (4f78031): Takip kartlarında "Şartlar ve ayrıntılar" düğmesi (#131).
- #135 (06e332d): İlan kartında "Başvuru: ..." satırı (#129).
- #136 (03a0c1d): Üst sekmeler İlanlar / Takip / KPSS / CV'im / Diğer (#133).
- #137 (a23c52f): İki ilan karşılaştırma, özel şartlarla (#132).
- #138 (ec81fa3): Kategori çipleri 5'e (#129, #133).
- #139 (5fbd967): "Beklenen alım" kartı (#130).
- #140 (329bff7): Kodlu (MÜ-1) çok kadrolu ilanlarda da gruplu "Kadrolar" kartı.
- #141 (4e6e69b): Okunamayan ilanlarda tek satırlık "Kadrolar" kartı; İlan Ayrıntısı'nda "Karşılaştırmaya ekle (n/2)".
- #142 (3f0e4e3): Uzun kadro listesi varsayılan kapalı.
- #143 (b279d1b): Kadro tablosu okunamayan ilanda (Tarım 128) metindeki unvanlar (Ziraat Mühendisi, Veteriner Hekim, Büro Personeli…) ayrı satır; sayı yalnız unvanın hemen arkasındaysa. Karşılaştırma sayfası: üstte kurum+unvan, satırlar FARKLI/aynı işaretli. Unvan listesi sabit sözlük (CareerPositionParser.knownTitles); yeni unvan çıkarsa eklenir.
Hepsinde derleme 2 kez yeşil. #134-#143 telefonda denenmedi. Worker değişmedi, canlı deploy yok.

## Telefonda bak (APK açıklamasında b279d1b)
1. Tarım ve Orman 128 personel ilanında "Kadrolar · N pozisyon" altında unvanlar görünüyor mu; kontenjan ve öğrenim çoğunda "okunamadı" olabilir (PDF biçimi bilinmiyor).
2. İki ilanı karşılaştır: yeni düzen.
3. "BEKLENEN ALIM" kartı.

## Kalan
- Unvan satırlarında öğrenim/KPSS/kontenjan, gerçek PDF metni görülünce doldurulmalı (ilan metni örneği lazım).
- Beklenen alım bildirimi; özel sektör sayfası.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
