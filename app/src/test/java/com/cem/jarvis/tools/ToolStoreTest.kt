package com.cem.jarvis.tools

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolStoreTest {
    @Test
    fun completingRecurringTaskAddsNextOnlyOnce() {
        val tasks = JSONArray().put(JSONObject().put("t", "su").put("d", false).put("due", "2026-12-20").put("rec", "weekly"))
        ToolJson.toggleTask(tasks, 0, "2026-12-27")
        assertEquals(2, tasks.length())
        assertEquals("2027-01-03", tasks.getJSONObject(1).getString("due"))
        ToolJson.toggleTask(tasks, 0, "2026-12-27")
        ToolJson.toggleTask(tasks, 0, "2026-12-27")
        assertEquals(2, tasks.length())
    }

    @Test
    fun importingSameBackupTwiceDoesNotDuplicate() {
        val incoming = JSONArray().put(JSONObject().put("t", "a").put("d", false))
        val merged = ToolJson.mergeTasks(ToolJson.mergeTasks(JSONArray(), incoming), incoming)
        assertEquals(1, merged.length())
    }

    @Test
    fun budgetRoundTripAndBrokenData() {
        val tx = Tx("1", true, 100, "Maaş", "x", "2027-01-01", true)
        assertEquals(listOf(tx), ToolJson.readTx(ToolJson.writeTx(listOf(tx))))
        assertEquals(emptyList<Tx>(), ToolJson.readTx("bozuk"))
    }

    @Test
    fun missingWeatherDataIsNotShownAsZero() {
        assertNull(WeatherData.parse("{\"current\":{}}"))
    }
}

class ToolCommandsTest {
    @Test
    fun onlyExactPhrasesOpenScreens() {
        assertEquals("weather", ToolCommands.pageFor("Hava durumu"))
        assertEquals("budget", ToolCommands.pageFor("butce"))
        assertEquals("budget", ToolCommands.pageFor("bütçe aç"))
        assertNull(ToolCommands.pageFor("Ankara'da yarın hava durumu nasıl olacak"))
        assertNull(ToolCommands.pageFor("devlet bütçesi açıklandı mı"))
    }
}
