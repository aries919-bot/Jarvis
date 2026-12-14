# S112: PR #124-#128, #134-#143, #145-#148 birleşti

Kod dalı: is/nitelik-yas-iptal (PR #148 birleşti, derleme 2 kez yeşil)

- #124-#142: sekmeler, çipler, Başvuru satırı, Takip ayrıntı, karşılaştırma, beklenen alım, kompakt kadro kartı, uzun liste kapalı.
- #143: sözlükle unvan listesi (yedek). #145: fromTable (art arda Unvan: Sayı satırları). #146: karşılaştırma tablo düzeni. #147: sekme şeridi seçili sekmeye kayar.
- #148: LİSTE BOŞALMA HATASI. Yenilemede arama anahtarı (kategori|meslek|yer) değişince önceki ilanların hepsi atılıyor (CareerRefreshCarry.keep) ve önbellek yalnız yeni sonuçla (çoğu haber) üzerine yazılıyordu. Cem 14 Aralık 07:28: "1 aktif aday · 27 Haber'e ayrıldı". Düzeltme: arama değişse de resmî kaynaklı, iş ilanı sayılan, süresi dolmamış, 30 günden eski olmayan ilanlar taşınır. Not: 06:29 ekran görüntüsünde VPN açıktı; SBB yurt dışı IP'yi engelliyor olabilir, bu da yenilemede resmî ilanların gelmemesine yol açar (doğrulanmadı).
Telefonda denenmedi. Worker değişmedi.

## Cem için
- VPN kapalıyken yenile. Önbellekteki eski ilanlar (Tarım 128, Doğa Koruma, Munzur) arama değişikliğinde artık silinmez; zaten silinmiş olan önbellek yenilemeyle yeniden dolar.
- Tarım 128 kadro tablosu hâlâ görülmedi: "Tamamını oku" tablo görüntüsü lazım.

## Açık
- Beklenen alım bildirimi; özel sektör sayfası.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
