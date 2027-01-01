package com.cem.jarvis

import org.json.JSONArray

/** Web sürümündeki genel aramanın karşılığı: sayfalar ve kayıtlı her şey tek kutudan. */
object GlobalSearch {
    /** [key]: tıklanınca nereye gidileceği. [body]: listede görünmeyen ama aranan yazı. */
    data class Entry(val group: String, val title: String, val subtitle: String, val key: String, val body: String = "")

    private val turkish = java.util.Locale("tr", "TR")

    fun fold(text: String): String = text.lowercase(turkish)
        .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g').replace('ü', 'u')
        .replace('ö', 'o').replace('ç', 'c').replace('â', 'a').replace('î', 'i').replace('û', 'u')

    /** Boş aramada yalnız sayfalar; yazınca bütün kelimeleri içerenler, başlık eşleşenler önde. */
    fun filter(entries: List<Entry>, query: String, limit: Int = 40): List<Entry> {
        val q = fold(query.trim())
        val words = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return entries.filter { it.group == PAGES }.take(limit)
        return entries.mapNotNull { e ->
            val title = fold(e.title)
            val all = "$title ${fold(e.subtitle)} ${fold(e.body)}"
            if (!words.all { all.contains(it) }) return@mapNotNull null
            val rank = when {
                title.startsWith(q) -> 0
                words.all { title.contains(it) } -> 1
                else -> 2
            }
            rank to e
        }.sortedBy { it.first }.map { it.second }.take(limit)
    }

    const val PAGES = "Sayfalar"

    fun pages(): List<Entry> = listOf(
        "Yeni sohbet" to ("Temiz bir sohbet aç" to "newchat"),
        "Ana Sayfa" to ("Sohbet ekranı" to "page:0"),
        "Günlük Özet" to ("Kur, görev ve haber özeti" to "tool:today"),
        "İş ve Kariyer" to ("İlanlar, CV, takip" to "career"),
        "Sana Uygun: Kamu" to ("Sana uygun kamu ilanları" to "suitable:KAMU"),
        "Sana Uygun: Özel" to ("Sana uygun özel sektör ilanları" to "suitable:OZEL"),
        "KPSS" to ("Puan ve takvim" to "kpss"),
        "Piyasa Merkezi" to ("Döviz, altın, borsa" to "finance"),
        "Bütçe" to ("Gelir gider" to "tool:budget"),
        "Hava Durumu" to ("81 il tahmini" to "tool:weather"),
        "Film ve Dizi" to ("İzleme listesi" to "media"),
        "Haberler" to ("Güncel haberler" to "news"),
        "Ajanda, Alışkanlık ve Odak" to ("Takvim, tekrar, Pomodoro" to "tool:agenda"),
        "Özetle" to ("Metin özeti" to "tool:summary"),
        "Ön Yazı ve Mülakat" to ("Başvuru hazırlığı" to "tool:letter"),
        "Çalışma Takibi" to ("Süre, soru, deneme neti" to "tool:study"),
        "Başvuru Dosyam" to ("Belgeler, kurslar, notlar" to "tool:dossier"),
        "Hatırlatmalar" to ("Görevler" to "page:2"),
        "Favoriler ve Notlar" to ("Hafızadaki notlar" to "page:5"),
        "Sesli Asistan" to ("Hey Jarvis ve dinleme" to "page:1"),
        "Ayarlar" to ("Tema, yedek, anahtarlar" to "page:4")
    ).map { (title, rest) -> Entry(PAGES, title, rest.first, rest.second) }

    fun tasks(array: JSONArray): List<Entry> = (0 until array.length()).mapNotNull { i ->
        val o = array.optJSONObject(i) ?: return@mapNotNull null
        val text = o.optString("t")
        if (text.isBlank() || o.optBoolean("d", false)) return@mapNotNull null
        Entry("Açık görevler", text, o.optString("due").ifBlank { "Görev" }, "page:2")
    }

    fun notes(facts: String): List<Entry> = facts.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        .map { Entry("Notlar", it.take(90), "Hafıza", "page:5", it) }

    fun savedJobs(raw: String): List<Entry> {
        val array = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val title = o.optString("title")
            if (title.isBlank()) null else Entry("Takip edilen ilanlar", title, "İlan", "career", o.optString("snippet"))
        }
    }
}
