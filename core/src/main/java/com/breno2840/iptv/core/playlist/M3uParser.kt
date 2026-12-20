package com.breno2840.iptv.core.playlist

import com.breno2840.iptv.core.model.PlaylistEntry
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.Charset
import java.security.MessageDigest

/** Tolerant parser for standard M3U/M3U8 playlists. */
object M3uParser {
    fun parse(input: InputStream, charset: Charset = Charsets.UTF_8): List<PlaylistEntry> =
        input.use { stream ->
            BufferedReader(InputStreamReader(stream, charset)).use { reader ->
                parseLines(reader.readLines())
            }
        }

    fun parse(content: String): List<PlaylistEntry> =
        parseLines(content.lineSequence().toList())

    private fun parseLines(lines: Iterable<String>): List<PlaylistEntry> {
        val result = mutableListOf<PlaylistEntry>()
        var pendingName: String? = null
        var pendingAttributes: Map<String, String> = emptyMap()
        var pendingGroup: String? = null

        for (raw in lines) {
            val line = raw.trim().removePrefix("\uFEFF")
            if (line.isEmpty() || line.equals("#EXTM3U", ignoreCase = true)) continue
            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val payload = line.substringAfter(':')
                    val comma = findExtInfSeparator(payload)
                    val metadata = if (comma >= 0) payload.substring(0, comma) else payload
                    val displayName = if (comma >= 0) payload.substring(comma + 1).trim() else ""
                    pendingAttributes = parseAttributes(metadata)
                    pendingName = displayName.ifBlank { pendingAttributes["tvg-name"].orEmpty() }
                        .ifBlank { "Canal ${result.size + 1}" }
                    pendingGroup = pendingAttributes["group-title"] ?: pendingAttributes["tvg-group"]
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) ->
                    pendingGroup = line.substringAfter(':').trim().ifBlank { pendingGroup }
                line.startsWith("#") -> Unit
                else -> {
                    val name = pendingName
                    if (name != null) result += PlaylistEntry(
                        id = stableId(line, pendingAttributes["tvg-id"], name),
                        name = name,
                        streamUrl = line,
                        group = pendingGroup?.takeIf(String::isNotBlank),
                        logoUrl = pendingAttributes["tvg-logo"]?.takeIf(String::isNotBlank),
                        tvgId = pendingAttributes["tvg-id"]?.takeIf(String::isNotBlank),
                        attributes = pendingAttributes
                    )
                    pendingName = null
                    pendingAttributes = emptyMap()
                    pendingGroup = null
                }
            }
        }
        return result
    }

    /** Finds the display-name separator without splitting commas inside quoted attributes. */
    private fun findExtInfSeparator(payload: String): Int {
        var quote: Char? = null
        var escaped = false
        payload.forEachIndexed { index, char ->
            when {
                escaped -> escaped = false
                char == '\\' && quote != null -> escaped = true
                quote != null && char == quote -> quote = null
                quote == null && (char == '"' || char == '\'') -> quote = char
                quote == null && char == ',' -> return index
            }
        }
        return -1
    }

    private fun parseAttributes(metadata: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        val regex = Regex("""([\w-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s]+))""")
        regex.findAll(metadata).forEach { match ->
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            result[match.groupValues[1].lowercase()] = value
        }
        return result
    }

    private fun stableId(url: String, tvgId: String?, name: String): String {
        val source = listOf(tvgId.orEmpty(), url, name).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(source.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
