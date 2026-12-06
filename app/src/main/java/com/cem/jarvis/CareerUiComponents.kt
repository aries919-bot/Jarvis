package com.cem.jarvis

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.widget.TextViewCompat

internal object CareerUiComponents {

    fun glassPanel(ctx: Context, radiusDp: Int = Tok.R_CARD): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        val dp = Ui.dp(ctx, 1)
        setPadding(dp * 14, dp * 13, dp * 14, dp * 13)
        background = Ui.cardBg(ctx, radiusDp)
        elevation = (dp * 2).toFloat()
    }

    fun accentStripCard(
        ctx: Context,
        stripColor: Int,
        radiusDp: Int = Tok.R_CARD
    ): Pair<LinearLayout, LinearLayout> {
        val outer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = Ui.cardBg(ctx, radiusDp)
            elevation = Ui.dp(ctx, 2).toFloat()
        }
        val strip = View(ctx).apply {
            background = GradientDrawable().apply {
                val r = Ui.dp(ctx, radiusDp).toFloat()
                cornerRadii = floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                setColor(stripColor)
            }
        }
        outer.addView(strip, LinearLayout.LayoutParams(Ui.dp(ctx, 4), -1))
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(ctx, 13), Ui.dp(ctx, 12), Ui.dp(ctx, 13), Ui.dp(ctx, 12))
        }
        outer.addView(body, LinearLayout.LayoutParams(0, -2, 1f))
        return outer to body
    }

    fun segmentedControl(
        ctx: Context,
        labels: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ): LinearLayout {
        val t = ThemeManager.current
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4))
            background = GradientDrawable().apply {
                setColor(t.card2)
                cornerRadius = Ui.dp(ctx, 16).toFloat()
                setStroke(Ui.dp(ctx, 1), t.line)
            }
        }
        labels.forEachIndexed { idx, title ->
            val selected = idx == selectedIndex
            val item = TextView(ctx).apply {
                text = title
                setTextColor(if (selected) t.onAccent else t.muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(12f))
                if (selected) setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                    this, 10, t.scaledSp(12f).toInt().coerceAtLeast(11), 1, TypedValue.COMPLEX_UNIT_SP
                )
                minimumHeight = Ui.dp(ctx, 44)
                setPadding(Ui.dp(ctx, 6), Ui.dp(ctx, 8), Ui.dp(ctx, 6), Ui.dp(ctx, 8))
                val pillBg = GradientDrawable().apply {
                    setColor(if (selected) t.accent else Color.TRANSPARENT)
                    cornerRadius = Ui.dp(ctx, 12).toFloat()
                }
                background = Ui.pressable(ctx, pillBg, 12)
                isClickable = true
                contentDescription = title
                setOnClickListener {
                    ThemeManager.performHaptic(this)
                    if (!selected) onSelect(idx)
                }
            }
            container.addView(item, LinearLayout.LayoutParams(0, Ui.dp(ctx, 44), 1f))
        }
        return container
    }

    fun statusPill(ctx: Context, text: String, textColor: Int, bgColor: Int, strokeColor: Int): TextView =
        TextView(ctx).apply {
            val t = ThemeManager.current
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(11f))
            setTextColor(textColor)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(Ui.dp(ctx, 9), Ui.dp(ctx, 4), Ui.dp(ctx, 9), Ui.dp(ctx, 4))
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = Ui.dp(ctx, 10).toFloat()
                setStroke(Ui.dp(ctx, 1), strokeColor)
            }
        }

    fun stateCard(
        ctx: Context,
        iconName: String,
        title: String,
        message: String,
        toneColor: Int,
        primaryLabel: String? = null,
        onPrimary: (() -> Unit)? = null,
        secondaryLabel: String? = null,
        onSecondary: (() -> Unit)? = null
    ): LinearLayout {
        val t = ThemeManager.current
        val card = glassPanel(ctx)
        val head = Ui.row(ctx)
        val badge = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                setColor(ColorUtils.setAlphaComponent(toneColor, if (t.isLight) 28 else 44))
                cornerRadius = Ui.dp(ctx, 12).toFloat()
                setStroke(Ui.dp(ctx, 1), ColorUtils.setAlphaComponent(toneColor, 120))
            }
            val iv = Ui.icon(ctx, iconName, 20, Pal.TEXT).apply {
                setColorFilter(toneColor, android.graphics.PorterDuff.Mode.SRC_IN)
            }
            addView(iv, FrameLayout.LayoutParams(Ui.dp(ctx, 20), Ui.dp(ctx, 20), Gravity.CENTER))
        }
        head.addView(badge, LinearLayout.LayoutParams(Ui.dp(ctx, 40), Ui.dp(ctx, 40)).apply {
            rightMargin = Ui.dp(ctx, 10)
        })
        head.addView(Ui.text(ctx, title, 15f, Pal.TEXT, true).apply {
            maxLines = 2
        }, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(head)
        card.addView(Ui.text(ctx, message, 12f, Pal.MUTED).apply {
            setPadding(0, Ui.dp(ctx, 8), 0, 0)
            setLineSpacing(Ui.dp(ctx, 2).toFloat(), 1.1f)
        })
        if (primaryLabel != null && onPrimary != null) {
            card.addView(Ui.primary(ctx, primaryLabel, onPrimary), LinearLayout.LayoutParams(-1, Ui.dp(ctx, 48)).apply {
                topMargin = Ui.dp(ctx, 10)
            })
        }
        if (secondaryLabel != null && onSecondary != null) {
            card.addView(Ui.button(ctx, secondaryLabel, onSecondary), LinearLayout.LayoutParams(-1, Ui.dp(ctx, 48)).apply {
                topMargin = Ui.dp(ctx, 6)
            })
        }
        return card
    }

    fun skeletonList(ctx: Context, count: Int = 3): LinearLayout {
        val wrap = Ui.column(ctx)
        repeat(count) { idx ->
            wrap.addView(UiEffects.skeletonCard(ctx), LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = if (idx == 0) Ui.dp(ctx, 4) else Ui.dp(ctx, 8)
            })
        }
        return wrap
    }
}

