package com.cem.jarvis

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.core.graphics.ColorUtils

// ============================================================
// RENKLER: Tüm renkler merkezi ThemeManager jetonlarından okunur.
// ============================================================
object Pal {
    val tokens: ThemeTokens get() = ThemeManager.current
    val BG: String get() = tokens.bgHex
    val CARD: String get() = tokens.cardHex
    val CARD2: String get() = tokens.card2Hex
    val RAISED: String get() = tokens.raisedHex
    val LINE: String get() = tokens.lineHex
    val TEXT: String get() = tokens.textHex
    val MUTED: String get() = tokens.mutedHex
    val WHITE: String get() = tokens.textHex
    val GREEN: String get() = tokens.greenHex
    val RED: String get() = tokens.redHex
    val AMBER: String get() = tokens.amberHex
    val BLUE: String get() = tokens.blueHex
    val ACCENT: String get() = tokens.accentHex
    val ACCENT_TEXT: String get() = tokens.accentTextHex
    val ON_ACCENT: String get() = tokens.onAccentHex
    val ACCENT_SOFT: String get() = tokens.accentSoftHex
    val BUBBLE_ME: String get() = tokens.bubbleMeHex
}

object Tok {
    const val MIN_TOUCH_DP = 48
    const val R_CARD = 16
    const val R_SHEET = 24
    const val R_CONTROL = 12
    const val R_PILL = 22
    const val R_TAB = 12
    const val T_CAPTION = 12f
    const val T_BODY = 15f
    const val T_TITLE = 18f
}

