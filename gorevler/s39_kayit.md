# Kayıt: S39 (6 Aralık 2026), ÖS-5 başvuru yönlendirmesi, ilk parça

- Kod dalı is/nitelik-yas-iptal, commit 689d5d2.
- Eklendi: CareerApplyRoute.kt (saf Kotlin) + CareerApplyRouteTest.kt. from(ilanMetni, resmîAdres) → Route(kind, url, label): e-Devlet/Kariyer Kapısı geçiyorsa https://kariyerkapisi.gov.tr/isealim ("e-Devlet ile başvur"); İŞKUR geçiyorsa https://iskur.gov.tr/ ("İŞKUR'a git"); ikisi birden ya da hiçbiri yoksa resmî ilan adresi ("Resmî ilanı aç"). Resmî adres aynı sitedeyse (kariyerkapisi.gov.tr veya iskur.gov.tr alt alanı) o korunur; benzer alan adı korunmaz.
- BAĞLANMADI: "Başvur" düğmesi CareerActivity.kt içinde (405 KB, API ile düzenlenmedi). Kabuklu oturumda düğmenin onClick'i bulunup CareerApplyRoute.from(başlık + özet + belge metni, resmî adres) çağrılacak, route.url null ise düğme gizlenecek, route.label düğme yazısı olacak, açma ExternalLinks.openExternalHttpsUrl ile (e-Devlet notu orada).
- Derlenmedi, test çalıştırılmadı (ExternalLinksTest ve CareerApplyRouteTest ilk derlemede kontrol edilmeli; testler continue-on-error olduğu için log okunmalı).
- İŞKUR adresi https://iskur.gov.tr/ : 24 Kasım denemesinde iskur.gov.tr/duyurular çalıştı (devir notu K10); bu oturumda ayrıca açılmadı.
- BU TURDA YAPILMAYANLAR ve nedeni: ÖS-1 (şirket sayfası takibi) CareerEmployerResearcher.kt User-Agent düzeltmesi ve yeni tarama kodu için derleme gerekir; 17 KB dosyayı körlemesine yeniden yazmak tüm APK'yı bozabilir. ÖS-2 (tuş denetimi) telefon/test gerektirir. ÖS-3 (Sana uygun) CareerActivity düzeni gerektirir. ÖS-4 curl ile kaynak denemesi gerektirir.
