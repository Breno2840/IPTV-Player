package com.breno2840.iptv.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer

/**
 * Shared Media3 playback engine used by the Mobile and Android TV applications.
 * The owner must call release() when its playback session is finished.
 */
class IptvPlayerEngine(context: Context) {
    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    var onPlaybackError: ((String) -> Unit)? = null
    var onPlaybackUnavailable: (() -> Unit)? = null
    var onPlaybackReady: (() -> Unit)? = null

    private val listener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            onPlaybackError?.invoke(
                error.localizedMessage ?: "Não foi possível reproduzir este canal."
            )
            if (isDefinitelyUnavailable(error)) onPlaybackUnavailable?.invoke()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) onPlaybackReady?.invoke()
        }
    }

    init {
        player.addListener(listener)
    }

    fun play(streamUrl: String) {
        require(streamUrl.startsWith("https://", true) ||
            streamUrl.startsWith("http://", true)) {
            "Endereço de transmissão inválido."
        }
        player.setMediaItem(MediaItem.fromUri(streamUrl))
        player.prepare()
        player.playWhenReady = true
    }

    fun pause() {
        player.pause()
    }

    fun resume() {
        player.play()
    }

    fun release() {
        player.removeListener(listener)
        onPlaybackError = null
        onPlaybackUnavailable = null
        onPlaybackReady = null
        player.release()
    }
}


/**
 * Returns true only for explicit server responses that mean the requested stream
 * is unavailable. Timeouts, connection failures and buffering are deliberately
 * excluded because they can be caused by a slow or unstable network.
 */
private fun isDefinitelyUnavailable(error: PlaybackException): Boolean {
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            return cause.responseCode == 401 ||
                cause.responseCode == 403 ||
                cause.responseCode == 404 ||
                cause.responseCode == 410
        }
        cause = cause.cause
    }
    return false
}
