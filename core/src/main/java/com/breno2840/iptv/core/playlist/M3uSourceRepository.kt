package com.breno2840.iptv.core.playlist

import android.content.Context
import android.net.Uri
import com.breno2840.iptv.core.model.IptvSource
import com.breno2840.iptv.core.model.SourceType
import com.breno2840.iptv.core.storage.IptvSourceStore
import com.breno2840.iptv.core.storage.SourceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Shared import workflow used by the Mobile and Android TV applications.
 * Network and document parsing are kept off the main thread.
 */
class M3uSourceRepository(
    context: Context,
    private val store: IptvSourceStore = IptvSourceStore(context)
) {
    private val resolver = context.applicationContext.contentResolver

    suspend fun importLocal(uri: Uri, displayName: String): SourceSnapshot =
        withContext(Dispatchers.IO) {
            val entries = resolver.openInputStream(uri)?.use { stream -> M3uParser.parse(stream) }
                ?: error("Não foi possível abrir o arquivo selecionado.")
            require(entries.isNotEmpty()) { "O arquivo não contém canais M3U válidos." }

            val source = IptvSource(
                id = UUID.randomUUID().toString(),
                name = displayName.ifBlank { "Playlist local" },
                type = SourceType.LOCAL_M3U,
                location = uri.toString(),
                lastUpdatedEpochMillis = System.currentTimeMillis()
            )
            SourceSnapshot(source, entries).also { store.save(it) }
        }

    suspend fun addRemote(url: String, allowInsecureHttp: Boolean = false): SourceSnapshot =
        withContext(Dispatchers.IO) {
            val normalizedUrl = url.trim()
            val entries = M3uLoader.load(normalizedUrl, allowInsecureHttp)
            require(entries.isNotEmpty()) { "A playlist não contém canais M3U válidos." }

            val host = M3uUrlPolicy.validate(normalizedUrl, allowInsecureHttp).host
            val source = IptvSource(
                id = UUID.randomUUID().toString(),
                name = host,
                type = SourceType.REMOTE_M3U,
                location = normalizedUrl,
                lastUpdatedEpochMillis = System.currentTimeMillis()
            )
            SourceSnapshot(source, entries).also { store.save(it) }
        }

    suspend fun remove(sourceId: String) = store.remove(sourceId)
}
