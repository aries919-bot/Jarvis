import sys
# S18b: Aries cevap metni okuma duzeni (Views.kt, Ui.line). YALNIZ cevap metni (Aries); "Sen"/"Sistem" ve dugmeler degismez.
# Serif yazi tipi, satir araligi 1.35, yan bosluk 20dp (dis kutu 16dp + metin 4dp), 16sp zaten vardi (S17 oncesi).
# S17b'de YAPILANLAR tekrarlanmadi: breakStrategy SIMPLE, tireleme kapali, MATCH_PARENT.
# Kullanim: python3 s18b_cevap_serif.py app/src/main/java/com/cem/jarvis/Views.kt
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
edits = [
("        } else {\n            tv.setTextColor(t.text)\n        }\n        box.addView(tv, ",
 "        } else {\n"
 "            tv.setTextColor(t.text)\n"
 "            tv.typeface = android.graphics.Typeface.SERIF\n"
 "            tv.setLineSpacing(0f, 1.35f)\n"
 "            tv.setPadding(dp(ctx, 4), 0, dp(ctx, 4), 0)\n"
 "        }\n"
 "        box.addView(tv, "),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali; S17b uygulandi mi?). Dosya degismedi." % (i, n))
for old, new in edits:
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
print("TAMAM: S18b 1 parca")
