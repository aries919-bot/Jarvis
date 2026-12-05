# S18: acilis siyah ekran, "kayit" adimi ~8,5 sn (DEVIR: onbellek isi, cacheKey/ConditionalHttpCache sahibine)

Okunan: Store.kt (tamami). Okunmayan: Ai.kt ConditionalHttpCache (yalniz Store'daki kullanimi gorulduğu kadar).

## Bulgu
- Store.init -> app.getSharedPreferences("j") ilk erisimde TUM XML dosyasini ana is parcacigi uzerinde okur/ayristirir.
- Store.clearAllData "http_cond_" on ekli anahtarlari ayni "j" prefs icinden siliyor => ConditionalHttpCache sayfa govdelerini "j" icinde tutuyor.
- Onceki oturum notu: sayfalar ana ayar dosyasinda birikiyor (her biri 180 bin karaktere kadar). Dosya MB'lara cikarsa ilk getSharedPreferences("j") saniyelerce surer = siyah ekran.
- Olculen: Acilis ms -> bekleme "kayit" adiminda (~8,5 sn). Hipotez ONCELIKLI ama DOGRULANMADI: "j" dosya boyutu olculmedi.

## Dogrulama (Cem, Termux degil; telefonda adb yoksa uygulama icinden)
- "j" dosya boyutu: Aries -> Ayarlar -> Tanilama'ya "j.xml bayt" satiri eklenebilir (yalniz okuma). Ya da run-as ile ls -l shared_prefs/j.xml.

## Duzeltme (onbellek sahibi yapar; arayuz dosyalarina dokunmaz)
1. ConditionalHttpCache govdelerini "j"den cikar: ayri prefs ("http_cond_v2") veya dosya (cacheDir), toplam ust sinir (ornek 2 MB) ve girdi basina sinir.
2. Tek seferlik gocte "j" icindeki tum "http_cond_*" anahtarlarini sil (prefs.edit().remove(...).apply(), arka is parcacigi).
3. Store.clearAllData'daki "http_cond_" temizligi yeni yeri de kapsasin.
4. Sonuc: "Acilis ms" -> kayit adimi < 500 ms olmali; sonra gecici "Acilis ms" toast'i (S15) KALDIRILACAK.

## Arayuz tarafinin yapabilecegi (onbellek duzelmeden yalnizca hafifletir)
- Store olusturmayi ilk kareden sonraya almak MainActivity yapisini degistirir; getSharedPreferences("j") yine ana is parcacigini bloklar. Boyut kucultulmeden anlamli kazanc beklenmiyor.