// ============================================================
// Aries Küresi: Parçacık küresi + iki yörünge halkası + merkezde ♈ sembolü.
// Tüm renkler aktif temadan okunur; onDraw içinde bellek ayrılmaz.
// ============================================================
class HoloView(c: Context) : View(c) {
    var state: Int = 0
        set(v) {
            field = v
            invalidate()
        }
    var animated: Boolean = true
        set(v) {
            field = v
            invalidate()
        }
    var level: Float = 0f
    var dotScale: Float = 1f

    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
    }
    private val glowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val orbitP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val ramP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val orbitRect1 = RectF()
    private val orbitRect2 = RectF()
    private val ramPath = Path()
    private var glowSig = ""
    private var glowR = 0f

    private var t = 0f
    private var sc = 0.9f
    private val n: Int
    private val px: FloatArray
    private val py: FloatArray
    private val pz: FloatArray
    private val pr: IntArray
    private val qx = FloatArray(30)
    private val qy = FloatArray(30)
    private val qz = FloatArray(30)

    fun refreshTheme() {
        glowSig = ""
        rebuildVisualCache()
        invalidate()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        glowSig = ""
        rebuildVisualCache()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && animated && isAttachedToWindow && ThemeManager.shouldAnimate(context)) {
            postInvalidateOnAnimation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (animated && isShown && ThemeManager.shouldAnimate(context)) {
            postInvalidateOnAnimation()
        }
    }

    init {
        val xs = ArrayList<Float>()
        val ys = ArrayList<Float>()
        val zs = ArrayList<Float>()
        val rs = ArrayList<Int>()
        val rows = 15
        for (ri in 0 until rows) {
            val lat = -Math.PI / 2 + Math.PI * (ri + 0.5) / rows
            val y = Math.sin(lat)
            val rr = Math.cos(lat)
            val cnt = maxOf(5, Math.round(30 * rr).toInt())
            for (j in 0 until cnt) {
                val lon = 2 * Math.PI * j / cnt + (ri % 2) * Math.PI / cnt
                xs.add((Math.cos(lon) * rr).toFloat())
                ys.add(y.toFloat())
                zs.add((Math.sin(lon) * rr).toFloat())
                rs.add(ri)
            }
        }
        n = xs.size
        px = xs.toFloatArray()
        py = ys.toFloatArray()
        pz = zs.toFloatArray()
        pr = rs.toIntArray()
    }

    private fun rebuildVisualCache() {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val tokens = ThemeManager.current
        val sig = "${width}x$height:${tokens.resolvedMode.id}:${tokens.accentChoice.id}:$state"
        if (sig == glowSig) return
        glowSig = sig

        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) / 2f - 4f
        glowR = r * 0.96f
        val haloColor = if (state == 3) tokens.green else tokens.accent
        val haloAlpha = if (tokens.isLight) 48 else (105 * tokens.glowStrength).toInt().coerceIn(40, 125)
        glowP.shader = RadialGradient(
            cx, cy, glowR.coerceAtLeast(1f),
            intArrayOf(
                ColorUtils.setAlphaComponent(haloColor, haloAlpha),
                ColorUtils.setAlphaComponent(tokens.glowSecondary, haloAlpha / 2),
                ColorUtils.setAlphaComponent(haloColor, 0)
            ),
            floatArrayOf(0.15f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        val ow = r * 0.88f
        val oh = r * 0.31f
        orbitRect1.set(cx - ow, cy - oh, cx + ow, cy + oh)
        orbitRect2.set(cx - ow * 0.94f, cy - oh * 0.92f, cx + ow * 0.94f, cy + oh * 0.92f)

        val sym = r * 0.27f
        ramPath.reset()
        ramPath.moveTo(cx, cy + sym * 0.82f)
        ramPath.lineTo(cx, cy - sym * 0.12f)
        ramPath.cubicTo(
            cx - sym * 0.04f, cy - sym * 0.78f,
            cx - sym * 0.95f, cy - sym * 0.95f,
            cx - sym * 0.88f, cy - sym * 0.22f
        )
        ramPath.moveTo(cx, cy - sym * 0.12f)
        ramPath.cubicTo(
            cx + sym * 0.04f, cy - sym * 0.78f,
            cx + sym * 0.95f, cy - sym * 0.95f,
            cx + sym * 0.88f, cy - sym * 0.22f
        )
    }

    private fun hash(i: Int): Double {
        val v = Math.sin(i * 12.9898) * 43758.5453
        return v - Math.floor(v)
    }

    private fun put(cv: Canvas, x: Float, y: Float, size: Float, a: Int, col: Int) {
        dot.color = col
        dot.alpha = a.coerceIn(0, 255)
        cv.drawCircle(x, y, size, dot)
    }

    override fun onDraw(cv: Canvas) {
        rebuildVisualCache()
        val canMove = animated && ThemeManager.shouldAnimate(context)
        if (canMove) {
            t += when (state) {
                2 -> 0.045f
                1 -> 0.04f
                5 -> 0.035f
                4, 6 -> 0.03f
                else -> 0.02f
            }
        }
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) / 2f - 4f
        if (r <= 8f) return

        val tokens = ThemeManager.current
        cv.drawCircle(cx, cy, glowR, glowP)

        val target = when (state) {
            0 -> 0.84f
            1 -> 0.98f
            2 -> 0.92f
            3 -> 1.02f
            4 -> 0.88f
            5 -> 0.98f
            6 -> 0.90f
            else -> 0.88f
        }
        sc += if (canMove) (target - sc) * 0.06f else (target - sc)
        if (level > 0.01f) level *= 0.88f else level = 0f
        val lv = level.toDouble()
        val u = r * 0.76f * sc * (1f + level * 0.1f)
        val dotColor = when {
            state == 3 -> tokens.green
            state == 1 || state == 2 -> tokens.accentText
            else -> tokens.accent
        }
        lineP.color = tokens.accentText
        val ds = maxOf(1.3f, r * 0.0085f) * dotScale
        val rot = t * 0.5
        val cr = Math.cos(rot)
        val sr = Math.sin(rot)
        val tilt = 0.35
        val ct = Math.cos(tilt)
        val st = Math.sin(tilt)

        // İki kesişen yörünge halkası (Ultra Purple referans küresi)
        val ringAlpha = if (tokens.isLight) 115 else 155
        orbitP.strokeWidth = maxOf(1.5f, r * 0.012f)
        orbitP.color = ColorUtils.setAlphaComponent(tokens.accent, ringAlpha)
        cv.save()
        cv.rotate(-22f + if (canMove) (t * 8f) % 360f else 0f, cx, cy)
        cv.drawOval(orbitRect1, orbitP)
        cv.restore()

        orbitP.color = ColorUtils.setAlphaComponent(tokens.blue, (ringAlpha * 0.85f).toInt())
        cv.save()
        cv.rotate(26f - if (canMove) (t * 6f) % 360f else 0f, cx, cy)
        cv.drawOval(orbitRect2, orbitP)
        cv.restore()

        if (state == 6) {
            val m = 30
            for (k in 0 until m) {
                val i = k * n / m
                val x0 = px[i].toDouble()
                val y0 = py[i].toDouble()
                val z0 = pz[i].toDouble()
                val xr = x0 * cr + z0 * sr
                val zr = -x0 * sr + z0 * cr
                qx[k] = xr.toFloat()
                qy[k] = (y0 * ct - zr * st).toFloat()
                qz[k] = (y0 * st + zr * ct).toFloat()
            }
            val prog = (t * 0.3) % 1.0
            for (k in 0 until m) {
                for (l in k + 1 until m) {
                    val dx = qx[k] - qx[l]
                    val dy = qy[k] - qy[l]
                    val dz = qz[k] - qz[l]
                    if (dx * dx + dy * dy + dz * dz < 0.8f && hash(k * m + l) < prog * 1.15) {
                        val dep = ((qz[k] + qz[l]) / 4f + 0.5f).coerceIn(0f, 1f)
                        lineP.alpha = (40 + 160 * dep).toInt()
                        cv.drawLine(cx + qx[k] * u, cy + qy[k] * u, cx + qx[l] * u, cy + qy[l] * u, lineP)
                    }
                }
            }
            for (k in 0 until m) {
                val dep = ((qz[k] + 1f) / 2f).coerceIn(0f, 1f)
                put(cv, cx + qx[k] * u, cy + qy[k] * u, ds * (1f + 1.2f * dep), (90 + 165 * dep).toInt(), dotColor)
            }
        } else {
            val scan = (t * 1.6) % (2 * Math.PI) - Math.PI
            val ph = (t * 0.5) % 1.0
            val scr = maxOf(0.0, 1.0 - ph * 2.2)
            for (i in 0 until n) {
                var x0 = px[i].toDouble()
                var y0 = py[i].toDouble()
                var z0 = pz[i].toDouble()
                var rad = 1.0
                var boost = 0.0
                var vis = 1.0
                val lon = Math.atan2(z0, x0)
                if (state == 0) {
                    rad = 1.0 + 0.025 * Math.sin(t * 2.6)
                } else if (state == 1) {
                    rad = 1.0 + (0.04 + lv * 0.35) * Math.sin(pr[i] * 0.9 - t * 6.0)
                } else if (state == 4) {
                    val w = 0.45 * Math.sin(lon * 2 + t * 2.5)
                    boost = maxOf(0.0, 1.0 - Math.abs(y0 - w) / 0.35)
                    vis = 0.15 + 0.85 * boost
                    y0 += 0.12 * Math.sin(lon * 3 - t * 3.0)
                } else if (state == 5) {
                    var dl = Math.abs(lon - scan)
                    if (dl > Math.PI) dl = 2 * Math.PI - dl
                    boost = maxOf(0.0, 1.0 - dl / 0.4)
                } else if (state == 2) {
                    val wv = Math.sin(pr[i] * 0.7 - t * 7.0)
                    rad = 1.0 + (0.04 + lv * 0.3) * wv
                    boost = maxOf(0.0, wv) * 0.7
                } else if (state == 3) {
                    x0 += scr * 0.6 * (hash(i) - 0.5)
                    y0 += scr * 0.6 * (hash(i + 500) - 0.5)
                    z0 += scr * 0.6 * (hash(i + 900) - 0.5)
                }
                val xr = x0 * cr + z0 * sr
                val zr = -x0 * sr + z0 * cr
                val yt = y0 * ct - zr * st
                val zt = y0 * st + zr * ct
                val dep = ((zt + 1) / 2).coerceIn(0.0, 1.0)
                val a = ((35 + 180 * dep) * vis + 110 * boost).toInt()
                val sz = ds * (0.55f + 0.85f * dep.toFloat() + 0.75f * boost.toFloat())
                put(cv, cx + (xr * rad * u).toFloat(), cy + (yt * rad * u).toFloat(), sz, a, dotColor)
            }
        }

        // Merkezde Aries ♈ işareti (ince parlayan çizgi)
        val symColor = if (state == 3) tokens.green else tokens.text
        if (!tokens.isLight) {
            ramP.strokeWidth = maxOf(4f, r * 0.048f)
            ramP.color = ColorUtils.setAlphaComponent(if (state == 3) tokens.green else tokens.accent, 85)
            cv.drawPath(ramPath, ramP)
        }
        ramP.strokeWidth = maxOf(2.4f, r * 0.025f)
        ramP.color = ColorUtils.setAlphaComponent(symColor, 235)
        cv.drawPath(ramPath, ramP)

        if (canMove && isShown && isAttachedToWindow) postInvalidateOnAnimation()
    }
}

