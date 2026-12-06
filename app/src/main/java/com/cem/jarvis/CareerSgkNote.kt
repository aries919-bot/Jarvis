package com.cem.jarvis

import android.content.SharedPreferences

/** İlan kartındaki tek satırlık SGK günü notu. Şart yoksa null döner, kartta bir şey gösterilmez. */
internal object CareerSgkNote {
    fun text(saved: CareerSgkDays.Saved, listingText: String): String? {
        val need = CareerSgkDays.requiredDays(listingText) ?: return null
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
