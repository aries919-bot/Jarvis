import sys
# S17b: Aries cevabi yazi duzeni (Views.kt, Ui.line). Yalniz arayuz; cacheKey / onbellek koduna DOKUNMAZ.
# 1) Satir kirma: greedy (SIMPLE) + tireleme kapali -> kelime ortasindan bolunme ve dengeli-kirma kaynakli sag bosluk olmaz.
# 2) Aries metni acikca MATCH_PARENT genislik (sag kenara kadar).
# DURUM: neden ekran goruntusuyle DOGRULANMADI; telefonda denenmeli. minSdk 24 (breakStrategy API 23+).
# Kullanim: python3 s17b_yazi_duzeni.py app/src/main/java/com/cem/jarvis/Views.kt
# Parca tutmazsa dosya degismez.
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
edits = [
("            setLineSpacing(0f, 1.25f)\n",
 "            setLineSpacing(0f, 1.25f)\n"
 "            breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE\n"
 "            hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE\n"),
("        box.addView(tv)\n        outer.addView(box, lp)\n",
 "        box.addView(tv, LinearLayout.LayoutParams(if (me || sys) -2 else -1, -2))\n        outer.addView(box, lp)\n"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Dosya degismedi." % (i, n))
for old, new in edits:
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
print("TAMAM: S17b 2 parca")
