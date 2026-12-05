import sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
edits = [
("        private const val REQ_PICK_PDF_OCR = 9401\n    }\n",
 "        private const val REQ_PICK_PDF_OCR = 9401\n\n"
 "        // S5: ayni surecte Kariyer ekranina tekrar girince JSON cozme ve ozet hesabini atla.\n"
 "        @Volatile private var warmKey: String? = null\n"
 "        @Volatile private var warmHits: List<Net.Hit>? = null\n"
 "        @Volatile private var warmSnap: Any? = null\n    }\n"),
("            CareerListingDetailStore.prewarm(prefs)\n            val arr = runCatching { JSONArray(raw) }.getOrNull()\n",
 "            CareerListingDetailStore.prewarm(prefs)\n"
 "            val warmKeyNow = buildListingsSignature(\n"
 "                cacheVersion = nextCacheVer, roleText = roleSnap, placeText = placeSnap, targetMode = modeSnap,\n"
 "                sectorFilter = sectorSnap, eduFilter = eduSnap, tabFilter = filterSnap, advFilter = advSnap,\n"
 "                associateGraduated = assocSnap, cvSnapshot = cvSnap\n"
 "            ) + \"|\" + cachedTs + \"|\" + raw.length + \"|\" + prefs.all.hashCode() + \"|\" +\n"
 "                ((System.currentTimeMillis() + java.util.TimeZone.getDefault().rawOffset) / 86_400_000L)\n"
 "            val warmOk = warmKey == warmKeyNow && warmHits != null && warmSnap != null\n"
 "            val arr = if (warmOk) null else runCatching { JSONArray(raw) }.getOrNull()\n"),
("            val dupMap = HashMap<String, Int>(loaded.size.coerceAtLeast(16))\n            loaded.forEach { h ->\n",
 "            if (warmOk) loaded.addAll(warmHits.orEmpty())\n"
 "            val dupMap = HashMap<String, Int>(loaded.size.coerceAtLeast(16))\n            loaded.forEach { h ->\n"),
("            val snapshot = computePreparedListingsSnapshotBg(\n                signature = sig,\n                hits = loaded,\n",
 "            val snapshot = if (warmOk) (warmSnap as PreparedListingsSnapshot) else computePreparedListingsSnapshotBg(\n                signature = sig,\n                hits = loaded,\n"),
("            runOnUiThread {\n                if (isFinishing || isDestroyed) return@runOnUiThread\n                isInitialCacheLoading = false\n                if (loaded.isNotEmpty() && searchHits.isEmpty()) {\n",
 "            if (!warmOk && loaded.isNotEmpty()) {\n                warmHits = loaded; warmSnap = snapshot; warmKey = warmKeyNow\n            }\n"
 "            runOnUiThread {\n                if (isFinishing || isDestroyed) return@runOnUiThread\n                isInitialCacheLoading = false\n                if (loaded.isNotEmpty() && searchHits.isEmpty()) {\n"),
("searchDiagnostic = \"Önbellekten yüklendi (${loaded.size} kayıt)\"",
 "searchDiagnostic = \"Önbellekten yüklendi (${loaded.size} kayıt)\" + (if (warmOk) \" · hızlı\" else \"\")"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % (i, n))
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
print("TAMAM: 6 parca uygulandi")
