import os, sys
# S9: ilk gorulme gunu KALICI sabitlenir (URL basina bir kez yazilir, guncellenmez).
# Yeni dosyalar: CareerFirstSeenStore.kt + CareerFirstSeenStoreTest.kt. Duzenleme: CareerDashboardComponents.kt (4 parca).
# Kullanim: python3 s9.py app/src/main/java/com/cem/jarvis/CareerDashboardComponents.kt
# Parca tutmazsa HICBIR dosya degismez/olusmaz.
p = sys.argv[1]
d = os.path.dirname(os.path.abspath(p))
store_path = os.path.join(d, "CareerFirstSeenStore.kt")
test_dir = os.path.normpath(os.path.join(d, "../../../../../test/java/com/cem/jarvis"))
test_path = os.path.join(test_dir, "CareerFirstSeenStoreTest.kt")
if os.path.exists(store_path):
    sys.exit("DURDU: CareerFirstSeenStore.kt zaten var. Hicbir sey degismedi.")

STORE = '''package com.cem.jarvis

import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Ilanin ilk gorulme zamani URL basina BIR KEZ yazilir ve bir daha degismez.
 * Yayin/basvuru tarihi okunamayan ilan ilk bulundugu gunde kalir; yenilemeyle ileri kaymaz.
 */
object CareerFirstSeenStore {
    private const val KEY = "career_first_seen_v1"
    private const val MAX_AGE_MS = 180L * 24L * 60L * 60L * 1000L
    private val lock = Any()
    private var cache: HashMap<String, Long>? = null
    private var dirty = false

    /** Saf karar: kayit varsa o; yoksa aday gecerliyse (0 < aday <= simdi) kendisi, degilse simdi. */
    fun decide(existing: Long?, candidateMs: Long, nowMs: Long): Long {
        if (existing != null && existing > 0L) return existing
        return if (candidateMs in 1L..nowMs) candidateMs else nowMs
    }

    private fun load(prefs: SharedPreferences): HashMap<String, Long> {
        cache?.let { return it }
        val map = HashMap<String, Long>()
        runCatching {
            val o = JSONObject(prefs.getString(KEY, "{}").orEmpty())
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = o.optLong(k, 0L)
                if (v > 0L) map[k] = v
            }
        }
        cache = map
        return map
    }

    /** Yazmadan okur. */
    fun peek(prefs: SharedPreferences, url: String): Long? = synchronized(lock) { load(prefs)[url] }

    /** Kayit varsa onu doner; yoksa yazar ve doner. */
    fun pin(prefs: SharedPreferences, url: String, candidateMs: Long, nowMs: Long): Long {
        if (url.isBlank()) return decide(null, candidateMs, nowMs)
        synchronized(lock) {
            val map = load(prefs)
            val existing = map[url]
            val v = decide(existing, candidateMs, nowMs)
            if (existing == null) {
                map[url] = v
                dirty = true
            }
            return v
        }
    }

    /** Yeni kayit varsa diske yazar; 180 gunden eskileri atar. */
    fun flush(prefs: SharedPreferences, nowMs: Long) {
        synchronized(lock) {
            if (!dirty) return
            val map = load(prefs)
            map.entries.removeAll { nowMs - it.value > MAX_AGE_MS }
            val o = JSONObject()
            map.forEach { (k, v) -> o.put(k, v) }
            prefs.edit().putString(KEY, o.toString()).apply()
            dirty = false
        }
    }
}
'''

TEST = '''package com.cem.jarvis

import org.junit.Assert.assertEquals
import org.junit.Test

class CareerFirstSeenStoreTest {
    @Test
    fun keepsExistingValue() {
        assertEquals(100L, CareerFirstSeenStore.decide(100L, 500L, 900L))
    }

    @Test
    fun usesValidCandidate() {
        assertEquals(500L, CareerFirstSeenStore.decide(null, 500L, 900L))
    }

    @Test
    fun fallsBackToNow() {
        assertEquals(900L, CareerFirstSeenStore.decide(null, 0L, 900L))
        assertEquals(900L, CareerFirstSeenStore.decide(null, 5000L, 900L))
    }
}
'''

s = open(p, encoding="utf-8").read()
edits = [
("        for ((hit, seenAt, dupCount) in merged) {\n",
 "        for ((hit, seenAtRaw, dupCount) in merged) {\n"),
("            val startDayMs = parseTurkishDateDayMillis(startText)\n",
 "            // S9: ilk gorulme gunu kalici; yenilemeyle kaymaz.\n"
 "            val seenAt = CareerFirstSeenStore.pin(prefs, hit.url, seenAtRaw, nowMillis)\n"
 "            val startDayMs = parseTurkishDateDayMillis(startText)\n"),
("        return out\n    }\n\n    fun buildDayBuckets(\n",
 "        CareerFirstSeenStore.flush(prefs, nowMillis)\n        return out\n    }\n\n    fun buildDayBuckets(\n"),
("        return parseTurkishDateDayMillis(publishRaw)\n",
 "        return parseTurkishDateDayMillis(publishRaw)\n"
 "            ?: prefs?.let { CareerFirstSeenStore.peek(it, hit.url) }?.let(::startOfDayMillis)\n"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Hicbir dosya degismedi." % (i, n))
for old, new in edits:
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
open(store_path, "w", encoding="utf-8").write(STORE)
os.makedirs(test_dir, exist_ok=True)
open(test_path, "w", encoding="utf-8").write(TEST)
print("TAMAM: S9 4 parca + 2 yeni dosya")
