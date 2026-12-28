package com.cem.jarvis.tools

import org.json.JSONArray
import org.json.JSONObject

data class Habit(val id: String, val name: String, val done: List<String>)

/** Araç ekranlarının JSON kayıt biçimi. Depolama çağıranındır (SharedPreferences "j"). */
object ToolJson {
    const val KEY_TX = "tool_budget_tx"
    const val KEY_LIMITS = "tool_budget_limits"
    const val KEY_HABITS = "tool_habits"
    const val KEY_CITY = "tool_weather_city"
    const val KEY_WEATHER = "tool_weather_cache"
    const val KEY_FOCUS_END = "tool_focus_end"
    const val KEY_FOCUS_ID = "tool_focus_id"
    const val KEY_FOCUS_LOG = "tool_focus_log"
    const val KEY_LETTER = "tool_letter_text"

    const val KEY_STUDY = "tool_study_log"
    const val KEY_MOCKS = "tool_study_mocks"
    const val KEY_DOCS = "tool_docs"
    const val KEY_COURSES = "tool_courses"
    const val KEY_NOTES = "tool_job_notes"

    /** Yedeğe giren anahtarlar. */
    val BACKUP_KEYS = listOf(KEY_TX, KEY_LIMITS, KEY_HABITS, KEY_CITY, KEY_FOCUS_LOG, KEY_LETTER,
        KEY_STUDY, KEY_MOCKS, KEY_DOCS, KEY_COURSES, KEY_NOTES)

    private fun array(raw: String?): JSONArray = runCatching { JSONArray(raw ?: "[]") }.getOrDefault(JSONArray())

    private fun objects(raw: String?): List<JSONObject> {
        val a = array(raw)
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    fun readTx(raw: String?): List<Tx> = objects(raw).mapNotNull { o ->
        val kurus = o.optLong("kurus", 0)
        val date = o.optString("date")
        if (kurus <= 0 || !Days.isValid(date)) null
        else Tx(
            o.optString("id"), o.optBoolean("income"), kurus, o.optString("category", "Diğer"),
            o.optString("note"), date, o.optBoolean("recurring")
        )
    }

    fun writeTx(list: List<Tx>): String = JSONArray().also { a ->
        list.forEach {
            a.put(
                JSONObject().put("id", it.id).put("income", it.income).put("kurus", it.kurus)
                    .put("category", it.category).put("note", it.note).put("date", it.dateIso)
                    .put("recurring", it.recurring)
            )
        }
    }.toString()

    fun readLimits(raw: String?): Map<String, Long> {
        val o = runCatching { JSONObject(raw ?: "{}") }.getOrDefault(JSONObject())
        val out = LinkedHashMap<String, Long>()
        for (k in o.keys()) o.optLong(k, 0).takeIf { it > 0 }?.let { out[k] = it }
        return out
    }

    fun writeLimits(limits: Map<String, Long>): String =
        JSONObject().also { o -> limits.forEach { (k, v) -> o.put(k, v) } }.toString()

    fun readHabits(raw: String?): List<Habit> = objects(raw).mapNotNull { o ->
        val name = o.optString("name").trim()
        if (name.isEmpty()) return@mapNotNull null
        val d = o.optJSONArray("done") ?: JSONArray()
        Habit(o.optString("id"), name, (0 until d.length()).map { d.optString(it) })
    }

    fun writeHabits(list: List<Habit>): String = JSONArray().also { a ->
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("done", JSONArray(it.done)))
        }
    }.toString()

    /**
     * Görev biçimi {"t": metin, "d": bitti, "due": tarih?, "rec": tekrar?, "day": ayın günü?}.
     * Tekrarlayan görev ilk kez tamamlanınca bir sonraki kopyası eklenir.
     */
    fun toggleTask(tasks: JSONArray, index: Int, todayIso: String): JSONArray {
        val o = tasks.optJSONObject(index) ?: return tasks
        val done = !o.optBoolean("d", false)
        o.put("d", done)
        val rule = Recurrence.fromId(o.optString("rec"))
        if (done && rule != Recurrence.NONE && !o.optBoolean("spawned", false)) {
            val due = o.optString("due").takeIf { Days.isValid(it) } ?: todayIso
            val anchor = o.optInt("day", due.substring(8).toInt())
            var next = rule.next(due, anchor)
            // Gecikmiş görev geçmişe değil ileriye kurulur.
            var guard = 0
            while (next != null && next <= todayIso && guard++ < 1000) next = rule.next(next, anchor)
            if (next != null) {
                o.put("spawned", true)
                tasks.put(
                    JSONObject().put("t", o.optString("t")).put("d", false).put("due", next)
                        .put("rec", rule.id).put("day", anchor)
                )
            }
        }
        return tasks
    }

    /** Aynı yedek iki kez içe aktarılınca görevler çoğalmasın. */
    fun mergeTasks(current: JSONArray, incoming: JSONArray): JSONArray {
        fun key(o: JSONObject) = o.optString("t") + "|" + o.optString("due") + "|" + o.optBoolean("d")
        val seen = (0 until current.length()).mapNotNull { current.optJSONObject(it) }.map { key(it) }.toHashSet()
        for (i in 0 until incoming.length()) {
            val o = incoming.optJSONObject(i) ?: continue
            if (seen.add(key(o))) current.put(o)
        }
        return current
    }
}
