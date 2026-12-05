package com.cem.jarvis

import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat

/**
 * Sıfır-ayırımlı (zero-allocation) arka plan görünümü:
 * İki yumuşak radyal gradyan ve ince akan kavisli ışık çizgileri.
 */
class UltraBackdropView(context: Context) : View(context) {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint1 = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint2 = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val curve1 = Path()
    private val curve2 = Path()
    private val curve3 = Path()
    private var lastSignature = ""
    private var cx1 = 0f
    private var cy1 = 0f
    private var r1 = 0f
    private var cx2 = 0f
    private var cy2 = 0f
    private var r2 = 0f

    fun refreshTheme() {
        lastSignature = ""
        rebuildShadersIfNeeded()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildPaths(w.toFloat(), h.toFloat())
        lastSignature = ""
        rebuildShadersIfNeeded()
    }

    private fun rebuildPaths(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        cx1 = w * 0.24f
        cy1 = h * 0.16f
        r1 = maxOf(w, h) * 0.58f

        cx2 = w * 0.80f
        cy2 = h * 0.72f
        r2 = maxOf(w, h) * 0.62f

        curve1.reset()
        curve1.moveTo(-w * 0.1f, h * 0.26f)
        curve1.cubicTo(w * 0.28f, h * 0.14f, w * 0.68f, h * 0.36f, w * 1.12f, h * 0.18f)

        curve2.reset()
        curve2.moveTo(-w * 0.1f, h * 0.68f)
        curve2.cubicTo(w * 0.32f, h * 0.82f, w * 0.70f, h * 0.56f, w * 1.12f, h * 0.74f)

        curve3.reset()
        curve3.moveTo(w * 0.05f, h * 0.96f)
        curve3.cubicTo(w * 0.35f, h * 0.78f, w * 0.75f, h * 0.90f, w * 1.08f, h * 0.62f)
    }

