import sys
# S18d (S8): istatistik karti katlama. Ozet metrikleri (Yayinda / 7 gunde kapaniyor / Yeni ilan) acik kalir;
# iki grafik varsayilan GIZLI, "Grafikleri goster" ile acilir. Liste ilk ekranda daha yukari gelir.
# Durum her yenilemede kapali baslar (kalicilastirma yok; bilerek). Yalniz CareerActivity.kt (1 parca).
# Kullanim: python3 s18d_istatistik_katla.py app/src/main/java/com/cem/jarvis/CareerActivity.kt
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
old = "        parent.addView(chartsRow, params(-1, -2, 0, 0, 0, 12))\n"
new = (
"        chartsRow.visibility = android.view.View.GONE\n"
"        val chartsToggle = label(\"Grafikleri göster ▾\", 12f, true, accentTextColor).apply {\n"
"            minHeight = dp(48)\n"
"            gravity = android.view.Gravity.CENTER_VERTICAL\n"
"            setPadding(dp(4), dp(8), dp(4), dp(8))\n"
"            setOnClickListener {\n"
"                val show = chartsRow.visibility != android.view.View.VISIBLE\n"
"                chartsRow.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE\n"
"                text = if (show) \"Grafikleri gizle ▴\" else \"Grafikleri göster ▾\"\n"
"            }\n"
"        }\n"
"        parent.addView(chartsToggle, params(-1, -2, 0, 0, 0, 4))\n"
"        parent.addView(chartsRow, params(-1, -2, 0, 0, 0, 12))\n"
)
n = s.count(old)
if n != 1:
    sys.exit("DURDU: parca %d kez bulundu (1 olmali). Dosya degismedi." % n)
open(p, "w", encoding="utf-8").write(s.replace(old, new))
print("TAMAM: S18d 1 parca")
