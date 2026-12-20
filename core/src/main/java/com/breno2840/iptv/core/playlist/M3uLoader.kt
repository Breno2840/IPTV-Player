package com.breno2840.iptv.core.playlist

import com.breno2840.iptv.core.model.PlaylistEntry
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Downloads a remote M3U playlist. HTTPS is preferred; HTTP requires explicit consent. */
object M3uLoader {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECTS = 5

    /**
     * @param allowInsecureHttp true only after the user has accepted a clear warning that
     * HTTP traffic is not encrypted and may be intercepted or modified.
     */
    fun load(url: String, allowInsecureHttp: Boolean = false): List<PlaylistEntry> {
        var currentUrl = M3uUrlPolicy.validate(url, allowInsecureHttp)
        val startedWithHttps = currentUrl.protocol.equals("https", ignoreCase = true)
        var redirects = 0

        while (true) {
            val connection = currentUrl.openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty(
                "Accept",
                "audio/x-mpegurl, application/vnd.apple.mpegurl, text/plain, */*"
            )

            try {
                val status = connection.responseCode
                if (status in REDIRECT_CODES) {
                    require(redirects < MAX_REDIRECTS) {
                        "A playlist excedeu o limite de redirecionamentos."
                    }
                    val location = connection.getHeaderField("Location")
                        ?: error("O servidor retornou um redirecionamento sem destino.")
                    val nextUrl = URI(currentUrl.toString()).resolve(location).toURL()
                    M3uUrlPolicy.validate(nextUrl.toString(), allowInsecureHttp)
                    require(!(startedWithHttps &&
                        nextUrl.protocol.equals("http", ignoreCase = true))) {
                        "Redirecionamento de HTTPS para HTTP bloqueado por segurança."
                    }
                    currentUrl = nextUrl
                    redirects++
                    continue
                }

                require(status in 200..299) {
                    "Não foi possível carregar a playlist (HTTP $status)."
                }
                return M3uParser.parse(connection.inputStream)
            } finally {
                connection.disconnect()
            }
        }
    }

    private val REDIRECT_CODES = setOf(
        HttpURLConnection.HTTP_MOVED_PERM,
        HttpURLConnection.HTTP_MOVED_TEMP,
        HttpURLConnection.HTTP_SEE_OTHER,
        307,
        308
    )
}
