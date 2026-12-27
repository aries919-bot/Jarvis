package com.cem.jarvis.tools

/** Sohbete yazılan kısa ifadeyle ekran açma. Yalnız tam eşleşme: normal sorular yapay zekâya gider. */
object ToolCommands {
    private val phrases = mapOf(
        ToolsActivity.PAGE_TODAY to listOf("günlük özet", "bugün ne var"),
        ToolsActivity.PAGE_BUDGET to listOf("bütçe", "bütçem", "gelir gider"),
        ToolsActivity.PAGE_AGENDA to listOf("ajanda", "ajandam", "alışkanlıklarım", "pomodoro"),
        ToolsActivity.PAGE_WEATHER to listOf("hava durumu"),
        ToolsActivity.PAGE_LETTER to listOf("ön yazı", "mülakat provası"),
        ToolsActivity.PAGE_SUMMARY to listOf("metin özetle")
    )
    private val tr = java.util.Locale("tr", "TR")

    fun pageFor(text: String): String? {
        var s = text.trim().trimEnd('.', '!', '?').lowercase(tr).replace(Regex("\\s+"), " ")
        s = s.removeSuffix(" aç").removeSuffix(" göster")
        return phrases.entries.firstOrNull { s in it.value }?.key
    }
}
