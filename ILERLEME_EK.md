# ILERLEME_EK (S7 ve sonrasi; ILERLEME.md ile birlikte oku, oturum sonunda ILERLEME'ye katlanir)

- S7 YAPILDI (yerel 60ec880, yamalar/s7_eligibility_cache.py): CareerExpandedEligibility.evaluate ayni imzayla 96 girisli LRU onbellege sarildi; asil hesap evaluateUncached. TELEFONDA: ayrinti ekrani ikinci acilista titremesi azalmali; azalmazsa titreme yeniden cizimden geliyor, ayrinti render kodu okunacak.
- S8a YAPILDI (yerel 8ead349 + dfd89ac): CareerRichListing.publishFromSeen, CareerDayEvent.label; CareerActivity'de 3 yerde ev.kind.label -> ev.label. Enum'a dokunulmadi.
- S8b YAPILDI (yerel c5fd0e0): buildTodayOverview publishedToday ve new7Days publishFromSeen olanlari saymaz.
- Kartta yayin satiri (CareerActivity ~4584 publishDisplay) zaten yalniz gercek yayin tarihini yaziyor, yama gerekmedi. Gun gruplari ("Bugun · 2 ilan") publishDayMs ile kurulu, bilerek birakildi.
- S8c YAPILDI (yerel b4d753f): collectRichListings(recentExpiredDays) ve buildDayBuckets(daysBack); suresi dolanlar yalniz DEADLINE olayi, etiket "Suresi doldu".
- S8d YAPILDI (yerel 8cbfa70, yamalar/s8d_serit_28.py): serit 14 gun geri + 14 ileri, 46dp hucreler, HorizontalScrollView, varsayilan secim 14 (bugun), acilista secili gune kayar; 1690'da pastExpiredRich ayni konum/hedef suzgeciyle. buildSevenDayStripCard tek yerden cagriliyor (2052, grep dogrulandi). Derlenmedi.
- Yerel dal HEAD 8cbfa70; uzakta yalniz S1 (b4ea235). PUSH/DERLEME/MERGE YOK. S1-S8d icin tek derleme + push icin Cem onayi ("derle") bekleniyor.
- TELEFON TESTI (derleme sonrasi): SBB ilaninda beyaz ekran yok; sohbette klavye kapanmiyor; iptal ilan kartinda "Iptal edildi"; ikinci cip satiri adlari; Kariyer ikinci giriste "hizli"; soguk acilista siyah kare yok; ayrinti ikinci acilista titreme azaldi; serit kayiyor, bugun secili, gecmis gunlerde "Suresi doldu"; yayin tarihsiz ilanda "Ilk goruldu"; "Yeni ilan" sayisi.
- SIRADA: istatistik katlama, ilk 20 kayit + "Daha fazla", menu tasima (Gelismis Filtre, Haritada Ara, Kaynak Kontrolu).
