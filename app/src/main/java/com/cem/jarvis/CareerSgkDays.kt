package com.cem.jarvis

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.text.InputType
import android.util.TypedValue
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * SGK günü (S-11). Kişisel veridir: yalnız cihazda SharedPreferences'ta durur;
 * buluta, loga ve yapay zekâ istemine gitmez.
 */
internal object CareerSgkDays {
    const val PREF_TOTAL = "career_sgk_total_days"
    const val PREF_INTERN = "career_sgk_intern_days"
    const val PREF_NEVER = "career_sgk_never_worked"
    const val EDEVLET_URL = "https://www.turkiye.gov.tr/sgk-tescil-ve-hizmet-dokumu"

    data class Saved(val total: Int?, val intern: Int?, val neverWorked: Boolean)

    private val REQUIRED = Regex(
        """(\d{2,5})\s*(?:\([^)]{0,40}\)\s*)?gün(?:lük)?\s*(?:sigortalı|prim|hizmet|SGK)""",
        RegexOption.IGNORE_CASE
    )

    /** Boş ya da geçersizse null; 0..20000 arası gün kabul edilir. */
    fun parseDays(text: String): Int? =
        text.trim().toIntOrNull()?.takeIf { it in 0..20000 }

    /** İlan metninde "X gün sigortalı/prim/hizmet" şartı varsa X; yoksa null. */
    fun requiredDays(text: String): Int? =
        REQUIRED.findAll(text).mapNotNull { it.groupValues[1].toIntOrNull() }
            .firstOrNull { it in 30..20000 }

    /** true: gün yeter, false: yetmez, null: şart ya da kullanıcı günü bilinmiyor. */
    fun check(userDays: Int?, listingText: String): Boolean? {
        val need = requiredDays(listingText) ?: return null
        val have = userDays ?: return null
        return have >= need
    }

    fun load(prefs: SharedPreferences): Saved = Saved(
        total = if (prefs.contains(PREF_TOTAL)) prefs.getInt(PREF_TOTAL, 0) else null,
        intern = if (prefs.contains(PREF_INTERN)) prefs.getInt(PREF_INTERN, 0) else null,
        neverWorked = prefs.getBoolean(PREF_NEVER, false)
    )

    fun save(prefs: SharedPreferences, total: Int?, intern: Int?, neverWorked: Boolean) {
        prefs.edit().apply {
            if (neverWorked) {
                putInt(PREF_TOTAL, 0)
                putInt(PREF_INTERN, 0)
            } else {
                if (total != null) putInt(PREF_TOTAL, total) else remove(PREF_TOTAL)
                if (intern != null) putInt(PREF_INTERN, intern) else remove(PREF_INTERN)
            }
            putBoolean(PREF_NEVER, neverWorked)
        }.apply()
    }

    fun showSheet(activity: Activity, prefs: SharedPreferences) {
        val t = ThemeManager.current
        val saved = load(prefs)

        fun text(s: String, sp: Float, bold: Boolean, color: Int) = TextView(activity).apply {
            this.text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(sp))
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, Ui.dp(activity, 2), 0, Ui.dp(activity, 2))
        }

        fun field(value: String, hintText: String) = EditText(activity).apply {
            setText(value)
            hint = hintText
            setTextColor(t.text)
            setHintTextColor(t.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(13f))
            minimumHeight = Ui.dp(activity, 48)
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        fun btn(label: String, primary: Boolean, onClick: () -> Unit) = Button(activity).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(12f))
            setTextColor(if (primary) t.onAccent else t.text)
            minimumHeight = Ui.dp(activity, 48)
            background = Ui.pressable(
                activity,
                android.graphics.drawable.GradientDrawable().apply {
                    setColor(if (primary) t.accent else t.card2)
                    cornerRadius = Ui.dp(activity, 12).toFloat()
                    setStroke(Ui.dp(activity, 1), if (primary) t.accent else t.line)
                },
                12
            )
            setOnClickListener { onClick() }
        }

        val gap = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = Ui.dp(activity, 6) }

        UiEffects.showBottomSheet(activity, "SGK günüm") { body, dlg ->
            body.addView(
                text(
                    "Bazı ilanlar belli gün sayısı sigortalı çalışma ister. Gün sayını yalnız bu cihazda tutarım; buluta, loga ve yapay zekâya gönderilmez.",
                    11f, false, t.muted
                ), gap
            )
            body.addView(
                text(
                    "Staj günlerinin deneyim sayılıp sayılmayacağına ilanı veren kurum karar verir.",
                    11f, false, t.muted
                ), gap
            )
            body.addView(
                text(
                    "Gün sayını e-Devlet'te \"SGK Tescil ve Hizmet Dökümü\" sayfasından görebilirsin.",
                    12f, false, t.text
                ), gap
            )
            body.addView(btn("e-Devlet'i aç", false) {
                runCatching {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(EDEVLET_URL)))
                }.onFailure {
                    Toast.makeText(activity, "Sayfa açılamadı.", Toast.LENGTH_SHORT).show()
                }
            }, gap)

            val totalEt = field(saved.total?.toString().orEmpty(), "Toplam SGK günü (staj dahil)")
            val internEt = field(saved.intern?.toString().orEmpty(), "Staj günü (isteğe bağlı)")
            val neverCb = CheckBox(activity).apply {
                text = "Hiç çalışmadım"
                isChecked = saved.neverWorked
                setTextColor(t.text)
                minimumHeight = Ui.dp(activity, 48)
            }
            body.addView(totalEt, gap)
            body.addView(internEt, gap)
            body.addView(neverCb, gap)
            body.addView(btn("Kaydet", true) {
                val total = parseDays(totalEt.text.toString())
                val intern = parseDays(internEt.text.toString())
                if (!neverCb.isChecked && total == null) {
                    Toast.makeText(activity, "Toplam gün sayısını yaz ya da \"Hiç çalışmadım\"ı işaretle.", Toast.LENGTH_LONG).show()
                } else if (intern != null && total != null && intern > total) {
                    Toast.makeText(activity, "Staj günü toplamdan büyük olamaz.", Toast.LENGTH_LONG).show()
                } else {
                    save(prefs, total, intern, neverCb.isChecked)
                    Toast.makeText(activity, "SGK günü yalnız cihazına kaydedildi.", Toast.LENGTH_SHORT).show()
                    dlg.dismiss()
                }
            }, gap)
        }
    }
}
