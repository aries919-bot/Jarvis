package com.cem.jarvis

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class FootballEngineTest {

    @Test
    fun parseTffSuperLigHtml_parsesMatchesAndScores() {
        // SENTETİK ÖRNEK: TFF dtlHaftaninMaclari HTML yapısı
        val html = """
            <html><body>
              <table>
                <tr id="ctl00_ctl00_dtlHaftaninMaclari_ctl01_ayrt1">
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl01_lblTarih">29.11.2026</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl01_lblSaat">20:00</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl01_Label4">GALATASARAY A.Ş.</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl01_Label1">FENERBAHÇE A.Ş.</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl01_Label5"></span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl01_Label6"></span></td>
                </tr>
                <tr id="ctl00_ctl00_dtlHaftaninMaclari_ctl02_ayrt1">
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl02_lblTarih">28.11.2026</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl02_lblSaat">17:00</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl02_Label4">TÜMOSAN KONYASPOR</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl02_Label1">BEŞİKTAŞ A.Ş.</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl02_Label5">1</span></td>
                  <td><span id="ctl00_ctl00_dtlHaftaninMaclari_ctl02_Label6">2</span></td>
                </tr>
              </table>
            </body></html>
        """.trimIndent()

        val matches = FootballScheduleParser.parseTffSuperLigHtml(html)
        assertEquals(2, matches.size)

        assertEquals("29.11.2026", matches[0].dateDdMmYyyy)
        assertEquals("20:00", matches[0].timeHhMm)
        assertEquals("GALATASARAY A.Ş.", matches[0].homeTeam)
        assertFalse(matches[0].isPlayed)

        assertTrue(matches[1].isPlayed)
        assertEquals("1", matches[1].homeScore)
        assertEquals("2", matches[1].awayScore)
    }

    @Test
    fun parseTheSportsDbJson_convertsUtcToIstanbulTime() {
        // SENTETİK ÖRNEK: TheSportsDB eventsnextleague JSON yapısı
        val json = """
            {
              "events": [
                {
                  "strHomeTeam": "Trabzonspor",
                  "strAwayTeam": "Samsunspor",
                  "dateEvent": "2026-12-05",
                  "strTime": "17:00:00"
                }
              ]
            }
        """.trimIndent()

        val matches = FootballScheduleParser.parseTheSportsDbJson(json)
        assertEquals(1, matches.size)
        assertEquals("05.12.2026", matches[0].dateDdMmYyyy)
        assertEquals("20:00", matches[0].timeHhMm)
        assertEquals("TheSportsDB", matches[0].sourceName)
    }

    @Test
    fun matchesTeam_handlesSponsorPrefixesAndTurkishCharacters() {
        assertTrue(FootballScheduleParser.matchesTeam("Konyaspor", "TÜMOSAN Konyaspor"))
        assertTrue(FootballScheduleParser.matchesTeam("Galatasaray", "GALATASARAY A.Ş."))
        assertTrue(FootballScheduleParser.matchesTeam("Fenerbahçe", "FENERBAHÇE"))
        assertTrue(FootballScheduleParser.matchesTeam("Alanyaspor", "Corendon Alanyaspor"))
        assertFalse(FootballScheduleParser.matchesTeam("Galatasaray", "Beşiktaş A.Ş."))
    }

    @Test
    fun findTodaysMatchAndFormatNotificationText_matchesExactSpec() {
        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        }
        val matchDayMs = sdf.parse("29.11.2026 09:00")!!.time
        val offDayMs = sdf.parse("30.11.2026 09:00")!!.time

        val matches = listOf(
            FootballMatch(
                dateDdMmYyyy = "29.11.2026",
                timeHhMm = "20:00",
                homeTeam = "GALATASARAY A.Ş.",
                awayTeam = "Beşiktaş",
                sourceName = "TFF Süper Lig"
            )
        )

        val todayMatch = FootballScheduleParser.findTodaysMatchForTeam("Galatasaray", matches, matchDayMs)
        assertNotNull(todayMatch)
        assertEquals("Bugün maç var: Beşiktaş, 20:00", FootballScheduleParser.formatNotificationText("Galatasaray", todayMatch!!))

        assertNull(FootballScheduleParser.findTodaysMatchForTeam("Galatasaray", matches, offDayMs))
        assertNull(FootballScheduleParser.findTodaysMatchForTeam("Trabzonspor", matches, matchDayMs))
    }

    @Test
    fun preferencesAndSuperLigCatalog_persistSelectionAndNotificationDeduplication() {
        assertTrue(FootballTeams.superLigTeams.contains("Galatasaray"))
        assertTrue(FootballTeams.superLigTeams.contains("Fenerbahçe"))
        assertTrue(FootballTeams.superLigTeams.contains("Beşiktaş"))
        assertEquals(18, FootballTeams.superLigTeams.size)

        val prefs = InMemoryPrefs()
        assertEquals("", FootballPreferences.getFavoriteTeam(prefs))
        FootballPreferences.setFavoriteTeam(prefs, "Beşiktaş")
        assertEquals("Beşiktaş", FootballPreferences.getFavoriteTeam(prefs))

        val match = FootballMatch("29.11.2026", "20:00", "Beşiktaş", "Trabzonspor")
        val key = FootballPreferences.matchNotifyKey("Beşiktaş", match)
        assertFalse(FootballPreferences.wasMatchNotified(prefs, key))
        FootballPreferences.markMatchNotified(prefs, key)
        assertTrue(FootballPreferences.wasMatchNotified(prefs, key))

        FootballPreferences.setFavoriteTeam(prefs, "")
        assertEquals("", FootballPreferences.getFavoriteTeam(prefs))
    }

    @Test
    fun parseTffSuperLigHtml_handlesFlexibleClubLinkTableRows_andMergesWithSeason() {
        val flexibleHtml = """
            <html><body>
              <table class="fikstur">
                <tr>
                  <td>06.12.2026</td>
                  <td>19:00</td>
                  <td><a href="/default.aspx?pageID=395&kulupID=1">FENERBAHÇE A.Ş.</a></td>
                  <td> - </td>
                  <td><a href="/default.aspx?pageID=395&kulupID=2">TRABZONSPOR A.Ş.</a></td>
                </tr>
              </table>
            </body></html>
        """.trimIndent()

        val parsed = FootballScheduleParser.parseTffSuperLigHtml(flexibleHtml)
        assertEquals(1, parsed.size)
        assertEquals("06.12.2026", parsed[0].dateDdMmYyyy)
        assertEquals("19:00", parsed[0].timeHhMm)
        assertTrue(FootballScheduleParser.matchesTeam("Fenerbahçe", parsed[0].homeTeam))
        assertTrue(FootballScheduleParser.matchesTeam("Trabzonspor", parsed[0].awayTeam))

        val secondary = listOf(
            FootballMatch("06.12.2026", "16:00", "Fenerbahce", "Trabzonspor", sourceName = "TheSportsDB"),
            FootballMatch("13.12.2026", "20:00", "Galatasaray", "Besiktas", sourceName = "TheSportsDB")
        )
        val merged = FootballScheduleParser.mergeMatchLists(parsed, secondary)
        assertEquals(2, merged.size)
        assertEquals("19:00", merged[0].timeHhMm)
        assertEquals("TFF Süper Lig", merged[0].sourceName)

        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).apply {
            timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        }
        assertEquals("2026-2027", FootballScheduleParser.currentSuperLigSeason(sdf.parse("30.11.2026 12:00")!!.time))
        assertEquals("2025-2026", FootballScheduleParser.currentSuperLigSeason(sdf.parse("15.03.2026 12:00")!!.time))
    }

    private class InMemoryPrefs(
        private val map: MutableMap<String, Any?> = mutableMapOf()
    ) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = map
        override fun getString(key: String?, defValue: String?): String? = map[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST") (map[key] as? MutableSet<String> ?: defValues)
        override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private var cleared = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { cleared = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (cleared) map.clear()
                for ((k, v) in pending) {
                    if (v == null) map.remove(k) else map[k] = v
                }
            }
        }
    }
}
