package com.breno.iptv.core

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class PlaylistImporter(private val context: Context, private val store: ChannelStore) {
    suspend fun importUrl(url: String): Int = withContext(Dispatchers.IO) {
        require(url.startsWith("https://") || url.startsWith("http://")) { "URL inválida" }
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000; conn.readTimeout = 20000
        try {
            require(conn.responseCode in 200..299) { "Servidor retornou HTTP ${conn.responseCode}" }
            val id = UUID.randomUUID().toString()
            val channels = conn.inputStream.bufferedReader().use { M3uParser.parseLines(it.lineSequence(), id) }
            require(channels.isNotEmpty()) { "Playlist vazia ou inválida" }
            store.put(Playlist(id, url, "url", url), channels)
            channels.size
        } finally { conn.disconnect() }
    }
    /** Refreshes a playlist transactionally, retaining its id and existing data on network/parse failure. */
    suspend fun refresh(playlist: Playlist): Int = withContext(Dispatchers.IO) {
        val id = playlist.id
        val channels = when (playlist.kind) {
            "url" -> {
                val conn = URL(playlist.source).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000; conn.readTimeout = 20000
                try {
                    require(conn.responseCode in 200..299) { "Servidor indisponível" }
                    conn.inputStream.bufferedReader().use { M3uParser.parseLines(it.lineSequence(), id) }
                } finally { conn.disconnect() }
            }
            "local" -> context.contentResolver.openInputStream(Uri.parse(playlist.source))?.bufferedReader()?.use {
                M3uParser.parseLines(it.lineSequence(), id)
            } ?: error("Arquivo local indisponível")
            else -> error("Formato de playlist não suportado")
        }
        require(channels.isNotEmpty()) { "A atualização retornou uma lista vazia" }
        store.put(playlist, channels)
        channels.size
    }
    suspend fun importLocal(uri: Uri): Int = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val channels = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
            M3uParser.parseLines(it.lineSequence(), id)
        } ?: error("Não foi possível abrir o arquivo")
        require(channels.isNotEmpty()) { "Playlist vazia ou inválida" }
        store.put(Playlist(id, "Arquivo importado", "local", uri.toString()), channels)
        channels.size
    }
}
