# S81 durum (10 Aralık 2026)

- Cem yokken yapılabilen iş bitti: Sağlık Bakanlığı "KPSS'siz alım" haberi araştırıldı. 7-8 Aralık'ta resmî ilan yok (38 bin hekim dışı alım, ilan 31 Aralık'a kadar bekleniyor, İŞKUR sürekli işçi alımı da henüz yayımlanmadı). Aries'in ilan koymaması doğru; eksik olan "Beklenen alım" takibi. Ayrıntı: sorunlar dalı S81_NOT.md.
- Bekleyen (Cem veya Termux gerekir): `is/pdf-sartlar` derlenip testleri çalıştırılmalı; sonra `CareerOfficialTermsReader` ilan ayrıntı ekranına bağlanmalı. Kod bağlama dosyaları 428 KB (`CareerActivity.kt`) ve 76 KB (`CareerSearchInfrastructure.kt`); GitHub bağlantısıyla satır düzenleme yok, tam dosya yeniden yazmak riskli.
- Sıradaki: Cem dönünce 1) `gh workflow run android.yml --ref is/pdf-sartlar`, 2) bağlama, 3) ölçüm kodunu silme, 4) Takip "Şartlar" ve "Başvuru yeri" düğmeleri.
