import sys
# S18c (S8): ilk 20 kayit + "Daha fazla goster". Dugme ve artirma mantigi ZATEN VAR (3 listede: suresi dolmus,
# arama sonuclari, gunluk akis); tek degisiklik sayfa boyutu 60 -> 20 (dugme metni ve artis ayni sabiti kullanir).
# Dokunulan: yalniz CareerActivity.kt (1 parca). Kullanim: python3 s18c_ilk20.py app/src/main/java/com/cem/jarvis/CareerActivity.kt
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
old = "    private val cardBatchSize = 60\n"
new = "    private val cardBatchSize = 20\n"
n = s.count(old)
if n != 1:
    sys.exit("DURDU: parca %d kez bulundu (1 olmali). Dosya degismedi." % n)
open(p, "w", encoding="utf-8").write(s.replace(old, new))
print("TAMAM: S18c 1 parca")
