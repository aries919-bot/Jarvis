"""S19 (Claude-1): Kariyer ana ekran: Gelisikmis Filtre, Haritada Ara, Kaynak Kontrol cipleri tek 'Araclar' menusune.
Plan: DEVIR_NOTU_6 madde 5 (S8 kalani). Dokunulan dosya: CareerActivity.kt (quickToolsRow, 3 cip -> 1 cip + PopupMenu).
Ayni uc islev: showAdvancedFilterSheet(isDaily = false), showOsmJobMapSheet(), showSourceHealthSheet() aynen cagrilir.
Gelismis filtre aktifse cip ve menu satiri sayiyi gosterir. Derleme/telefon testi YAPILMADI.
Kullanim: python s19_arac_menusu.py ~/Jarvis   (hata olursa dosya degismez)
"""
import os
import sys

root = sys.argv[1]
path = os.path.join(root, "app/src/main/java/com/cem/jarvis/CareerActivity.kt")
s = open(path, encoding="utf-8").read()

old = '''        quickToolsRow.addView(chipButton(advLabel, advancedFilter.hasActiveFilters()) {
            showAdvancedFilterSheet(isDaily = false)
        }, LinearLayout.LayoutParams(-2, dp(48)).apply { rightMargin = dp(6) })
        quickToolsRow.addView(chipButton("Haritada Ara (OSM)", false) {
            showOsmJobMapSheet()
        }, LinearLayout.LayoutParams(-2, dp(48)).apply { rightMargin = dp(6) })
        quickToolsRow.addView(chipButton("Kaynak Kontrol Paneli", false) {
            showSourceHealthSheet()
        }, LinearLayout.LayoutParams(-2, dp(48)).apply { rightMargin = dp(6) })
'''
new = '''        // S19: Gelismis Filtre, Haritada Ara ve Kaynak Kontrol tek menude.
        var toolsChipRef: android.view.View? = null
        val toolsLabel = if (advancedFilter.hasActiveFilters()) "Araçlar (${advancedFilter.activeCount()}) ▾" else "Araçlar ▾"
        val toolsChip = chipButton(toolsLabel, advancedFilter.hasActiveFilters()) {
            toolsChipRef?.let { anchor ->
                val pm = android.widget.PopupMenu(this, anchor)
                pm.menu.add(0, 1, 0, advLabel)
                pm.menu.add(0, 2, 1, "Haritada Ara (OSM)")
                pm.menu.add(0, 3, 2, "Kaynak Kontrol Paneli")
                pm.setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        1 -> showAdvancedFilterSheet(isDaily = false)
                        2 -> showOsmJobMapSheet()
                        3 -> showSourceHealthSheet()
                    }
                    true
                }
                pm.show()
            }
        }
        toolsChipRef = toolsChip
        quickToolsRow.addView(toolsChip, LinearLayout.LayoutParams(-2, dp(48)).apply { rightMargin = dp(6) })
'''
n = s.count(old)
if n != 1:
    sys.exit("DURDU: eski cip blogu %d kez bulundu (1 olmali). Dosya DEGISMEDI." % n)
s = s.replace(old, new)
open(path, "w", encoding="utf-8").write(s)
print("TAMAM: S19 3 cip -> Araclar menusu")
