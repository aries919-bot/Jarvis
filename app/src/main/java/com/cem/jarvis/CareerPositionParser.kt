package com.cem.jarvis

enum class CareerPositionLevel { HIGH_SCHOOL, ASSOCIATE, BACHELOR, UNKNOWN }

enum class CareerPositionFit { OWN_FIELD, ANY_FIELD, CHECK, NOT_FIT }

data class CareerPosition(
    val name: String,
    val unit: String,
    val education: String,
    val level: CareerPositionLevel,
    val anyField: Boolean,
    val kpssType: String?,
    val kpssMin: Int?,
    val extraConditions: List<String>,
    /** Yalnız bu kadroya ait olduğu kesin kontenjan. */
    val quota: Int?,
    /** Aynı birimde unvan toplamı (ör. tüm "destek personeli" dalları). */
    val groupQuota: Int?,
    /** Sağlık raporu/beyanı cümleleri; ek şartlardan ayrı gösterilir. */
    val healthNotes: List<String> = emptyList()
)

/** "X Pozisyonu İçin:" biçimli ilanlardaki kadroları kodla ayırır. Okunamayan alan boş kalır, tahmin edilmez. */
object CareerPositionParser {
    private val spaceRegex = Regex("""\s+""")
    private val headingRegex =
        Regex("""(\p{Lu}\p{Ll}+(?: (?:ve )?\p{Lu}\p{Ll}+)*(?: \([^()]{2,60}\))?) Pozisyonu İçin ?:""")
    private val unitRegex =
        Regex("""(?:GENEL MÜDÜRLÜK )?(MERKEZ|TAŞRA)(?: \([^()]{0,30}\))? TEŞKİLATINDA [^:]{0,60}?POZİSYONLAR ?:?""")
    private val sectionEndRegex = Regex("""(?<= )\d{1,2}\. ?\p{Lu}{4,}""")
    private val clauseRegex = Regex("""(?:^| )([a-hçğı])\) """)
    private val kpssRegex = Regex("""kpss ?p ?(\d{1,3}) puan turunden asgari (\d{2})""")
    private val centralCountsRegex = Regex("""merkez teskilatinda (\d.*?) ile tasra""")
    private val fieldCountsRegex = Regex("""tasra teskilatinda (\d.*?) olmak uzere""")
    private val countRegex = Regex("""(\d+) ([a-z][a-z ]*?)(?=,| ve \d| ile |$)""")
    private val namedFieldRegex = Regex("""(?:kurumlarinin|dallari ile|,) ([a-z][a-z -]{5,80}?) alan""")

    private val knownTitles = listOf(
        "ziraat muhendisi" to "Ziraat Mühendisi", "gida muhendisi" to "Gıda Mühendisi",
        "su urunleri muhendisi" to "Su Ürünleri Mühendisi", "balikcilik teknolojisi muhendisi" to "Balıkçılık Teknolojisi Mühendisi",
        "harita muhendisi" to "Harita Mühendisi", "orman muhendisi" to "Orman Mühendisi", "cevre muhendisi" to "Çevre Mühendisi",
        "insaat muhendisi" to "İnşaat Mühendisi", "makine muhendisi" to "Makine Mühendisi", "elektrik muhendisi" to "Elektrik Mühendisi",
        "bilgisayar muhendisi" to "Bilgisayar Mühendisi", "peyzaj mimari" to "Peyzaj Mimarı", "jeoloji muhendisi" to "Jeoloji Mühendisi",
        "veteriner hekim" to "Veteriner Hekim", "biyolog" to "Biyolog", "avukat" to "Avukat", "kimyager" to "Kimyager",
        "koruma ve guvenlik gorevlisi" to "Koruma ve Güvenlik Görevlisi", "buro personeli" to "Büro Personeli",
        "destek personeli" to "Destek Personeli", "sofor" to "Şoför", "asci" to "Aşçı", "temizlik gorevlisi" to "Temizlik Görevlisi",
        "tekniker" to "Tekniker", "teknisyen" to "Teknisyen", "gemi adami" to "Gemi Adamı", "hemsire" to "Hemşire",
        "diyetisyen" to "Diyetisyen", "laborant" to "Laborant", "orman muhafaza memuru" to "Orman Muhafaza Memuru"
    )

