# ILERLEME_EK (S7 ve sonrasi; ILERLEME.md ile birlikte oku, oturum sonunda ILERLEME'ye katlanir)

- S7 YAPILDI (60ec880): CareerExpandedEligibility.evaluate 96 girisli LRU onbellek (evaluateUncached).
- S8a YAPILDI (8ead349 + dfd89ac): publishFromSeen, CareerDayEvent.label ("Ilk goruldu"), CareerActivity 3 yerde ev.label.
- S8b YAPILDI (c5fd0e0): Yeni ilan sayaci ve 7 gun grafigi ilk gorulmeleri saymaz.
- S8c YAPILDI (b4d753f): collectRichListings(recentExpiredDays), buildDayBuckets(daysBack), "Suresi doldu".
- S8d YAPILDI (8cbfa70): serit 14 gun geri + 14 ileri, kaydirmali, varsayilan secim bugun.
- S1-S8d PUSH EDILDI (b4ea235..8cbfa70; main'e merge YOK). DERLEME 47512837007 YESIL (testler, Lint, APK). APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk

## TELEFON TESTI 5 Aralik 14:35 (Cem, 5 ekran goruntusu)
- S2 DOGRULANDI: sohbette cevap gelince klavye kapanmiyor (Cem: iyi).
- S6 CIKMADI: acilista hala siyah ekran var, biraz sonra uygulama aciliyor. values-v31 temasi + Keystore arka plana yetmedi; MainActivity.onCreate / Application baslangici okunmali.
- SOHBET DUZENI (Cem istegi): Aries konusurken cevap kucuk bir pencerede kisitli, metin dar sutunda (x~680'e kadar) ve alttan kesiliyor; "Merhaba" gibi kisa cevap tam gorunuyor. Cem cevabin dogrudan, tam ve duzgun gorunmesini istiyor (Claude'daki gibi tam genislik). "." gonderince duzeliyor (son hal tam genislikte). Ayrica aksiyon satirinda "Oku" dugmesi iki satira bolunuyor ("Ok/u"); "." gonderilince "Bunu yapamiyorum." cevabi geliyor (not).
- KARIYER (Cem istegi): "Is & Kariyer" her giriste iskelet + "Ilan verileri hazirlaniyor" ile bekletiyor; azaltilsin. Ilanlar surekli degismiyor: bugun bak, yenisi icin yenile.
- GUN MANTIGI (Cem karari): ilan hangi gun ilk bulunduysa O GUNDE KALIR; basvuru/yayin tarihi okunamayan ilan her yenilemede 5'e, 6'ya kaymasin (ilk gorulme gunu sabitlenir, guncellenmez). Mantigi Claude kuracak.
- AYRINTI (Cem istegi): ilan ayrintisini acinca ekran bir gidip dolu sekilde geri geliyor (titreme); sayfa HIC kapanmasin, yukleme gostergesi olsun, dogrulama arka planda sayfa acikken yapilsin.

## SIRADA (oncelik sirasiyla)
1. Kariyer: ilk gorulme gununu kalici sabitle (URL anahtarli, bir kez yaz, guncelleme yok); CareerMonitor createdAt/lastSeenAt akisini oku.
2. Kariyer: onbellekten aninda goster, arkada yenile (iskelet yerine eski liste).
3. Ayrinti: kapanip acilma/titreme kaldir, yerinde yukleme.
4. Sohbet: konusma sirasinda tam genislik, tam metin, "Oku" dugmesi tek satir.
5. Acilis siyah ekran: onCreate agir isleri.
6. Kalan S8: istatistik katlama, ilk 20 kayit + "Daha fazla", menu tasima.