// Ses dalgası: dinlerken ve konuşurken hareket eden çubuklar (sıfır bellek ayırımı)
class WaveView(c: Context) : View(c) {
    var state = 0
        set(value) {
            field = value
            invalidate()
        }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var t = 0f

    fun refreshTheme() {
        invalidate()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isAttachedToWindow && ThemeManager.shouldAnimate(context)) {
            postInvalidateOnAnimation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isShown && ThemeManager.shouldAnimate(context)) postInvalidateOnAnimation()
    }

    override fun onDraw(cv: Canvas) {
        val canMove = ThemeManager.shouldAnimate(context)
        if (canMove) t += if (state == 0) 0.05f else 0.25f
        val tokens = ThemeManager.current
        val bars = 28
        val gap = width.toFloat() / bars
        val amp = when (state) {
            2 -> 1f
            1 -> 0.6f
            3 -> 0.3f
            else -> 0.14f
        }
        p.color = when (state) {
            1, 2 -> tokens.accentText
            3 -> tokens.green
            else -> ColorUtils.setAlphaComponent(tokens.accent, if (tokens.isLight) 140 else 170)
        }
        val mid = height / 2f
        for (i in 0 until bars) {
            val wobble = 0.4f + 0.6f * Math.abs(Math.sin((t + i * 0.6).toDouble())).toFloat()
            val h = (height * 0.46f) * amp * wobble + 3f
            val x = i * gap + gap / 2f
            cv.drawRoundRect(x - gap * 0.18f, mid - h, x + gap * 0.18f, mid + h, 4f, 4f, p)
        }
        if (canMove && isShown && isAttachedToWindow) postInvalidateOnAnimation()
    }
}

