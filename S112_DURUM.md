# S112: PR #124-#128, #134-#143, #145 birleşti, issue #129-#133 ele alındı

Kod dalı: is/nitelik-yas-iptal (son birleşme cc1d578)

- #124-#142: önceki notlardaki gibi (sekmeler, çipler, Başvuru satırı, Takip ayrıntı, karşılaştırma, beklenen alım, kompakt kadro kartı her ilanda, uzun liste kapalı).
- #143 (b279d1b): sözlükle unvan listesi + karşılaştırma yeni düzen (Cem karşılaştırmayı beğenmedi, ne istediği netleşmedi).
- #145 (cc1d578): CareerPositionParser.fromTable: ilan metninde art arda en az 3 "Unvan: Sayı" / "Unvan · Sayı" / "Sayı Unvan" satırı varsa kadro tablosu sayılır, sözlük gerekmez. Sözlük (fromTitles) yedek. İlk derleme düştü (filtre "Destek" kelimesini eliyordu), düzeltildi, sonra 2 derleme yeşil.
Telefonda denenmedi. Gerçek Tarım PDF metnini görmedim; PDF'de tablo satır satır değilse kadro yine çıkmaz. Worker değişmedi.

## Telefonda bak
1. Tarım 128 ilanında kadrolar unvan unvan çıkıyor mu. Çıkmazsa "Tamamını oku" ekranındaki tablo kısmının görüntüsü lazım.
2. Karşılaştırma: Cem'in istediği biçim sorulacak.

## Kalan
- Karşılaştırma tasarımı (Cem'den tarif).
- Kadro satırında öğrenim/KPSS, tablo biçimi görülünce.
- Beklenen alım bildirimi; özel sektör sayfası.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
