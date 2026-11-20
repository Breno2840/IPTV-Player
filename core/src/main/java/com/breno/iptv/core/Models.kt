package com.breno.iptv.core

data class Channel(val id: String, val name: String, val url: String, val number: Int? = null, val logo: String? = null, val group: String? = null, val epgId: String? = null, val playlistId: String = "default")
data class Playlist(val id: String, val name: String, val kind: String, val source: String)
object ChannelIdentity {
    fun stable(url: String, epgId: String?): String {
        val value = epgId?.takeIf { it.isNotBlank() } ?: url
        return java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
