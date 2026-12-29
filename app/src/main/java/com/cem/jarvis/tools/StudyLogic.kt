package com.cem.jarvis.tools

import org.json.JSONArray
import org.json.JSONObject

data class Study(val id: String, val dateIso: String, val topic: String, val minutes: Int, val correct: Int, val wrong: Int)

/** KPSS denemesi: genel yetenek (GY) ve genel kültür (GK), 60'ar soru. */
data class Mock(val id: String, val dateIso: String, val gyCorrect: Int, val gyWrong: Int, val gkCorrect: Int, val gkWrong: Int) {
    val gyNet: Double get() = StudyLogic.net(gyCorrect, gyWrong)
    val gkNet: Double get() = StudyLogic.net(gkCorrect, gkWrong)
    val totalNet: Double get() = gyNet + gkNet
}

data class StudyStats(val todayMinutes: Int, val weekMinutes: Int, val weekQuestions: Int, val streak: Int)

data class Doc(val id: String, val title: String, val url: String, val ready: Boolean)

data class Course(val id: String, val title: String, val provider: String, val status: String)

data class JobNote(val id: String, val title: String, val text: String)

object StudyLogic {
    /** Dört yanlış bir doğruyu götürür; net eksiye inmez. */
    fun net(correct: Int, wrong: Int): Double = maxOf(0.0, correct - wrong / 4.0)

    fun mockValid(correct: Int, wrong: Int): Boolean = correct >= 0 && wrong >= 0 && correct + wrong <= 60

    fun format(net: Double): String = java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols(java.util.Locale("tr", "TR"))).format(net)

    fun stats(all: List<Study>, todayIso: String): StudyStats {
        val from = Days.plus(todayIso, -6)
        val week = all.filter { it.dateIso >= from && it.dateIso <= todayIso }
        return StudyStats(
            all.filter { it.dateIso == todayIso }.sumOf { it.minutes },
            week.sumOf { it.minutes },
            week.sumOf { it.correct + it.wrong },
            Habits.stats(all.map { it.dateIso }, todayIso).current
        )
    }

    val COURSE_STATUS = listOf("Planlandı", "Devam ediyor", "Tamamlandı")

    fun nextStatus(status: String): String = COURSE_STATUS[(COURSE_STATUS.indexOf(status) + 1) % COURSE_STATUS.size]

    private const val EDEVLET = "https://www.turkiye.gov.tr/"
    val DEFAULT_DOCS = listOf(
        Doc("lise", "Lise mezuniyet belgesi", EDEVLET + "milli-egitim-lise-mezuniyet-belgesi-sorgulama", false),
        Doc("universite", "Üniversite mezun belgesi", EDEVLET + "yuksekogretim-mezun-belgesi-sorgulama", false),
        Doc("kpss", "KPSS / EKPSS sonuç belgesi", "https://ais.osym.gov.tr/", false),
        Doc("adli", "Adli sicil kaydı", EDEVLET + "adli-sicil-kaydi", false),
        Doc("ikamet", "Yerleşim yeri (ikametgâh) belgesi", EDEVLET + "nvi-yerlesim-yeri-ve-diger-adres-belgesi-sorgulama", false),
        Doc("askerlik", "Askerlik durum belgesi", EDEVLET + "mill-savunma-askerligim", false),
        Doc("sgk", "SGK hizmet dökümü", EDEVLET + "sgk-tescil-ve-hizmet-dokumu", false),
        Doc("sertifika", "Kurs sertifikaları", EDEVLET + "meb-sertifika-bilgileri-sorgulama", false),
        Doc("myk", "MYK mesleki yeterlilik belgesi", EDEVLET + "myk-mesleki-yeterlilik-belgesi-sorgulama", false),
        Doc("foto", "Biyometrik fotoğraf", "", false),
        Doc("ehliyet", "Sürücü belgesi (gerekirse)", "", false)
    )

    private fun objects(raw: String?): List<JSONObject> {
        val a = runCatching { JSONArray(raw ?: "[]") }.getOrDefault(JSONArray())
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    private fun <T> write(list: List<T>, row: (T) -> JSONObject): String = JSONArray().also { a -> list.forEach { a.put(row(it)) } }.toString()

    fun readStudy(raw: String?): List<Study> = objects(raw).filter { Days.isValid(it.optString("date")) }.map {
        Study(it.optString("id"), it.optString("date"), it.optString("topic"), it.optInt("min"), it.optInt("c"), it.optInt("w"))
    }

    fun writeStudy(list: List<Study>): String = write(list) {
        JSONObject().put("id", it.id).put("date", it.dateIso).put("topic", it.topic).put("min", it.minutes).put("c", it.correct).put("w", it.wrong)
    }

    fun readMocks(raw: String?): List<Mock> = objects(raw).filter { Days.isValid(it.optString("date")) }.map {
        Mock(it.optString("id"), it.optString("date"), it.optInt("yc"), it.optInt("yw"), it.optInt("kc"), it.optInt("kw"))
    }

    fun writeMocks(list: List<Mock>): String = write(list) {
        JSONObject().put("id", it.id).put("date", it.dateIso).put("yc", it.gyCorrect).put("yw", it.gyWrong).put("kc", it.gkCorrect).put("kw", it.gkWrong)
    }

    /** Kayıt yoksa hazır liste gelir. */
    fun readDocs(raw: String?): List<Doc> = if (raw == null) DEFAULT_DOCS else objects(raw).map {
        Doc(it.optString("id"), it.optString("title"), it.optString("url"), it.optBoolean("ready"))
    }

    fun writeDocs(list: List<Doc>): String = write(list) {
        JSONObject().put("id", it.id).put("title", it.title).put("url", it.url).put("ready", it.ready)
    }

    fun readCourses(raw: String?): List<Course> = objects(raw).map {
        Course(it.optString("id"), it.optString("title"), it.optString("provider"), it.optString("status", COURSE_STATUS[0]))
    }

    fun writeCourses(list: List<Course>): String = write(list) {
        JSONObject().put("id", it.id).put("title", it.title).put("provider", it.provider).put("status", it.status)
    }

    fun readNotes(raw: String?): List<JobNote> = objects(raw).map { JobNote(it.optString("id"), it.optString("title"), it.optString("text")) }

    fun writeNotes(list: List<JobNote>): String = write(list) { JSONObject().put("id", it.id).put("title", it.title).put("text", it.text) }
}