    private val rowTitleFirst = Regex("""^(?:\d{1,2}[.)]?\s+)?(\p{Lu}[\p{L}()/ .,'-]{2,70}?)\s*[:·–—-]?\s*(\d{1,3})\s*(?:kişi|kisi|adet|kadro)?\.?$""")
    private val rowCountFirst = Regex("""^(\d{1,3})\s+(\p{Lu}[\p{L}()/ .,'-]{2,70})$""")
    private val rowStop = Regex("(?<!\\p{L})(toplam|sayfa|madde|tarih|puan|kpss|başvuru|basvuru|ilan no|sıra|sira|yaş|yas|ek|bölüm|bolum)(?!\\p{L})", RegexOption.IGNORE_CASE)

    /** Metinde art arda gelen "Unvan  Sayı" / "Sayı  Unvan" satırlarından kadro tablosunu çıkarır (sözlüksüz). */
    fun fromTable(text: String): List<CareerPosition> {
        data class Row(val title: String, val count: Int)
        fun parseRow(line: String): Row? {
            val l = line.replace(spaceRegex, " ").trim()
            if (l.length < 4 || l.length > 90) return null
            val m1 = rowTitleFirst.find(l)
            val (title, count) = when {
                m1 != null -> m1.groupValues[1].trim(' ', '.', ',', ':', '-') to m1.groupValues[2]
                else -> rowCountFirst.find(l)?.let { it.groupValues[2].trim(' ', '.', ',') to it.groupValues[1] } ?: return null
            }
            val n = count.toIntOrNull() ?: return null
            if (n !in 1..999 || title.length < 3 || title.split(' ').size > 7 || rowStop.containsMatchIn(title)) return null
            return Row(title, n)
        }
        val groups = ArrayList<MutableList<Row>>()
        var cur = ArrayList<Row>()
        for (line in text.lineSequence()) {
            val r = parseRow(line)
            if (r != null) cur.add(r) else if (line.isNotBlank() && cur.isNotEmpty()) { groups.add(cur); cur = ArrayList() }
        }
        if (cur.isNotEmpty()) groups.add(cur)
        val best = groups.filter { g -> g.size >= 3 && g.map { it.title.lowercase() }.distinct().size == g.size }.maxByOrNull { it.size } ?: return emptyList()
        return best.map { r ->
            val n = CareerCategoryMapper.normalizeTurkish(r.title)
            val degree = Regex("muhendis|hekim|biyolog|avukat|kimyager|mimar").containsMatchIn(n)
            CareerPosition(
                name = r.title, unit = "", education = if (degree) "Lisans" else "",
                level = if (degree) CareerPositionLevel.BACHELOR else CareerPositionLevel.UNKNOWN,
                anyField = false, kpssType = if (degree) "P3" else null, kpssMin = null,
                extraConditions = emptyList(), quota = r.count, groupQuota = null
            )
        }
    }

    private val unvanHeader = Regex("""^(\p{Lu}[\p{L}()/ .,'-]{2,70}?)\s*[–—-]\s*(\d{1,3})\s*(?:personel|kişi|kisi|kadro)\.?$""", RegexOption.IGNORE_CASE)

    private val nitelikEdu = Regex("^(on ?lisans|lisans|ortaogretim|lise)\\b")
    private val nitelikOneLine = Regex("^(\\d{1,2})\\s+(.{3,90}?)\\s+(\\d{1,3})\\s+(\\S.*)$")

