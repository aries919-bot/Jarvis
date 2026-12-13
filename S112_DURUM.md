# S112: PR #124-#128, #134-#137 birleşti

Kod dalı: is/nitelik-yas-iptal (son birleşme a23c52f)

- #124 (81c607d): "AI kontenjanı farklı okudu" uyarısı çok kadrolu ilanda çıkmaz.
- #125 (4e4c4f6): Genel ve özel şartlar kartı Öğrenim / KPSS-Puan / Belge / Diğer başlıklı. CareerCondGroups.kt.
- #126 (ea46007): özet KPSS "✓" yerine "(AI de aynı okudu)".
- #127 (72d1e24): ilan sınıflandırma özette "Sınıf" satırı.
- #128 (33901fa): "1lisans" bitişik yazımı Lisans sayılır.
- #134 (4f78031): issue #131 bitti. Takip kartlarında "Şartlar ve ayrıntılar" düğmesi.
- #135 (06e332d): issue #129 1. adım. İlan kartında "Başvuru: ..." satırı.
- #136 (03a0c1d): issue #133 1. adım. Üst sekmeler İlanlar / Takip / KPSS / CV'im / Diğer. Aramalarım ve Süresi Dolan "Diğer" sayfasında (CareerActivity.renderTabBar, showMoreTabsSheet).
- #137 (a23c52f): issue #132. Takip kartı "Başvuru işlemleri" menüsünde "Karşılaştırmaya ekle (n/2)"; ikinci ilanda "İlan karşılaştırma" sayfası açılır: kurum, unvan, kontenjan, yer, son başvuru, öğrenim, KPSS, başvuru yeri, özel şartlar (CareerCompare.kt + 3 test). Ayrı sekme açılmadı.
Hepsinde derleme 2 kez yeşil. #134-#137 telefonda denenmedi. Denetçi (is.sh bitir) çalıştırılmadı, anahtar yok.

Telefon denemesi (13 Aralık 03:45, APK 72d1e24): #124-#127 doğru çalıştı.

## DÜZELTME
13 Aralık 03:53'teki ekran görüntüleri KadromuBul uygulamasından, ÖRNEK. Aries'te Merkezi Atama yoktu; karşılaştırma #137 ile eklendi. Issue #132 metnindeki "başlık üst üste biniyor" KadromuBul hatası, Aries ile ilgisiz (token issue yazmaya izin vermiyor, düzeltilemedi).

## Telefonda bak (yeni APK, açıklamada a23c52f)
1. Üst sekmeler: İlanlar, Takip, KPSS, CV'im, Diğer. Diğer'e basınca Aramalarım ve Süresi Dolan ilanlar.
2. İlan listesi kartında "Başvuru: ..." satırı.
3. Takip kartında "Şartlar ve ayrıntılar" ayrıntı sayfasını açıyor.
4. İki Takip kartında "Başvuru işlemleri (⋯) > Karşılaştırmaya ekle", ikincisinde karşılaştırma sayfası; Munzur'da örgün öğrenci olmama şartı "Özel şartlar" satırında çıkmalı.

## Kalan
- #133 devamı: İlanlar ekranında çipleri sadeleştirme (Tümü / Bana Uygun / Sınavsız / Son Gün), Kamu | Özel ayrımı. Önce telefonda sekme düzenine bak.
- #129 devamı: özel sektör ilanlarını ayrı listeye alma (#133 ile birlikte).
- #130 Haber kaynaklı alımlar (Sağlık Bakanlığı KPSS'siz): jarvis-cloud Worker değişikliği ve canlı deploy gerektirir. AGENTS.md "canlı deploy (jarvis-cloud main)" bulutlara yasak; Cem'in kendi kararı olmadan yapılmadı. Plan: kurum duyuru sayfaları + SBB duyuruları + İŞKUR taranır, resmî ilan açılana kadar "duyuru" etiketiyle listelenir, Bana Uygun bildirimine düşer.

Eski dal is/ilan-siniflandirma gereksiz; silmeyi Cem SHA doğrulayarak Termux'ta yapar.
Not: merge yetkisi Cem tarafından 13 Aralık 2026 için sözlü verildi (yalnız yeşil derlemede).
Not: CareerActivity.kt büyük; depo klonlanıp sed/grep ile yalnız ilgili aralık okunuyor.
