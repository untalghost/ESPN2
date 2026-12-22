package com.futboltv.espn

import com.futboltv.espn.data.iptv.xtream.XtreamCategory
import com.futboltv.espn.data.iptv.xtream.XtreamStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class XtreamCodesClientTest {

    @Test
    fun testXtreamDataClasses() {
        val category = XtreamCategory(
            categoryId = "10",
            categoryName = "Sports Football",
            parentId = 0
        )
        assertEquals("10", category.categoryId)
        assertEquals("Sports Football", category.categoryName)

        val stream = XtreamStream(
            num = 1,
            name = "ESPN 1 Football HD",
            streamType = "live",
            streamId = 12345,
            streamIcon = "http://logo.com/espn.png",
            epgChannelId = "espn1",
            categoryId = "10"
        )
        assertEquals(12345L, stream.streamId)
        assertEquals("ESPN 1 Football HD", stream.name)
        assertNotNull(stream.streamIcon)
    }
}
