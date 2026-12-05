package com.cem.jarvis

/** Ilan basligindaki "20 uzman yardimcisi alacak" gibi ifadelerden kadro sayisini cikarir. */
object CareerTitleQuota {
    private val recruitRegex = Regex("alacak|alınacak|alımı|alım ilanı")
    private val countRegex = Regex(
        "(?<![\\d./,'’-])(\\d{1,3}(?:\\.\\d{3})+|\\d{1,5})\\s+(?=(?:adet |kişilik )?(?:personel|işçi|memur|uzman|öğretim|araştırma|engelli|eski|sürekli|geçici|sözleşmeli|müfettiş|denetçi|akademik|öğretmen|bekçi|polis|hemşire|teknisyen|tekniker|mühendis|büro|temizlik|güvenlik|stajyer|kişi|avukat|şoför|zabıta|itfaiye))"
    )
    // Iki sayi yalniz "7 engelli ve 6 eski ..." gibi baglanmissa toplanir (parantez ici dokum sayilmaz).
    private val joinRegex = Regex("^[\\p{L} ]*(?: ve |, ?)$")

    fun fromTitle(title: String): String? {
        val text = title.replace('İ', 'i').replace('I', 'ı').lowercase()
        val end = recruitRegex.find(text)?.range?.first ?: return null
        val head = text.substring(0, end)
        var total = 0L
        var previousEnd = -1
        for (match in countRegex.findAll(head)) {
            if (previousEnd >= 0 && !joinRegex.matches(head.substring(previousEnd, match.range.first))) break
            total += match.groupValues[1].replace(".", "").toLong()
            previousEnd = match.range.last + 1
        }
        return total.takeIf { it in 1L..100_000L }?.toString()
    }
}
