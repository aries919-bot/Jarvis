# ILERLEME_EK (S7 ve sonrasi; ILERLEME.md ile birlikte oku, oturum sonunda ILERLEME'ye katlanir)

- S7 YAPILDI (yerel 60ec880, yamalar/s7_eligibility_cache.py): CareerExpandedEligibility.evaluate ayni imzayla 96 girisli LRU onbellege sarildi; asil hesap evaluateUncached. Cagri yerleri degismedi. Derlenmedi. TELEFONDA: ayrinti ekrani ikinci acilista titremesi azalmali; azalmazsa titreme yeniden cizimden geliyor, ayrinti render kodu okunacak.
- S8a YAPILDI (yerel 8ead349 + dfd89ac, yamalar/s8a_ilk_goruldu.py): CareerRichListing.publishFromSeen, CareerDayEvent.label; CareerActivity'de 3 yerde ev.kind.label -> ev.label. Enum'a dokunulmadi. Derlenmedi.
- S8b YAPILDI (yerel c5fd0e0): buildTodayOverview publishedToday ve new7Days publishFromSeen olanlari saymaz.
- Kartta yayin satiri (CareerActivity ~4584 publishDisplay) zaten yalniz gercek yayin tarihini yaziyor, yama gerekmedi. Gun gruplari ("Bugun · 2 ilan") publishDayMs ile kurulu, bilerek birakildi (secenek B).
- Yerel dal HEAD c5fd0e0; uzakta yalniz S1 (b4ea235). PUSH/DERLEME/MERGE YOK.
- S8c HAZIR, UYGULANMADI (yamalar/s8c_gecmis_veri.py, hedef CareerDashboardComponents.kt): collectRichListings(recentExpiredDays=0) >0 ise YALNIZ son N gunde suresi dolanlari dondurur; buildDayBuckets(daysBack=0) bugunden once N gun ekler (bugun indeksi = daysBack); suresi dolanlar yalniz DEADLINE olayi uretir, etiket "Suresi doldu". Ekran degismez.
- S8d SIRADA (UI): CareerActivity.buildSevenDayStripCard (2459) sabit 7 sutun, selectedCalendarDayOffset 0 = bugun. Cagri 1690 (dayCount=7) ve 1970/2046. Yapilacak: 1690'da gecmis veri (recentExpiredDays=14) + daysBack=14, serit HorizontalScrollView, varsayilan secim = bugun indeksi, "Bu gun icin kayit yok" metni. Fonksiyonun stripRow doldurma kismi (2459+75 sonrasi) ve selectedCalendarDayOffset diger kullanimlari OKUNMADI.
- S8 SONRAKI: istatistik katlama, ilk 20 kayit.
