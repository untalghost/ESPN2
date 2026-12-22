package com.futboltv.espn

import com.futboltv.espn.data.iptv.M3uParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun testParseStandardM3u() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="espn.hd" tvg-name="ESPN HD" tvg-logo="http://logo.com/espn.png" group-title="Deportes", ESPN HD
            #EXTVLCOPT:http-user-agent=Mozilla/5.0 (Android TV)
            #EXTVLCOPT:http-referrer=http://stream.referer.com
            http://server.com/live/espn.m3u8
            #EXTINF:-1 tvg-id="cine.hd" group-title="Cine", Pelicula Estreno HD
            http://server.com/live/cine.ts
            #EXTINF:-1 tvg-id="fox.sports" group-title="Sports", Fox Sports 1
            http://server.com/live/fox.ts
        """.trimIndent()

        val channels = M3uParser.parse(sampleM3u, "test-playlist-id")

        assertEquals(2, channels.size)

        val espn = channels[0]
        assertEquals("ESPN HD", espn.name)
        assertEquals("espn.hd", espn.tvgId)
        assertEquals("http://logo.com/espn.png", espn.logoUrl)
        assertEquals("Deportes", espn.groupTitle)
        assertEquals("http://server.com/live/espn.m3u8", espn.streamUrl)
        assertEquals("Mozilla/5.0 (Android TV)", espn.userAgent)
        assertEquals("http://stream.referer.com", espn.referer)
        assertTrue(espn.isFootballChannel)

        val fox = channels[1]
        assertEquals("Fox Sports 1", fox.name)
        assertEquals("Sports", fox.groupTitle)
        assertEquals("http://server.com/live/fox.ts", fox.streamUrl)
        assertTrue(fox.isFootballChannel)
    }

    @Test
    fun testParseEmptyContent() {
        val channels = M3uParser.parse("", "playlist-123")
        assertTrue(channels.isEmpty())
    }
}
