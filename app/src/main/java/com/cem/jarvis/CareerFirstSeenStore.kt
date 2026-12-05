package com.cem.jarvis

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
