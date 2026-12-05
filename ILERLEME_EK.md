# ILERLEME_EK (S7 ve sonrasi; ILERLEME.md ile birlikte oku, oturum sonunda ILERLEME'ye katlanir)

- S7 YAPILDI (60ec880): CareerExpandedEligibility.evaluate 96 girisli LRU onbellek (evaluateUncached). TELEFONDA: ayrinti ikinci acilista titreme azalmali; azalmazsa ayrinti render kodu okunacak.
- S8a YAPILDI (8ead349 + dfd89ac): publishFromSeen, CareerDayEvent.label ("Ilk goruldu"), CareerActivity 3 yerde ev.label.
- S8b YAPILDI (c5fd0e0): Yeni ilan sayaci ve 7 gun grafigi ilk gorulmeleri saymaz.
- Kartta yayin satiri zaten dogru; gun gruplari publishDayMs ile, bilerek birakildi.
- S8c YAPILDI (b4d753f): collectRichListings(recentExpiredDays), buildDayBuckets(daysBack), "Suresi doldu" etiketi.
- S8d YAPILDI (8cbfa70): serit 14 gun geri + 14 ileri, kaydirmali, varsayilan secim bugun (indeks 14).
- 5 Aralik: Cem onayladi, S1-S8d PUSH EDILDI (b4ea235..8cbfa70, 12 commit; main'e merge YOK). Derleme baslatildi: gh run 47512837007 (Android APK, dal is/nitelik-yas-iptal). Sonuc bekleniyor. Yesilse APK: https://github.com/aries919-bot/Jarvis/releases/download/test-apk/Aries.apk. Kirmizi ise: gh run view 47512837007 --log-failed | grep "^e: \|error:\|FAILED" | head, hata satirina gore duzeltme yamasi yaz.
- TELEFON TESTI (derleme sonrasi): SBB ilaninda beyaz ekran yok; sohbette klavye kapanmiyor; iptal ilan kartinda "Iptal edildi"; ikinci cip satiri adlari; Kariyer ikinci giriste "hizli"; soguk acilista siyah kare yok; ayrinti ikinci acilista titreme azaldi; serit kayiyor, bugun secili, gecmis gunlerde "Suresi doldu"; yayin tarihsiz ilanda "Ilk goruldu"; "Yeni ilan" sayisi.
- SIRADA: istatistik katlama, ilk 20 kayit + "Daha fazla", menu tasima (Gelismis Filtre, Haritada Ara, Kaynak Kontrolu).
