import sys
# S8d: gun seridi 14 gun geri + 14 gun ileri, yatay kaydirmali, acilista bugun secili.
# Onkosul: S8c uygulanmis olmali (daysBack, recentExpiredDays). Parca tutmazsa dosyayi degistirmez.
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
edits = [
("    private var selectedCalendarDayOffset: Int = 0\n",
 "    private var selectedCalendarDayOffset: Int = 14 // S8d: serit 14 gun geriden baslar, 14 = bugun\n"),
("            richListings = filteredRich\n"
 "            dayBuckets = CareerDashboardEngine.buildDayBuckets(filteredRich, dayCount = 7, nowMillis = nowMs)\n",
 "            richListings = filteredRich\n"
 "            val pastExpiredRich = CareerDashboardEngine.collectRichListings(prefs, hits, nowMs, recentExpiredDays = 14).filter {\n"
 "                CareerCityFilter.matchesLocation(it.hit.title, it.hit.snippet, it.hit.url, placeText) &&\n"
 "                    CareerDashboardEngine.matchesTargetMode(prefs, it.hit, targetMode, cvSnapshot)\n"
 "            }\n"
 "            dayBuckets = CareerDashboardEngine.buildDayBuckets(\n"
 "                filteredRich + pastExpiredRich, dayCount = 14, nowMillis = nowMs, daysBack = 14\n"
 "            )\n"),
("            stripRow.addView(dayCell, LinearLayout.LayoutParams(0, -2, 1f).apply {\n"
 "                if (idx < buckets.lastIndex) rightMargin = dp(4)\n"
 "            })\n"
 "        }\n"
 "        card.addView(stripRow)\n",
 "            stripRow.addView(dayCell, LinearLayout.LayoutParams(dp(46), -2).apply {\n"
 "                if (idx < buckets.lastIndex) rightMargin = dp(4)\n"
 "            })\n"
 "        }\n"
 "        val stripScroll = HorizontalScrollView(this).apply {\n"
 "            isHorizontalScrollBarEnabled = false\n"
 "            overScrollMode = android.view.View.OVER_SCROLL_NEVER\n"
 "            addView(stripRow)\n"
 "        }\n"
 "        card.addView(stripScroll)\n"
 "        stripScroll.post {\n"
 "            stripRow.getChildAt(selectedCalendarDayOffset)?.let { stripScroll.scrollTo((it.left - dp(70)).coerceAtLeast(0), 0) }\n"
 "        }\n"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % (i, n))
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
print("TAMAM: S8d 3 parca uygulandi")
