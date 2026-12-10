# S80 durum (10 Aralık 2026)

- İstek (Cem, ekran görüntüleri): İş & Kariyer'de şartlar genel ve doğru okunmalı; kaynak resmî ilan. Plan 7 adım (temizlik, şartları okuma, kart düğmeleri, karşılaştırma, kamu/özel ayrımı, haber→ilan adayı, sadeleştirme). Ayrıntı: sorunlar dalı S80_NOT.md.
- Yapıldı: yeni dal `is/pdf-sartlar` (tabanı `is/nitelik-yas-iptal` f44f2fb). `CareerOfficialTerms.kt` + `CareerOfficialTermsTest.kt` (6 test): resmî ilan metninden öğrenim, KPSS puan türü/en az puan ve özel şartlar (sürücü belgesi, üst yaş, cinsiyet, askerlik, açıköğretim/örgün ifadesi) okur. Commit f1d8447, 0aabde1.
- DERLENMEDİ, TEST EDİLMEDİ: bu oturumda derleme yok. İlk iş: `gh workflow run android.yml --ref is/pdf-sartlar`, "Birim testleri" adımı yeşil mi bak.
- BAĞLANMADI: okuyucu henüz hiçbir ekranda kullanılmıyor. Bağlama yeri: ilan ayrıntı sayfasındaki Mezuniyet şartı / KPSS satırı "Belgede bulunamadı" iken `CareerOfficialTermsReader.read(CareerBodyTextCache.get(...))` sonucunu göstermek (CareerActivity.kt / sheet kodu, Termux ile).
- Ölçüm kodu (CareerPerf, S79) `is/nitelik-yas-iptal`'de duruyor; ekranda kesik mesaj çıkarıyor, silinecek.
- Sıradaki: 1) is/pdf-sartlar testlerini derle, 2) bağlama, 3) Takip kartına "Şartlar" düğmesi, 4) başvuru yeri düğmesi.