// Ortak arayüz yardımcıları. Tüm renkler ve yazı ölçeği ThemeManager'dan okunur.
object Ui {
    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

    fun rounded(fill: String, stroke: String?, radius: Float): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(fill))
        g.cornerRadius = radius
        if (stroke != null) g.setStroke(strokePx(), Color.parseColor(stroke))
        return g
    }

    fun cardBg(ctx: Context, radiusDp: Int = Tok.R_CARD): GradientDrawable =
        UiEffects.cardGradient(ThemeManager.current, dp(ctx, radiusDp).toFloat(), strokePx())

    fun glassPillDrawable(ctx: Context, fillInt: Int, strokeInt: Int, radiusDp: Int = Tok.R_PILL): GradientDrawable =
        GradientDrawable().apply {
            setColor(fillInt)
            cornerRadius = dp(ctx, radiusDp).toFloat()
            setStroke(strokePx(), strokeInt)
        }

    private fun strokePx(): Int =
        android.content.res.Resources.getSystem().displayMetrics.density.let { maxOf(1, Math.round(it)) }

    fun pressable(ctx: Context, content: android.graphics.drawable.Drawable, radiusDp: Int = Tok.R_CONTROL): android.graphics.drawable.Drawable {
        val mask = GradientDrawable()
        mask.setColor(Color.WHITE)
        mask.cornerRadius = dp(ctx, radiusDp).toFloat()
        val rippleColor = if (ThemeManager.current.isLight) "#220F172A" else "#33FFFFFF"
        return android.graphics.drawable.RippleDrawable(
            ColorStateList.valueOf(Color.parseColor(rippleColor)),
            content,
            mask
        )
    }

    /** Sistem diyaloğu yerine Aries renkli diyalog. */
    fun alert(ctx: Context): android.app.AlertDialog.Builder = android.app.AlertDialog.Builder(
        ctx, if (ThemeManager.current.isLight) R.style.AriesAlertLight else R.style.AriesAlert
    )

    fun column(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
    }

    fun row(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun streamLine(ctx: Context, initialText: String): Pair<LinearLayout, TextView> {
        val outer = LinearLayout(ctx)
        outer.orientation = LinearLayout.VERTICAL
        outer.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 6))
        val bubble = TextView(ctx)
        bubble.text = initialText
        bubble.textSize = 18f
        bubble.setTextColor(Color.parseColor(Pal.TEXT))
        bubble.background = rounded(Pal.CARD, Pal.LINE, dp(ctx, 18).toFloat())
        bubble.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
        bubble.maxWidth = (ctx.resources.displayMetrics.widthPixels * 0.84f).toInt()
        bubble.setTextIsSelectable(true)
        outer.addView(bubble, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.START })
        return outer to bubble
    }

    fun text(ctx: Context, s: String, size: Float = 15f, color: String = Pal.TEXT, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            text = s
            textSize = ThemeManager.current.scaledSp(size)
            setTextColor(Color.parseColor(color))
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    fun section(ctx: Context, s: String): TextView =
        text(ctx, s, 16f, Pal.TEXT, true).apply {
            setPadding(dp(ctx, 2), dp(ctx, 16), 0, dp(ctx, 6))
        }

    fun card(ctx: Context, s: String): TextView =
        TextView(ctx).apply {
            text = s
            textSize = ThemeManager.current.scaledSp(14f)
            setTextColor(Color.parseColor(Pal.TEXT))
            background = cardBg(ctx, Tok.R_CARD)
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
            setTextIsSelectable(true)
        }

    fun button(ctx: Context, s: String, onClick: () -> Unit): Button =
        Button(ctx).apply {
            text = s
            isAllCaps = false
            textSize = ThemeManager.current.scaledSp(14f)
            stateListAnimator = null
            minHeight = 0
            minimumHeight = dp(ctx, Tok.MIN_TOUCH_DP)
            setTextColor(Color.parseColor(Pal.TEXT))
            background = pressable(ctx, rounded(Pal.CARD2, Pal.LINE, dp(ctx, Tok.R_CONTROL).toFloat()))
            setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
            setOnClickListener {
                ThemeManager.performHaptic(this)
                onClick()
            }
        }

    fun primary(ctx: Context, s: String, onClick: () -> Unit): Button =
        button(ctx, s, onClick).apply {
            setTextColor(Color.parseColor(Pal.ON_ACCENT))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = pressable(ctx, rounded(Pal.ACCENT, null, dp(ctx, Tok.R_CONTROL).toFloat()))
        }

    fun input(ctx: Context, hint: String): EditText =
        EditText(ctx).apply {
            this.hint = hint
            textSize = ThemeManager.current.scaledSp(15f)
            setTextColor(Color.parseColor(Pal.TEXT))
            setHintTextColor(Color.parseColor(Pal.MUTED))
            background = rounded(Pal.CARD2, Pal.LINE, dp(ctx, Tok.R_CONTROL).toFloat())
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12))
        }

    private fun iconRes(name: String): Int = when (name) {
        "jbt" -> R.drawable.ic_jbt
        "jclose" -> R.drawable.ic_jclose
        "jdown" -> R.drawable.ic_jdown
        "jgear" -> R.drawable.ic_jgear
        "jmenu" -> R.drawable.ic_jmenu
        "jmic" -> R.drawable.ic_jmic
        "jplus" -> R.drawable.ic_jplus
        "jsend" -> R.drawable.ic_jsend
        "jspeaker" -> R.drawable.ic_jspeaker
        "jstop" -> R.drawable.ic_jstop
        "jup" -> R.drawable.ic_jup
        "kpss" -> R.drawable.ic_kpss
        "today" -> R.drawable.ic_today
        "weather" -> R.drawable.ic_weather
        "search" -> R.drawable.ic_search
        "agenda" -> R.drawable.ic_agenda
        "summarize" -> R.drawable.ic_summarize
        "budget" -> R.drawable.ic_budget
        "study" -> R.drawable.ic_study
        "dossier" -> R.drawable.ic_dossier
        "letter" -> R.drawable.ic_letter
        "home" -> R.drawable.ic_home
        "career" -> R.drawable.ic_career
        "market" -> R.drawable.ic_market
        "media" -> R.drawable.ic_media
        "history" -> R.drawable.ic_history
        "reminder" -> R.drawable.ic_reminder
        "star" -> R.drawable.ic_star
        "info" -> R.drawable.ic_info
        "palette" -> R.drawable.ic_palette
        "font" -> R.drawable.ic_font
        "cloud" -> R.drawable.ic_cloud
        "trash" -> R.drawable.ic_trash
        "file" -> R.drawable.ic_file
        "copy" -> R.drawable.ic_copy
        "back" -> R.drawable.ic_arrow_back
        "career_listings" -> R.drawable.ic_career_listings
        "career_tracking" -> R.drawable.ic_career_tracking
        "career_apps" -> R.drawable.ic_career_apps
        "career_cv" -> R.drawable.ic_career_cv
        "career_news" -> R.drawable.ic_career_news
        "filter" -> R.drawable.ic_filter
        "refresh" -> R.drawable.ic_refresh
        "bookmark" -> R.drawable.ic_bookmark
        "aries_crest" -> R.drawable.ic_aries_crest
        "chevron_right" -> R.drawable.ic_chevron_right
        "chevron_left" -> R.drawable.ic_chevron_left
        "open_external" -> R.drawable.ic_open_external
        "more_horiz" -> R.drawable.ic_more_horiz
        "expand_more" -> R.drawable.ic_expand_more
        "check" -> R.drawable.ic_check
        "circle_outline" -> R.drawable.ic_circle_outline
        "dot" -> R.drawable.ic_dot
        "bell" -> R.drawable.ic_bell
        "play" -> R.drawable.ic_play
        "pause" -> R.drawable.ic_pause
        "lock" -> R.drawable.ic_lock
        "lock_open" -> R.drawable.ic_lock_open
        "brightness" -> R.drawable.ic_brightness
        "volume" -> R.drawable.ic_volume
        "replay_10" -> R.drawable.ic_replay_10
        "forward_10" -> R.drawable.ic_forward_10
        "globe" -> R.drawable.ic_globe
        "star_outline" -> R.drawable.ic_star_outline
        "location" -> R.drawable.ic_location
        else -> 0
    }

    fun icon(ctx: Context, name: String, sizeDp: Int = 22, color: String = Pal.TEXT): ImageView =
        ImageView(ctx).apply {
            val id = iconRes(name)
            if (id != 0) setImageResource(id)
            setColorFilter(Color.parseColor(color), PorterDuff.Mode.SRC_IN)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        }

    fun iconBtn(
        ctx: Context,
        name: String,
        desc: String,
        sizeDp: Int = Tok.MIN_TOUCH_DP,
        iconDp: Int = 22,
        color: String = Pal.TEXT,
        bg: String? = null,
        stroke: String? = null,
        onClick: () -> Unit
    ): FrameLayout {
        val touchDp = sizeDp.coerceAtLeast(Tok.MIN_TOUCH_DP)
        val f = FrameLayout(ctx)
        val iv = icon(ctx, name, iconDp, color)
        f.addView(iv, FrameLayout.LayoutParams(dp(ctx, iconDp), dp(ctx, iconDp), Gravity.CENTER))
        if (bg != null) {
            val g = GradientDrawable()
            g.setColor(Color.parseColor(bg))
            if (stroke != null) g.setStroke(strokePx(), Color.parseColor(stroke))
            // Çizgili düğmeler web'deki gibi köşeli kare; vurgu düğmesi (mikrofon) daire.
            if (stroke == null) {
                g.shape = GradientDrawable.OVAL
                f.background = pressable(ctx, g, touchDp / 2)
            } else {
                g.cornerRadius = dp(ctx, Tok.R_TAB).toFloat()
                f.background = pressable(ctx, android.graphics.drawable.InsetDrawable(g, dp(ctx, 4)), Tok.R_TAB)
            }
        } else {
            f.background = pressable(ctx, GradientDrawable().apply { setColor(Color.TRANSPARENT); shape = GradientDrawable.OVAL }, touchDp / 2)
        }
        f.isClickable = true
        f.contentDescription = desc
        f.minimumWidth = dp(ctx, Tok.MIN_TOUCH_DP)
        f.minimumHeight = dp(ctx, Tok.MIN_TOUCH_DP)
        f.setOnClickListener {
            ThemeManager.performHaptic(f)
            onClick()
        }
        f.layoutParams = LinearLayout.LayoutParams(dp(ctx, touchDp), dp(ctx, touchDp))
        return f
    }

    fun swapIcon(btn: FrameLayout, name: String, color: String) {
        val iv = btn.getChildAt(0) as ImageView
        val id = iconRes(name)
        if (id != 0) iv.setImageResource(id)
        iv.setColorFilter(Color.parseColor(color), PorterDuff.Mode.SRC_IN)
    }

    fun badge(ctx: Context, s: String, color: String): TextView =
        text(ctx, s, Tok.T_CAPTION, color, true).apply {
            background = rounded(Pal.CARD2, color, dp(ctx, 10).toFloat())
            setPadding(dp(ctx, 9), dp(ctx, 4), dp(ctx, 9), dp(ctx, 4))
        }

    fun chip(ctx: Context, s: String, active: Boolean, onClick: () -> Unit): TextView =
        text(ctx, s, 14f, if (active) Pal.ON_ACCENT else Pal.TEXT, active).apply {
            background = pressable(
                ctx,
                rounded(if (active) Pal.ACCENT else Pal.CARD2, if (active) null else Pal.LINE, dp(ctx, Tok.R_TAB).toFloat()),
                Tok.R_TAB
            )
            gravity = Gravity.CENTER
            minHeight = dp(ctx, Tok.MIN_TOUCH_DP)
            setPadding(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8))
            isClickable = true
            setOnClickListener {
                ThemeManager.performHaptic(this)
                onClick()
            }
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(ctx, 8), 0) }
        }

    fun listRow(ctx: Context, ico: String, title: String, sub: String?, trailing: View?, onClick: (() -> Unit)?): LinearLayout {
        val r = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = if (onClick != null) pressable(ctx, cardBg(ctx, Tok.R_CARD), Tok.R_CARD) else cardBg(ctx, Tok.R_CARD)
            minimumHeight = dp(ctx, 64)
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
        }
        val tile = FrameLayout(ctx).apply {
            background = rounded(Pal.ACCENT_SOFT, Pal.LINE, dp(ctx, 12).toFloat())
            addView(icon(ctx, ico, 20, Pal.ACCENT_TEXT), FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER))
        }
        r.addView(tile, LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)))
        val col = column(ctx).apply {
            setPadding(dp(ctx, 12), 0, dp(ctx, 8), 0)
            addView(text(ctx, title, 15f, Pal.TEXT, true).apply { maxLines = 2 })
            if (!sub.isNullOrBlank()) addView(text(ctx, sub, 12f, Pal.MUTED).apply { maxLines = 2 })
        }
        r.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        if (trailing != null) r.addView(trailing)
        else if (onClick != null) r.addView(icon(ctx, "chevron_right", 18, Pal.MUTED))
        if (onClick != null) {
            r.isClickable = true
            r.setOnClickListener {
                ThemeManager.performHaptic(r)
                onClick()
            }
        }
        return r
    }

    fun switchRow(ctx: Context, title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit): Pair<LinearLayout, Switch> {
        val r = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(ctx, Tok.R_CARD)
            minimumHeight = dp(ctx, 56)
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
        }
        val col = column(ctx).apply {
            addView(text(ctx, title, 15f, Pal.TEXT, true))
            if (!sub.isNullOrBlank()) addView(text(ctx, sub, 12f, Pal.MUTED))
        }
        r.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val t = ThemeManager.current
        val sw = Switch(ctx)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(t.accent, t.muted))
        sw.trackTintList = ColorStateList(states, intArrayOf(t.accentSel, t.raised))
        sw.isChecked = checked
        val l = CompoundButton.OnCheckedChangeListener { buttonView, b ->
            ThemeManager.performHaptic(buttonView)
            onChange(b)
        }
        sw.setOnCheckedChangeListener(l)
        sw.tag = l
        r.addView(sw)
        return Pair(r, sw)
    }

    fun line(
        ctx: Context,
        who: String,
        text: String,
        sources: List<Pair<String, String>> = emptyList(),
        onSpeak: (() -> Unit)? = null,
        onVote: ((Int) -> Unit)? = null,
        suggestions: List<String> = emptyList(),
        onSuggest: ((String) -> Unit)? = null,
        showActions: Boolean = false
    ): View {
        val me = who == "Sen"
        val sys = who == "Sistem"
        val t = ThemeManager.current
        val outer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // Sohbet ekranin tamamini kullansin: dis bosluk zaten sayfadan geliyor.
            setPadding(0, dp(ctx, 6), 0, dp(ctx, 6))
        }
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        // Aries cevabi tam genislik: yoksa genisligi alttaki oneri dugmeleri belirler, metin kesilir.
        val lp = LinearLayout.LayoutParams(if (me || sys) -2 else -1, -2).apply {
            gravity = if (me) Gravity.END else Gravity.START
        }
        val tv = TextView(ctx).apply {
            this.text = text
            textSize = t.scaledSp(if (sys) 14f else if (me) 15f else 16f)
            setLineSpacing(0f, 1.25f)
            breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE
            hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
            setOnClickListener {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Aries", text))
                android.widget.Toast.makeText(ctx, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
            }
            setTextIsSelectable(true)
        }
        if (sys) {
            tv.setTextColor(t.muted)
            lp.gravity = Gravity.CENTER_HORIZONTAL
        } else if (me) {
            tv.setTextColor(t.text)
            tv.maxWidth = (ctx.resources.displayMetrics.widthPixels * 0.80f).toInt()
            tv.background = rounded(Pal.BUBBLE_ME, Pal.LINE, dp(ctx, 18).toFloat())
            tv.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 10))
        } else {
            tv.setTextColor(t.text)
            tv.typeface = android.graphics.Typeface.SERIF
            tv.setLineSpacing(0f, 1.35f)
            tv.setPadding(dp(ctx, 4), 0, dp(ctx, 4), 0)
        }
        box.addView(tv, LinearLayout.LayoutParams(if (me || sys) -2 else -1, -2))
        outer.addView(box, lp)
        if (who == "J" && text != "Düşünüyorum…" && showActions) {
            fun act(label: String, run: () -> Unit): TextView = TextView(ctx).apply {
                this.text = label
                textSize = t.scaledSp(13f)
                setTextColor(t.muted)
                gravity = Gravity.CENTER_VERTICAL
                minHeight = dp(ctx, Tok.MIN_TOUCH_DP)
                setPadding(dp(ctx, 6), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8))
                setOnClickListener { run() }
            }
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            row.addView(act("Kopyala") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Aries", text))
                android.widget.Toast.makeText(ctx, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
            })
            row.addView(act("Paylaş") {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, text)
                }
                ctx.startActivity(android.content.Intent.createChooser(i, "Paylaş"))
            })
            row.addView(act("Büyüt") {
                val big = TextView(ctx).apply {
                    this.text = text
                    textSize = t.scaledSp(26f)
                    setTextColor(t.text)
                    setPadding(dp(ctx, 20), dp(ctx, 20), dp(ctx, 20), dp(ctx, 20))
                    setTextIsSelectable(true)
                }
                val sv = android.widget.ScrollView(ctx).apply {
                    setBackgroundColor(t.card)
                    addView(big)
                }
                Ui.alert(ctx).setView(sv).setPositiveButton("Kapat", null).show()
            })
            if (onSpeak != null) row.addView(act("Oku") { onSpeak() })
            if (onVote != null) {
                val vk = text.hashCode()
                val touchPx = dp(ctx, Tok.MIN_TOUCH_DP)
                val up = icon(ctx, "jup", Tok.MIN_TOUCH_DP, if (oyDurum[vk] == 1) Pal.ACCENT_TEXT else Pal.MUTED).apply {
                    contentDescription = "Beğen"
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    minimumWidth = touchPx
                    minimumHeight = touchPx
                    setPadding(dp(ctx, 15), dp(ctx, 15), dp(ctx, 15), dp(ctx, 15))
                }
                val dn = icon(ctx, "jdown", Tok.MIN_TOUCH_DP, if (oyDurum[vk] == 0) Pal.ACCENT_TEXT else Pal.MUTED).apply {
                    contentDescription = "Beğenme"
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    minimumWidth = touchPx
                    minimumHeight = touchPx
                    setPadding(dp(ctx, 15), dp(ctx, 15), dp(ctx, 15), dp(ctx, 15))
                }
                up.setOnClickListener {
                    oyDurum[vk] = 1
                    up.setColorFilter(ThemeManager.current.accentText)
                    dn.setColorFilter(ThemeManager.current.muted)
                    onVote(1)
                }
                dn.setOnClickListener {
                    oyDurum[vk] = 0
                    dn.setColorFilter(ThemeManager.current.accentText)
                    up.setColorFilter(ThemeManager.current.muted)
                    onVote(0)
                }
                row.addView(up)
                row.addView(dn)
            }
            if (sources.isNotEmpty()) {
                row.addView(act("Kaynak (" + sources.size + ")") {
                    val names = sources.map { it.first }.toTypedArray()
                    Ui.alert(ctx).setTitle("Kaynaklar").setItems(names) { _, w ->
                        ExternalLinks.openExternalHttpsUrl(ctx, sources[w].second)
                    }.show()
                })
            }
            // Sigmayan dugmeler alt satira bolunmez, yana kaydirilir.
            box.addView(android.widget.HorizontalScrollView(ctx).apply {
                isHorizontalScrollBarEnabled = false
                tag = "aksiyon"
                addView(row)
            })
            if (suggestions.isNotEmpty() && onSuggest != null) {
                val srow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    tag = "oneri"
                }
                for (s in suggestions) {
                    val b = TextView(ctx).apply {
                        this.text = s
                        textSize = t.scaledSp(12f)
                        setTextColor(t.accentText)
                        gravity = Gravity.CENTER_VERTICAL
                        minHeight = dp(ctx, Tok.MIN_TOUCH_DP)
                        background = pressable(ctx, rounded(Pal.CARD2, Pal.LINE, dp(ctx, 14).toFloat()), 14)
                        setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8))
                        setOnClickListener { onSuggest(s) }
                    }
                    srow.addView(b, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(ctx, 6) })
                }
                box.addView(srow, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(ctx, 4) })
            }
        }
        return outer
    }
}

private val oyDurum = HashMap<Int, Int>()
