"""S21: sayfa gezinmesinde 'Sayfa N / M' yazisini dikey ortala (telefon testinde yukarida kaliyordu).
Dokunulan: yalniz CareerActivity.kt, S20 satiri (pageLabel). Derleme/test YAPILMADI.
Kullanim: python3 s21_sayfa_yazi_hiza.py ~/Jarvis   (hata olursa dosya degismez)
"""
import os
import sys

root = sys.argv[1]
path = os.path.join(root, "app/src/main/java/com/cem/jarvis/CareerActivity.kt")
s = open(path, encoding="utf-8").read()

old = "            pageLabel.textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER\n"
new = old + "            (pageLabel as? android.widget.TextView)?.gravity = Gravity.CENTER\n"

n = s.count(old)
if n != 1:
    sys.exit("DURDU: parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % n)
open(path, "w", encoding="utf-8").write(s.replace(old, new))
print("TAMAM: S21 1 parca (sayfa yazisi hiza)")
