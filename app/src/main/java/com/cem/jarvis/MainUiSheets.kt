package com.cem.jarvis

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object MainUiSheets {

    fun showAppearanceSheet(ctx: Context): Dialog {
        var sheetDialog: Dialog? = null
        val previewModes = listOf(
            AriesThemeMode.ULTRA_PURPLE,
            AriesThemeMode.DARK,
            AriesThemeMode.BLUE_NIGHT,
            AriesThemeMode.LIGHT
        )

        lateinit var renderBody: (LinearLayout, Dialog) -> Unit
        renderBody = { body, dlg ->
            body.removeAllViews()
            val current = ThemeManager.current
            val followSystem = current.followSystem

            body.addView(Ui.section(ctx, "Tema önizlemeleri").apply {
                setPadding(Ui.dp(ctx, 2), 0, 0, Ui.dp(ctx, 8))
            })

            for (rowModes in previewModes.chunked(2)) {
                val row = Ui.row(ctx)
                for ((idx, mode) in rowModes.withIndex()) {
                    val previewTokens = ThemeManager.buildTokens(
                        requestedMode = mode,
                        accent = current.accentChoice,
                        fontScale = current.fontScale,
                        systemDark = !current.isLight,
                        lastDarkMode = mode
                    )
                    val isSelected = if (followSystem) {
                        current.resolvedMode == mode
                    } else {
                        current.requestedMode == mode
                    }
                    val card = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        val strokeCol = if (isSelected) current.accent else current.line
                        val strokePx = Ui.dp(ctx, if (isSelected) 2 else 1)
                        background = GradientDrawable().apply {
                            setColor(previewTokens.bg)
                            cornerRadius = Ui.dp(ctx, 16).toFloat()
                            setStroke(strokePx, strokeCol)
                        }
                        minimumHeight = Ui.dp(ctx, 96)
                        setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 10), Ui.dp(ctx, 12), Ui.dp(ctx, 10))
                        isClickable = true
                        contentDescription = "${mode.label} teması"
                        setOnClickListener {
                            ThemeManager.performHaptic(this)
                            ThemeManager.setThemeMode(ctx, mode)
                            renderBody(body, dlg)
                        }
                    }

                    val miniTop = Ui.row(ctx)
                    val dot = View(ctx).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(previewTokens.accent)
                        }
                    }
                    miniTop.addView(dot, LinearLayout.LayoutParams(Ui.dp(ctx, 12), Ui.dp(ctx, 12)).apply {
                        rightMargin = Ui.dp(ctx, 8)
                    })
                    val miniLine = View(ctx).apply {
                        background = GradientDrawable().apply {
                            setColor(ColorUtils.setAlphaComponent(previewTokens.text, 180))
                            cornerRadius = Ui.dp(ctx, 3).toFloat()
                        }
                    }
                    miniTop.addView(miniLine, LinearLayout.LayoutParams(0, Ui.dp(ctx, 6), 1f))
                    card.addView(miniTop)

                    val miniCard = View(ctx).apply {
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor(previewTokens.card2Hex))
                            cornerRadius = Ui.dp(ctx, 8).toFloat()
                            setStroke(Ui.dp(ctx, 1), previewTokens.line)
                        }
                    }
                    card.addView(miniCard, LinearLayout.LayoutParams(-1, Ui.dp(ctx, 22)).apply {
                        topMargin = Ui.dp(ctx, 8)
                        bottomMargin = Ui.dp(ctx, 8)
                    })

                    val labelRow = Ui.row(ctx)
                    val nameTv = TextView(ctx).apply {
                        text = mode.label
                        textSize = current.scaledSp(13f)
                        setTextColor(previewTokens.text)
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                        maxLines = 1
                    }
                    labelRow.addView(nameTv, LinearLayout.LayoutParams(0, -2, 1f))
                    if (isSelected) {
                        val check = Ui.icon(ctx, "check", 16, previewTokens.accentTextHex)
                        labelRow.addView(check)
                    }
                    card.addView(labelRow)

                    val lp = LinearLayout.LayoutParams(0, -2, 1f)
                    if (idx == 0) lp.rightMargin = Ui.dp(ctx, 8)
                    row.addView(card, lp)
                }
                body.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = Ui.dp(ctx, 8)
                })
            }

            val (sysRow, _) = Ui.switchRow(
                ctx,
                "Sistem temasını izle",
                if (followSystem) "Telefonun açık/koyu ayarına göre otomatik geçer" else "Seçtiğin tema sabit kalır",
                followSystem
            ) { checked ->
                ThemeManager.setFollowSystem(ctx, checked)
                renderBody(body, dlg)
            }
            body.addView(sysRow, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = Ui.dp(ctx, 4)
                bottomMargin = Ui.dp(ctx, 8)
            })

            body.addView(Ui.section(ctx, "Vurgu rengi").apply {
                setPadding(Ui.dp(ctx, 2), Ui.dp(ctx, 8), 0, Ui.dp(ctx, 8))
            })

            val accentRow = Ui.row(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
            }
            for (accent in AriesAccent.entries) {
                val active = current.accentChoice == accent
                val col = Ui.column(ctx).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    minimumWidth = Ui.dp(ctx, Tok.MIN_TOUCH_DP)
                    minimumHeight = Ui.dp(ctx, Tok.MIN_TOUCH_DP)
                    setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4))
                    isClickable = true
                    contentDescription = "${accent.label} vurgu rengi"
                    setOnClickListener {
                        ThemeManager.performHaptic(this)
                        ThemeManager.setAccent(ctx, accent)
                        renderBody(body, dlg)
                    }
                }
                val swatchFrame = FrameLayout(ctx).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.TRANSPARENT)
                        if (active) setStroke(Ui.dp(ctx, 2), current.text)
                    }
                    setPadding(Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4), Ui.dp(ctx, 4))
                }
                val circle = View(ctx).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(accent.fillHex))
                    }
                }
                swatchFrame.addView(circle, FrameLayout.LayoutParams(Ui.dp(ctx, 32), Ui.dp(ctx, 32), Gravity.CENTER))
                col.addView(swatchFrame, LinearLayout.LayoutParams(Ui.dp(ctx, 42), Ui.dp(ctx, 42)))
                col.addView(Ui.text(
                    ctx,
                    accent.label,
                    12f,
                    if (active) Pal.ACCENT_TEXT else Pal.MUTED,
                    active
                ).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    maxLines = 1
                }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = Ui.dp(ctx, 4) })
                accentRow.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            }
            body.addView(accentRow)

            body.addView(Ui.section(ctx, "Yazı boyutu").apply {
                setPadding(Ui.dp(ctx, 2), Ui.dp(ctx, 12), 0, Ui.dp(ctx, 8))
            })
            val fontRow = Ui.row(ctx)
            for ((idx, scale) in AriesFontScale.entries.withIndex()) {
                val active = current.fontScale == scale
                val chip = Ui.chip(ctx, scale.label, active) {
                    ThemeManager.setFontScale(ctx, scale)
                    renderBody(body, dlg)
                }
                val lp = LinearLayout.LayoutParams(0, -2, 1f)
                if (idx < AriesFontScale.entries.size - 1) lp.rightMargin = Ui.dp(ctx, 6)
                chip.layoutParams = lp
                fontRow.addView(chip)
            }
            body.addView(fontRow)
        }

        sheetDialog = UiEffects.showBottomSheet(ctx, "Görünüm ve Tema") { body, dlg ->
            renderBody(body, dlg)
        }
        return sheetDialog!!
    }

    fun showChatHistorySheet(
        ctx: Context,
        store: Store,
        tr: Locale,
        onNewChat: () -> Unit,
        onOpenConv: (Conv) -> Unit,
        onDeleteConv: (Conv, () -> Unit) -> Unit,
        onExportConv: () -> Unit
    ): Dialog {
        lateinit var populate: (LinearLayout, Dialog) -> Unit
        populate = { body, dlg ->
            body.removeAllViews()
            val actions = Ui.row(ctx)
            actions.addView(Ui.primary(ctx, "+ Yeni sohbet") {
                dlg.dismiss()
                onNewChat()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = Ui.dp(ctx, 8) })
            actions.addView(Ui.button(ctx, "Panoya kopyala") {
                onExportConv()
            }, LinearLayout.LayoutParams(-2, -2))
            body.addView(actions, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(ctx, 12) })

            val currentId = store.current().id
            val convs = store.convs()
            if (convs.isEmpty()) {
                body.addView(Ui.card(ctx, "Henüz kayıtlı sohbet yok."))
            } else {
                for (c in convs) {
                    val date = SimpleDateFormat("d MMM HH:mm", tr).format(Date(c.updated))
                    val active = c.id == currentId
                    val title = c.title
                    val delBtn = Ui.iconBtn(ctx, "trash", "Sohbeti sil", 48, 18, Pal.RED) {
                        onDeleteConv(c) { populate(body, dlg) }
                    }
                    val row = Ui.listRow(ctx, if (active) "dot" else "history", title, "$date · ${c.msgs.size} mesaj", delBtn) {
                        dlg.dismiss()
                        onOpenConv(c)
                    }
                    body.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(ctx, 8) })
                }
            }
        }
        return UiEffects.showBottomSheet(ctx, "Sohbet Geçmişi") { body, dlg ->
            populate(body, dlg)
        }
    }

    fun showAboutSheet(ctx: Context, aboutText: String): Dialog {
        return UiEffects.showBottomSheet(ctx, "Uygulama Hakkında") { body, _ ->
            val header = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = Ui.cardBg(ctx, Tok.R_CARD)
                setPadding(Ui.dp(ctx, 16), Ui.dp(ctx, 14), Ui.dp(ctx, 16), Ui.dp(ctx, 14))
            }
            val crest = FrameLayout(ctx).apply {
                background = Ui.rounded(Pal.ACCENT_SOFT, Pal.ACCENT, Ui.dp(ctx, 16).toFloat())
                addView(Ui.icon(ctx, "aries_crest", 24, Pal.ACCENT_TEXT), FrameLayout.LayoutParams(Ui.dp(ctx, 24), Ui.dp(ctx, 24), Gravity.CENTER))
            }
            header.addView(crest, LinearLayout.LayoutParams(Ui.dp(ctx, 48), Ui.dp(ctx, 48)).apply {
                rightMargin = Ui.dp(ctx, 12)
            })
            val meta = Ui.column(ctx).apply {
                addView(Ui.text(ctx, "Aries", 18f, Pal.TEXT, true))
                addView(Ui.text(ctx, "Daima Yanında · Gizlilik öncelikli asistan", 12f, Pal.MUTED))
            }
            header.addView(meta, LinearLayout.LayoutParams(0, -2, 1f))
            body.addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(ctx, 12) })

            for (paragraph in aboutText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }) {
                body.addView(Ui.card(ctx, paragraph), LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = Ui.dp(ctx, 8)
                })
            }
        }
    }

    private fun searchIcon(key: String): String = when (key) {
        "newchat" -> "jplus"
        "page:0" -> "home"
        "page:1" -> "jmic"
        "page:2" -> "reminder"
        "page:4" -> "jgear"
        "page:5" -> "star"
        "career" -> "career"
        "kpss" -> "kpss"
        "finance" -> "market"
        "media" -> "media"
        "news" -> "career_news"
        "tool:today" -> "today"
        "tool:budget" -> "budget"
        "tool:weather" -> "weather"
        "tool:agenda" -> "agenda"
        "tool:summary" -> "summarize"
        "tool:letter" -> "letter"
        "tool:study" -> "study"
        "tool:dossier" -> "dossier"
        else -> "file"
    }

    fun showSearchSheet(ctx: Context, entries: List<GlobalSearch.Entry>, onPick: (GlobalSearch.Entry) -> Unit): Dialog {
        return UiEffects.showBottomSheet(ctx, "Ara") { body, dlg ->
            body.removeAllViews()
            val box = Ui.input(ctx, "Sayfa, sohbet, görev, not, ilan, film…")
            val results = Ui.column(ctx)
            fun render(query: String) {
                results.removeAllViews()
                val found = GlobalSearch.filter(entries, query)
                if (found.isEmpty()) results.addView(Ui.card(ctx, "Sonuç yok."))
                var group = ""
                for (e in found) {
                    if (e.group != group) {
                        group = e.group
                        results.addView(Ui.section(ctx, group))
                    }
                    val row = Ui.listRow(ctx, searchIcon(e.key), e.title, e.subtitle, null) {
                        dlg.dismiss()
                        onPick(e)
                    }
                    results.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(ctx, 8) })
                }
            }
            box.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render(s?.toString().orEmpty())
                override fun afterTextChanged(s: android.text.Editable?) = Unit
            })
            body.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(ctx, 12) })
            body.addView(results)
            render("")
        }
    }
}
