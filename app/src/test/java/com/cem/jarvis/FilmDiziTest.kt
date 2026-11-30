package com.cem.jarvis

import com.cem.jarvis.media.Entry
import com.cem.jarvis.media.NextEpisodeInfo
import com.cem.jarvis.media.Page
import com.cem.jarvis.media.Providers
import com.cem.jarvis.media.TmdbCatalogCache
import com.cem.jarvis.media.TvInfo
import com.cem.jarvis.media.WATCHED_MOVIE_TAG
import com.cem.jarvis.media.buildEpisodeReminderLabel
import com.cem.jarvis.media.computeEpisodeReminderTimeMs
import com.cem.jarvis.media.extractTrWatchProviders
import com.cem.jarvis.media.formatTmdbAirDateTr
import com.cem.jarvis.media.formatTmdbRating
import com.cem.jarvis.media.isUsableTmdbToken
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilmDiziTest {

    private val gson = Gson()

    @Test
    fun formatTmdbRating_neverReturnsZeroPointZero() {
        assertEquals("--", formatTmdbRating(null))
        assertEquals("--", formatTmdbRating(0.0))
        assertEquals("--", formatTmdbRating(-1.5))
        assertEquals("--", formatTmdbRating(Double.NaN))
        assertEquals("8.4", formatTmdbRating(8.42))
    }

    @Test
    fun isUsableTmdbToken_rejectsPlaceholderAndBlank() {
        assertFalse(isUsableTmdbToken(null))
        assertFalse(isUsableTmdbToken(""))
        assertFalse(isUsableTmdbToken("   "))
        assertFalse(isUsableTmdbToken("your_tmdb_token_here"))
        assertTrue(isUsableTmdbToken("tmdb_v4_or_v3_token_sample"))
    }

    @Test
    fun parseTmdbPageAndTotalPages_syntheticFixture() {
        // SENTETİK ÖRNEK: TMDB /trending/all/week şemasına uygun test yükü
        val json = """
            {
              "page": 2,
              "total_pages": 14,
              "results": [
                {
                  "id": 101,
                  "title": "Örnek Film",
                  "overview": "Kısa özet",
                  "poster_path": "/abc.jpg",
                  "vote_average": 7.6,
                  "media_type": "movie",
                  "release_date": "2026-04-12"
                },
                {
                  "id": 102,
                  "name": "Örnek Dizi",
                  "vote_average": 0.0,
                  "media_type": "tv",
                  "first_air_date": "2025-11-01"
                }
              ]
            }
        """.trimIndent()

        val page = gson.fromJson(json, Page::class.java)
        assertEquals(2, page.page)
        assertEquals(14, page.total_pages)
        assertEquals(2, page.results.size)
        assertEquals("7.6", formatTmdbRating(page.results[0].vote_average))
        assertEquals("--", formatTmdbRating(page.results[1].vote_average))
    }

    @Test
    fun parseTvInfoNextEpisodeAndReminderTime_syntheticFixture() {
        // SENTETİK ÖRNEK: TMDB /tv/{id} şemasına uygun test yükü
        val json = """
            {
              "number_of_seasons": 3,
              "next_episode_to_air": {
                "season_number": 3,
                "episode_number": 4,
                "name": "Yeni Başlangıç",
                "air_date": "2099-05-18"
              }
            }
        """.trimIndent()

        val tvInfo = gson.fromJson(json, TvInfo::class.java)
        val next = tvInfo.next_episode_to_air
        assertNotNull(next)
        assertEquals(3, tvInfo.number_of_seasons)
        assertEquals("18 Mayıs 2099", formatTmdbAirDateTr(next?.air_date))
        assertEquals("Yeni bölüm: Örnek Dizi S3E4", buildEpisodeReminderLabel("Örnek Dizi", next!!))
        assertNotNull(computeEpisodeReminderTimeMs(next.air_date, nowMs = 1_700_000_000_000L))
        assertNull(computeEpisodeReminderTimeMs("2020-01-01", nowMs = 1_700_000_000_000L))
        assertNull(computeEpisodeReminderTimeMs("invalid-date"))
    }

    @Test
    fun parseTrProviders_extractsFlatrateRentBuyAndLink_syntheticFixture() {
        // SENTETİK ÖRNEK: TMDB /watch/providers şemasına uygun test yükü
        val json = """
            {
              "results": {
                "US": {
                  "link": "https://www.themoviedb.org/movie/10/watch?locale=US",
                  "flatrate": [{"provider_name": "Hulu"}]
                },
                "TR": {
                  "link": "https://www.themoviedb.org/movie/10/watch?locale=TR",
                  "flatrate": [{"provider_name": "Netflix"}],
                  "rent": [{"provider_name": "Apple TV"}],
                  "buy": [{"provider_name": "Google Play Movies"}]
                }
              }
            }
        """.trimIndent()

        val providers = gson.fromJson(json, Providers::class.java)
        val tr = extractTrWatchProviders(providers)
        assertNotNull(tr)
        assertEquals("https://www.themoviedb.org/movie/10/watch?locale=TR", tr?.link)
        assertEquals(listOf("Netflix"), tr?.flatrate?.map { it.provider_name })
        assertEquals(listOf("Apple TV"), tr?.rent?.map { it.provider_name })
        assertEquals(listOf("Google Play Movies"), tr?.buy?.map { it.provider_name })
    }

    @Test
    fun catalogCache_expiresAfterTenMinutes() {
        var now = 1_000_000L
        val cache = TmdbCatalogCache(ttlMs = 10 * 60_000L, clockMs = { now })
        cache.put("tab:0", items = emptyList(), nextPage = 2, totalPages = 5)

        now += 9 * 60_000L
        assertNotNull(cache.get("tab:0"))

        now += 60_000L
        assertNull(cache.get("tab:0"))
    }

    @Test
    fun libraryEntryGson_backwardCompatibleWithoutWatchlistField() {
        val legacyJson = """
            [
              {
                "id": 550,
                "type": "movie",
                "title": "Fight Club",
                "poster": "/pB8BM7pdSp6B6Ih7QZ4DrQ3PmJK.jpg",
                "favorite": true,
                "season": 1,
                "episode": 1,
                "positionMs": 0,
                "durationMs": 0,
                "updatedAt": 0,
                "upNext": false,
                "dismissed": false
              }
            ]
        """.trimIndent()
        val listType = object : TypeToken<List<Entry>>() {}.type
        val parsed: List<Entry> = gson.fromJson(legacyJson, listType)
        assertEquals(1, parsed.size)
        assertTrue(parsed[0].favorite)
        assertFalse(parsed[0].watchlist)
        val label = buildEpisodeReminderLabel("Test", NextEpisodeInfo(episode_number = 2, season_number = 1))
        assertEquals("Yeni bölüm: Test S1E2", label)
    }

    @Test
    fun entryWatchedStateTracksMoviesAndSeriesEpisodesIndependently() {
        val movieNotWatched = Entry(id = 1, type = "movie", title = "Örnek Film", poster = null, watched = null)
        assertFalse(movieNotWatched.isMovieWatched)
        assertEquals(0, movieNotWatched.watchedEpisodeCount)

        val movieWatched = movieNotWatched.copy(watched = listOf(WATCHED_MOVIE_TAG))
        assertTrue(movieWatched.isMovieWatched)
        assertEquals(0, movieWatched.watchedEpisodeCount)

        val tvEntry = Entry(
            id = 2,
            type = "tv",
            title = "Örnek Dizi",
            poster = null,
            watched = listOf("s1e1", "s1e2", "s2e1")
        )
        assertFalse(tvEntry.isMovieWatched)
        assertEquals(3, tvEntry.watchedEpisodeCount)
    }

    @Test
    fun parseRecommendationsResponse_parsesSimilarMediaList() {
        // SENTETİK ÖRNEK: TMDB /{type}/{id}/recommendations şemasına uygun test yükü
        val json = """
            {
              "page": 1,
              "total_pages": 2,
              "results": [
                {
                  "id": 9001,
                  "title": "Öneri Film",
                  "overview": "Kısa açıklama",
                  "poster_path": "/rec.jpg",
                  "vote_average": 7.9,
                  "media_type": "movie",
                  "release_date": "2024-09-10"
                }
              ]
            }
        """.trimIndent()
        val page = gson.fromJson(json, Page::class.java)
        assertEquals(1, page.results.size)
        assertEquals(9001, page.results[0].id)
        assertEquals("Öneri Film", page.results[0].label)
    }
}
