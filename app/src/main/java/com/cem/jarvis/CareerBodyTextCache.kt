package com.cem.jarvis

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * Belge metnini ilan basina bir kez okur (S-20). Metin kaydedilince
 * CareerLocalStore.bodyTextRevision artar ve ilan yeniden okunur.
 */
object CareerBodyTextCache {
    private class Entry(val revision: Int, val text: String?)

    private val map = ConcurrentHashMap<String, Entry>()

    fun get(context: Context, url: String, title: String): String? {
        val rev = CareerLocalStore.bodyTextRevision(url)
        val cached = map[url]
        if (cached != null && cached.revision == rev) return cached.text
        val text = CareerLocalStore.getListingBodyText(context, url, title)
        map[url] = Entry(rev, text)
        return text
    }
}
