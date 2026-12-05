"""S20 (Claude-1): Kariyer 'Ilanlar' listesi: 'Daha fazla goster' yerine sayfa numarali gezinme (< Onceki | Sayfa 2 / 3 | Sonraki >).
Sayfa boyutu cardBatchSize (20). Sayfa numarasi searchVisibleLimit'ten turetilir: limit = (sayfa) * 20.
Boylece koddaki tum 'searchVisibleLimit = cardBatchSize' sifirlamalari otomatik 1. sayfaya doner.
Sayfa degisince liste basina kayar (ust ScrollView bulunamazsa kaymaz, bozulmaz).
Dokunulan: yalniz CareerActivity.kt bindSearchResults (ana Ilanlar listesi). Suresi dolan ve gunluk akis listelerinde 'Daha fazla' aynen kalir.
Derleme/telefon testi YAPILMADI. Kullanim: python s20_sayfalama.py ~/Jarvis   (hata olursa dosya degismez)
"""
import os
import sys

root = sys.argv[1]
path = os.path.join(root, "app/src/main/java/com/cem/jarvis/CareerActivity.kt")
s = open(path, encoding="utf-8").read()

edits = [
('''        val visibleCount = minOf(searchVisibleLimit, allCards.size)
        results.addView(label(
            "${allCards.size} kayıt · $visibleCount gösteriliyor · Son güncelleme: ${ConditionalHttpCache.formatUpdatedClock(searchUpdatedAtMs)}",
            12f, true, accentTextColor
        ))
        if (searchDiagnostic.isNotBlank()) results.addView(label(searchDiagnostic, 10f, false, muted))
        var previousDayGroup = ""
        allCards.take(visibleCount).forEachIndexed { index, card ->
''',
'''        // S20: sayfa numarali gezinme (sayfa = searchVisibleLimit / cardBatchSize).
        val pageCount = maxOf(1, (allCards.size + cardBatchSize - 1) / cardBatchSize)
        val pageIndex = ((searchVisibleLimit / cardBatchSize) - 1).coerceIn(0, pageCount - 1)
        val pageStart = pageIndex * cardBatchSize
        val pageEnd = minOf(allCards.size, pageStart + cardBatchSize)
        val visibleCount = pageEnd - pageStart
        results.addView(label(
            "${allCards.size} kayıt · ${pageStart + 1}–$pageEnd gösteriliyor · Son güncelleme: ${ConditionalHttpCache.formatUpdatedClock(searchUpdatedAtMs)}",
            12f, true, accentTextColor
        ))
        if (searchDiagnostic.isNotBlank()) results.addView(label(searchDiagnostic, 10f, false, muted))
        var previousDayGroup = ""
        allCards.drop(pageStart).take(visibleCount).forEachIndexed { index, card ->
'''),
('''            showHitPrepared(index + 1, card, parent = results)
        }
        val remaining = allCards.size - visibleCount
        if (remaining > 0) {
            results.addView(button("Daha fazla göster (${minOf(cardBatchSize, remaining)} / $remaining ilan daha)") {
                searchVisibleLimit += cardBatchSize
                bindSearchResults(snap, failed)
            }, params(-1, dp(48), 0, 6, 0, 8))
        }
''',
'''            showHitPrepared(pageStart + index + 1, card, parent = results)
        }
        if (pageCount > 1) {
            fun goToPage(target: Int) {
                searchVisibleLimit = (target + 1) * cardBatchSize
                bindSearchResults(snap, failed)
                var host: android.view.ViewParent? = results.parent
                while (host != null && host !is android.widget.ScrollView) host = host.parent
                (host as? android.widget.ScrollView)?.let { sv ->
                    val r = android.graphics.Rect(0, 0, 0, 0)
                    runCatching { sv.offsetDescendantRectToMyCoords(results, r) }
                    sv.post { sv.smoothScrollTo(0, r.top) }
                }
            }
            val hasPrev = pageIndex > 0
            val hasNext = pageIndex < pageCount - 1
            val prevBtn = button("‹ Önceki") { if (hasPrev) goToPage(pageIndex - 1) }
            prevBtn.isEnabled = hasPrev
            prevBtn.alpha = if (hasPrev) 1f else 0.4f
            val nextBtn = button("Sonraki ›") { if (hasNext) goToPage(pageIndex + 1) }
            nextBtn.isEnabled = hasNext
            nextBtn.alpha = if (hasNext) 1f else 0.4f
            val pageLabel = label("Sayfa ${pageIndex + 1} / $pageCount", 12f, true, accentTextColor)
            pageLabel.textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
            val pager = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            pager.addView(prevBtn, LinearLayout.LayoutParams(0, dp(48), 1f))
            pager.addView(pageLabel, LinearLayout.LayoutParams(0, dp(48), 1.2f))
            pager.addView(nextBtn, LinearLayout.LayoutParams(0, dp(48), 1f))
            results.addView(pager, params(-1, -2, 0, 8, 0, 12))
        }
'''),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % (i, n))
    s = s.replace(old, new)
open(path, "w", encoding="utf-8").write(s)
print("TAMAM: S20 2 parca (sayfalama)")
