# ILERLEME_EK (S7 ve sonrasi; ILERLEME.md ile birlikte oku, oturum sonunda ILERLEME'ye katlanir)

- S7 YAPILDI (yerel 60ec880, yamalar/s7_eligibility_cache.py): CareerExpandedEligibility.evaluate ayni imzayla 96 girisli LRU onbellege sarildi; asil hesap evaluateUncached. Cagri yerleri degismedi. Derlenmedi. TELEFONDA: ayrinti ekrani ikinci acilista titremesi azalmali; azalmazsa titreme yeniden cizimden geliyor, ayrinti render kodu okunacak.
- S8a YAPILDI (yerel 8ead349 + dfd89ac, yamalar/s8a_ilk_goruldu.py): CareerRichListing.publishFromSeen, CareerDayEvent.label ("Ilk goruldu" veya kind.label); CareerActivity'de 3 yerde ev.kind.label -> ev.label (gun seridi olay etiketi). Enum'a dokunulmadi. Derlenmedi. TELEFONDA: yayin tarihi olmayan ilan gun seridinde "Ilk goruldu" yazmali.
- S8b YAPILDI (yerel c5fd0e0): buildTodayOverview publishedToday ve new7Days publishFromSeen olanlari saymaz (2 satir). Telefonda "Yeni ilan" sayisi dusebilir, dogru.
- Yerel dal HEAD c5fd0e0; uzakta yalniz S1 (b4ea235). PUSH/DERLEME/MERGE YOK.
- Acik (S8): gun gruplari (dayGroupLabelForDay) hala publishDayMs ile kuruldugu icin ilk gorulenler "Bugun" altinda; secenek B (varsayilan): grup kalir, ilan kartina kucuk "Ilk goruldu" etiketi; secenek A: ayri grup. Kart uzerindeki tarih etiketinin yeri okunmadi.
- S8 SONRAKI: 14 gun geri serit (buildDayBuckets yalniz ileri dayCount=7), istatistik katlama, ilk 20 kayit.
