# ILERLEME_EK (S7 ve sonrasi; ILERLEME.md ile birlikte oku, oturum sonunda ILERLEME'ye katlanir)

- S7 (60ec880) uygunluk onbellegi; S8a (8ead349, dfd89ac) Ilk goruldu etiketi; S8b (c5fd0e0) Yeni ilan sayaci; S8c (b4d753f) gecmis gun verisi; S8d (8cbfa70) 28 gunluk kaydirmali serit. S1-S8d PUSH EDILDI, derleme 47512837007 YESIL. APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk
- S9 YAPILDI (yerel 299f5d3, PUSH YOK, derlenmedi; yamalar/s9_ilk_gorulme_kalici.py): CareerFirstSeenStore.kt (prefs "career_first_seen_v1", URL -> ilk gorulme ms, bir kez yazilir, guncellenmez, 180 gun sonra temizlenir) + CareerFirstSeenStoreTest (3 test). collectRichListings seenAt'i pin() ile alir, sonunda flush(); publishDayMillisForHit yayin tarihi yoksa peek() ile ilk gorulme gunune duser ("Tarih yok" grubu azalir). Sinir: yama oncesi kaymis ilanlar geri alinmaz; ilan uygulamada ilk goruldugu gunde sabitlenir.

## TELEFON TESTI 5 Aralik 14:35 (Cem, 5 ekran goruntusu)
- S2 DOGRULANDI: sohbette klavye kapanmiyor.
- S6 CIKMADI: acilista hala siyah ekran; MainActivity.onCreate / Application baslangici okunmali.
- SOHBET DUZENI: Aries konusurken cevap kucuk pencerede kisitli, dar sutunda (x~680) ve alttan kesiliyor; "." gonderince tam genislikte duzeliyor. "Oku" dugmesi iki satira bolunuyor ("Ok/u"). Cem: cevap dogrudan, tam, Claude gibi duzgun gorunsun.
- KARIYER: her giriste iskelet + "Ilan verileri hazirlaniyor"; azaltilsin (onbellekten aninda goster, arkada yenile).
- AYRINTI: acinca ekran bir gidip dolu geri geliyor; sayfa HIC kapanmasin, yerinde yukleme gostergesi, dogrulama arkada.

## SIRADA
1. Kariyer: onbellekten aninda goster, arkada yenile (CareerActivity onCreate/ilk yukleme akisi okunmali).
2. Ayrinti: kapanip acilma/titreme kaldir.
3. Sohbet: konusma sirasinda tam genislik/tam metin, "Oku" tek satir (MainActivity).
4. Acilis siyah ekran (MainActivity.onCreate).
5. Kalan S8: istatistik katlama, ilk 20 kayit + "Daha fazla", menu tasima.
- NOT: GitHub aramasi buyuk dosyalari indekslemiyor (CareerMonitor/CareerActivity/MainActivity); bunlar icin Cem'den Termux grep/sed -n ciktisi gerekir.

## 5 Aralik 15:34 sonrasi oturum (depo kopyasiyla; buyuk dosyalar artik okunabiliyor)
- S10 ayrinti titremesi: neden DOGRULANDI (reopenWithDocument pencereyi kapatip yeniden aciyordu); artik ayni pencerede icerik yenileniyor.
- S11 Kariyer girisi: ayni surecte son liste ilk karede gosterilir, hesap arkada; yenilemede eski liste ekranda kalir. Sinir: uygulama sureci kapandiysa ilk giriste iskelet yine gorunur.
- S12 sohbet: cevap altindaki dugmeler bolunmez, yana kayar (Views.line).
- Yama: yamalar/s10_s12.patch (git am; S9 299f5d3 ustune). KOD DALINA PUSH YOK. Android derlemesi YOK; yalniz Kotlin sozdizimi taramasi (CareerActivity, Views) ve saf testler 5/5 (FirstSeenStore, CancelNotice; SharedPreferences taklidiyle).
- ACIK: (a) sohbette konusurken dar sutun/alttan kesilme: kodda neden dogrulanamadi, ekran goruntusu gerek. (b) acilis siyah ekran: sure olcumu gerek (adaylar, dogrulanmadi: Store init migrateSecrets/loadConvs, buildUi). (c) kalan S8: istatistik katlama, ilk 20 + "Daha fazla", menu.