    private fun rebuildShadersIfNeeded() {
        val t = ThemeManager.current
        val sig = "${width}x$height:${t.resolvedMode.id}:${t.accentChoice.id}"
        if (sig == lastSignature || width <= 0 || height <= 0) return
        lastSignature = sig

        bgPaint.color = t.bg
        val primaryGlow = t.glowPrimary
        val secondaryGlow = t.glowSecondary
        val alpha1 = if (t.isLight) 42 else (95 * t.glowStrength).toInt().coerceIn(30, 120)
        val alpha2 = if (t.isLight) 34 else (80 * t.glowStrength).toInt().coerceIn(25, 110)

        glowPaint1.shader = RadialGradient(
            cx1, cy1, r1.coerceAtLeast(1f),
            intArrayOf(
                ColorUtils.setAlphaComponent(primaryGlow, alpha1),
                ColorUtils.setAlphaComponent(primaryGlow, 0)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )

        glowPaint2.shader = RadialGradient(
            cx2, cy2, r2.coerceAtLeast(1f),
            intArrayOf(
                ColorUtils.setAlphaComponent(secondaryGlow, alpha2),
                ColorUtils.setAlphaComponent(secondaryGlow, 0)
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )

        linePaint.strokeWidth = resources.displayMetrics.density * 1.3f
        linePaint.color = ColorUtils.setAlphaComponent(
            t.accent,
            if (t.isLight) 24 else (46 * t.glowStrength).toInt().coerceIn(18, 56)
        )
    }

    override fun onDraw(canvas: Canvas) {
        rebuildShadersIfNeeded()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        canvas.drawCircle(cx1, cy1, r1, glowPaint1)
        canvas.drawCircle(cx2, cy2, r2, glowPaint2)
        canvas.drawPath(curve1, linePaint)
        canvas.drawPath(curve2, linePaint)
        if (!ThemeManager.current.isLight) {
            canvas.drawPath(curve3, linePaint)
        }
    }
}

/**
 * Yön 3 + Yön 1 birleşimi: CV tamamlama halkası (aktif vurgu rengiyle).
 */
class CompletionRingView(context: Context) : View(context) {
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val rect = RectF()

    var progress: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var centerText: String = "0%"
        set(value) {
            field = value
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val stroke = resources.displayMetrics.density * 6f
        trackPaint.strokeWidth = stroke
        progressPaint.strokeWidth = stroke
        val pad = stroke / 2f + 4f
        rect.set(pad, pad, w - pad, h - pad)
    }

    override fun onDraw(canvas: Canvas) {
        val t = ThemeManager.current
        trackPaint.color = t.raised
        progressPaint.color = t.accent
        textPaint.color = t.text
        textPaint.textSize = width * 0.24f

        canvas.drawArc(rect, 0f, 360f, false, trackPaint)
        val sweep = (progress * 360f).coerceAtLeast(if (progress > 0f) 10f else 0f)
        canvas.drawArc(rect, -90f, sweep, false, progressPaint)

        val fm = textPaint.fontMetrics
        val baseline = height / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(centerText, width / 2f, baseline, textPaint)
    }
}

/**
 * Hafif sürükle-yenile (pull-to-refresh) kapsayıcısı.
 * Takip sekmesi dahil dışarıdan verilen onRefresh bloğunu yalnızca çekip bırakınca çağırır.
 */
class PullToRefreshLayout(context: Context, private val scrollView: ScrollView) : FrameLayout(context) {
    var onRefresh: (() -> Unit)? = null
    private var startY = 0f
    private var pulling = false
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val triggerPx = Ui.dp(context, 72).toFloat()
    private val indicator: LinearLayout
    private val indicatorLabel: TextView
    private val progressBar: ProgressBar

    init {
        addView(scrollView, LayoutParams(-1, -1))
        val t = ThemeManager.current
        indicator = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = Ui.glassPillDrawable(context, t.raised, t.line)
            setPadding(Ui.dp(context, 14), Ui.dp(context, 8), Ui.dp(context, 14), Ui.dp(context, 8))
            elevation = Ui.dp(context, 6).toFloat()
            visibility = GONE
        }
        progressBar = ProgressBar(context).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(t.accent)
        }
        indicator.addView(progressBar, LinearLayout.LayoutParams(Ui.dp(context, 18), Ui.dp(context, 18)).apply {
            rightMargin = Ui.dp(context, 8)
        })
        indicatorLabel = TextView(context).apply {
            text = "Yenilemek için bırak"
            textSize = 12f
            setTextColor(t.text)
        }
        indicator.addView(indicatorLabel)
        addView(indicator, LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = Ui.dp(context, 8)
        })
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (onRefresh == null || scrollView.scrollY > 0) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = ev.y
                pulling = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = ev.y - startY
                if (dy > touchSlop && scrollView.scrollY == 0) {
                    pulling = true
                    return true
                }
            }
        }
        return false
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (onRefresh == null) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dy = (ev.y - startY).coerceAtLeast(0f)
                if (dy > touchSlop) {
                    val t = ThemeManager.current
                    indicator.visibility = VISIBLE
                    indicator.background = Ui.glassPillDrawable(context, t.raised, t.line)
                    progressBar.indeterminateTintList = android.content.res.ColorStateList.valueOf(t.accent)
                    indicatorLabel.setTextColor(t.text)
                    val ready = dy >= triggerPx
                    indicatorLabel.text = if (ready) "Yenilemek için bırak" else "Yenilemek için aşağı çek"
                    indicator.translationY = minOf(dy * 0.35f, Ui.dp(context, 42).toFloat())
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val dy = ev.y - startY
                indicator.translationY = 0f
                indicator.visibility = GONE
                if (ev.actionMasked == MotionEvent.ACTION_UP) {
                    if (pulling && dy >= triggerPx) {
                        ThemeManager.performHaptic(this)
                        onRefresh?.invoke()
                    }
                    performClick()
                }
                pulling = false
                return true
            }
        }
        return super.onTouchEvent(ev)
    }
}

