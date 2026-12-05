"""S16 (Claude-1): web onbellek govdeleri ana ayar dosyasindan (j) cikarilip dosyaya tasinir.
Neden: acilista 'kayit' adimi ~8,5 sn; j icinde http_cond_*_body anahtarlari (her biri <=180 bin karakter) birikiyor.
Dokunulan dosyalar: Ai.kt (ConditionalHttpCache), FootballEngine.kt (TFF govdesi). Cagri yerleri (cacheKey=) degismez.
Govde: cacheDir/http_cond/<anahtar>.body ; etag/lm/ts j icinde kalir. Eski _body anahtarlari ilk agda bir kez silinir.
Kullanim: python s16_onbellek_dosya.py ~/Jarvis   (hata olursa hicbir dosya degismez)
"""
import os
import sys

root = sys.argv[1]
base = os.path.join(root, "app/src/main/java/com/cem/jarvis")
files = {"Ai.kt": [], "FootballEngine.kt": []}

files["Ai.kt"] += [
('''    const val AUTO_REFRESH_STALE_MS: Long = 3L * 60L * 60_000L
''',
'''    const val AUTO_REFRESH_STALE_MS: Long = 3L * 60L * 60_000L

    // S16: govdeler j ayar dosyasina degil cacheDir dosyasina yazilir (acilis hizi).
    @Volatile private var legacyPurged = false

    private fun bodyFile(context: android.content.Context, safeKey: String): java.io.File =
        java.io.File(java.io.File(context.applicationContext.cacheDir, "http_cond"), "$safeKey.body")

    internal fun readBody(context: android.content.Context?, safeKey: String): String {
        if (context == null) return ""
        return runCatching {
            bodyFile(context, safeKey).takeIf { it.isFile }?.readText(Charsets.UTF_8).orEmpty()
        }.getOrDefault("")
    }

    internal fun writeBody(context: android.content.Context?, safeKey: String, body: String) {
        if (context == null) return
        runCatching {
            val f = bodyFile(context, safeKey)
            f.parentFile?.mkdirs()
            f.writeText(body, Charsets.UTF_8)
        }
    }

    internal fun purgeLegacyBodies(prefs: android.content.SharedPreferences?) {
        if (prefs == null || legacyPurged) return
        legacyPurged = true
        val old = prefs.all.keys.filter { it.startsWith("http_cond_") && it.endsWith("_body") }
        if (old.isEmpty()) return
        val ed = prefs.edit()
        old.forEach { ed.remove(it) }
        ed.apply()
    }
'''),
('''        val prevBody = prefs?.getString("${safeKey}_body", "").orEmpty()
''',
'''        purgeLegacyBodies(prefs)
        val prevBody = readBody(context, safeKey)
'''),
('''                if (prefs != null && body.isNotBlank() && body.length <= 180_000) {
                    prefs.edit()
''',
'''                if (prefs != null && body.isNotBlank() && body.length <= 180_000) {
                    writeBody(context, safeKey, body)
                    prefs.edit()
'''),
('''                        .putString("${safeKey}_body", body)
''', ''),
]

files["FootballEngine.kt"] += [
('''            val prevBody = prefs.getString("${condPrefix}_body", "").orEmpty()
''',
'''            ConditionalHttpCache.purgeLegacyBodies(prefs)
            val prevBody = ConditionalHttpCache.readBody(context, condPrefix)
'''),
('''                    if (html.isNotBlank() && html.length <= 260_000) {
                        prefs.edit()
''',
'''                    if (html.isNotBlank() && html.length <= 260_000) {
                        ConditionalHttpCache.writeBody(context, condPrefix, html)
                        prefs.edit()
'''),
('''                            .putString("${condPrefix}_body", html)
''', ''),
]

new = {}
for name, edits in files.items():
    path = os.path.join(base, name)
    s = open(path, encoding="utf-8").read()
    for i, (old, rep) in enumerate(edits, 1):
        n = s.count(old)
        if n != 1:
            sys.exit("DURDU: %s %d. parca %d kez bulundu (1 olmali). Hicbir dosya DEGISMEDI." % (name, i, n))
        s = s.replace(old, rep)
    new[path] = s
for path, s in new.items():
    open(path, "w", encoding="utf-8").write(s)
print("TAMAM: S16 Ai.kt 4 parca + FootballEngine.kt 3 parca")
