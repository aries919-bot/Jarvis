import sys
# S8c: gecmis gunler icin VERI tarafi (ekran degismez; varsayilanlar eski davranis).
#  - collectRichListings(recentExpiredDays): >0 ise YALNIZ son N gunde suresi dolan ilanlari dondurur.
#  - buildDayBuckets(daysBack): bugunden once N gun ekler; bugun indeksi = daysBack.
#  - suresi dolan ilanlar yalniz DEADLINE olayi uretir; etiketi 'Suresi doldu'.
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
edits = [
("        searchHits: List<Net.Hit>,\n        nowMillis: Long = System.currentTimeMillis()\n    ): List<CareerRichListing> {\n",
 "        searchHits: List<Net.Hit>,\n        nowMillis: Long = System.currentTimeMillis(),\n        recentExpiredDays: Int = 0\n    ): List<CareerRichListing> {\n"),
("            if (deadlineSummary.isExpired) continue\n",
 "            if (deadlineSummary.isExpired != (recentExpiredDays > 0)) continue\n"),
("            val deadlineDayMs = parseTurkishDateDayMillis(deadlineText)\n",
 "            val deadlineDayMs = parseTurkishDateDayMillis(deadlineText)\n"
 "            if (recentExpiredDays > 0 &&\n"
 "                (deadlineDayMs == null ||\n"
 "                    deadlineDayMs < startOfDayMillis(nowMillis) - TimeUnit.DAYS.toMillis(recentExpiredDays.toLong()))\n"
 "            ) continue\n"),
("        nowMillis: Long = System.currentTimeMillis(),\n        deadlineOnly: Boolean = false\n    ): List<CareerDayBucket> {\n",
 "        nowMillis: Long = System.currentTimeMillis(),\n        deadlineOnly: Boolean = false,\n        daysBack: Int = 0\n    ): List<CareerDayBucket> {\n"),
("        val out = ArrayList<CareerDayBucket>(dayCount)\n        for (offset in 0 until dayCount) {\n",
 "        val out = ArrayList<CareerDayBucket>(dayCount + daysBack)\n        for (offset in -daysBack until dayCount) {\n"),
("                if (!deadlineOnly && item.startDayMs == dayStart) {\n",
 "                if (!deadlineOnly && !item.deadlineSummary.isExpired && item.startDayMs == dayStart) {\n"),
("                if (!deadlineOnly && item.publishDayMs == dayStart) {\n",
 "                if (!deadlineOnly && !item.deadlineSummary.isExpired && item.publishDayMs == dayStart) {\n"),
("        get() = if (kind == CareerDayEventKind.PUBLISH && listing.publishFromSeen) \"İlk görüldü\" else kind.label\n",
 "        get() = when {\n"
 "            kind == CareerDayEventKind.PUBLISH && listing.publishFromSeen -> \"İlk görüldü\"\n"
 "            kind == CareerDayEventKind.DEADLINE && listing.deadlineSummary.isExpired -> \"Süresi doldu\"\n"
 "            else -> kind.label\n"
 "        }\n"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % (i, n))
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
print("TAMAM: S8c 8 parca uygulandi")
