package com.cem.jarvis.tools

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/** "yyyy-MM-dd" gün hesapları. minSdk 24 olduğu için java.time kullanılmaz. */
object Days {
    private val pattern = Regex("(\\d{4})-(\\d{2})-(\\d{2})")

    private fun calendar(year: Int, month: Int, day: Int): GregorianCalendar =
        GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month - 1, day)
        }

    private fun format(c: Calendar): String = "%04d-%02d-%02d".format(
        java.util.Locale.ROOT,
        c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)
    )

    private fun toCalendar(iso: String): GregorianCalendar? {
        val m = pattern.matchEntire(iso.trim()) ?: return null
        val (y, mo, d) = m.destructured
        val c = calendar(y.toInt(), mo.toInt(), d.toInt())
        return if (format(c) == iso.trim()) c else null
    }

    fun isValid(iso: String): Boolean = toCalendar(iso) != null

    fun today(nowMs: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): String =
        format(GregorianCalendar(zone).apply { timeInMillis = nowMs })

    fun plus(iso: String, days: Int): String {
        val c = toCalendar(iso) ?: return iso
        c.add(Calendar.DAY_OF_MONTH, days)
        return format(c)
    }

    /** 0 = Pazartesi ... 6 = Pazar */
    fun weekday(iso: String): Int = toCalendar(iso)?.let { (it.get(Calendar.DAY_OF_WEEK) + 5) % 7 } ?: 0

    fun daysInMonth(year: Int, month: Int): Int = calendar(year, month, 1).getActualMaximum(Calendar.DAY_OF_MONTH)

    fun of(year: Int, month: Int, day: Int): String = format(calendar(year, month, day))

    /** "31.12.2027" veya "2027-12-31" -> "2027-12-31"; geçersizse null. */
    fun parse(raw: String): String? {
        val text = raw.trim()
        if (isValid(text)) return text
        val m = Regex("(\\d{1,2})[./](\\d{1,2})[./](\\d{4})").matchEntire(text) ?: return null
        val (d, mo, y) = m.destructured
        val iso = "%s-%02d-%02d".format(java.util.Locale.ROOT, y, mo.toInt(), d.toInt())
        return iso.takeIf { isValid(it) }
    }

    fun pretty(iso: String): String = if (isValid(iso)) "${iso.substring(8)}.${iso.substring(5, 7)}.${iso.substring(0, 4)}" else iso
}

enum class Recurrence(val id: String, val label: String) {
    NONE("none", "Tek seferlik"),
    DAILY("daily", "Her gün"),
    WEEKDAYS("weekdays", "Hafta içi"),
    WEEKLY("weekly", "Haftalık"),
    MONTHLY("monthly", "Aylık");

    companion object {
        fun fromId(raw: String?): Recurrence = values().firstOrNull { it.id == raw } ?: NONE
    }

    /**
     * Bir sonraki tarih. [anchorDay] aylık kuralın asıl günüdür: 31'inde kurulan görev
     * Şubat'ta 28'e iner ama Mart'ta yeniden 31'ine döner.
     */
    fun next(fromIso: String, anchorDay: Int = 0): String? {
        if (this == NONE || !Days.isValid(fromIso)) return null
        return when (this) {
            DAILY -> Days.plus(fromIso, 1)
            WEEKDAYS -> {
                var d = Days.plus(fromIso, 1)
                while (Days.weekday(d) >= 5) d = Days.plus(d, 1)
                d
            }
            WEEKLY -> Days.plus(fromIso, 7)
            MONTHLY -> {
                var y = fromIso.substring(0, 4).toInt()
                var m = fromIso.substring(5, 7).toInt() + 1
                if (m > 12) {
                    m = 1
                    y++
                }
                val day = if (anchorDay in 1..31) anchorDay else fromIso.substring(8).toInt()
                Days.of(y, m, minOf(day, Days.daysInMonth(y, m)))
            }
            NONE -> null
        }
    }
}

data class HabitStats(
    val doneToday: Boolean,
    val current: Int,
    val longest: Int,
    /** En eskiden bugüne son 7 gün. */
    val last7: List<Pair<String, Boolean>>
)

object Habits {
    fun stats(completed: Collection<String>, todayIso: String): HabitStats {
        val dates = completed.filter { Days.isValid(it) }.toSortedSet()
        val done = todayIso in dates
        var cursor = if (done) todayIso else Days.plus(todayIso, -1)
        var current = 0
        while (cursor in dates) {
            current++
            cursor = Days.plus(cursor, -1)
        }
        var longest = 0
        var run = 0
        var previous: String? = null
        for (d in dates) {
            run = if (previous != null && Days.plus(previous, 1) == d) run + 1 else 1
            longest = maxOf(longest, run)
            previous = d
        }
        val last7 = (6 downTo 0).map { Days.plus(todayIso, -it) }.map { it to (it in dates) }
        return HabitStats(done, current, longest, last7)
    }
}

data class AgendaEvent(val dateIso: String, val title: String, val detail: String)

data class MonthCell(val dateIso: String, val day: Int, val inMonth: Boolean)

object MonthGrid {
    /** Pazartesiyle başlayan tam haftalar. */
    fun cells(year: Int, month: Int): List<MonthCell> {
        val first = Days.of(year, month, 1)
        val offset = Days.weekday(first)
        val total = (offset + Days.daysInMonth(year, month) + 6) / 7 * 7
        return (0 until total).map {
            val iso = Days.plus(first, it - offset)
            MonthCell(iso, iso.substring(8).toInt(), iso.substring(5, 7).toInt() == month)
        }
    }
}
