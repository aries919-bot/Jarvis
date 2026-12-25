package com.cem.jarvis

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class AriesNotifService : NotificationListenerService() {
    companion object {
        @Volatile var instance: AriesNotifService? = null
        @Volatile var gizliSay: ((String) -> Unit)? = null
        private val itemsLock = Any()
        val items: MutableList<String> = ArrayList()
        private val sonlar = ConcurrentHashMap<String, Long>()
        private val sonSoyleme = ConcurrentHashMap<String, Long>()
        private const val TEKRAR_MS = 5000L
        private const val SOYLEME_ARALIK_MS = 10000L
        private val susPaketler = setOf("android", "com.android.systemui")

        private data class ParsedItem(val raw: String, val pkg: String, val sender: String, val text: String, val time: Long)

        private fun encodeItem(pkg: String, sender: String, text: String, time: Long): String =
            JSONObject()
                .put("pkg", pkg)
                .put("sender", sender)
                .put("text", text)
                .put("time", time)
                .toString()

        private fun decodeItem(raw: String): ParsedItem {
            if (raw.startsWith("{")) {
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                if (obj != null) {
                    return ParsedItem(
                        raw = raw,
                        pkg = obj.optString("pkg"),
                        sender = obj.optString("sender"),
                        text = obj.optString("text"),
                        time = obj.optLong("time", 0L)
                    )
                }
            }
            val lastSep = raw.lastIndexOf('|')
            val time = if (lastSep >= 0) raw.substring(lastSep + 1).toLongOrNull() ?: 0L else 0L
            val head = if (lastSep > 0) raw.substring(0, lastSep) else raw
            val parts = head.split("|", limit = 3)
            return ParsedItem(
                raw = raw,
                pkg = parts.getOrNull(0).orEmpty(),
                sender = parts.getOrNull(1).orEmpty(),
                text = parts.getOrNull(2).orEmpty(),
                time = time
            )
        }

        fun oku(ctx: Context, say: (String) -> Unit) {
            val appCtx = ctx.applicationContext
            val svc = instance
            if (svc == null) { say("Bildirim erişimi kapalı. Ayarlar'dan ver."); return }
            val kopya = synchronized(itemsLock) { items.toList() }
            if (kopya.isEmpty()) { say("Yeni bildirim yok."); return }
            val sirali = kopya.map { decodeItem(it) }.sortedBy { it.time }
            val okunacak = sirali.take(8)
            val parcalar = okunacak.map { item ->
                val ad = svc.uygulamaAdi(item.pkg, appCtx)
                val metin = if (item.text.length > 200) item.text.substring(0, 200) else item.text
                if (item.sender.isBlank()) "$ad: $metin" else "$ad, ${item.sender}: $metin"
            }
            var sonuc = parcalar.joinToString(" ")
            if (sirali.size > 8) sonuc += " " + (sirali.size - 8) + " bildirim daha var, devam için tekrar söyle."
            val removeKeys = okunacak.mapTo(HashSet()) { it.raw }
            synchronized(itemsLock) { items.removeAll { it in removeKeys } }
            val gizli = gizliSay
            if (gizli != null) gizli(sonuc) else svc.soyle(sonuc)
        }
    }

    private var tts: TextToSpeech? = null
    @Volatile private var ttsHazir = false

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.setLanguage(Locale("tr", "TR"))
                ttsHazir = true
            }
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        tts = null
        ttsHazir = false
        super.onDestroy()
    }

    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { instance = null }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val e = sbn.notification.extras
        val hamBaslik = e.getCharSequence("android.title")?.toString() ?: ""
        val hamMetin = e.getCharSequence("android.text")?.toString() ?: ""
        val baglam = "$hamBaslik $hamMetin"
        val title = NotifMask.mask(hamBaslik, baglam).take(120)
        val text = NotifMask.mask(hamMetin, baglam).take(300)
        if (title.isBlank() && text.isBlank()) return
        val anahtar = sbn.packageName + "|" + text
        val simdi = System.currentTimeMillis()
        val onceki = sonlar[anahtar]
        if (onceki != null && simdi - onceki < TEKRAR_MS) return
        sonlar[anahtar] = simdi
        if (sonlar.size > 100) sonlar.entries.removeIf { simdi - it.value > 60000L }
        val limit = simdi - 12 * 3600_000L
        val encoded = encodeItem(sbn.packageName, title, text, sbn.postTime)
        synchronized(itemsLock) {
            items.removeAll { raw ->
                val d = decodeItem(raw)
                d.time < limit || (d.pkg == sbn.packageName && d.sender == title && d.text == text)
            }
            items.add(0, encoded)
            while (items.size > 20) items.removeAt(items.size - 1)
        }
        if (!getSharedPreferences("j", Context.MODE_PRIVATE).getBoolean("bildirim_soyle", true)) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.category == Notification.CATEGORY_TRANSPORT) return
        if (e.containsKey("android.progress")) return
        if (susPaketler.contains(sbn.packageName)) return
        val sonSoz = sonSoyleme[sbn.packageName]
        if (sonSoz != null && simdi - sonSoz < SOYLEME_ARALIK_MS) return
        sonSoyleme[sbn.packageName] = simdi
        val cumle = kaynakCumlesi(sbn.packageName, title)
        soyle(cumle)
    }

    private fun soyle(cumle: String) {
        val engine = tts
        if (!ttsHazir || engine == null) return
        engine.speak(cumle, TextToSpeech.QUEUE_ADD, null, "bildirim")
    }

    private fun uygulamaAdi(paket: String, fallbackCtx: Context = this): String = try {
        val pm = fallbackCtx.packageManager ?: packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(paket, 0)).toString()
    } catch (ex: Exception) { paket }

    private fun kaynakCumlesi(paket: String, gonderen: String): String {
        val ad = uygulamaAdi(paket)
        return if (gonderen.isBlank()) ad + ": bildirim geldi." else ad + ", " + gonderen + ": bildirim geldi."
    }
}
