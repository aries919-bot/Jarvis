import sys
# S7: CareerExpandedEligibility.evaluate sonucunu bellekte onbellekle (ayni ilan + ayni profil + ayni yil).
# Imza ve cagri yerleri DEGISMEZ. Parca tutmazsa dosyayi degistirmez.
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
old = ("    fun evaluate(\n"
       "        title: String,\n"
       "        snippet: String,\n"
       "        url: String,\n"
       "        fullBodyText: String = \"\",\n"
       "        profile: ExtendedCandidateProfile,\n"
       "        nowYear: Int = Calendar.getInstance().get(Calendar.YEAR)\n"
       "    ): ExpandedEligibilityResult {\n")
new = (
"    // S7: ayni ilan + ayni profil + ayni yil icin sonucu yeniden hesaplama (ayrinti ekrani titremesi).\n"
"    private data class EvalKey(\n"
"        val title: String, val snippet: String, val url: String,\n"
"        val bodyLen: Int, val bodyHash: Int,\n"
"        val profile: ExtendedCandidateProfile, val nowYear: Int\n"
"    )\n"
"\n"
"    private val evalCache = object : LinkedHashMap<EvalKey, ExpandedEligibilityResult>(64, 0.75f, true) {\n"
"        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<EvalKey, ExpandedEligibilityResult>?): Boolean = size > 96\n"
"    }\n"
"\n"
"    fun evaluate(\n"
"        title: String,\n"
"        snippet: String,\n"
"        url: String,\n"
"        fullBodyText: String = \"\",\n"
"        profile: ExtendedCandidateProfile,\n"
"        nowYear: Int = Calendar.getInstance().get(Calendar.YEAR)\n"
"    ): ExpandedEligibilityResult {\n"
"        val key = EvalKey(title, snippet, url, fullBodyText.length, fullBodyText.hashCode(), profile, nowYear)\n"
"        synchronized(evalCache) { evalCache[key] }?.let { return it }\n"
"        val result = evaluateUncached(title, snippet, url, fullBodyText, profile, nowYear)\n"
"        synchronized(evalCache) { evalCache[key] = result }\n"
"        return result\n"
"    }\n"
"\n"
"    private fun evaluateUncached(\n"
"        title: String,\n"
"        snippet: String,\n"
"        url: String,\n"
"        fullBodyText: String,\n"
"        profile: ExtendedCandidateProfile,\n"
"        nowYear: Int\n"
"    ): ExpandedEligibilityResult {\n")
n = s.count(old)
if n != 1:
    sys.exit("DURDU: parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % n)
open(p, "w", encoding="utf-8").write(s.replace(old, new))
print("TAMAM: S7 onbellek eklendi")
