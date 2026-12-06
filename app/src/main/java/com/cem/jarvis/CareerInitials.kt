package com.cem.jarvis

import java.util.Locale

/** Kurum amblemi yerine baş harfler; dışarıdan logo çekilmez. */
object CareerInitials {
    private val tr = Locale("tr", "TR")
    private val skipped = setOf("ve", "ile", "t.c.", "tc")

    fun of(name: String): String = name.split(Regex("\\s+"))
        .filter { it.lowercase(tr) !in skipped }
        .mapNotNull { word -> word.firstOrNull { it.isLetter() } }
        .take(2)
        .joinToString("")
        .uppercase(tr)
        .ifBlank { "?" }
}
