package com.cem.jarvis.tools

/** Sohbete yazılan kısa ifadeyle ekran açma. Yalnız tam eşleşme: normal sorular yapay zekâya gider. */
object ToolCommands {
    private val phrases = mapOf(
        ToolsActivity.PAGE_TODAY to listOf("günlük özet", "bugün ne var"),
        ToolsActivity.PAGE_BUDGET to listOf("bütçe", "bütçem", "gelir gider"),
        ToolsActivity.PAGE_AGENDA to listOf("ajanda", "ajandam", "alışkanlıklarım", "pomodoro"),
        ToolsActivity.PAGE_WEATHER to listOf("hava durumu"),
        ToolsActivity.PAGE_LETTER to listOf("ön yazı", "mülakat provası"),
        ToolsActivity.PAGE_SUMMARY to listOf("metin özetle"),
        ToolsActivity.PAGE_STUDY to listOf("çalışma takibi", "deneme netlerim"),
        ToolsActivity.PAGE_DOSSIER to listOf("başvuru dosyam", "belgelerim")
    )
    private val tr = java.util.Locale("tr", "TR")

    /** "butce" ile "bütçe" aynı sayılır. */
    private fun fold(text: String): String = text.lowercase(tr).map {
        when (it) {
            'ç' -> 'c'
            'ğ' -> 'g'
            'ı' -> 'i'
            'ö' -> 'o'
            'ş' -> 's'
            'ü' -> 'u'
            else -> it
        }
    }.joinToString("").replace(Regex("\\s+"), " ")

    fun pageFor(text: String): String? {
        var s = fold(text.trim().trimEnd('.', '!', '?'))
        s = s.removeSuffix(" ac").removeSuffix(" goster")
        return phrases.entries.firstOrNull { entry -> entry.value.any { fold(it) == s } }?.key
    }
}
