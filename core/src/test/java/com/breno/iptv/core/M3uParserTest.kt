package com.breno.iptv.core

import org.junit.Assert.*
import org.junit.Test

class M3uParserTest {
    @Test fun parsesMetadata() {
        val channels = M3uParser.parse("""
            #EXTM3U
            #EXTINF:-1 tvg-id="news" tvg-logo="https://example.org/logo.png" group-title="Notícias" tvg-chno="12",Canal Teste
            https://example.org/live.m3u8
        """.trimIndent())
        assertEquals(1, channels.size)
        assertEquals("Canal Teste", channels[0].name)
        assertEquals(12, channels[0].number)
        assertEquals("Notícias", channels[0].group)
        assertEquals("news", channels[0].epgId)
        assertEquals("https://example.org/logo.png", channels[0].logo)
    }
    @Test fun ignoresInvalidEntries() {
        assertTrue(M3uParser.parse("#EXTM3U\n#EXTINF:-1,Inválido\nnot-a-url").isEmpty())
    }
    @Test fun stableIdentity() {
        assertEquals(ChannelIdentity.stable("https://example.org/one", "id"), ChannelIdentity.stable("https://example.org/two", "id"))
    }
}
