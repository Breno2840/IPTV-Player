package com.breno2840.iptv.core.playlist

import java.net.URL

/**
 * Validates remote playlist URLs and requires explicit caller consent for cleartext HTTP.
 * The UI must explain that HTTP traffic can be intercepted or modified before passing
 * allowInsecureHttp = true.
 */
object M3uUrlPolicy {
    fun validate(url: String, allowInsecureHttp: Boolean): URL {
        val parsed = try {
            URL(url.trim())
        } catch (error: Exception) {
            throw IllegalArgumentException("Informe um endereço HTTP ou HTTPS válido.", error)
        }

        val scheme = parsed.protocol.lowercase()
        require(scheme == "https" || scheme == "http") {
            "Somente endereços HTTP ou HTTPS são aceitos."
        }
        require(!parsed.host.isNullOrBlank()) {
            "O endereço informado não contém um servidor válido."
        }
        if (scheme == "http" && !allowInsecureHttp) {
            throw SecurityException(
                "Esta playlist usa HTTP, uma conexão sem criptografia. " +
                    "Aceite explicitamente o risco antes de continuar."
            )
        }
        return parsed
    }
}
