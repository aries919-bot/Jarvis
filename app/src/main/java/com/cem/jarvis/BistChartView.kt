package com.cem.jarvis

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.ColorUtils
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BistChartView(context: Context) : View(context) {
    private var points: List<FinanceChartPoint> = emptyList()
    private var selectedIndex: Int = -1
    var unitSuffix: String = " ₺"
    var showTimeInAxis: Boolean = false
    var onPointSelected: ((FinanceChartPoint?) -> Unit)? = null

    private val linePath = Path()
    private val fillPath = Path()
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val priceFmt = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale("tr", "TR")))
    private val dateFmt = SimpleDateFormat("dd MMM", Locale("tr", "TR"))
    private val timeDateFmt = SimpleDateFormat("dd MMM HH:mm", Locale("tr", "TR"))
    private val yearDateFmt = SimpleDateFormat("dd.MM.yy", Locale("tr", "TR"))

    private var cachedMin = 0.0
    private var cachedMax = 1.0
    private var lastGradientHeight = 0f
    private var lastIsPositive = true

    fun setSeries(
        data: List<FinanceChartPoint>,
        unitSuffix: String = this.unitSuffix,
        showTimeInAxis: Boolean = this.showTimeInAxis
    ) {
        this.unitSuffix = unitSuffix
        this.showTimeInAxis = showTimeInAxis
        points = data.filter { it.close.isFinite() && it.close > 0.0 }
        selectedIndex = -1
        lastGradientHeight = 0f
        if (points.isNotEmpty()) {
            var mn = Double.MAX_VALUE
            var mx = Double.MIN_VALUE
            for (p in points) {
                if (p.close < mn) mn = p.close
                if (p.close > mx) mx = p.close
            }
            if (mx - mn < 0.0001) {
                mn *= 0.99
                mx *= 1.01
            }
            cachedMin = mn
            cachedMax = mx
        }
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (points.size < 2 || width <= 0) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                updateSelectedFromX(event.x)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                selectedIndex = -1
                onPointSelected?.invoke(null)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateSelectedFromX(x: Float) {
        val padH = dp(12).toFloat()
        val usableW = (width - padH * 2f).coerceAtLeast(1f)
        val fraction = ((x - padH) / usableW).coerceIn(0f, 1f)
        val idx = Math.round(fraction * (points.size - 1)).coerceIn(0, points.size - 1)
        if (idx != selectedIndex) {
            selectedIndex = idx
            onPointSelected?.invoke(points[idx])
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val tokens = ThemeManager.current
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val padL = dp(12).toFloat()
        val padR = dp(12).toFloat()
        val padT = dp(18).toFloat()
        val padB = dp(24).toFloat()
        val chartW = (w - padL - padR).coerceAtLeast(1f)
        val chartH = (h - padT - padB).coerceAtLeast(1f)

        gridPaint.color = ColorUtils.setAlphaComponent(tokens.line, 180)
        gridPaint.strokeWidth = dp(1).toFloat()
        labelPaint.color = tokens.muted
        labelPaint.textSize = dp(10).toFloat()

        if (points.size < 2) {
            labelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Grafik için yeterli veri yok", w / 2f, h / 2f, labelPaint)
            return
        }

        val isPositive = points.last().close >= points.first().close
        val strokeColor = if (isPositive) tokens.green else tokens.red
        linePaint.color = strokeColor
        linePaint.strokeWidth = dp(2).toFloat()

        if (lastGradientHeight != chartH || lastIsPositive != isPositive) {
            lastGradientHeight = chartH
            lastIsPositive = isPositive
            fillPaint.shader = LinearGradient(
                0f, padT, 0f, padT + chartH,
                ColorUtils.setAlphaComponent(strokeColor, if (tokens.isLight) 60 else 85),
                ColorUtils.setAlphaComponent(strokeColor, 0),
                Shader.TileMode.CLAMP
            )
        }

        // Grid lines
        for (i in 0..2) {
            val gy = padT + chartH * (i / 2f)
            canvas.drawLine(padL, gy, padL + chartW, gy, gridPaint)
        }

        val span = (cachedMax - cachedMin).coerceAtLeast(0.0001)
        linePath.reset()
        fillPath.reset()

        var selX = 0f
        var selY = 0f
        val count = points.size
        for (i in 0 until count) {
            val p = points[i]
            val px = padL + chartW * (i.toFloat() / (count - 1).toFloat())
            val py = padT + chartH * (1f - ((p.close - cachedMin) / span).toFloat())
            if (i == 0) {
                linePath.moveTo(px, py)
                fillPath.moveTo(px, padT + chartH)
                fillPath.lineTo(px, py)
            } else {
                linePath.lineTo(px, py)
                fillPath.lineTo(px, py)
            }
            if (i == selectedIndex) {
                selX = px
                selY = py
            }
        }
        fillPath.lineTo(padL + chartW, padT + chartH)
        fillPath.close()

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)

        // Min / max & date axis labels
        val spanSec = points.last().timestampSeconds - points.first().timestampSeconds
        val axisFmt = when {
            showTimeInAxis -> timeDateFmt
            spanSec > 150L * 86_400L -> yearDateFmt
            else -> dateFmt
        }
        labelPaint.textAlign = Paint.Align.LEFT
        canvas.drawText(priceFmt.format(cachedMax) + unitSuffix, padL, padT - dp(4).toFloat(), labelPaint)
        canvas.drawText(axisFmt.format(Date(points.first().timestampSeconds * 1000L)), padL, h - dp(6).toFloat(), labelPaint)
        labelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(priceFmt.format(cachedMin) + unitSuffix, padL + chartW, padT + chartH - dp(4).toFloat(), labelPaint)
        canvas.drawText(axisFmt.format(Date(points.last().timestampSeconds * 1000L)), padL + chartW, h - dp(6).toFloat(), labelPaint)

        // Interactive crosshair
        if (selectedIndex in 0 until count) {
            crosshairPaint.color = ColorUtils.setAlphaComponent(tokens.text, 140)
            crosshairPaint.strokeWidth = dp(1).toFloat()
            canvas.drawLine(selX, padT, selX, padT + chartH, crosshairPaint)
            dotPaint.color = tokens.bg
            canvas.drawCircle(selX, selY, dp(6).toFloat(), dotPaint)
            dotPaint.color = strokeColor
            canvas.drawCircle(selX, selY, dp(4).toFloat(), dotPaint)
        }
    }

    private fun dp(v: Int): Int = Ui.dp(context, v)
}
