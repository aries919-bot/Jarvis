import sys
# S17c: gun ayrimi, 2. vekil. S17a'dan SONRA uygulanir (onun metnine dayanir).
# Kamu ilani basliklari yilsiz aralik tasir: "( 5 Aralik - 22 Aralik)". Baska yayin tarihi bulunamazsa,
# bugunden BUYUK OLMAYAN basvuru baslangic gunu yayin gunu sayilir; ondan sonra ilk gorulme.
# Ayni gun hem "Basliyor" hem "Yayimlandi" olayi cikmasin diye PUBLISH, baslangic gunuyle ayni gunde atlanir.
# Dokunulan: yalniz CareerDashboardComponents.kt (4 parca). cacheKey / onbellek koduna DOKUNMAZ.
# Kullanim: python3 s17c_baslangic_vekil.py app/src/main/java/com/cem/jarvis/CareerDashboardComponents.kt
# Parca tutmazsa dosya degismez.
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
edits = [
# 1) liste olusturma: baslangic gunu vekil
("                ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, nowMillis, setOfNotNull(startDayMs, deadlineDayMs))\n",
 "                ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, nowMillis, setOfNotNull(startDayMs, deadlineDayMs))\n"
 "                ?: startDayMs?.takeIf { it <= startOfDayMillis(nowMillis) }\n"),
# 2) gun serisi: ayni gun PUBLISH + START cift olmasin
("                if (!deadlineOnly && !item.deadlineSummary.isExpired && item.publishDayMs == dayStart) {\n",
 "                if (!deadlineOnly && !item.deadlineSummary.isExpired && item.publishDayMs == dayStart &&\n"
 "                    item.startDayMs != dayStart\n"
 "                ) {\n"),
# 3-4) publishDayMillisForHit (liste gun basligi)
("        val excluded = setOfNotNull(\n"
 "            parseTurkishDateDayMillis(meta?.startDate ?: extractStartDateText(hit.title, hit.snippet)),\n",
 "        val startDay = parseTurkishDateDayMillis(meta?.startDate ?: extractStartDateText(hit.title, hit.snippet))\n"
 "        val excluded = setOfNotNull(\n"
 "            startDay,\n"),
("            ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, System.currentTimeMillis(), excluded)\n",
 "            ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, System.currentTimeMillis(), excluded)\n"
 "            ?: startDay?.takeIf { it <= startOfDayMillis(System.currentTimeMillis()) }\n"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali; S17a uygulandi mi?). Dosya degismedi." % (i, n))
for old, new in edits:
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
print("TAMAM: S17c 4 parca")
