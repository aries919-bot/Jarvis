"""S22: Kariyer kartinda 'Kadro Sayisi' satiri '--' iken sag ustteki rozet (displayQuota) dolu ise ayni degeri satirda goster.
Rozet: parsedMeta.quota ?: facts.quotaText (displayQuota). Satir: structured.quotaText. Satir bos ('--') ise rozet degerine dusulur.
Dokunulan: yalniz CareerActivity.kt, 'Kadro Sayisi' satirlari (Public + Private, 2 yer). Derleme/test YAPILMADI.
Guvenlik: displayQuota ile satirlar ayni fonksiyonda degilse DURDU yazar, dosya degismez.
Kullanim: python3 s22_kadro_satiri.py ~/Jarvis
"""
import os
import re
import sys

root = sys.argv[1]
path = os.path.join(root, "app/src/main/java/com/cem/jarvis/CareerActivity.kt")
s = open(path, encoding="utf-8").read()

old = 'if (!CareerCancelNotice.isCancelled(hit.title)) addFieldLine(card, "Kadro Sayısı", structured.quotaText)'
new = ('if (!CareerCancelNotice.isCancelled(hit.title)) addFieldLine(card, "Kadro Sayısı", '
       'structured.quotaText.takeIf { it.isNotBlank() && it != "--" } '
       '?: displayQuota?.takeIf { it.isNotBlank() }?.let { q -> '
       'val d = q.filter { c -> c.isDigit() || c == \'.\' }; if (d.isNotBlank()) "$d kadro" else q } '
       '?: structured.quotaText)')

n = s.count(old)
if n != 2:
    sys.exit("DURDU: Kadro Sayisi satiri %d kez bulundu (2 olmali). Dosya DEGISMEDI." % n)

decl = "val displayQuota = prepared.displayQuota"
if s.count(decl) != 1:
    sys.exit("DURDU: displayQuota tanimi %d kez bulundu (1 olmali). Dosya DEGISMEDI." % s.count(decl))
d_idx = s.index(decl)
last_idx = s.rindex(old)
between = s[d_idx:last_idx]
if re.search(r"\n    (?:private |internal |override )?fun ", between):
    sys.exit("DURDU: displayQuota ile Kadro satirlari farkli fonksiyonlarda. Dosya DEGISMEDI.")
if s.index(old) < d_idx:
    sys.exit("DURDU: Kadro satiri displayQuota tanimindan once. Dosya DEGISMEDI.")

open(path, "w", encoding="utf-8").write(s.replace(old, new))
print("TAMAM: S22 2 parca (kadro satiri rozetle ayni)")
