# S112: PR #124-#128 ve #134 birleşti

Kod dalı: is/nitelik-yas-iptal (son birleşme 4f78031)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): Genel ve özel şartlar kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklı. CareerCondGroups.kt.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): ilan sınıflandırma özette "Sınıf" satırı.
- #128 (33901fa): "1lisans" bitişik yazımı Lisans sayılır.
- PR #134 (4f78031): issue #131 bitti. Takip ve tamamlanan başvuru kartlarında "Şartlar ve ayrıntılar" düğmesi, ilan ayrıntı sayfasını yeniden açar (CareerActivity.openSavedListingDetail). Derleme 2 kez yeşil, telefonda denenmedi.
Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.

Telefon denemesi (13 Aralık 03:45, APK 72d1e24): #124-#127 doğru çalıştı.

## DÜZELTME (önemli)
13 Aralık 03:53'te Cem'in attığı ekran görüntüleri KadromuBul uygulamasından, ÖRNEK olarak. Aries'te Karşılaştır ve Merkezi Atama sekmesi yok. Issue #132 metni yanlış yazıldı: "başlık durum çubuğuyla üst üste biniyor" KadromuBul'un hatası, Aries ile ilgisiz. Doğrusu: Aries'e iki ilanı yan yana karşılaştıran ekran EKLENECEK, özel şartları da (Munzur: örgün öğrenci olmama + puan) gösterecek. (Token issue yazmaya izin vermediği için issue düzeltilemedi.)
KadromuBul'dan örnek özellikler: Bana Uygun / İşçi-Sınavsız / Son Gün / Şehrim çipleri, Geçmiş Atamalar, Merkezi Atama (tercih simülasyonu), Karşılaştır.

## Sıradaki (issue olarak açık)
1. #132 Karşılaştırma ekranı (yeni özellik, düzen planına bağlı)
2. #133 İş & Kariyer düzen planı (önce Cem'le karar)
3. #129 İlan kartında başvuru yeri/bağlantısı; özel sektör ayrı
4. #130 Haber kaynaklı alımlar (Sağlık Bakanlığı KPSS'siz), kaynak planı gerekir
Bitti: #131.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
