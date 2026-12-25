package com.cem.jarvis

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.ColorUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService

internal object CareerFeatureSheets {

    private fun lbl(ctx: Activity, text: String, sp: Float, bold: Boolean, color: Int): TextView =
        TextView(ctx).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, ThemeManager.current.scaledSp(sp))
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, Ui.dp(ctx, 2), 0, Ui.dp(ctx, 2))
        }

    private fun boxBg(fill: Int, stroke: Int, radiusDp: Int = 14, ctx: Activity): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = Ui.dp(ctx, radiusDp).toFloat()
            setStroke(Ui.dp(ctx, 1), stroke)
        }

    private fun inputField(ctx: Activity, value: String, hintText: String, numberDecimal: Boolean = false): EditText =
        EditText(ctx).apply {
            val t = ThemeManager.current
            setText(value)
            hint = hintText
            setTextColor(t.text)
            setHintTextColor(t.muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(13f))
            minimumHeight = Ui.dp(ctx, 48)
            setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 10), Ui.dp(ctx, 12), Ui.dp(ctx, 10))
            background = boxBg(t.card2, t.line, 12, ctx)
            if (numberDecimal) {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            }
        }

    private fun actionBtn(ctx: Activity, labelText: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(ctx).apply {
            val t = ThemeManager.current
            text = labelText
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, t.scaledSp(12f))
            setTextColor(if (primary) t.onAccent else t.text)
            if (primary) setTypeface(typeface, android.graphics.Typeface.BOLD)
            minimumHeight = Ui.dp(ctx, 48)
            setPadding(Ui.dp(ctx, 12), Ui.dp(ctx, 8), Ui.dp(ctx, 12), Ui.dp(ctx, 8))
            val bg = boxBg(if (primary) t.accent else t.card2, if (primary) t.accent else t.line, 12, ctx)
            background = Ui.pressable(ctx, bg, 12)
            setOnClickListener {
                ThemeManager.performHaptic(this)
                onClick()
            }
        }

    private fun lp(ctx: Activity, w: Int = -1, h: Int = -2, topDp: Int = 0, bottomDp: Int = 6): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(w, h).apply {
            setMargins(0, Ui.dp(ctx, topDp), 0, Ui.dp(ctx, bottomDp))
        }

    fun showExtendedProfileSheet(
        activity: Activity,
        prefs: SharedPreferences,
        onSaved: () -> Unit
    ) {
        val current = CareerExpandedEligibility.loadProfile(prefs)
        val t = ThemeManager.current
        UiEffects.showBottomSheet(activity, "Detaylı Aday Profili (9 Kriter)") { body, dlg ->
            body.addView(
                lbl(
                    activity,
                    "Boy, kilo, doğum yılı ve ikamet bilgileri yalnızca cihazınızda saklanır; bulut yedeğine gönderilmez.",
                    11f,
                    false,
                    t.muted
                ),
                lp(activity, bottomDp = 8)
            )

            val birthEt = inputField(activity, current.birthYear?.toString().orEmpty(), "Doğum yılı (ör. 1998)", true)
            val cityEt = inputField(activity, current.residenceCity, "İkamet ili / ilçesi (ör. Malatya)")
            fun kpssScoreOf(k: String): String =
                (current.kpssScores[k] ?: current.kpssScore?.takeIf { current.kpssType == k })?.toString().orEmpty()
            val kpssP94Et = inputField(activity, kpssScoreOf("P94"), "P94 puanı (Lise)", true)
            val kpssP93Et = inputField(activity, kpssScoreOf("P93"), "P93 puanı (Ön lisans)", true)
            val kpssP3Et = inputField(activity, kpssScoreOf("P3"), "P3 puanı (Lisans)", true)
            val kpssYearEt = inputField(activity, current.kpssYear?.toString().orEmpty(), "KPSS Yılı (ör. 2024 veya 2026)", true)
            val heightEt = inputField(activity, current.heightCm?.toString().orEmpty(), "Boy (cm, isteğe bağlı)", true)
            val weightEt = inputField(activity, current.weightKg?.toString().orEmpty(), "Kilo (kg, isteğe bağlı)", true)
            val certEt = inputField(activity, current.certificatesText, "Sertifika / Ehliyet (ör. B sınıfı ehliyet, MEB Bilgisayar 6225)")

            var selectedGender = current.gender
            var selectedMilitary = current.military
            var selectedEdu = current.educationLevel
            var selectedKpssType = current.kpssType

            val formalCheck = CheckBox(activity).apply {
                text = "Örgün öğretim mezunuyum / devam ediyorum"
                isChecked = current.formalEducation
                setTextColor(t.text)
                minimumHeight = Ui.dp(activity, 48)
            }

            fun renderToggleGroup(title: String, labels: List<String>, activeIdx: Int, onPick: (Int) -> Unit): LinearLayout {
                val wrap = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                wrap.addView(lbl(activity, title, 11f, true, t.accentText))
                lateinit var holder: LinearLayout
                fun draw(idxNow: Int) {
                    holder.removeAllViews()
                    labels.forEachIndexed { idx, s ->
                        val active = idx == idxNow
                        val b = actionBtn(activity, s, primary = active) {
                            onPick(idx)
                            draw(idx)
                        }
                        holder.addView(b, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply {
                            if (idx < labels.lastIndex) rightMargin = Ui.dp(activity, 4)
                        })
                    }
                }
                holder = Ui.row(activity)
                draw(activeIdx)
                wrap.addView(holder)
                return wrap
            }

            body.addView(renderToggleGroup("Öğrenim Düzeyi", listOf("Lise", "Ön Lisans", "Lisans"), when (selectedEdu) {
                ExtendedEduLevel.HIGH_SCHOOL -> 0
                ExtendedEduLevel.BACHELOR -> 2
                else -> 1
            }) { idx ->
                selectedEdu = when (idx) {
                    0 -> ExtendedEduLevel.HIGH_SCHOOL
                    2 -> ExtendedEduLevel.BACHELOR
                    else -> ExtendedEduLevel.ASSOCIATE
                }
            }, lp(activity, bottomDp = 6))

            body.addView(renderToggleGroup("KPSS Puan Türü", listOf("P94", "P93", "P3"), when (selectedKpssType) {
                "P94" -> 0
                "P3" -> 2
                else -> 1
            }) { idx ->
                selectedKpssType = listOf("P94", "P93", "P3")[idx]
            }, lp(activity, bottomDp = 6))

            body.addView(renderToggleGroup("Cinsiyet", GenderOption.entries.map { it.label }, selectedGender.ordinal) {
                selectedGender = GenderOption.entries[it]
            }, lp(activity, bottomDp = 6))

            body.addView(renderToggleGroup("Askerlik", MilitaryOption.entries.map { it.label }, selectedMilitary.ordinal) {
                selectedMilitary = MilitaryOption.entries[it]
            }, lp(activity, bottomDp = 6))

            body.addView(formalCheck, lp(activity, bottomDp = 6))
            body.addView(lbl(activity, "Doğum yılı / KPSS puanı / KPSS yılı", 11f, true, t.accentText))
            body.addView(birthEt, lp(activity, bottomDp = 4))
            body.addView(kpssP94Et, lp(activity, bottomDp = 4))
            body.addView(kpssP93Et, lp(activity, bottomDp = 4))
            body.addView(kpssP3Et, lp(activity, bottomDp = 4))
            body.addView(kpssYearEt, lp(activity, bottomDp = 4))
            body.addView(lbl(activity, "İkamet ili ve belgeler", 11f, true, t.accentText))
            body.addView(cityEt, lp(activity, bottomDp = 4))
            body.addView(certEt, lp(activity, bottomDp = 4))
            body.addView(lbl(activity, "Boy ve kilo (yalnızca ilgili kadro kontrolleri için)", 11f, true, t.accentText))
            val hwRow = Ui.row(activity)
            hwRow.addView(heightEt, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = Ui.dp(activity, 6) })
            hwRow.addView(weightEt, LinearLayout.LayoutParams(0, -2, 1f))
            body.addView(hwRow, lp(activity, bottomDp = 10))

            body.addView(actionBtn(activity, "SGK günümü gir (yalnız cihazda)", false) {
                CareerSgkDays.showSheet(activity, prefs)
            }, lp(activity, bottomDp = 6))

            body.addView(actionBtn(activity, "Detaylı Profili Kaydet", primary = true) {
                fun parseScore(e: EditText): Double? =
                    e.text.toString().replace(',', '.').trim().toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
                val scoresMap = listOfNotNull(
                    parseScore(kpssP94Et)?.let { "P94" to it },
                    parseScore(kpssP93Et)?.let { "P93" to it },
                    parseScore(kpssP3Et)?.let { "P3" to it }
                ).toMap()
                val updated = ExtendedCandidateProfile(
                    birthYear = birthEt.text.toString().trim().toIntOrNull()?.takeIf { it in 1950..2012 },
                    gender = selectedGender,
                    heightCm = heightEt.text.toString().trim().toIntOrNull()?.takeIf { it in 120..230 },
                    weightKg = weightEt.text.toString().trim().toIntOrNull()?.takeIf { it in 30..220 },
                    residenceCity = cityEt.text.toString().trim(),
                    military = selectedMilitary,
                    formalEducation = formalCheck.isChecked,
                    educationLevel = selectedEdu,
                    kpssYear = kpssYearEt.text.toString().trim().toIntOrNull()?.takeIf { it in 2020..2030 } ?: current.kpssYear,
                    kpssType = selectedKpssType,
                    kpssScore = scoresMap[selectedKpssType] ?: scoresMap.values.firstOrNull(),
                    kpssScores = scoresMap,
                    certificatesText = certEt.text.toString().trim(),
                    departmentKeywords = current.departmentKeywords
                )
                CareerExpandedEligibility.saveProfile(prefs, updated)
                Toast.makeText(activity, "Detaylı aday profili kaydedildi.", Toast.LENGTH_SHORT).show()
                dlg.dismiss()
                onSaved()
            }, lp(activity))
        }
    }

    fun showKpssExtendedAndCatalogSheet(activity: Activity, prefs: SharedPreferences) {
        val t = ThemeManager.current
        fun lbl(text: String, sp: Float, bold: Boolean, color: Int): TextView =
            this@CareerFeatureSheets.lbl(activity, text, sp, bold, color)
        UiEffects.showBottomSheet(activity, "KPSS Hedef Net & Nitelik/Taban Kataloğu") { body, _ ->
            var activeTab = 0
            val contentSlot = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

            fun renderTab() {
                contentSlot.removeAllViews()
                when (activeTab) {
                    0 -> {
                        // Net & Puan Hesaplayıcı (4 yanlış 1 doğruyu götürür)
                        var scoreType = "P93"
                        val card = CareerUiComponents.glassPanel(activity)
                        card.addView(lbl("KPSS PUAN & NET HESAPLAYICI (4 yanlış 1 doğruyu götürür)", 11f, true, t.accentText))
                        val typeRow = Ui.row(activity)
                        lateinit var outLbl: TextView
                        val subjects = listOf(
                            "Türkçe" to 30,
                            "Matematik" to 30,
                            "Tarih" to 27,
                            "Coğrafya" to 18,
                            "Vatandaşlık" to 15
                        )
                        val cInputs = ArrayList<EditText>()
                        val wInputs = ArrayList<EditText>()

                        fun drawTypes() {
                            typeRow.removeAllViews()
                            listOf("P94 (Lise)", "P93 (Önlisans)", "P3 (Lisans)").forEach { label ->
                                val code = label.substringBefore(' ')
                                val active = code == scoreType
                                typeRow.addView(actionBtn(activity, label, active) {
                                    scoreType = code
                                    drawTypes()
                                }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
                            }
                        }
                        drawTypes()
                        card.addView(typeRow, lp(activity, topDp = 4, bottomDp = 6))

                        subjects.forEach { (name, maxQ) ->
                            val row = Ui.row(activity)
                            row.addView(lbl("$name ($maxQ)", 12f, true, t.text), LinearLayout.LayoutParams(0, -2, 1.2f))
                            val ce = inputField(activity, "20", "Doğru", true)
                            val we = inputField(activity, "4", "Yanlış", true)
                            cInputs += ce
                            wInputs += we
                            row.addView(ce, LinearLayout.LayoutParams(0, -2, 0.9f).apply { rightMargin = Ui.dp(activity, 4) })
                            row.addView(we, LinearLayout.LayoutParams(0, -2, 0.9f))
                            card.addView(row, lp(activity, bottomDp = 4))
                        }

                        outLbl = lbl("Sonucu görmek için 'Hesapla'ya basın.", 12f, true, t.blue)
                        card.addView(actionBtn(activity, "Net & Tahmini Puanı Hesapla", primary = true) {
                            val inputs = subjects.mapIndexed { idx, (name, maxQ) ->
                                val c = cInputs[idx].text.toString().toIntOrNull() ?: 0
                                val w = wInputs[idx].text.toString().toIntOrNull() ?: 0
                                KpssSubjectInput(name, maxQ, c, w)
                            }
                            val est = KpssExtendedCalculator.estimateScore(scoreType, inputs)
                            outLbl.text = buildString {
                                appendLine("Tahmini ${est.scoreType} Puanı: ${"%.3f".format(Locale("tr", "TR"), est.estimatedScore)}")
                                appendLine("Toplam Net: ${est.totalNet} (GY: ${est.totalGyNet} · GK: ${est.totalGkNet})")
                                est.breakdowns.forEach { b ->
                                    appendLine("• ${b.name}: ${b.correct}D ${b.wrong}Y → ${b.net} net")
                                }
                                append(est.disclaimer)
                            }
                        }, lp(activity, topDp = 4, bottomDp = 6))
                        card.addView(outLbl)
                        contentSlot.addView(card)
                    }
                    1 -> {
                        // Hedef Net Planlayıcı
                        val card = CareerUiComponents.glassPanel(activity)
                        card.addView(lbl("HEDEF PUAN İÇİN GEREKLİ DERS NETLERİ", 11f, true, t.accentText))
                        val targetEt = inputField(activity, "85", "Hedef KPSS puanı (50 - 100)", true)
                        var scoreType = "P93"
                        val typeRow = Ui.row(activity)
                        fun drawTypes() {
                            typeRow.removeAllViews()
                            listOf("P94", "P93", "P3").forEach { code ->
                                typeRow.addView(actionBtn(activity, code, code == scoreType) {
                                    scoreType = code
                                    drawTypes()
                                }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
                            }
                        }
                        drawTypes()
                        val planOut = lbl("", 12f, false, t.text)
                        fun refreshPlan() {
                            val tScore = targetEt.text.toString().replace(',', '.').toDoubleOrNull() ?: 85.0
                            val plan = KpssExtendedCalculator.planTargetNets(tScore, scoreType)
                            planOut.text = buildString {
                                appendLine(plan.note)
                                appendLine()
                                plan.subjects.forEach { s ->
                                    appendLine("• ${s.subjectName} (${s.maxQuestions} soru): önerilen ${s.recommendedNet} net")
                                }
                                append("\nNot: Tahmini katsayı hesabıdır; gerçek puan ÖSYM ortalamasına göre değişir.")
                            }
                        }
                        card.addView(typeRow, lp(activity, topDp = 4, bottomDp = 6))
                        card.addView(targetEt, lp(activity, bottomDp = 6))
                        card.addView(actionBtn(activity, "Hedef Net Dağılımını Hesapla", true) { refreshPlan() }, lp(activity, bottomDp = 6))
                        refreshPlan()
                        card.addView(planOut)
                        contentSlot.addView(card)
                    }
                    2 -> {
                        // Nitelik Kodları Kataloğu
                        val card = CareerUiComponents.glassPanel(activity)
                        card.addView(lbl("ÖSYM NİTELİK KODLARI (L / N / O / ÖZEL)", 11f, true, t.accentText))
                        val searchEt = inputField(activity, "", "Kod veya bölüm ara (ör. 3291, elektrik, 6225)")
                        var lvl = "ALL"
                        val listBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                        fun renderQuals() {
                            listBox.removeAllViews()
                            val rows = CareerKpssCatalog.searchQualificationCodes(searchEt.text.toString(), lvl, activity)
                            listBox.addView(lbl("${rows.size} nitelik kodu listeleniyor", 11f, true, t.muted))
                            rows.take(40).forEach { q ->
                                val item = LinearLayout(activity).apply {
                                    orientation = LinearLayout.VERTICAL
                                    setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6))
                                    background = boxBg(t.card2, t.line, 10, activity)
                                }
                                item.addView(lbl("${q.code} · Düzey: ${q.level} · ${q.source}", 11f, true, t.accentText))
                                item.addView(lbl(q.description, 12f, false, t.text))
                                listBox.addView(item, lp(activity, topDp = 3, bottomDp = 3))
                            }
                        }
                        val lvlRow = Ui.row(activity)
                        fun drawLvls() {
                            lvlRow.removeAllViews()
                            listOf("ALL" to "Tümü", "O" to "O (Lise)", "N" to "N (Ön)", "L" to "L (Lis)", "OZEL" to "Özel").forEach { (k, l) ->
                                lvlRow.addView(actionBtn(activity, l, lvl == k) {
                                    lvl = k
                                    drawLvls()
                                    renderQuals()
                                }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 3) })
                            }
                        }
                        drawLvls()
                        card.addView(lvlRow, lp(activity, topDp = 4, bottomDp = 4))
                        card.addView(searchEt, lp(activity, bottomDp = 4))
                        card.addView(actionBtn(activity, "Nitelik Kodlarında Ara", true) { renderQuals() }, lp(activity, bottomDp = 6))
                        renderQuals()
                        card.addView(listBox)
                        contentSlot.addView(card)
                    }
                    else -> {
                        // Taban Puan & Merkezi Yerleştirme Arşivi
                        val card = CareerUiComponents.glassPanel(activity)
                        card.addView(lbl("MERKEZİ YERLEŞTİRME & TABAN PUAN ARŞİVİ", 11f, true, t.accentText))
                        val searchEt = inputField(activity, "", "Kurum, şehir, bölüm veya kod ara (ör. TEİAŞ, Malatya)")
                        var lvl = "ALL"
                        val listBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                        fun renderCutoffs() {
                            listBox.removeAllViews()
                            val rows = CareerKpssCatalog.searchCutoffs(searchEt.text.toString(), lvl, null, activity)
                            listBox.addView(lbl("${rows.size} yerleştirme kaydı bulundu", 11f, true, t.muted))
                            rows.take(40).forEach { r ->
                                val item = LinearLayout(activity).apply {
                                    orientation = LinearLayout.VERTICAL
                                    setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6))
                                    background = boxBg(t.card2, t.line, 10, activity)
                                }
                                item.addView(lbl("${r.series} (${r.levelCode}) · ${r.city} · Kontenjan: ${r.quota}", 10f, true, t.blue))
                                item.addView(lbl("${r.institution} — ${r.department}", 12f, true, t.text))
                                item.addView(lbl("Taban: ${r.minScore} · Tavan: ${r.maxScore} · Nitelik: ${r.qualificationCodes}", 11f, false, t.green))
                                listBox.addView(item, lp(activity, topDp = 3, bottomDp = 3))
                            }
                        }
                        val lvlRow = Ui.row(activity)
                        fun drawLvls() {
                            lvlRow.removeAllViews()
                            listOf("ALL" to "Tümü", "O" to "Ortaöğretim", "N" to "Ön Lisans", "L" to "Lisans").forEach { (k, l) ->
                                lvlRow.addView(actionBtn(activity, l, lvl == k) {
                                    lvl = k
                                    drawLvls()
                                    renderCutoffs()
                                }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 3) })
                            }
                        }
                        drawLvls()
                        card.addView(lvlRow, lp(activity, topDp = 4, bottomDp = 4))
                        card.addView(searchEt, lp(activity, bottomDp = 4))
                        card.addView(actionBtn(activity, "Taban Puanlarda Ara", true) { renderCutoffs() }, lp(activity, bottomDp = 6))
                        renderCutoffs()
                        card.addView(listBox)
                        contentSlot.addView(card)
                    }
                }
            }

            fun buildSeg() {
                val seg = CareerUiComponents.segmentedControl(
                    activity,
                    listOf("Net/Puan", "Hedef Net", "Nitelik", "Taban"),
                    activeTab
                ) { next ->
                    activeTab = next
                    body.removeViewAt(0)
                    buildSeg()
                    renderTab()
                }
                body.addView(seg, 0, lp(activity, bottomDp = 8))
            }

            body.addView(contentSlot)
            buildSeg()
            renderTab()
        }
    }

    fun showEkpssPortalSheet(activity: Activity, prefs: SharedPreferences) {
        val t = ThemeManager.current
        fun lbl(text: String, sp: Float, bold: Boolean, color: Int): TextView =
            this@CareerFeatureSheets.lbl(activity, text, sp, bold, color)
        var profile = CareerEkpssAcademicModule.loadEkpssProfile(prefs)
        UiEffects.showBottomSheet(activity, "EKPSS / Engelli Aday Portalı") { body, _ ->
            val privacyCard = CareerUiComponents.glassPanel(activity)
            privacyCard.addView(lbl("ÜCRETSİZ & YEREL GİZLİLİK", 11f, true, t.green))
            privacyCard.addView(lbl(CareerEkpssAcademicModule.EKPSS_FREE_PRIVACY_NOTE, 11f, false, t.text))
            body.addView(privacyCard, lp(activity, bottomDp = 8))

            val profileCard = CareerUiComponents.glassPanel(activity)
            profileCard.addView(lbl("EKPSS PROFİLİ", 11f, true, t.accentText))
            var selEdu = profile.education
            var selRoute = profile.route
            var selGroup = profile.disabilityGroup
            var selRate = profile.disabilityRate

            val scoreEt = inputField(activity, profile.ekpssScore?.toString().orEmpty(), "EKPSS Puanı (Kura ise boş bırak)", true)
            val reportCb = CheckBox(activity).apply {
                text = "Geçerli Engelli Sağlık Kurulu Raporum (%40+) var"
                isChecked = profile.hasValidReport
                setTextColor(t.text)
                minimumHeight = Ui.dp(activity, 48)
            }

            val eduRow = Ui.row(activity)
            fun drawEdu() {
                eduRow.removeAllViews()
                EkpssEducation.entries.forEach { e ->
                    eduRow.addView(actionBtn(activity, "${e.label} (${e.code})", selEdu == e) {
                        selEdu = e
                        drawEdu()
                    }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 3) })
                }
            }
            drawEdu()

            val routeRow = Ui.row(activity)
            fun drawRoute() {
                routeRow.removeAllViews()
                EkpssRoute.entries.forEach { r ->
                    routeRow.addView(actionBtn(activity, if (r == EkpssRoute.PUAN) "EKPSS Puanı" else "Kura Yolu", selRoute == r) {
                        selRoute = r
                        drawRoute()
                    }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
                }
            }
            drawRoute()

            val groupRow = Ui.row(activity)
            fun drawGroup() {
                groupRow.removeAllViews()
                listOf(DisabilityGroup.GENEL, DisabilityGroup.GORME, DisabilityGroup.ISITME, DisabilityGroup.ORTOPEDIK).forEach { g ->
                    groupRow.addView(actionBtn(activity, g.label.substringBefore(' '), selGroup == g) {
                        selGroup = g
                        drawGroup()
                    }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 3) })
                }
            }
            drawGroup()

            val rateRow = Ui.row(activity)
            fun drawRate() {
                rateRow.removeAllViews()
                DisabilityRate.entries.forEach { r ->
                    rateRow.addView(actionBtn(activity, r.label, selRate == r) {
                        selRate = r
                        drawRate()
                    }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 3) })
                }
            }
            drawRate()

            val archiveSlot = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            fun renderArchive() {
                archiveSlot.removeAllViews()
                val archCard = CareerUiComponents.glassPanel(activity)
                archCard.addView(lbl("EKPSS YERLEŞTİRME ARŞİVİ (${selEdu.code}) & NİTELİK KODLARI", 11f, true, t.accentText))
                val rows = CareerEkpssAcademicModule.getEkpssArchive("", selEdu.code, activity)
                rows.take(12).forEach { r ->
                    val status = CareerEkpssAcademicModule.evaluateEkpssSummary(profile, r)
                    val box = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6))
                        background = boxBg(t.card2, t.line, 10, activity)
                    }
                    box.addView(lbl("${r.year} (${r.levelCode}) · ${r.city} · Taban: ${r.minScore} · Kod: ${r.qualCode}", 10f, true, t.blue))
                    box.addView(lbl("${r.institution} — ${r.department}", 12f, true, t.text))
                    box.addView(lbl(status, 11f, false, t.green))
                    archCard.addView(box, lp(activity, topDp = 3, bottomDp = 3))
                }
                val quals = CareerEkpssAcademicModule.getEkpssQuals("", selEdu.code, activity)
                archCard.addView(lbl("EKPSS Nitelik Kodları (${quals.size})", 11f, true, t.accentText), lp(activity, topDp = 6, bottomDp = 2))
                quals.take(8).forEach { q ->
                    archCard.addView(lbl("• ${q.code} (${q.level}): ${q.description}", 11f, false, t.text))
                }
                archiveSlot.addView(archCard)
            }

            profileCard.addView(eduRow, lp(activity, topDp = 4, bottomDp = 4))
            profileCard.addView(routeRow, lp(activity, bottomDp = 4))
            profileCard.addView(groupRow, lp(activity, bottomDp = 4))
            profileCard.addView(rateRow, lp(activity, bottomDp = 4))
            profileCard.addView(reportCb, lp(activity, bottomDp = 4))
            profileCard.addView(scoreEt, lp(activity, bottomDp = 6))
            profileCard.addView(actionBtn(activity, "EKPSS Profilini Kaydet & Arşivi Karşılaştır", true) {
                profile = EkpssProfile(
                    education = selEdu,
                    disabilityGroup = selGroup,
                    disabilityRate = selRate,
                    route = selRoute,
                    ekpssScore = scoreEt.text.toString().replace(',', '.').trim().toDoubleOrNull()?.takeIf { it in 0.0..100.0 },
                    hasValidReport = reportCb.isChecked
                )
                CareerEkpssAcademicModule.saveEkpssProfile(prefs, profile)
                Toast.makeText(activity, "EKPSS profili yerel olarak kaydedildi.", Toast.LENGTH_SHORT).show()
                renderArchive()
            })
            body.addView(profileCard, lp(activity, bottomDp = 8))
            renderArchive()
            body.addView(archiveSlot)
        }
    }

    fun showAcademicPortalSheet(
        activity: Activity,
        prefs: SharedPreferences,
        activeHits: List<Net.Hit>
    ) {
        val t = ThemeManager.current
        fun lbl(text: String, sp: Float, bold: Boolean, color: Int): TextView =
            this@CareerFeatureSheets.lbl(activity, text, sp, bold, color)
        var profile = CareerEkpssAcademicModule.loadAcademicProfile(prefs)
        UiEffects.showBottomSheet(activity, "Akademik Kadro & ALES Değerlendirme") { body, _ ->
            body.addView(lbl(CareerEkpssAcademicModule.ACADEMIC_FORMULA_NOTE, 11f, false, t.muted), lp(activity, bottomDp = 8))
            val formCard = CareerUiComponents.glassPanel(activity)
            formCard.addView(lbl("AKADEMİK PROFİL (KPSS PROFİLİNDEN AYRIDIR)", 11f, true, t.accentText))

            var selDegree = profile.degree
            val degRow = Ui.row(activity)
            fun drawDeg() {
                degRow.removeAllViews()
                AcademicDegree.entries.forEach { d ->
                    degRow.addView(actionBtn(activity, d.label.substringBefore(' '), selDegree == d) {
                        selDegree = d
                        drawDeg()
                    }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 3) })
                }
            }
            drawDeg()

            val alesEt = inputField(activity, profile.alesScore.toString(), "ALES Puanı (0-100)", true)
            val gpaEt = inputField(activity, profile.gpa100.toString(), "Mezuniyet Notu 100'lük (0-100)", true)
            val langEt = inputField(activity, profile.foreignLangScore.toString(), "Yabancı Dil YDS/YÖKDİL (0-100)", true)
            val examEt = inputField(activity, profile.entranceExamScore.toString(), "Giriş Sınavı Tahmini (0-100)", true)
            val birthEt = inputField(activity, profile.birthYear?.toString().orEmpty(), "Doğum yılı (Arş. Gör. 35 yaş için)", true)
            val fieldEt = inputField(activity, profile.fieldKeyword, "Bölüm / Anabilim dalı (ör. Elektrik)")

            val resultSlot = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            fun renderEval() {
                resultSlot.removeAllViews()
                val (pre, fin) = CareerEkpssAcademicModule.calculateAcademicScore(profile)
                val summaryCard = CareerUiComponents.glassPanel(activity)
                val passText = if (fin >= 65.0) "65 BARAJI GEÇİLİYOR" else "65 BARAJININ ALTINDA"
                val passColor = if (fin >= 65.0) t.green else t.red
                summaryCard.addView(lbl("Ön Değerlendirme (%60 ALES + %40 Dil): $pre", 12f, true, t.blue))
                summaryCard.addView(lbl("Nihai Puan (30/30/10/30): $fin · $passText", 13f, true, passColor))

                val academicHits = activeHits.filter {
                    val n = CareerCategoryMapper.normalizeTurkish("${it.title} ${it.snippet}")
                    n.contains("arastirma gorevlisi") || n.contains("ogretim gorevlisi") || n.contains("doktor ogretim") || n.contains("akademik")
                }
                if (academicHits.isEmpty()) {
                    val sample = CareerEkpssAcademicModule.evaluateAcademicRow(
                        profile,
                        "Araştırma Görevlisi / Öğretim Görevlisi İlanları",
                        "Örnek Devlet Üniversitesi"
                    )
                    summaryCard.addView(lbl("Örnek Durum: ${sample.statusNote}", 11f, false, t.text), lp(activity, topDp = 4))
                } else {
                    summaryCard.addView(lbl("Mevcut Akademik Kadro İlanlarıyla Eşleşme (${academicHits.size})", 11f, true, t.accentText), lp(activity, topDp = 6))
                    academicHits.take(10).forEach { h ->
                        val row = CareerEkpssAcademicModule.evaluateAcademicRow(
                            profile,
                            h.title,
                            CareerCardFieldExtractor.extractInstitutionFromTitle(h.title) ?: "Üniversite"
                        )
                        val box = LinearLayout(activity).apply {
                            orientation = LinearLayout.VERTICAL
                            setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6))
                            background = boxBg(t.card2, t.line, 10, activity)
                        }
                        box.addView(lbl("${row.institution} · ${row.title.take(90)}", 12f, true, t.text))
                        box.addView(lbl(row.statusNote, 11f, false, if (row.passes65Threshold && row.age35Eligible != false) t.green else t.amber))
                        summaryCard.addView(box, lp(activity, topDp = 3, bottomDp = 3))
                    }
                }
                resultSlot.addView(summaryCard)
            }

            formCard.addView(degRow, lp(activity, topDp = 4, bottomDp = 4))
            formCard.addView(alesEt, lp(activity, bottomDp = 4))
            formCard.addView(gpaEt, lp(activity, bottomDp = 4))
            formCard.addView(langEt, lp(activity, bottomDp = 4))
            formCard.addView(examEt, lp(activity, bottomDp = 4))
            formCard.addView(birthEt, lp(activity, bottomDp = 4))
            formCard.addView(fieldEt, lp(activity, bottomDp = 6))
            formCard.addView(actionBtn(activity, "Akademik Profili Kaydet & Hesapla", true) {
                profile = AcademicProfile(
                    degree = selDegree,
                    alesScore = alesEt.text.toString().replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 75.0,
                    gpa100 = gpaEt.text.toString().replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 80.0,
                    foreignLangScore = langEt.text.toString().replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 65.0,
                    entranceExamScore = examEt.text.toString().replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 75.0,
                    birthYear = birthEt.text.toString().trim().toIntOrNull()?.takeIf { it in 1950..2010 },
                    fieldKeyword = fieldEt.text.toString().trim()
                )
                CareerEkpssAcademicModule.saveAcademicProfile(prefs, profile)
                Toast.makeText(activity, "Akademik profil kaydedildi.", Toast.LENGTH_SHORT).show()
                renderEval()
            })
            body.addView(formCard, lp(activity, bottomDp = 8))
            renderEval()
            body.addView(resultSlot)
        }
    }

    /** Halk Eğitim: seçili ildeki açılan kurslar ve yeni kurs bildirimi. */
    fun showCoursesSheet(
        activity: Activity,
        prefs: SharedPreferences,
        ioExecutor: ExecutorService,
        onOpenUrl: (String) -> Unit
    ) {
        val t = ThemeManager.current
        UiEffects.showBottomSheet(activity, "Halk Eğitim kursları") { body, dlg ->
            var provinces: List<String> = emptyList()
            val status = lbl(activity, "", 11f, false, t.muted)
            val controls = Ui.row(activity)
            val listBox = Ui.column(activity)
            body.addView(controls, lp(activity))
            body.addView(status, lp(activity))
            body.addView(listBox, lp(activity))

            fun load() {
                val city = CareerCourses.city(prefs)
                listBox.removeAllViews()
                status.text = if (city.isBlank()) "İl listesi alınıyor…" else "$city kursları alınıyor…"
                if (ioExecutor.isShutdown) return
                ioExecutor.execute {
                    val result = CareerCourses.fetch(city)
                    val seen = CareerCourses.seen(prefs, city)
                    val fresh = CareerCourses.newOnes(seen, result.courses).map { it.key }.toSet()
                    if (result.error == null && city.isNotBlank()) CareerCourses.markSeen(prefs, city, result.courses)
                    activity.runOnUiThread {
                        if (activity.isFinishing || activity.isDestroyed || !dlg.isShowing) return@runOnUiThread
                        if (result.provinces.isNotEmpty()) provinces = result.provinces
                        if (result.error != null) {
                            listBox.addView(actionBtn(activity, "Sayfayı uygulamada aç", true) {
                                showCoursePage(activity, prefs)
                            }, lp(activity))
                        }
                        status.text = result.error ?: when {
                            city.isBlank() -> "Kursları görmek için ilini seç."
                            result.courses.isEmpty() -> "$city için listelenen açık kurs yok."
                            else -> "$city: ${result.courses.size} kurs (sitenin ilk sayfası) · ${fresh.size} yeni"
                        }
                        result.courses.sortedByDescending { it.key in fresh }.forEach { c ->
                            val card = Ui.column(activity).apply {
                                setPadding(Ui.dp(activity, 10), Ui.dp(activity, 8), Ui.dp(activity, 10), Ui.dp(activity, 8))
                                background = boxBg(t.card2, t.line, 12, activity)
                            }
                            card.addView(lbl(activity, (if (c.key in fresh) "YENİ · " else "") + c.name, 13f, true, t.text))
                            listOf(
                                listOf(c.district, c.institution).filter { it.isNotBlank() }.joinToString(" · "),
                                c.place,
                                listOf(c.startDate, c.endDate).filter { it.isNotBlank() }.joinToString(" – "),
                                listOf(
                                    c.hours.takeIf { it.isNotBlank() }?.let { "Süre: $it" },
                                    c.quota.takeIf { it.isNotBlank() }?.let { "Kontenjan: $it" },
                                    c.terms.takeIf { it.isNotBlank() }?.let { "Şartlar: $it" }
                                ).filterNotNull().joinToString(" · ")
                            ).filter { it.isNotBlank() }.forEach { card.addView(lbl(activity, it, 11f, false, t.muted)) }
                            listBox.addView(card, lp(activity))
                        }
                    }
                }
            }

            fun notifyLabel() = if (prefs.getBoolean(CareerCourses.PREF_NOTIFY, false)) "Bildirim açık" else "Bildirim aç"
            controls.addView(actionBtn(activity, "İl seç", false) {
                if (provinces.isEmpty()) {
                    load()
                } else {
                    android.app.AlertDialog.Builder(activity)
                        .setTitle("Kurs ili")
                        .setItems(provinces.toTypedArray()) { _, index ->
                            prefs.edit().putString(CareerCourses.PREF_CITY, provinces[index]).apply()
                            load()
                        }
                        .show()
                }
            }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
            lateinit var notifyBtn: Button
            notifyBtn = actionBtn(activity, notifyLabel(), false) {
                val on = !prefs.getBoolean(CareerCourses.PREF_NOTIFY, false)
                prefs.edit().putBoolean(CareerCourses.PREF_NOTIFY, on).apply()
                notifyBtn.text = notifyLabel()
            }
            controls.addView(notifyBtn, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
            controls.addView(actionBtn(activity, "Başvur (site)", true) {
                dlg.dismiss()
                onOpenUrl(IskurLiveClient.MEB_COURSES_URL)
            }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f))
            load()
        }
    }

    /**
     * Resmî kurs sayfasını uygulama içinde açar; il kayıtlıysa seçip "Listele"ye basar.
     * Sayfanın yapısı ne olursa olsun kullanıcı listeyi elle de getirebilir.
     */
    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private fun showCoursePage(activity: Activity, prefs: SharedPreferences) {
        val t = ThemeManager.current
        val city = CareerCourses.city(prefs)
        val dialog = android.app.Dialog(activity, android.R.style.Theme_DeviceDefault_NoActionBar)
        val root = Ui.column(activity).apply { setBackgroundColor(t.card) }
        val info = lbl(activity, "Sayfa açılıyor…", 11f, false, t.text).apply { maxLines = 5 }
        val web = android.webkit.WebView(activity)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.builtInZoomControls = true
        web.settings.displayZoomControls = false
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        var autoSteps = 0
        val autoJs = "(function(c){function n(s){return (s||'').toLocaleUpperCase('tr-TR')}" +
            "var sel=null,opt=null;document.querySelectorAll('select').forEach(function(s){Array.from(s.options).forEach(function(o){" +
            "if(!opt&&n(o.text).indexOf(n(c))>=0){sel=s;opt=o}})});if(!opt)return 'il-yok';" +
            "if(sel.value!==opt.value){sel.value=opt.value;sel.dispatchEvent(new Event('change',{bubbles:true}))}" +
            "var b=Array.from(document.querySelectorAll('input[type=submit],input[type=button],button,a')).find(function(e){" +
            "return n(e.value||e.innerText).indexOf('LİSTELE')>=0});if(!b)return 'dugme-yok';" +
            "setTimeout(function(){b.click()},600);return 'tamam'})(" + org.json.JSONObject.quote(city) + ")"
        fun readPage() {
            if (!dialog.isShowing) return
            web.evaluateJavascript("document.documentElement.outerHTML") { raw ->
                if (!dialog.isShowing) return@evaluateJavascript
                val html = runCatching { org.json.JSONArray("[$raw]").getString(0) }.getOrNull().orEmpty()
                val courses = CareerCourses.parseCourses(html)
                info.text = when {
                    !courses.isNullOrEmpty() -> {
                        if (city.isNotBlank()) CareerCourses.markSeen(prefs, city, courses)
                        "${courses.size} kurs listelendi."
                    }
                    CareerCourses.parseForm(html) == null -> CareerCourses.diagnose(html)
                    city.isBlank() -> "Sayfada ilini seçip Kursları Listele'ye bas."
                    else -> "$city seçiliyor. Liste gelmezse sayfada ilini seçip Kursları Listele'ye bas."
                }
            }
        }
        web.webViewClient = object : android.webkit.WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: android.webkit.WebView,
                request: android.webkit.WebResourceRequest
            ): Boolean = request.url.scheme != "https" || request.url.host?.endsWith(".meb.gov.tr") != true

            override fun onPageFinished(view: android.webkit.WebView, url: String?) {
                // İl seçimi sayfayı yenileyebilir; en çok iki kez denenir, sonrası kullanıcıda.
                if (city.isNotBlank() && autoSteps < 2) {
                    autoSteps++
                    view.evaluateJavascript(autoJs, null)
                }
                view.postDelayed({ readPage() }, 3000)
            }
        }
        val bar = Ui.row(activity)
        bar.addView(actionBtn(activity, "Kapat", false) { dialog.dismiss() },
            LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
        bar.addView(actionBtn(activity, "Yeniden oku", false) { readPage() },
            LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f))
        root.addView(bar, lp(activity))
        root.addView(info, lp(activity))
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        dialog.setContentView(root)
        dialog.setOnDismissListener { runCatching { root.removeView(web); web.stopLoading(); web.destroy() } }
        dialog.show()
        web.loadUrl(IskurLiveClient.MEB_COURSES_URL)
    }

    fun showIskurLivePortalSheet(
        activity: Activity,
        prefs: SharedPreferences,
        ioExecutor: ExecutorService,
        onOpenUrl: (String) -> Unit
    ) {
        val t = ThemeManager.current
        fun lbl(text: String, sp: Float, bold: Boolean, color: Int): TextView =
            this@CareerFeatureSheets.lbl(activity, text, sp, bold, color)
        UiEffects.showBottomSheet(activity, "İŞKUR Kamu İşçisi, e-Şube & İUP") { body, dlg ->
            var filterMode = 0 // 0=Tümü, 1=KPSS Puanlı, 2=KPSS Şartsız/Kura
            val statusLbl = lbl("", 12f, true, t.accentText)
            val listBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

            fun renderSnap(snap: IskurSnapshot?) {
                listBox.removeAllViews()
                if (snap == null) {
                    statusLbl.text = "Henüz İŞKUR anlık verisi indirilmedi. 'Şimdi Güncelle' butonuna basın."
                    listBox.addView(lbl("Canlı kaynaklar: e-Şube Açık İş, Kurum Dışı Kamu İşçisi, İUP Programları ve MEB e-Yaygın Kurslar.", 11f, false, t.muted))
                    return
                }
                val timeStr = SimpleDateFormat("dd.MM HH:mm", Locale("tr", "TR")).format(Date(snap.fetchedAtMs))
                statusLbl.text = "${snap.statusNote} · Son güncelleme: $timeStr"

                val visibleJobs = when (filterMode) {
                    1 -> snap.jobs.filter { it.requiresKpss }
                    2 -> snap.jobs.filter { it.isLotteryOrNoKpss || !it.requiresKpss }
                    else -> snap.jobs
                }
                listBox.addView(lbl("İlanlar (${visibleJobs.size}) · KPSS: ${snap.kpssJobsCount} · KPSS'siz/Kura: ${snap.noKpssOrLotteryCount}", 11f, true, t.blue))
                visibleJobs.take(30).forEach { j ->
                    val card = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(Ui.dp(activity, 9), Ui.dp(activity, 7), Ui.dp(activity, 9), Ui.dp(activity, 7))
                        background = boxBg(t.card2, t.line, 12, activity)
                        isClickable = true
                        setOnClickListener {
                            ThemeManager.performHaptic(this)
                            dlg.dismiss()
                            onOpenUrl(j.url)
                        }
                    }
                    val badge = if (j.requiresKpss) "KPSS Puanlı" else "KPSS Şartsız / Kura"
                    card.addView(lbl("${j.institution} · ${j.city} · $badge", 10f, true, if (j.requiresKpss) t.blue else t.green))
                    card.addView(lbl(j.title, 12f, true, t.text).apply {
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                    })
                    if (j.mayHaveScannedPdfDateDifference) {
                        card.addView(lbl("Uyarı: Taranmış PDF olabilir; listedeki tarih ile PDF içindeki tarihi kontrol edin.", 10f, false, t.amber))
                    }
                    listBox.addView(card, lp(activity, topDp = 3, bottomDp = 4))
                }
                if (snap.iupPrograms.isNotEmpty()) {
                    listBox.addView(lbl("İUP Programları (${snap.iupPrograms.size})", 11f, true, t.accentText), lp(activity, topDp = 6))
                    snap.iupPrograms.take(8).forEach { p ->
                        listBox.addView(lbl("• ${p.city}: ${p.title}", 11f, false, t.text))
                    }
                }
            }

            val topLinks = Ui.row(activity)
            topLinks.addView(actionBtn(activity, "Güncelle", true) {
                statusLbl.text = "İŞKUR resmî kaynakları taranıyor…"
                if (!ioExecutor.isShutdown) {
                    runCatching {
                        ioExecutor.execute {
                            val live = runCatching { IskurLiveClient.fetchLive(activity.applicationContext) }.getOrNull()
                            activity.runOnUiThread {
                                if (!activity.isFinishing && !activity.isDestroyed && dlg.isShowing) {
                                    renderSnap(live)
                                }
                            }
                        }
                    }
                }
            }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
            topLinks.addView(actionBtn(activity, "MEB Kurslar", false) {
                dlg.dismiss()
                showCoursesSheet(activity, prefs, ioExecutor, onOpenUrl)
            }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
            topLinks.addView(actionBtn(activity, "İŞKUR e-Şube", false) {
                dlg.dismiss()
                onOpenUrl(IskurLiveClient.ESUBE_OPEN_JOBS_URL)
            }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f))
            body.addView(topLinks, lp(activity, bottomDp = 6))

            val filterRow = Ui.row(activity)
            fun drawFilters() {
                filterRow.removeAllViews()
                listOf("Tümü", "KPSS Puanlı", "KPSS'siz / Kura").forEachIndexed { idx, l ->
                    filterRow.addView(actionBtn(activity, l, filterMode == idx) {
                        filterMode = idx
                        drawFilters()
                        renderSnap(IskurLiveClient.readSnapshot(prefs))
                    }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { if (idx < 2) rightMargin = Ui.dp(activity, 4) })
                }
            }
            drawFilters()
            body.addView(filterRow, lp(activity, bottomDp = 6))
            body.addView(statusLbl, lp(activity, bottomDp = 6))
            renderSnap(IskurLiveClient.readSnapshot(prefs))
            body.addView(listBox)
        }
    }

    fun showPdfOcrResultSheet(
        activity: Activity,
        title: String,
        result: PdfOcrResult,
        applyLabel: String,
        onApply: () -> Unit
    ) {
        val t = ThemeManager.current
        fun lbl(text: String, sp: Float, bold: Boolean, color: Int): TextView =
            this@CareerFeatureSheets.lbl(activity, text, sp, bold, color)
        UiEffects.showBottomSheet(activity, "PDF Belge Okuma") { body, _ ->
            body.addView(lbl(title, 13f, true, t.text), lp(activity, bottomDp = 4))
            val engineLabel = buildString {
                append("Sayfa: ${result.pageCount}")
                if (result.usedPdfBox) append(" · PDFBox")
                if (result.usedMlKitOcr) append(" · ML Kit OCR")
                if (result.isScannedDocument) append(" · Taranmış Görsel PDF")
            }
            body.addView(lbl(engineLabel, 11f, true, t.blue), lp(activity, bottomDp = 4))
            if (!result.errorNote.isNullOrBlank()) {
                body.addView(lbl(result.errorNote, 12f, true, t.red), lp(activity, bottomDp = 6))
            }
            if (!result.warningNote.isNullOrBlank()) {
                body.addView(lbl(result.warningNote, 11f, false, t.amber), lp(activity, bottomDp = 6))
            }
            body.addView(actionBtn(activity, applyLabel, true) { onApply() }, lp(activity, bottomDp = 6))
            val bodyBox = CareerUiComponents.glassPanel(activity)
            val txt = result.text.ifBlank { "Belgeden metin çıkarılamadı. Resmî ilanı tarayıcıdan inceleyin." }
            // Metin parça parça gösterilir; eskiden ilk 12.000 karakterden sonrası hiç görünmüyordu.
            val pages = txt.chunked(12_000)
            if (result.text.isNotBlank()) {
                body.addView(lbl("${result.text.length} karakter okundu" + (if (result.pageCount > 0) " · PDF ${result.pageCount} sayfa" else ""), 11f, true, t.blue), lp(activity, bottomDp = 4))
            }
            bodyBox.addView(lbl(pages.first(), 11.5f, false, t.text))
            body.addView(bodyBox)
            var shown = 1
            if (pages.size > 1) {
                lateinit var more: View
                more = actionBtn(activity, "Metnin devamını göster", false) {
                    bodyBox.addView(lbl(pages[shown], 11.5f, false, t.text))
                    shown++
                    if (shown >= pages.size) more.visibility = View.GONE
                }
                body.addView(more, lp(activity, topDp = 6))
            }
        }
    }

    private fun statusChip(ctx: Activity, state: CriterionState, text: String, color: Int): LinearLayout {
        val glyph = when (state) {
            CriterionState.MET -> "\u2713"
            CriterionState.NOT_MET -> "\u2715"
            CriterionState.PARTIAL -> "!"
            CriterionState.UNKNOWN -> "?"
        }
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(ctx, 8), Ui.dp(ctx, 2), Ui.dp(ctx, 10), Ui.dp(ctx, 2))
            background = boxBg(ColorUtils.setAlphaComponent(color, 48), ColorUtils.setAlphaComponent(color, 150), 10, ctx)
            addView(lbl(ctx, glyph, 12f, true, color).apply { setPadding(0, 0, Ui.dp(ctx, 5), 0) })
            addView(lbl(ctx, text, 11f, true, color).apply { setPadding(0, 0, 0, 0) })
        }
    }

    fun renderExpandedEligibilityAndPdfActions(
        activity: Activity,
        prefs: SharedPreferences,
        parent: LinearLayout,
        hit: Net.Hit,
        fullBodyText: String,
        institution: String,
        quotaText: String,
        deadlineText: String,
        educationText: String,
        kpssText: String,
        workLocText: String,
        onLaunchPdfPicker: () -> Unit,
        onInspectOnlinePdf: () -> Unit,
        onEditProfile: () -> Unit
    ) {
        val t = ThemeManager.current
        fun lbl(text: String, sp: Float, bold: Boolean, color: Int): TextView =
            this@CareerFeatureSheets.lbl(activity, text, sp, bold, color)
        val extProfile = CareerExpandedEligibility.loadProfile(prefs)
        val expanded = CareerExpandedEligibility.evaluate(
            title = hit.title,
            snippet = hit.snippet,
            url = hit.url,
            fullBodyText = CareerSummaryTerms.merge(fullBodyText, educationText, kpssText),
            profile = extProfile
        )

        val box = CareerUiComponents.glassPanel(activity)
        val vColor = when (expanded.verdict) {
            ExpandedVerdict.SUITABLE -> t.green
            ExpandedVerdict.PARTIAL -> t.accentText
            ExpandedVerdict.MISSING_DOC_CHECK -> t.amber
            ExpandedVerdict.NOT_ELIGIBLE, ExpandedVerdict.LOW_MATCH -> t.red
            ExpandedVerdict.UNREADABLE -> t.muted
        }
        if (expanded.verdict == ExpandedVerdict.NOT_ELIGIBLE) {
            val blockers = expanded.criteria.filter { it.state == CriterionState.NOT_MET }
            val alert = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(Ui.dp(activity, 12), Ui.dp(activity, 10), Ui.dp(activity, 12), Ui.dp(activity, 10))
                background = boxBg(0xFF7F1D1D.toInt(), 0xFFEF4444.toInt(), 12, activity)
            }
            alert.addView(lbl("ENGEL ŞART VAR", 13f, true, 0xFFFFFFFF.toInt()))
            blockers.forEach { alert.addView(lbl("${it.area}: ${it.detail}", 11f, false, 0xFFFFE4E6.toInt())) }
            box.addView(alert, lp(activity, bottomDp = 8))
        }
        val hdr = Ui.row(activity)
        hdr.addView(lbl("GENİŞLETİLMİŞ UYGUNLUK (9 KRİTER) · ${expanded.verdict.label}", 11f, true, vColor), LinearLayout.LayoutParams(0, -2, 1f))
        hdr.addView(lbl(expanded.percentText, 12f, true, vColor))
        box.addView(hdr)
        box.addView(lbl(expanded.summary, 11f, false, t.text), lp(activity, bottomDp = 4))
        if (expanded.detectedQualCodes.isNotEmpty()) {
            box.addView(lbl("Algılanan Nitelik Kodları: ${expanded.detectedQualCodes.joinToString(", ")}", 11f, true, t.blue), lp(activity, bottomDp = 4))
        }
        expanded.criteria.forEach { c ->
            val cc = when (c.state) {
                CriterionState.MET -> t.green
                CriterionState.PARTIAL -> t.amber
                CriterionState.NOT_MET -> t.red
                CriterionState.UNKNOWN -> t.muted
            }
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6))
                background = boxBg(t.card2, t.line, 10, activity)
            }
            val top = Ui.row(activity)
            top.addView(lbl(c.area, 12f, true, t.text), LinearLayout.LayoutParams(0, -2, 1f))
            top.addView(statusChip(activity, c.state, c.state.label, cc))
            row.addView(top)
            row.addView(lbl(c.detail, 10.5f, false, t.text))
            box.addView(row, lp(activity, topDp = 3, bottomDp = 3))
        }
        box.addView(lbl(expanded.disclaimerNote, 10f, false, t.muted), lp(activity, topDp = 4, bottomDp = 6))

        val actionsRow1 = Ui.row(activity)
        val pdfActionLabel = if ((hit.url.contains(".pdf", true) || hit.url.contains("kamuilan.sbb.gov.tr/ilanDetay", true))) "PDF Oku" else "Cihazdan PDF Oku"
        actionsRow1.addView(actionBtn(activity, pdfActionLabel, false) {
            if ((hit.url.contains(".pdf", true) || hit.url.contains("kamuilan.sbb.gov.tr/ilanDetay", true))) onInspectOnlinePdf() else onLaunchPdfPicker()
        }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })

        actionsRow1.addView(actionBtn(activity, "Özet PDF Oluştur", true) {
            val export = CareerPdfExporter.exportAndShareListingSummary(
                context = activity,
                hit = hit,
                institution = institution,
                quotaText = quotaText,
                deadlineText = deadlineText,
                workLocation = workLocText,
                educationText = educationText,
                kpssText = kpssText,
                verdictLabel = expanded.labelWithPercent,
                criteriaLines = expanded.criteria.map { "${it.area}: ${it.state.label} — ${it.detail}" }
            )
            Toast.makeText(activity, export.message, Toast.LENGTH_LONG).show()
        }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f))
        box.addView(actionsRow1, lp(activity, bottomDp = 4))

        val actionsRow2 = Ui.row(activity)
        if ((hit.url.contains(".pdf", true) || hit.url.contains("kamuilan.sbb.gov.tr/ilanDetay", true))) {
            actionsRow2.addView(actionBtn(activity, "Cihazdan Farklı PDF Seç", false) {
                onLaunchPdfPicker()
            }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f).apply { rightMargin = Ui.dp(activity, 4) })
        }
        actionsRow2.addView(actionBtn(activity, "9 Kriter Profili Düzenle", false) {
            onEditProfile()
        }, LinearLayout.LayoutParams(0, Ui.dp(activity, 48), 1f))
        box.addView(actionsRow2)

        parent.addView(box, lp(activity, bottomDp = 10))

        // Çok kadrolu ilanlarda her kadronun kendi şartları ve 9 kriter sonucu (tek kadrolu ilanda liste boş).
        val kadros = CareerKadroParser.evaluateAll(hit.title, hit.snippet, hit.url, fullBodyText, extProfile)
        if (kadros.isNotEmpty()) {
            val kBox = CareerUiComponents.glassPanel(activity)
            val kList = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; visibility = android.view.View.GONE }
            val kToggle = lbl("KADROLAR (${kadros.size}) · kadro kadro uygunluk ▼ göster", 11f, true, t.accentText)
            kToggle.setOnClickListener {
                val open = kList.visibility != android.view.View.VISIBLE
                kList.visibility = if (open) android.view.View.VISIBLE else android.view.View.GONE
                kToggle.text = "KADROLAR (${kadros.size}) · kadro kadro uygunluk " + if (open) "▲ gizle" else "▼ göster"
            }
            kBox.addView(kToggle, lp(activity, bottomDp = 4))
            kBox.addView(kList)
            kadros.forEach { k ->
                val kColor = when (k.result.verdict) {
                    ExpandedVerdict.SUITABLE -> t.green
                    ExpandedVerdict.PARTIAL -> t.accentText
                    ExpandedVerdict.MISSING_DOC_CHECK -> t.amber
                    ExpandedVerdict.NOT_ELIGIBLE, ExpandedVerdict.LOW_MATCH -> t.red
                    ExpandedVerdict.UNREADABLE -> t.muted
                }
                val kRow = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6))
                    background = boxBg(t.card2, t.line, 10, activity)
                }
                val kTop = Ui.row(activity)
                val countText = k.entry.count?.let { " · $it kişi" }.orEmpty()
                kTop.addView(lbl("${k.entry.code} · ${k.entry.title}$countText", 12f, true, t.text), LinearLayout.LayoutParams(0, -2, 1f))
                kTop.addView(lbl(k.result.labelWithPercent, 11f, true, kColor))
                kRow.addView(kTop)
                listOf("Eğitim", "KPSS").forEach { area ->
                    k.result.criteria.firstOrNull { it.area == area }?.let {
                        kRow.addView(lbl("$area: ${it.state.label} — ${it.detail}", 10.5f, false, t.text))
                    }
                }
                k.result.criteria
                    .filter { it.state == CriterionState.NOT_MET && it.area != "Eğitim" && it.area != "KPSS" }
                    .forEach { kRow.addView(lbl("${it.area}: ${it.detail}", 10.5f, false, t.red)) }
                CareerKadroParser.conditionLines(k.entry).takeIf { it.isNotEmpty() }?.let { lines ->
                    kRow.addView(lbl("Şartlar:", 10.5f, true, t.muted), lp(activity, topDp = 4))
                    lines.forEach { kRow.addView(lbl("• $it", 10.5f, false, t.text)) }
                }
                kList.addView(kRow, lp(activity, topDp = 3, bottomDp = 3))
            }
            parent.addView(kBox, lp(activity, bottomDp = 10))
        }
    }
}
