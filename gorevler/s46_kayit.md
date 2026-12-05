# S46 bulgu (6 Aralık 2026): e-Devlet düğmesi yanlış yere gidiyor

Cem (telefon, SGK 50 Müfettiş Yardımcısı ilanı): İlan Ayrıntısı alt çubuğunda "Resmî ilan / Uygun muyum? / e-Devlet" düğmeleri var. "e-Devlet" kamu personel alımı başvuru yerine ilanın bulunduğu siteye (kamuilan.sbb.gov.tr ana giriş) yönlendiriyor. Beklenen: https://kariyerkapisi.gov.tr/isealim (ilan metni e-Devlet/Kariyer Kapisi diyorsa).

Kod: düğme CareerFeatureSheets.kt'de DEĞİL (okundu, yok); CareerActivity.kt'de (BAĞLANMADI, 405 KB). CareerApplyRoute.from(başlık+özet+belge metni, resmî adres) hazır ve testli (S39).

Yapılacak (kabuklu oturum): grep -n "e-Devlet" app/src/main/java/com/cem/jarvis/CareerActivity.kt ; düğmenin onClick'inde açılan URL'yi CareerApplyRoute.from(...).url ile değiştir (url null ise düğmeyi gizle), açma ExternalLinks.openExternalHttpsUrl ile (e-Devlet notu orada). "Resmî ilan" düğmesi eskisi gibi kalsın. Ayrıca Aşama "Başvuru açıldı" metni (başlangıç 7 Aralık iken) aynı oturumda düzeltilsin (s45_bulgu.md madde 2).
