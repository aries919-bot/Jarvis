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
