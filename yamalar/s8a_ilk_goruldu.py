import sys
# S8a: yayin tarihi okunamayan ilanda ilk gorulme gunu 'Yayimlandi' sayilmasin. Veri modeli ayrimi (enum'a DOKUNMAZ).
# Etiket: CareerDayEvent.label ('Ilk goruldu' veya kind.label). Gosterim yerleri sonra kind.label -> label yapilir.
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
edits = [
("    val dupCount: Int = 1\n) {\n",
 "    val dupCount: Int = 1,\n    /** true: publishDayMs yayin tarihinden degil, ilk gorulmeden turetildi. */\n    val publishFromSeen: Boolean = false\n) {\n"),
("    val kind: CareerDayEventKind,\n    val dayMs: Long\n)\n",
 "    val kind: CareerDayEventKind,\n    val dayMs: Long\n) {\n"
 "    /** Yayin tarihi bilinmiyorsa 'Yayimlandi' denmez. */\n"
 "    val label: String\n"
 "        get() = if (kind == CareerDayEventKind.PUBLISH && listing.publishFromSeen) \"İlk görüldü\" else kind.label\n}\n"),
("            val publishDayMs = parseTurkishDateDayMillis(publishText)\n"
 "                ?: seenAt.takeIf { it > 0L }?.let(::startOfDayMillis)\n",
 "            val parsedPublishDayMs = parseTurkishDateDayMillis(publishText)\n"
 "            val publishDayMs = parsedPublishDayMs\n"
 "                ?: seenAt.takeIf { it > 0L }?.let(::startOfDayMillis)\n"
 "            val publishFromSeen = parsedPublishDayMs == null && publishDayMs != null\n"),
("                dupCount = dupCount\n            )\n",
 "                dupCount = dupCount,\n                publishFromSeen = publishFromSeen\n            )\n"),
]
for i, (old, new) in enumerate(edits, 1):
    n = s.count(old)
    if n != 1:
        sys.exit("DURDU: %d. parca %d kez bulundu (1 olmali). Dosya DEGISMEDI." % (i, n))
    s = s.replace(old, new)
open(p, "w", encoding="utf-8").write(s)
print("TAMAM: S8a 4 parca uygulandi")
