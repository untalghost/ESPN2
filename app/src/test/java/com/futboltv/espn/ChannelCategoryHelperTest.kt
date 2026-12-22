package com.futboltv.espn

import com.futboltv.espn.data.iptv.ChannelCategoryHelper
import com.futboltv.espn.data.iptv.M3uParser
import com.futboltv.espn.data.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelCategoryHelperTest {

    private fun fakeChannel(name: String, group: String? = null) = Channel(
        id = "$name-$group",
        playlistId = "p1",
        name = name,
        groupTitle = group,
        streamUrl = "http://example.com/live.m3u8"
    )

    @Test
    fun testNonSportsChannelsAreFilteredOut() {
        assertFalse(ChannelCategoryHelper.isSportsChannel("XXX Channel", "|ADULTOS| XXX"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("Discovery Channel", "CULTURA / DOCS"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("Disney Junior", "INFANTIL"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("HBO Plus", "CINE Y ESTRENOS"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("CNN en Español", "NOTICIAS"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("Telefe HD", "✔️ TV | ARGENTINA"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("Novelas 24H", "✔️ TV | 24 HORAS VIX NOVELAS"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("La Liga de la Justicia", "CINE Y PELICULAS"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("Fox News", "NEWS"))
        assertFalse(ChannelCategoryHelper.isSportsChannel("TNT Series", "SERIES"))

        assertTrue(ChannelCategoryHelper.isSportsChannel("ESPN 2 HD", "LAT | DEPORTES"))
        assertTrue(ChannelCategoryHelper.isSportsChannel("Real Madrid vs Barcelona", "|PPV| EVENTOS"))
        assertTrue(ChannelCategoryHelper.isSportsChannel("Win Sports+", "COLOMBIA"))
        assertTrue(ChannelCategoryHelper.isSportsChannel("TyC Sports", "ARGENTINA"))
        assertTrue(ChannelCategoryHelper.isSportsChannel("DAZN LaLiga", "ESPAÑA"))
        assertTrue(ChannelCategoryHelper.isSportsChannel("NBA TV", "USA SPORTS"))
    }

    @Test
    fun testSportsCategoryClassificationAndOrdering() {
        val channels = listOf(
            fakeChannel("XXX Channel", "|ADULTOS| XXX"),
            fakeChannel("HBO Plus", "CINE Y ESTRENOS"),
            fakeChannel("ESPN 2 HD", "LAT | DEPORTES"),
            fakeChannel("Fox Sports Premium", "ARGENTINA"),
            fakeChannel("TNT Sports HD", "CHILE"),
            fakeChannel("DSports 1", "DEPORTES"),
            fakeChannel("Win Sports+", "COLOMBIA"),
            fakeChannel("DAZN LaLiga", "ESPAÑA"),
            fakeChannel("NBA TV", "USA SPORTS"),
            fakeChannel("Real Madrid vs Barcelona", "|PPV| EVENTOS")
        )

        val ordered = ChannelCategoryHelper.buildOrderedCategories(channels)

        assertEquals(
            listOf(
                ChannelCategoryHelper.CATEGORY_ALL,
                ChannelCategoryHelper.CATEGORY_FAVORITES,
                ChannelCategoryHelper.CATEGORY_EVENTS,
                ChannelCategoryHelper.CATEGORY_ESPN,
                ChannelCategoryHelper.CATEGORY_FOX_SPORTS,
                ChannelCategoryHelper.CATEGORY_TNT_TYC,
                ChannelCategoryHelper.CATEGORY_DSPORTS_CLARO,
                ChannelCategoryHelper.CATEGORY_LATAM_FOOTBALL,
                ChannelCategoryHelper.CATEGORY_EURO_FOOTBALL,
                ChannelCategoryHelper.CATEGORY_OTHER_SPORTS
            ),
            ordered
        )

        val sportsOnly = channels.filter { ChannelCategoryHelper.isSportsChannel(it.name, it.groupTitle) }
        val events = ChannelCategoryHelper.filterChannels(sportsOnly, ChannelCategoryHelper.CATEGORY_EVENTS)
        assertEquals(1, events.size)
        assertEquals("Real Madrid vs Barcelona", events[0].name)

        val espn = ChannelCategoryHelper.filterChannels(sportsOnly, ChannelCategoryHelper.CATEGORY_ESPN)
        assertEquals(1, espn.size)
        assertEquals("ESPN 2 HD", espn[0].name)
    }

    @Test
    fun testM3uParserFiltersOnlySportsAndPrecomputesCategories() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 tvg-id="espn.ar" tvg-name="ESPN 1" tvg-logo="http://img/espn.png" group-title="LAT | DEPORTES",ESPN Premium HD
            #EXTVLCOPT:http-user-agent=CustomUA/1.0
            http://stream.example.com/live/1.m3u8
            #EXTINF:-1 group-title="CINE",HBO Max HD
            http://stream.example.com/live/hbo.m3u8
            #EXTINF:-1 group-title="|PPV| EVENTOS",Boca Juniors vs River Plate
            http://stream.example.com/live/2.ts
        """.trimIndent()

        val parsed = M3uParser.parse(m3u, "pl1")
        assertEquals(2, parsed.size)

        assertEquals("ESPN Premium HD", parsed[0].name)
        assertEquals("espn.ar", parsed[0].tvgId)
        assertEquals("http://img/espn.png", parsed[0].logoUrl)
        assertEquals("CustomUA/1.0", parsed[0].userAgent)
        assertEquals(ChannelCategoryHelper.CATEGORY_ESPN, parsed[0].category)

        assertEquals("Boca Juniors vs River Plate", parsed[1].name)
        assertEquals(ChannelCategoryHelper.CATEGORY_EVENTS, parsed[1].category)

        val fromCounts = ChannelCategoryHelper.buildOrderedCategoriesFromCounts(
            mapOf(
                ChannelCategoryHelper.CATEGORY_ESPN to 1,
                ChannelCategoryHelper.CATEGORY_EVENTS to 1
            )
        )
        assertEquals(
            listOf(
                ChannelCategoryHelper.CATEGORY_ALL,
                ChannelCategoryHelper.CATEGORY_FAVORITES,
                ChannelCategoryHelper.CATEGORY_EVENTS,
                ChannelCategoryHelper.CATEGORY_ESPN
            ),
            fromCounts
        )
    }

    @Test
    fun test1PlayCoolEmojiCategoriesAndLiveEvents() {
        assertFalse(
            ChannelCategoryHelper.isSportsChannel("Telefe HD", "✔️ TV | ARGENTINA")
        )
        assertFalse(
            ChannelCategoryHelper.isSportsChannel("Novelas 24H", "✔️ TV | 24 HORAS VIX NOVELAS")
        )
        assertEquals(
            ChannelCategoryHelper.CATEGORY_EVENTS,
            ChannelCategoryHelper.classifyNameAndGroup(
                "16:20 ◘ México vs. Haiti ◘ CONCACAF W Championship Qualifying ◘◘",
                "☑️ FUTBOL MUNDIAL ☑️"
            )
        )
        assertEquals(
            ChannelCategoryHelper.CATEGORY_ESPN,
            ChannelCategoryHelper.classifyNameAndGroup("ESPN HD", "✔️ TV | DEPORTES")
        )
    }
}
