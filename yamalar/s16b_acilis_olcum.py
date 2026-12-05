"""S16b (Claude-1): acilista ayar dosyasi temizligi arka planda + olcum ayrintisi.
Neden: S16 sonrasi ekran goruntusu kayit ~8800-10900 ms (degismedi). S16 temizligi yalniz ilk aga cikista
calisiyordu; iki acilis arasinda calismamis olabilir. Simdi acilista arka planda calisir.
Olcum: kayit = onCreate basi + Store olusturma. Toast artik: onceki kisim / Store / j.xml boyutu ayri.
Dokunulan dosya: MainActivity.kt (yalniz onCreate acilis satirlari). Kullanim: python s16b_acilis_olcum.py ~/Jarvis
"""
import os
import sys

root = sys.argv[1]
path = os.path.join(root, "app/src/main/java/com/cem/jarvis/MainActivity.kt")
s = open(path, encoding="utf-8").read()

edits = [
('''        store = Store(this)
        val storeAt = android.os.SystemClock.elapsedRealtime()
''',
'''        val preStoreAt = android.os.SystemClock.elapsedRealtime()
        store = Store(this)
        val storeAt = android.os.SystemClock.elapsedRealtime()
        ioExecutor.execute { runCatching { ConditionalHttpCache.purgeLegacyBodies(store.prefs) } }
'''),
('''"Açılış ms: süreç $processMs · kayıt ${storeAt - startAt} · arayüz ${uiAt - storeAt} · toplam $total",''',
 '''"süreç $processMs · önce ${preStoreAt - startAt} · kayıt ${storeAt - preStoreAt} · j ${java.io.File(applicationInfo.dataDir, "shared_prefs/j.xml").length() / 1024}KB · arayüz ${uiAt - storeAt}",'''),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % (i, n))
    s = s.replace(old, new)
open(path, "w", encoding="utf-8").write(s)
print("TAMAM: S16b 2 parca")
