package com.cem.jarvis.media

import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamResolverTest {

    @Test
    fun resolvesHlsAndDashFromExtensionAndQueryParams() {
        assertEquals(
            MimeTypes.APPLICATION_M3U8,
            StreamResolver.resolveStreamMimeType("https://cdn.example.com/hls/master.m3u8?token=123", null)
        )
        assertEquals(
            MimeTypes.APPLICATION_M3U8,
            StreamResolver.resolveStreamMimeType("https://cdn.example.com/stream?format=m3u8", "application/octet-stream")
        )
        assertEquals(
            MimeTypes.APPLICATION_MPD,
            StreamResolver.resolveStreamMimeType("https://cdn.example.com/live?mime=application%2Fdash%2Bxml", null)
        )
        assertEquals(
            MimeTypes.APPLICATION_M3U8,
            StreamResolver.resolveStreamMimeType("https://cdn.example.com/playlist", "audio/mpegurl; charset=utf-8")
        )
    }

    @Test
    fun rejectsNonMediaContentTypes() {
        assertTrue(StreamResolver.isNonMediaContentType("text/html; charset=utf-8"))
        assertTrue(StreamResolver.isNonMediaContentType("application/xhtml+xml"))
        assertTrue(StreamResolver.isNonMediaContentType("application/json"))
        assertTrue(StreamResolver.isNonMediaContentType("image/jpeg"))
        assertTrue(StreamResolver.isNonMediaContentType("application/javascript"))

        assertFalse(StreamResolver.isNonMediaContentType("video/mp4"))
        assertFalse(StreamResolver.isNonMediaContentType("application/vnd.apple.mpegurl"))
        assertFalse(StreamResolver.isNonMediaContentType("application/dash+xml"))
        assertFalse(StreamResolver.isNonMediaContentType("application/octet-stream"))
    }

    @Test
    fun filtersDecoyImagesAndAdHostsFromCandidates() {
        assertFalse(StreamResolver.isPlayableCandidateUrl("https://cdn.example.com/thumb.mp4.jpg"))
        assertFalse(StreamResolver.isPlayableCandidateUrl("https://cdn.example.com/player.html?ref=video.mp4"))
        assertFalse(StreamResolver.isPlayableCandidateUrl("https://pagead2.googlesyndication.com/pixel.mp4"))
        assertTrue(StreamResolver.isPlayableCandidateUrl("https://cdn.example.com/hls/master.m3u8?v=1"))
        assertTrue(StreamResolver.isPlayableCandidateUrl("https://cdn.example.com/play?format=m3u8"))
        assertNull(StreamResolver.resolveStreamMimeType("https://cdn.example.com/page", null))
    }

    @Test
    fun normalizesCaseInsensitiveHeadersWithoutDuplicates() {
        val headers = StreamResolver.normalizeMediaRequestHeaders(
            captured = mapOf(
                "referer" to "https://embed.example.com/watch",
                "user-agent" to "CustomUA/1.0",
                "Host" to "bad-host",
                "Accept-Encoding" to "gzip"
            ),
            pageUrl = "https://site.example.com/film",
            userAgent = "FallbackUA",
            cookies = "session=abc"
        )
        assertEquals(1, headers.keys.count { it.equals("Referer", ignoreCase = true) })
        assertEquals("https://embed.example.com/watch", headers["referer"] ?: headers["Referer"])
        assertEquals("CustomUA/1.0", headers["user-agent"] ?: headers["User-Agent"])
        assertEquals("session=abc", headers["Cookie"])
        assertEquals("https://site.example.com", headers["Origin"])
        assertFalse(headers.containsKey("Host"))
        assertFalse(headers.containsKey("Accept-Encoding"))
    }
}
