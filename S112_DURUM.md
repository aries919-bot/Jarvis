# S112: PR #124-#128, #134, #135 birleşti

Kod dalı: is/nitelik-yas-iptal (son birleşme 06e332d)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): Genel ve özel şartlar kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklı. CareerCondGroups.kt.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): ilan sınıflandırma özette "Sınıf" satırı.
- #128 (33901fa): "1lisans" bitişik yazımı Lisans sayılır.
- #134 (4f78031): issue #131 bitti. Takip ve tamamlanan başvuru kartlarında "Şartlar ve ayrıntılar" düğmesi (CareerActivity.openSavedListingDetail).
- #135 (06e332d): issue #129 1. adım. İlan listesi kartında "Başvuru: ..." satırı (ilandan okunan başvuru şekli, yoksa adresten çıkan kanal). Özel sektörü ayrı listeye alma yapılmadı (#133 planına bağlı).
Hepsinde derleme 2 kez yeşil, #134 ve #135 telefonda denenmedi. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.

Telefon denemesi (13 Aralık 03:45, APK 72d1e24): #124-#127 doğru çalıştı.

## DÜZELTME (önemli)
13 Aralık 03:53'te Cem'in attığı ekran görüntüleri KadromuBul uygulamasından, ÖRNEK olarak. Aries'te Karşılaştır ve Merkezi Atama sekmesi yok. Issue #132 metni yanlış: "başlık durum çubuğuyla üst üste biniyor" KadromuBul'un hatası. Doğrusu: Aries'e iki ilanı yan yana karşılaştıran ekran EKLENECEK, özel şartları da gösterecek (Munzur: örgün öğrenci olmama + puan). Token issue yazmaya izin vermediği için issue düzeltilemedi.
KadromuBul örnek özellikleri: Bana Uygun / İşçi-Sınavsız / Son Gün / Şehrim çipleri, Geçmiş Atamalar, Merkezi Atama (tercih simülasyonu), Karşılaştır.

## Kalan işler ve planı (Cem karar verecek, uyurken tahminle yapılmadı)
Neden yapılmadı: #132 yeni ekran, #133 sekme düzeni, #130 yeni veri kaynağı. Üçü de büyük/UI kararı gerektirir; çalışan kartları bozma riski var.

#133 İş & Kariyer düzeni (önce bu):
- Öneri: alt sekmeler İlanlar / Takip / Karşılaştır / Profil. KPSS ve Aramalarım İlanlar içindeki Filtre/Kayıtlı aramalar altına, Merkezi Atama şimdilik eklenmesin (yalnız tercih dönemi için).
- İlanlar ekranında çipler: Tümü / Bana Uygun / Sınavsız / Son Gün. Gerisi Filtrele'de.
- Kamu ve Özel sektör: İlanlar içinde iki üst seçenek (Kamu | Özel), özel sektör ayrı listede.
Cem'den karar: bu öneri uygun mu?

#132 Karşılaştırma: Takip kartında "Karşılaştır" seçimi (2 kayıt), yan yana satırlar: kurum, unvan, yer, kontenjan, son başvuru, öğrenim, KPSS tabanı, özel şartlar (CareerCondGroups), başvuru yeri. Veri hazır (ayrıntı sayfası), yeni ekran gerekir.

#130 Haber kaynaklı alımlar: Sağlık Bakanlığı gibi kurum duyuruları (KPSS'siz alım) için kaynak listesi (kurum siteleri, SBB duyuruları, İŞKUR) Worker'da taranmalı; resmî ilan açılana kadar "duyuru" etiketiyle gösterilmeli. jarvis-cloud (özel depo) değişikliği gerekir, bu oturumda depoya erişim yok.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