data class CareerCvAnalysis(
    val wordCount: Int,
    val missingPlaceholders: List<String>,
    val completionPercent: Int,
    val missingSections: List<String> = emptyList()
)

object CareerCvMetrics {
    private val placeholderRegex = Regex("\\[[^\\]]+\\]")

    fun analyze(text: String): CareerCvAnalysis {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return CareerCvAnalysis(
                wordCount = 0,
                missingPlaceholders = emptyList(),
                completionPercent = 0,
                missingSections = listOf("İletişim bilgisi", "Öğrenim düzeyi", "Bölüm / alan", "KPSS / sınav bilgisi", "Konum tercihi")
            )
        }
        val words = trimmed.split(Regex("\\s+")).count { it.isNotBlank() }
        val missing = placeholderRegex.findAll(trimmed).map { it.value }.distinct().toList()
        val norm = CareerCategoryMapper.normalizeTurkish(trimmed)
        val missingSections = ArrayList<String>(5)
        val hasContact = trimmed.contains("@") || Regex("""0\s*5\d{2}|telefon|e-?posta|iletisim""").containsMatchIn(norm)
        val hasEdu = listOf("lise", "ortaogretim", "on lisans", "onlisans", "lisans", "mezun", "okul", "universite").any(norm::contains)
        val hasMajor = listOf("bolum", "alan", "elektrik", "teknisyen", "tekniker", "muhendis", "bilgisayar", "buro", "isletme", "dal").any(norm::contains)
        val hasKpss = listOf("kpss", "ekpss", "p94", "p93", "p3", "ales").any(norm::contains)
        val hasCity = listOf("sehir", "konum", "tercih", "turkiye").any(norm::contains) ||
            Regex("""\bil\b""").containsMatchIn(norm) ||
            CareerCityFilter.extractCityOrNull(trimmed, "", "") != null
        if (!hasContact) missingSections += "İletişim (e-posta / telefon)"
        if (!hasEdu) missingSections += "Öğrenim düzeyi"
        if (!hasMajor) missingSections += "Bölüm veya meslek alanı"
        if (!hasKpss) missingSections += "KPSS / EKPSS puan bilgisi"
        if (!hasCity) missingSections += "Tercih edilen şehir"

        val basePercent = when {
            words >= 35 -> 100
            words >= 15 -> 75 + ((words - 15) * 25 / 20)
            else -> (words * 5).coerceIn(10, 74)
        }
        val missingPenalty = (missing.size * 6).coerceAtMost(70)
        val rawPercent = (basePercent - missingPenalty).coerceIn(if (missing.isEmpty()) 10 else 8, if (missing.isEmpty()) 100 else 94)
        return CareerCvAnalysis(
            wordCount = words,
            missingPlaceholders = missing,
            completionPercent = rawPercent,
            missingSections = missingSections
        )
    }
}

