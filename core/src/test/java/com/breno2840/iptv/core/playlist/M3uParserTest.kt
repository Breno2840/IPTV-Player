package com.breno2840.iptv.core.playlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
    @Test
    fun parsesCommasInsideQuotedExtinfAttributes() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="cnn.int" tvg-name="CNN, International" group-title="News, World",CNN International HD
            https://example.com/cnn.m3u8
        """.trimIndent()

        val entries = M3uParser.parse(playlist)

        assertEquals(1, entries.size)
        val channel = entries.single()
        assertEquals("CNN International HD", channel.name)
        assertEquals("CNN, International", channel.attributes["tvg-name"])
        assertEquals("News, World", channel.group)
        assertEquals("cnn.int", channel.tvgId)
        assertEquals("https://example.com/cnn.m3u8", channel.streamUrl)
    }

    @Test
    fun fallsBackToTvgNameWhenDisplayNameIsMissing() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-name='Radio, One' group-title='Audio, Radio',
            https://example.com/radio
        """.trimIndent()

        val channel = M3uParser.parse(playlist).single()

        assertEquals("Radio, One", channel.name)
        assertEquals("Audio, Radio", channel.group)
    }

    @Test
    fun keepsCommaInsideDisplayName() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1,News, local edition
            https://example.com/news
        """.trimIndent()

        val channel = M3uParser.parse(playlist).single()

        assertEquals("News, local edition", channel.name)
        assertTrue(channel.id.isNotBlank())
    }
}
