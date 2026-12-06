package com.cem.jarvis

import android.content.SharedPreferences
import java.util.Locale

/** İlan kartındaki tek satırlık SGK günü notu. Şart yoksa null döner, kartta bir şey gösterilmez. */
internal object CareerSgkNote {
    private val TR = Locale("tr", "TR")

    fun text(saved: CareerSgkDays.Saved, listingText: String): String? {
        // Büyük harfli "SİGORTALI" yazımı da yakalansın diye Türkçe küçük harfe çevrilir.
        val need = CareerSgkDays.requiredDays(listingText.lowercase(TR)) ?: return null
        val have = saved.total
        return when {
            have == null -> "SGK şartı: $need gün. Günün girilmedi: Profil › SGK günüm"
            have >= need -> "SGK şartı: $need gün · Sende $have gün: yeterli görünüyor."
            else -> "SGK şartı: $need gün · Sende $have gün: ${need - have} gün eksik."
        }
    }

    fun text(prefs: SharedPreferences, listingText: String): String? =
        text(CareerSgkDays.load(prefs), listingText)
}