object UiEffects {
    fun applyGlassBlur(target: View, radiusDp: Float = 18f) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val px = target.resources.displayMetrics.density * radiusDp
            target.setRenderEffect(RenderEffect.createBlurEffect(px, px, Shader.TileMode.CLAMP))
        }
    }

    fun clearGlassBlur(target: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            target.setRenderEffect(null)
        }
    }

    fun cardGradient(tokens: ThemeTokens, radiusPx: Float, strokePx: Int): GradientDrawable {
        val top = Color.parseColor(tokens.card2Hex)
        val bottom = Color.parseColor(tokens.cardHex)
        return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)).apply {
            cornerRadius = radiusPx
            setStroke(strokePx, tokens.line)
        }
    }

    fun skeletonBlock(ctx: Context, heightDp: Int, widthFraction: Float = 1f): View {
        val t = ThemeManager.current
        return View(ctx).apply {
            background = GradientDrawable().apply {
                setColor(ColorUtils.setAlphaComponent(t.raised, if (t.isLight) 200 else 190))
                cornerRadius = Ui.dp(ctx, 10).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                if (widthFraction >= 0.99f) -1 else (ctx.resources.displayMetrics.widthPixels * widthFraction * 0.78f).toInt(),
                Ui.dp(ctx, heightDp)
            ).apply {
                topMargin = Ui.dp(ctx, 6)
            }
        }
    }

    fun skeletonCard(ctx: Context): LinearLayout {
        val t = ThemeManager.current
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = cardGradient(t, Ui.dp(ctx, Tok.R_CARD).toFloat(), Ui.dp(ctx, 1))
            setPadding(Ui.dp(ctx, 16), Ui.dp(ctx, 14), Ui.dp(ctx, 16), Ui.dp(ctx, 14))
            addView(skeletonBlock(ctx, 12, 0.42f))
            addView(skeletonBlock(ctx, 18, 0.88f))
            addView(skeletonBlock(ctx, 12, 0.65f))
        }
        if (ThemeManager.shouldAnimate(ctx)) {
            val anim = android.animation.ObjectAnimator.ofFloat(box, View.ALPHA, 0.55f, 0.95f).apply {
                duration = 750L
                repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE
            }
            box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) { anim.start() }
                override fun onViewDetachedFromWindow(v: View) { anim.cancel() }
            })
        }
        return box
    }

    private const val FOOTER_TAG = "sheet_footer"

    /** Alt sayfada [footer] kaydirma alaninin altinda sabit kalir; yenisi eskisinin yerini alir. */
    fun pinFooter(body: LinearLayout, footer: View) {
        body.post {
            val scroll = body.parent as? ScrollView ?: return@post
            val sheet = scroll.parent as? LinearLayout ?: return@post
            sheet.findViewWithTag<View>(FOOTER_TAG)?.let { sheet.removeView(it) }
            footer.tag = FOOTER_TAG
            scroll.layoutParams = LinearLayout.LayoutParams(-1, -2, 1f)
            sheet.addView(footer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(body.context, 8) })
        }
    }

    fun showBottomSheet(ctx: Context, title: String, contentBuilder: (LinearLayout, Dialog) -> Unit): Dialog {
        val t = ThemeManager.current
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = FrameLayout(ctx).apply {
            setBackgroundColor(t.scrim)
        }
        val sheet = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val bg = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(t.card2, t.card)
            ).apply {
                val r = Ui.dp(ctx, Tok.R_SHEET).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                setStroke(Ui.dp(ctx, 1), t.line)
            }
            background = bg
            elevation = Ui.dp(ctx, 16).toFloat()
            setPadding(Ui.dp(ctx, 18), Ui.dp(ctx, 10), Ui.dp(ctx, 18), Ui.dp(ctx, 20))
            isClickable = true
        }

        val handle = View(ctx).apply {
            background = GradientDrawable().apply {
                setColor(ColorUtils.setAlphaComponent(t.muted, 110))
                cornerRadius = Ui.dp(ctx, 4).toFloat()
            }
        }
        sheet.addView(handle, LinearLayout.LayoutParams(Ui.dp(ctx, 42), Ui.dp(ctx, 4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = Ui.dp(ctx, 12)
        })

        val titleRow = Ui.row(ctx).apply {
            setPadding(0, 0, 0, Ui.dp(ctx, 10))
        }
        val titleTv = Ui.text(ctx, title, 18f, t.textHex, true)
        titleRow.addView(titleTv, LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(Ui.iconBtn(ctx, "jclose", "Kapat", 48, 20, t.mutedHex) { dialog.dismiss() })
        sheet.addView(titleRow)

        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
        }
        val body = Ui.column(ctx)
        contentBuilder(body, dialog)
        scroll.addView(body)
        sheet.addView(scroll, LinearLayout.LayoutParams(-1, -2))

        val slp = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
        val maxH = (ctx.resources.displayMetrics.heightPixels * 0.82f).toInt()
        sheet.post {
            if (sheet.height > maxH) {
                sheet.layoutParams = FrameLayout.LayoutParams(-1, maxH, Gravity.BOTTOM)
            }
        }
        root.setOnClickListener { dialog.dismiss() }
        root.addView(sheet, slp)
        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            } else {
                WindowCompat.setDecorFitsSystemWindows(this, false)
            }
        }

        if (ThemeManager.shouldAnimate(ctx)) {
            sheet.translationY = Ui.dp(ctx, 240).toFloat()
            sheet.alpha = 0f
            sheet.animate().translationY(0f).alpha(1f).setDuration(200L).start()
        }
        dialog.show()
        return dialog
    }
}
