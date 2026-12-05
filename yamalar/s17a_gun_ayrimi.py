import os, sys
# S17a: gun ayrimi. Yayin tarihi etiketsiz ilanlarda (etiket yok = tarih okunamiyor) once
# URL / baslik / ozet icindeki acik tarih aranir; ancak o da yoksa ilk gorulme gunune dusulur.
# Dokunulan: yalniz CareerDashboardComponents.kt (3 parca) + yeni test dosyasi. cacheKey / onbellek koduna DOKUNMAZ.
# Kullanim: python3 s17a_gun_ayrimi.py app/src/main/java/com/cem/jarvis/CareerDashboardComponents.kt
# Parca tutmazsa HICBIR dosya degismez/olusmaz.
p = sys.argv[1]
d = os.path.dirname(os.path.abspath(p))
test_dir = os.path.normpath(os.path.join(d, "../../../../../test/java/com/cem/jarvis"))
test_path = os.path.join(test_dir, "CareerLooseDateTest.kt")
if os.path.exists(test_path):
    sys.exit("DURDU: CareerLooseDateTest.kt zaten var. Hicbir sey degismedi.")

HELPER = '''    private val looseUrlDateRegex = Regex("""/(20\\d{2})/(\\d{1,2})/(\\d{1,2})(?:/|$|\\?)""")
    private val looseDmyRegex = Regex("""(?<!\\d)(\\d{1,2})[./](\\d{1,2})[./](20\\d{2})(?!\\d)""")
    private val looseIsoRegex = Regex("""(?<!\\d)(20\\d{2})-(\\d{2})-(\\d{2})(?!\\d)""")

    private fun dayMsOrNull(y: Int, m: Int, d: Int): Long? {
        if (m !in 1..12 || d !in 1..31) return null
        return runCatching {
            val cal = Calendar.getInstance(istanbulTz, trLocale)
            cal.isLenient = false
            cal.clear()
            cal.set(y, m - 1, d)
            startOfDayMillis(cal.timeInMillis)
        }.getOrNull()
    }

    /**
     * Etiketsiz yayin tarihi tahmini: URL (/2026/12/03/), sonra baslik+ozetteki gg.aa.yyyy / yyyy-aa-gg.
     * Gelecek tarih (son basvuru), 120 gunden eski tarih ve `excluded` (baslangic/son gun) elenir; kalanin en yenisi.
     */
    fun looseDateDayMillis(
        title: String,
        snippet: String,
        url: String,
        nowMillis: Long,
        excluded: Set<Long>
    ): Long? {
        val today = startOfDayMillis(nowMillis)
        val oldest = today - TimeUnit.DAYS.toMillis(120)
        val fromUrl = looseUrlDateRegex.find(url)?.let { m ->
            dayMsOrNull(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        if (fromUrl != null && fromUrl in oldest..today && fromUrl !in excluded) return fromUrl
        val text = "$title $snippet".let { if (it.length > MAX_EXTRACT_CHARS) it.take(MAX_EXTRACT_CHARS) else it }
        val found = ArrayList<Long>()
        looseDmyRegex.findAll(text).forEach { m ->
            dayMsOrNull(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())?.let { found += it }
        }
        looseIsoRegex.findAll(text).forEach { m ->
            dayMsOrNull(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())?.let { found += it }
        }
        return found.filter { it in oldest..today && it !in excluded }.maxOrNull()
    }

'''

TEST = '''package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CareerLooseDateTest {
    private val now = 1_765_000_000_000L // 6 Aralik 2025
    private fun day(s: String) = CareerDashboardEngine.parseTurkishDateDayMillis(s)

    @Test
    fun readsDateFromUrl() {
        val r = CareerDashboardEngine.looseDateDayMillis("Ilan", "", "https://x.gov.tr/2025/12/03/duyuru", now, emptySet())
        assertEquals(day("03.12.2025"), r)
    }

    @Test
    fun skipsFutureDeadlineKeepsPast() {
        val r = CareerDashboardEngine.looseDateDayMillis(
            "Ilan", "Duyuru 02.12.2025 son basvuru 20.12.2025", "https://x.gov.tr/a", now, emptySet()
        )
        assertEquals(day("02.12.2025"), r)
    }

    @Test
    fun excludedAndMissingGiveNull() {
        val ex = setOfNotNull(day("02.12.2025"))
        assertNull(CareerDashboardEngine.looseDateDayMillis("Ilan", "02.12.2025", "https://x.gov.tr/a", now, ex))
        assertNull(CareerDashboardEngine.looseDateDayMillis("Ilan", "tarih yok", "https://x.gov.tr/a", now, emptySet()))
    }
}
'''

s = open(p, encoding="utf-8").read()
edits = [
("    fun formatDayWithWeekday(dayStartMs: Long): String {\n",
 HELPER + "    fun formatDayWithWeekday(dayStartMs: Long): String {\n"),
("            val parsedPublishDayMs = parseTurkishDateDayMillis(publishText)\n",
 "            val parsedPublishDayMs = parseTurkishDateDayMillis(publishText)\n"
 "                ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, nowMillis, setOfNotNull(startDayMs, deadlineDayMs))\n"),
("        return parseTurkishDateDayMillis(publishRaw)\n            ?: prefs?.let { CareerFirstSeenStore.peek(it, hit.url) }?.let(::startOfDayMillis)\n",
 "        val excluded = setOfNotNull(\n"
 "            parseTurkishDateDayMillis(meta?.startDate ?: extractStartDateText(hit.title, hit.snippet)),\n"
 "            parseTurkishDateDayMillis(meta?.deadlineDate ?: CareerListingParser.deadlineDate(notice))\n"
 "        )\n"
 "        return parseTurkishDateDayMillis(publishRaw)\n"
 "            ?: looseDateDayMillis(hit.title, hit.snippet, hit.url, System.currentTimeMillis(), excluded)\n"
 "            ?: prefs?.let { CareerFirstSeenStore.peek(it, hit.url) }?.let(::startOfDayMillis)\n"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Hicbir dosya degismedi." % (i, n))
for old, new in edits:
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
os.makedirs(test_dir, exist_ok=True)
open(test_path, "w", encoding="utf-8").write(TEST)
print("TAMAM: S17a 3 parca + 1 test dosyasi")
