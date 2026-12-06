# S73 durum (6 Aralık 2026)

- T-19 geçti (dişli geri geldi). T-10: ilan açılışı yavaş (Cem, ekran görüntüsü). Süre rakamı verilmedi.
- S73 (`292a468` yeni dosya, `9be314f` bağlama; dal `is/nitelik-yas-iptal`): `CareerBodyTextCache.kt` belge metnini ilan başına bir kez okur, `bodyTextRevision` değişince yeniden okur. `CareerActivity.kt` içindeki 5 `getListingBodyText` çağrısı buna çevrildi.
- Risk: belge metni ilan url'sinden başka anahtarla kaydedilirse (id) revizyon artmaz ve önbellekteki eski sonuç (null dahil) kalabilir. T-20'de SGK notu belge okununca hâlâ çıkmıyorsa ilk bakılacak yer burası.
- Derlenmedi. Yeni APK ile T-10 tekrar ölçülecek; yine yavaşsa sıradaki: S68_NOT.md maliyet 2 ve 3 (kart anahtarı hesabı, matchesTargetMode iki kez).
- Kalan: S-20 ölçüme göre, S-18, S-01, tema kontrolü ve toplu APK.
