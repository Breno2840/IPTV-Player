package com.breno.iptv.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.breno.iptv.core.Channel

class PlaybackEngine(context: Context, view: PlayerView) {
    private val player = ExoPlayer.Builder(context.applicationContext).build()
    init {
        view.useController = false
        view.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        view.player = player
        player.repeatMode = Player.REPEAT_MODE_OFF
    }
    fun tune(channel: Channel) {
        player.setMediaItem(MediaItem.fromUri(channel.url))
        player.prepare()
        player.playWhenReady = true
    }
    fun release() { player.release() }
}
