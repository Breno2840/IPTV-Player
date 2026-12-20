package com.breno2840.iptv.core.playlist

import com.breno2840.iptv.core.model.PlaylistEntry
import java.net.HttpURLConnection
import java.net.URL

/** Downloads a remote M3U playlist with bounded timeouts and redirect support. */
object M3uLoader {
    fun load(url: String): List<PlaylistEntry> {
        require(url.startsWith("https://", true) || url.startsWith("http://", true)) {
            "Informe um endereço HTTP ou HTTPS válido."
        }
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Accept", "audio/x-mpegurl, application/vnd.apple.mpegurl, text/plain, */*")
        return try {
            val status = connection.responseCode
            require(status in 200..299) { "Não foi possível carregar a playlist (HTTP $status)." }
            M3uParser.parse(connection.inputStream)
        } finally {
            connection.disconnect()
        }
    }
}