    private fun nitelikPosition(name: String, count: Int, eduRaw: String): CareerPosition? {
        val e = CareerCategoryMapper.normalizeTurkish(eduRaw).trim()
        if (!nitelikEdu.containsMatchIn(e) || count !in 1..999) return null
        val (level, edu, kpss) = when {
            e.startsWith("on") -> Triple(CareerPositionLevel.ASSOCIATE, "Ön lisans", "P93")
            e.startsWith("lisans") -> Triple(CareerPositionLevel.BACHELOR, "Lisans", "P3")
            else -> Triple(CareerPositionLevel.HIGH_SCHOOL, "Ortaöğretim / Lise", "P94")
        }
        return CareerPosition(
            name = name.trim(), unit = "", education = edu, level = level, anyField = false,
            kpssType = kpss, kpssMin = null, extraConditions = emptyList(), quota = count, groupQuota = null
        )
    }

    /** Kariyer Kapısı "Özel Nitelik Tablosu" eki: No | Alt ilan adı | Sayı | Öğrenim (tek satır ya da hücre başına satır). */
    fun fromNitelikRows(text: String): List<CareerPosition> {
        val lines = text.lineSequence().map { it.replace(spaceRegex, " ").trim() }.filter { it.isNotEmpty() }.toList()
        val out = ArrayList<CareerPosition>()
        var i = 0
        while (i < lines.size) {
            val one = nitelikOneLine.find(lines[i])
            val p = if (one != null) {
                nitelikPosition(one.groupValues[2], one.groupValues[3].toInt(), one.groupValues[4])
            } else if (i + 3 < lines.size && lines[i].matches(Regex("\\d{1,2}")) && lines[i + 2].matches(Regex("\\d{1,3}"))) {
                nitelikPosition(lines[i + 1], lines[i + 2].toInt(), lines[i + 3]).also { if (it != null) i += 3 }
            } else null
            if (p != null) out += p
            i++
        }
        val distinct = out.distinctBy { it.name.lowercase() + it.quota }
        return if (distinct.size >= 3) distinct else emptyList()
    }

    private val kkUnvan = Regex("^Unvan \\((.+)\\)$")
    private val kkKontenjan = Regex("^(.*?)\\s*Kontenjan \\((\\d{1,3})\\)$")
    private val trLocale = java.util.Locale("tr", "TR")

    private fun titleCaseTr(raw: String): String = raw.lowercase(trLocale).split(' ').joinToString(" ") { w ->
        val i = w.indexOfFirst { it.isLetter() }
        if (i < 0) w else w.substring(0, i) + w[i].titlecase(trLocale) + w.substring(i + 1)
    }

