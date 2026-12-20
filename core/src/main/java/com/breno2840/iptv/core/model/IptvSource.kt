package com.breno2840.iptv.core.model

/** A playlist source. Local sources keep a persistable content URI; remote sources keep an M3U URL. */
data class IptvSource(
    val id: String,
    val name: String,
    val type: SourceType,
    val location: String,
    val lastUpdatedEpochMillis: Long? = null
)

enum class SourceType { LOCAL_M3U, REMOTE_M3U }

/** Normalized playlist entry; optional provider metadata is retained when available. */
data class PlaylistEntry(
    val id: String,
    val name: String,
    val streamUrl: String,
    val group: String? = null,
    val logoUrl: String? = null,
    val tvgId: String? = null,
    val attributes: Map<String, String> = emptyMap()
)