- 5 Aralik 15:47: S9-S12 push edildi (a92a95b), derleme 47520973748 YESIL, test-apk yayini a92a95b. Telefon testi BEKLIYOR: ayrinti kapanip acilmiyor; Kariyer'e ikinci giriste liste aninda; "Oku" tek satir; ilk gorulme gunu yenilemede kaymiyor.

## 5 Aralik 15:59 telefon testi (a92a95b) ve S13-S15
- Test: ayrinti penceresi cok iyi; Kariyer'e tekrar giris EVET; yenilemede / gun icinde giriste uzun bekleme VAR; sohbet cevabi dar sutun ve alttan kesik; acilista siyah ekran VAR.
- S13: dar sutun kok neden (koddan): oneri dugmeleri satiri cevap kutusunun genisligini belirliyordu, MATCH_PARENT metin eski yukseklikle daraltiliyordu. Aries kutusu tam genislik.
- S14: yenilemede liste ekranda kalir; ayni aramada eski ilanlar (ilk gorulme <= 30 gun) yeniyle birlestirilir, basarisiz taramada liste silinmez; surec yeni acildiysa kayitli ilk 15 baslik hemen gorunur. CareerRefreshCarry + 2 test.
- S15: ayarlar sayfasi acilista anahtar cozmuyor (SecureStore.has). Siyah ekranin tek nedeni oldugu OLCULMEDI; gecici toast "Acilis ms: surec/kayit/arayuz/toplam" eklendi, sonuca gore devam, sonra KALDIRILACAK.
- Yama: yamalar/s13_s15.patch (a92a95b ustune). Kod dalina push YOK (onay bekliyor), derleme yok; sozdizimi taramasi temiz, CareerRefreshCarry testi 2/2.
- 5 Aralik 16:12: S13-S15 push edildi (0ffe742), derleme 47522931200. Ilk deneme "APK derle"de Maven Central 429 (pdfbox indirilemedi; test+lint gecmisti), kod degismeden 2. deneme YESIL; test-apk 0ffe742. Telefon testi BEKLIYOR: cevap tam genislik; yenilemede liste kalir; "Acilis ms" yazisinin goruntusu.

## S17 (baska Claude cacheKey/onbellek uzerinde calisiyor; S17 yalniz arayuz dosyalari)
- Cem'in testi: gun ayrimi yok (hepsi "Bugun"); Aries yazisinda kelime kesilmesi + sag bosluk.
- S17a NEDEN (koddan DOGRULANDI): publicationDatePattern yalniz etiketli tarih ("ilan tarihi:", "yayim tarihi:", "posted"...) yakaliyor; etiketsiz ilanda publishText null -> publishDayMs ilk gorulmeye dusuyor; S9 pin'i ilk calistirmada hepsini ayni gune sabitliyor -> "Bugun" yigini. Yama: etiketsiz ilanda once URL (/yyyy/aa/gg/), sonra baslik+ozetteki gg.aa.yyyy / yyyy-aa-gg aranir (gelecek tarih, 120 gunden eski ve baslangic/son gun elenir); yoksa ilk gorulme. Dosya: CareerDashboardComponents.kt + CareerLooseDateTest (3 test). yamalar/s17a_gun_ayrimi.py. SINIR: kaynak sitelerde URL/ozette tarih yoksa gun ayrimi yine ilk gorulmeye dayanir; S9 oncesi bugune sabitlenen kayitlar geri alinmaz (sabitleme CareerFirstSeenStore'da, onbellek alani oldugu icin DOKUNULMADI).
- S17b: Views.kt Ui.line Aries metni: breakStrategy SIMPLE + tireleme kapali + acik MATCH_PARENT. Neden ekran goruntusuyle DOGRULANMADI (hipotez: HIGH_QUALITY dengeli kirma sag bosluk ve kelime bolme uretiyor). yamalar/s17b_yazi_duzeni.py.
- 5 Aralik: S17a+S17b Cem'in Termux'unda uygulandi, yerel commit 82df538 PUSH EDILDI (is/nitelik-yas-iptal, 0ffe742..82df538). APK DERLENMEDI (Cem: telefon APK'si en sona). Testler (CareerLooseDateTest) CALISTIRILMADI, Android derlemesi YOK. Telefon testi YOK. Not: Cem'in calisma kopyasinda izlenmeyen dosyalar var (.aistudio/, Aries_Guncel.zip, GOREV_ESUBE.txt, README.md, career-audit-report/, public/, scripts/); commit'e alinmadi.