    /**
     * Kariyer Kapısı ilan sayfası metni (sayfadan kopyalanan ya da uygulamanın okuduğu): her unvan için
     * önce şartlar, sonra "Unvan (X)" ve "... Kontenjan (n)" satırları gelir. Kontenjan satırları toplanır.
     */
    fun fromKariyerKapisiPage(text: String): List<CareerPosition> {
        val lines = text.lineSequence().map { it.replace(spaceRegex, " ").trim() }.filter { it.isNotEmpty() }.toList()
        val out = ArrayList<CareerPosition>()
        var boundary = 0
        var i = 0
        while (i < lines.size) {
            val m = kkUnvan.find(lines[i])
            if (m == null) { i++; continue }
            var end = i
            if (end > boundary && lines[end - 1].startsWith("İlan Bilgileri", ignoreCase = true)) end--
            var j = i + 1
            var total = 0
            val places = LinkedHashSet<String>()
            while (j < lines.size) {
                val k = kkKontenjan.find(lines[j])
                if (k != null) {
                    total += k.groupValues[2].toInt()
                    k.groupValues[1].substringBefore(" İL ").trim().takeIf { it.isNotEmpty() }?.let { places += titleCaseTr(it) }
                    j++
                } else if (lines[j].equals("Kontenjan", ignoreCase = true)) j++ else break
            }
            if (total > 0) {
                val region = lines.subList(boundary, end).filterNot {
                    it.startsWith("Değerleme") || it.startsWith("İlan Numarası") || it.startsWith("ILN") || it.startsWith("İlan Türü")
                }
                val firstNo = region.indexOfLast { it.startsWith("1.") }
                val nitelik = if (firstNo >= 0) region.subList(firstNo, region.size) else region.takeLast(15)
                val norm = CareerCategoryMapper.normalizeTurkish(nitelik.joinToString(" "))
                val (level, edu) = when {
                    Regex("(^|\\W)on ?lisans").containsMatchIn(norm) -> CareerPositionLevel.ASSOCIATE to "Ön lisans"
                    norm.contains("lisans") -> CareerPositionLevel.BACHELOR to "Lisans"
                    norm.contains("ortaogretim") || norm.contains("lise") -> CareerPositionLevel.HIGH_SCHOOL to "Ortaöğretim / Lise"
                    else -> CareerPositionLevel.UNKNOWN to ""
                }
                val kpss = Regex("kpss ?p ?(\\d{1,3})").find(norm)?.let { "P" + it.groupValues[1] }
                val kpssMin = Regex("asgari (\\d{2,3})").find(norm)?.groupValues?.get(1)?.toIntOrNull()
                val conditions = nitelik.filter { it.startsWith("•") }.map { it.trimStart('•', ' ').take(200) }.take(12)
                val unit = if (places.isEmpty()) "" else places.take(6).joinToString(", ") +
                    if (places.size > 6) " +${places.size - 6} il" else ""
                out += CareerPosition(
                    name = titleCaseTr(m.groupValues[1]), unit = unit, education = edu, level = level,
                    anyField = false, kpssType = kpss, kpssMin = kpssMin, extraConditions = conditions,
                    quota = total, groupQuota = null
                )
            }
            boundary = j
            i = j
        }
        return out.distinctBy { it.name }
    }

    private val kkStop = setOf("sozlesmeli", "personel", "alim", "ilani", "alacak", "alinacak", "ilan", "aralik", "ocak", "kasim", "ekim", "ve", "ile", "icin", "kamu")

    private val trMonths = mapOf(
        "ocak" to "01", "subat" to "02", "mart" to "03", "nisan" to "04", "mayis" to "05", "haziran" to "06",
        "temmuz" to "07", "agustos" to "08", "eylul" to "09", "ekim" to "10", "kasim" to "11", "aralik" to "12"
    )

    /** "14 Aralık - 20 Aralık" gibi başlıktan "14.12" ve "20.12" ipuçları. */
    fun dateHints(title: String): List<String> {
        val n = CareerCategoryMapper.normalizeTurkish(title)
        return Regex("(\\d{1,2}) (ocak|subat|mart|nisan|mayis|haziran|temmuz|agustos|eylul|ekim|kasim|aralik)").findAll(n)
            .map { it.groupValues[1].padStart(2, '0') + "." + trMonths.getValue(it.groupValues[2]) }.distinct().toList()
    }

    /**
     * Kariyer Kapısı listesindeki (bağlantı, kart metni) çiftlerinden ilan başlığına uyanın bağlantısı.
     * Kurum sözcükleri ≥%75 uymalı; ayrıca ilandaki 3+ haneli sayı kartta birebir geçmeli YA DA kartta
     * başlıktaki tarihlerden biri (gg.aa) geçmeli. Aksi halde yanlış ilana gitmemek için null.
     */
    fun matchKariyerKapisiListing(title: String, entries: List<Pair<String, String>>): String? {
        val norm = { v: String -> CareerCategoryMapper.normalizeTurkish(v).replace(Regex("[^a-z0-9 ]"), " ") }
        val words = norm(title).split(' ').filter { it.length >= 3 && it !in kkStop }.distinct()
        val numbers = words.filter { it.all(Char::isDigit) }
        val name = words - numbers.toSet()
        if (name.size < 2) return null
        val hints = dateHints(title)
        var bestLink: String? = null
        var bestScore = 0.0
        for ((link, text) in entries) {
            val set = norm(text).split(' ').toSet()
            val nameScore = name.count { it in set }.toDouble() / name.size
            if (nameScore < 0.75) continue
            val numOk = numbers.isNotEmpty() && numbers.all { it in set }
            val lower = CareerCategoryMapper.normalizeTurkish(text)
            val dateOk = hints.any { lower.contains(it) }
            if (!numOk && !dateOk) continue
            val score = nameScore + (if (numOk) 1.0 else 0.0) + (if (dateOk) 0.5 else 0.0)
            if (score > bestScore) { bestScore = score; bestLink = link }
        }
        return bestLink
    }

