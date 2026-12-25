package com.cem.jarvis

/** Bildirimlerdeki doğrulama kodlarını bellekte tutulmadan önce gizler. */
object NotifMask {
    private val keyword = Regex(
        """(?<!\p{L})(kod|[şs][iİı]fre|parola|do[ğg]rulama|otp|one[- ]time|code|passcode|password|verification)""",
        RegexOption.IGNORE_CASE
    )
    private val code = Regex(
        """(?<![\p{L}\d.,])(?:\d{3}[ -]\d{3}|\d{4,8})(?![\p{L}\d]|[.,]\d|\s*(?:(?i:tl|usd|eur)|₺))"""
    )

    /** [context] içinde kod/şifre ifadesi varsa [value] içindeki 4-8 haneli sayılar gizlenir. */
    fun mask(value: String, context: String = value): String =
        if (keyword.containsMatchIn(context)) code.replace(value, "[KOD]") else value
}
