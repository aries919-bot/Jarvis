package com.cem.jarvis

import android.app.Activity
import android.content.SharedPreferences
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.TextView

/** Ana ekranında "Tamamlaman iyi olur" kartı (S-15). Eksik yoksa ya da kapatıldıysa görünmez. */
internal object CareerMissingInfo {
    const val PREF_DISMISSED = "career_missing_info_dismissed"

    enum class Key(val label: String) {
        BIRTH("Doğum yılı"),
        KPSS("KPSS puanı"),
        SGK("SGK günü")
    }

    fun missing(birthYear: Int?, hasKpss: Boolean, sgk: CareerSgkDays.Saved): List<Key> = listOfNotNull(
        Key.BIRTH.takeIf { birthYear == null },
        Key.KPSS.takeIf { !hasKpss },
        Key.SGK.takeIf { sgk.total == null }
    )

    /** Kapatılan kart, eksik listesi değişince yeniden çıkar. */
    fun signature(keys: List<Key>): String = keys.joinToString(",") { it.name }

    fun card(activity: Activity, prefs: SharedPreferences, onChanged: () -> Unit): LinearLayout? {
        val profile = CareerExpandedEligibility.loadProfile(prefs)
        val keys = missing(
            birthYear = profile.birthYear,
            hasKpss = profile.kpssScore != null || profile.kpssScores.isNotEmpty(),
            sgk = CareerSgkDays.load(prefs)
        )
        if (keys.isEmpty()) return null
        val sig = signature(keys)
        if (prefs.getString(PREF_DISMISSED, "") == sig) return null

        val t = ThemeManager.current
        fun text(s: String, sp: Float, bold: Boolean, color: Int) = TextView(activity).apply {
            this.text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(sp))
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val panel = CareerUiComponents.glassPanel(activity)
        panel.addView(text("Tamamlaman iyi olur (${keys.size})", 14f, true, t.text))
        panel.addView(text("Eksik bilgi olunca uygunluk sonuçları \"Doğrulanamadı\" kalır. Bilgiler yalnız cihazında durur.", 11f, false, t.muted).apply {
            setPadding(0, Ui.dp(activity, 2), 0, Ui.dp(activity, 6))
        })

        keys.forEach { key ->
            val row = Ui.row(activity)
            row.minimumHeight = Ui.dp(activity, 48)
            row.addView(text(key.label, 13f, false, t.text).apply { gravity = android.view.Gravity.CENTER_VERTICAL }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("Ekle ›", 13f, true, t.accentText).apply {
                gravity = android.view.Gravity.CENTER
                minimumHeight = Ui.dp(activity, 48)
                setPadding(Ui.dp(activity, 12), 0, Ui.dp(activity, 4), 0)
                setOnClickListener {
                    when (key) {
                        Key.SGK -> CareerSgkDays.showSheet(activity, prefs)
                        else -> CareerFeatureSheets.showExtendedProfileSheet(activity, prefs, onChanged)
                    }
                }
            }, LinearLayout.LayoutParams(-2, Ui.dp(activity, 48)))
            panel.addView(row, LinearLayout.LayoutParams(-1, -2))
        }

        panel.addView(text("Kapat", 12f, false, t.muted).apply {
            gravity = android.view.Gravity.CENTER
            minimumHeight = Ui.dp(activity, 48)
            setOnClickListener {
                prefs.edit().putString(PREF_DISMISSED, sig).apply()
                panel.visibility = android.view.View.GONE
            }
        }, LinearLayout.LayoutParams(-1, Ui.dp(activity, 48)))
        return panel
    }
}