    /** İlan metni kadro tablosunu ayrı bir ek olarak anıyor mu ("Özel Nitelik Tablosu ilanın sonundadır", "ekte" vb.)? */
    fun mentionsSeparateTable(text: String): Boolean {
        val n = CareerCategoryMapper.normalizeTurkish(text).replace(spaceRegex, " ")
        return Regex("(ozel nitelik(ler)?|nitelik) tablo(su|sunda|lari|larinda)?").containsMatchIn(n)
    }

    /** "Avukat – 8 personel" gibi unvan başlıklı tablolar (altında görev yeri / kontenjan satırları). */
    fun fromUnvanHeaders(text: String): List<CareerPosition> {
        val rows = text.lineSequence().mapNotNull { line ->
            val m = unvanHeader.find(line.replace(spaceRegex, " ").trim()) ?: return@mapNotNull null
            val title = m.groupValues[1].trim(' ', '.', ',')
            val n = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
            if (n !in 1..999 || rowStop.containsMatchIn(title)) null else title to n
        }.distinctBy { it.first.lowercase() }.toList()
        if (rows.size < 3) return emptyList()
        return rows.map { (title, n) ->
            val norm = CareerCategoryMapper.normalizeTurkish(title)
            val degree = Regex("muhendis|hekim|biyolog|avukat|kimyager|mimar").containsMatchIn(norm)
            CareerPosition(
                name = title, unit = "", education = if (degree) "Lisans" else "",
                level = if (degree) CareerPositionLevel.BACHELOR else CareerPositionLevel.UNKNOWN,
                anyField = false, kpssType = if (degree) "P3" else null, kpssMin = null,
                extraConditions = emptyList(), quota = n, groupQuota = null
            )
        }
    }

