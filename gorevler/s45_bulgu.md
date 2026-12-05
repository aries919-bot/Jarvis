# S45 bulgu (6 Aralık 2026, telefon ekran görüntüleri, S37-S43 APK)

Cem'in gözlemi: ilanlar ve yönlendikleri yerlerde tarihler tutmuyor.

1) "DÜN" başlığı yanıltıyor (KODDAN DOĞRULANDI, CareerDashboardComponents.kt collectRichListings/publishDayMillisForHit/dayGroupLabelForDay):
   - EÜAŞ "574 Teknisyen..." ilanı: yönlendiği euas.gov.tr/haberler/5.. sayfasında tarih 15 Nisan 2025. Uygulama bu tarihi okuyamamış (sayfa metni başlık/özette yok), ilk görülme gününe düşüyor (publishFromSeen=true) ve liste başlığı "Dün" yazıyor. Son Başvuru: --.
   - ACO RECYCLING "... İş İlanı - 26.06.2026": başlıkta tarih var ama looseDateDayMillis 120 günden eski tarihleri eliyor (26.06 -> 163 gün); ilk görülmeye düşüyor, yine "Dün".
   - dayGroupLabelForDay/dayGroupLabelForHit ilk görülme kaynaklı günü yayın günü gibi gösteriyor (etkinlik etiketi "İlk görüldü" diyor, liste başlığı demiyor).
   Plan: (a) dayGroupLabelForHit: tarih ilk görülmeden geliyorsa "Dün · ilk görüldü" gibi yaz; (b) başlıktaki açık gg.aa.yyyy tarihi için 120 gün sınırını yalnız başlıkta gevşet (özette değil); (c) EÜAŞ gibi haber sayfalarında sayfa tarihi okunabilir mi (robots.txt'e uyarak) — kabuklu oturumda. Arçları: dayGroupLabelForHit çağrıları CareerActivity.kt'de, etiket karşılaştırması var mı grep'le bakılmalı (DÜN/Bugün dizesi).

2) SGK "50 Müfettiş Yardımcısı" ayrıntısı (ekran görüntüsü): Aşama "Başvuru açıldı" yazıyor ama başvuru başlangıcı 7 Aralık Pazartesi, bugün 6 Aralık Pazar. Başvuru henüz açılmadı; aşama başlangıç tarihine bakıp "Başvuru yakında" demeli. Aşama metninin üretildiği yer BULUNMADI (CareerListingIntelligence.kt veya CareerUiDomain.kt olası, okunmadı).

3) SBB yönlendirmesi: ilan ana girişe (kamuilan.sbb.gov.tr) açılıyor, toast "SBB ilanı için ana giriş açılıyor". Bilinen karar (ExternalLinks.kt, Referer olmadan sahte 404). Kullanıcı ilana doğrudan gitmiyor; başvuru düğmesi/Resmî ilan ayrı ele alınmalı.

4) Kadro sayısı: EÜAŞ kartında "574 kadro" (başlıkta 574 + 11 + 16). Toplam mı yalnız teknisyen mi karar verilmedi.
