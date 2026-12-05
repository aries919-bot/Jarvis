# S48 kayıt (6 Aralık 2026)

Kod: is/nitelik-yas-iptal, commit 58bb7f4, CareerFeatures.kt (CareerLifecycleMapper.inferStageForListing).
Sorun: SGK ilanında aşama "Başvuru açıldı" (başlangıç 7 Aralık, bugün 6 Aralık). Neden (kodda DOĞRULANDI): kalan gün >= 0 ise başlangıç tarihine bakılmadan BASVURU_ACILDI dönüyordu.
Düzeltme: başlik/özetten başlangıç günü (CareerDashboardEngine.extractStartDateText + parseTurkishDateDayMillis) bugünden sonra ve 60 gün içindeyse YENI döner (süreç aşamaları SONUC/KURA/SINAV önce kalır). Yeni aşama eklenmedi (7 aşamalı döngü bozulmasın).
RISK: DERLENMEDİ, test yazılmadı. Mevcut testlerden biri gelecek başlangıçlı ilan için BASVURU_ACILDI bekliyorsa kırılır (CareerLifecycle* testlerine bak). Aşama İlan Ayrıntısı'nda başka kaynaktan (meta.startDate) hesaplanıyorsa ekranda değişmeyebilir; kullanıcı telefonda SGK ilanını yeniden kontrol etmeli.

grep sonucu (Cem, Termux): e-Devlet etiketi CareerActivity.kt:5328 (appLink.contains("turkiye.gov.tr") || appMethodText.contains("e-Devlet") -> "e-Devlet"); "Başvuru açıldı" CareerActivity.kt:7170 (queuedStatuses) ve CareerFeatures.kt:131,176. Düğmenin onClick URL'si CareerActivity.kt:5328 civarında: kabuklu oturumda sed -n '5300,5380p' ile oku, CareerApplyRoute.from ile bağla.