    /** Kadro tablosu okunamayan ilanda metinde geçen unvanları ve (varsa) yanındaki sayıyı çıkarır. */
    fun fromTitles(text: String): List<CareerPosition> {
        val norm = CareerCategoryMapper.normalizeTurkish(text.replace(spaceRegex, " "))
        val found = knownTitles.mapNotNull { (key, label) ->
            // "muhendisi" için "su urunleri muhendisi" gibi daha uzun adın parçası sayılmasın diye sınır kontrolü
            val re = Regex("(?<![a-z])" + Regex.escape(key) + "(?![a-z])")
            val m = re.find(norm) ?: return@mapNotNull null
            val after = Regex("^ ?[:\\-]? ?(\\d{1,3})(?!\\d)").find(norm.substring(m.range.last + 1, minOf(norm.length, m.range.last + 8)))
            val count = after?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..999 }
            val degree = Regex("muhendis|hekim|biyolog|avukat|kimyager|mimar").containsMatchIn(key)
            CareerPosition(
                name = label, unit = "", education = if (degree) "Lisans" else "",
                level = if (degree) CareerPositionLevel.BACHELOR else CareerPositionLevel.UNKNOWN,
                anyField = false, kpssType = if (degree) "P3" else null, kpssMin = null,
                extraConditions = emptyList(), quota = count, groupQuota = null
            )
        }
        return if (found.size >= 2) found else emptyList()
    }

    /** Kod ("MÜ-1") ile ayrılmış kadroları, Doğa Koruma düzenindeki kompakt satırlara çevirir. */
    fun fromKadros(entries: List<KadroEntry>): List<CareerPosition> = entries.map { e ->
        val flat = e.text.replace(spaceRegex, " ").trim()
        val base = position(e.title, "", flat, emptyMap())
        val norm = CareerCategoryMapper.normalizeTurkish(flat)
        val level = if (base.level != CareerPositionLevel.UNKNOWN) base.level else when {
            norm.contains("on lisans") -> CareerPositionLevel.ASSOCIATE
            norm.contains("lisans") -> CareerPositionLevel.BACHELOR
            norm.contains("ortaogretim") || norm.contains("lise ") -> CareerPositionLevel.HIGH_SCHOOL
            else -> CareerPositionLevel.UNKNOWN
        }
        val kpss = Regex("""kpss ?\(?p ?-?(\d{1,3})\)?[^0-9]{0,60}?(\d{2})""").find(norm)
        val extra = if (base.extraConditions.isNotEmpty()) base.extraConditions else
            e.text.lines().drop(1).map { it.trim() }.filter { it.length > 12 && !CareerCategoryMapper.normalizeTurkish(it).contains("kpss") }
        base.copy(
            level = level,
            anyField = base.anyField || norm.contains("herhangi bir"),
            kpssType = base.kpssType ?: kpss?.let { "P" + it.groupValues[1] },
            kpssMin = base.kpssMin ?: kpss?.groupValues?.get(2)?.toIntOrNull(),
            extraConditions = extra,
            quota = e.count,
            groupQuota = null
        )
    }

    fun parse(text: String): List<CareerPosition> {
        val flat = text.replace(spaceRegex, " ").trim()
        val headings = headingRegex.findAll(flat).toList()
        if (headings.isEmpty()) return emptyList()
        val units = unitRegex.findAll(flat).toList()
        val norm = CareerCategoryMapper.normalizeTurkish(flat)
        val counts = mapOf("Merkez" to counts(norm, centralCountsRegex), "Taşra" to counts(norm, fieldCountsRegex))

        val positions = headings.mapIndexed { index, heading ->
            val start = heading.range.last + 1
            val end = listOfNotNull(
                headings.getOrNull(index + 1)?.range?.first,
                units.firstOrNull { it.range.first >= start }?.range?.first,
                sectionEndRegex.find(flat, start)?.range?.first,
                flat.length
            ).min()
            val unit = when (units.lastOrNull { it.range.first < heading.range.first }?.groupValues?.get(1)) {
                "MERKEZ" -> "Merkez"
                "TAŞRA" -> "Taşra"
                else -> ""
            }
            position(heading.groupValues[1], unit, flat.substring(start, end).trim(), counts[unit].orEmpty())
        }.distinctBy { it.unit to it.name }
        // Her kadroda en az bir kişi vardır: okunan dal sayısı unvan toplamına eşitse her dala bir kişi düşer.
        val branches = positions.groupingBy { it.unit to it.name.substringBefore(" (") }.eachCount()
        return positions.map { p ->
            if (p.quota == null && p.groupQuota == branches[p.unit to p.name.substringBefore(" (")]) p.copy(quota = 1) else p
        }
    }

    private fun position(name: String, unit: String, body: String, counts: Map<String, Int>): CareerPosition {
        val marks = clauseRegex.findAll(body).toList()
        val clauses = marks.mapIndexed { i, m ->
            m.groupValues[1] to body.substring(m.range.last + 1, marks.getOrNull(i + 1)?.range?.first ?: body.length).trim()
        }
        val education = clauses.firstOrNull { it.first == "a" }?.second.orEmpty()
        val eduNorm = CareerCategoryMapper.normalizeTurkish(education)
        val level = when {
            eduNorm.contains("ortaogretim") || eduNorm.contains("lise ") -> CareerPositionLevel.HIGH_SCHOOL
            eduNorm.contains("on lisans") -> CareerPositionLevel.ASSOCIATE
            eduNorm.contains("lisans") -> CareerPositionLevel.BACHELOR
            else -> CareerPositionLevel.UNKNOWN
        }
        val kpss = kpssRegex.find(CareerCategoryMapper.normalizeTurkish(body))
        val (health, extra) = clauses.filter { (letter, clause) ->
            letter != "a" && !CareerCategoryMapper.normalizeTurkish(clause).contains("kpss")
        }.map { it.second }.partition {
            val n = CareerCategoryMapper.normalizeTurkish(it)
            n.contains("saglik kurulu raporu") || n.contains("saglik beyan formu")
        }
        val title = CareerCategoryMapper.normalizeTurkish(name.substringBefore(" ("))
        val total = counts[title]
        return CareerPosition(
            name = name,
            unit = unit,
            education = education,
            level = level,
            anyField = eduNorm.contains("herhangi bir alan"),
            kpssType = kpss?.let { "P" + it.groupValues[1] },
            kpssMin = kpss?.groupValues?.get(2)?.toIntOrNull(),
            extraConditions = extra,
            quota = total.takeIf { !name.contains('(') },
            groupQuota = total,
            healthNotes = health
        )
    }

    fun quotaLabel(position: CareerPosition): String = when {
        position.quota != null -> "${position.quota} kişi"
        position.groupQuota != null -> "Sayısı okunamadı · birimdeki unvan toplamı ${position.groupQuota}"
        else -> "Sayısı okunamadı"
    }

    fun countBadge(position: CareerPosition): String = when {
        position.quota != null -> "${position.quota} kişi"
        position.groupQuota != null -> "toplam ${position.groupQuota} içinde"
        else -> "sayı okunamadı"
    }

    /** Yalnız tamamlanmış cümleden sonraki uzun parantez açıklaması katlanır; şart cümlesi hiç kesilmez. */
    fun shortClause(clause: String): String {
        val cut = clause.indexOf(". (")
        return if (clause.length > 220 && cut in 30..320) clause.substring(0, cut + 1) else clause
    }

    fun kpssLabel(position: CareerPosition): String =
        if (position.kpssType != null && position.kpssMin != null) "KPSS ${position.kpssType} en az ${position.kpssMin}"
        else if (position.kpssType != null) "KPSS ${position.kpssType} · taban puan okunamadı"
        else "KPSS okunamadı"

    private fun counts(norm: String, regex: Regex): Map<String, Int> {
        val list = regex.find(norm)?.groupValues?.get(1) ?: return emptyMap()
        return countRegex.findAll(list).associate { it.groupValues[2].trim() to it.groupValues[1].toInt() }
    }

    fun fit(position: CareerPosition, level: CareerPositionLevel, kpssScore: Double?, cvText: String): CareerPositionFit {
        if (position.level == CareerPositionLevel.UNKNOWN || level == CareerPositionLevel.UNKNOWN) return CareerPositionFit.CHECK
        if (position.level.ordinal > level.ordinal) return CareerPositionFit.NOT_FIT
        // Üst öğrenimdeki aday alt düzey kadroya ancak o puan türünde puanı varsa değerlendirilir.
        if (position.level != level && kpssScore == null) return CareerPositionFit.CHECK
        val min = position.kpssMin
        if (min != null && kpssScore != null && kpssScore < min) return CareerPositionFit.NOT_FIT
        if (position.anyField) return CareerPositionFit.ANY_FIELD
        if (cvText.isBlank()) return CareerPositionFit.CHECK
        val fields = namedFieldRegex.findAll(CareerCategoryMapper.normalizeTurkish(position.education))
            .map { it.groupValues[1].trim() }.toList()
        if (fields.isEmpty()) return CareerPositionFit.CHECK
        val cv = CareerCategoryMapper.normalizeTurkish(cvText)
        return if (fields.any { it in cv }) CareerPositionFit.OWN_FIELD else CareerPositionFit.NOT_FIT
    }
}
