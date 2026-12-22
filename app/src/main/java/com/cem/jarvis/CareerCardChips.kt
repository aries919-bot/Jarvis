package com.cem.jarvis

import android.content.Context
import android.view.View
import android.view.ViewGroup

/** Yalın ilan kartındaki çip metinleri (saf mantık, testli). */
object CareerCardChips {
    enum class Tone { DANGER, WARN, NEUTRAL, INFO, GOOD }
    data class Chip(val text: String, val tone: Tone)

    private val yearTail = Regex("""\s+\d{4}$""")

    /** "Bugün son gün", "Son: 23 Aralık (1 gün)", "Süresi doldu", "İptal edildi" ya da "Tarih ilanda". */
    fun deadline(formattedDate: String, remainingDays: Long?, isExpired: Boolean, cancelled: Boolean): Chip = when {
        cancelled -> Chip("İptal edildi", Tone.DANGER)
        isExpired -> Chip("Süresi doldu", Tone.DANGER)
        remainingDays == null || formattedDate == "--" -> Chip("Tarih ilanda", Tone.WARN)
        remainingDays == 0L -> Chip("Bugün son gün", Tone.DANGER)
        else -> Chip(
            "Son: ${formattedDate.replace(yearTail, "")} ($remainingDays gün)",
            if (remainingDays <= 3L) Tone.DANGER else if (remainingDays <= 7L) Tone.WARN else Tone.NEUTRAL
        )
    }

    /** "59 kişi" ya da null. Binlik noktası korunur ("1.200 kişi"). */
    fun quota(displayQuota: String?): Chip? {
        val digits = displayQuota.orEmpty().filter { it.isDigit() || it == '.' }.trim('.')
        if (digits.isBlank() || digits == "0") return null
        return Chip("$digits kişi", Tone.INFO)
    }

    fun quotaNumber(displayQuota: String?): Int =
        displayQuota.orEmpty().filter { it.isDigit() }.toIntOrNull() ?: 0

    fun summary(listingCount: Int, totalQuota: Int): String =
        if (totalQuota > 0) "$listingCount ilan · $totalQuota kadro" else "$listingCount ilan"
}

/** Çipleri satır sonunda alt satıra saran basit yerleşim. */
class WrapLayout(context: Context, private val hGap: Int, private val vGap: Int) : ViewGroup(context) {
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val maxW = MeasureSpec.getSize(widthSpec) - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == View.GONE) continue
            measureChild(c, MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED)
            if (x > 0 && x + c.measuredWidth > maxW) {
                x = 0
                y += rowH + vGap
                rowH = 0
            }
            x += c.measuredWidth + hGap
            rowH = maxOf(rowH, c.measuredHeight)
        }
        setMeasuredDimension(
            MeasureSpec.getSize(widthSpec),
            resolveSize(y + rowH + paddingTop + paddingBottom, heightSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxW = r - l - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == View.GONE) continue
            if (x > 0 && x + c.measuredWidth > maxW) {
                x = 0
                y += rowH + vGap
                rowH = 0
            }
            c.layout(paddingLeft + x, paddingTop + y, paddingLeft + x + c.measuredWidth, paddingTop + y + c.measuredHeight)
            x += c.measuredWidth + hGap
            rowH = maxOf(rowH, c.measuredHeight)
        }
    }
}
