package com.breno.iptv.core

object M3uParser {
    private val attr = Regex("""([\w-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")
    fun parse(source: String, playlistId: String = "default"): List<Channel> = parseLines(source.lineSequence(), playlistId)
    fun parseLines(lines: Sequence<String>, playlistId: String = "default"): List<Channel> {
        val result = ArrayList<Channel>()
        var pending: Map<String, String>? = null
        var title = ""
        for (raw in lines) {
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val metadata = line.substringAfter(':')
                    pending = attr.findAll(metadata.substringBeforeLast(',', metadata)).associate { m ->
                        m.groupValues[1].lowercase() to (m.groupValues[2].ifEmpty { m.groupValues[3].ifEmpty { m.groupValues[4] } })
                    }
                    title = metadata.substringAfterLast(',', "").trim()
                }
                line.isEmpty() || line.startsWith('#') -> Unit
                else -> {
                    if (pending != null && (line.startsWith("http://") || line.startsWith("https://"))) {
                        val a = pending
                        val name = title.ifEmpty { a["tvg-name"].orEmpty() }.ifEmpty { "Canal ${result.size + 1}" }
                        val num = (a["tvg-chno"] ?: a["channel-number"])?.toIntOrNull()
                        val epg = a["tvg-id"]?.takeIf { it.isNotBlank() }
                        result += Channel(ChannelIdentity.stable(line, epg), name, line, num, a["tvg-logo"], a["group-title"], epg, playlistId)
                    }
                    pending = null
                    title = ""
                }
            }
        }
        return result
    }
}
