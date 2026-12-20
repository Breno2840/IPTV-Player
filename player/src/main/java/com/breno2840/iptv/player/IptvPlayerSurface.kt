package com.breno2840.iptv.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * Video surface shared by both apps. Playback controls remain native to each app's UI.
 */
@Composable
fun IptvPlayerSurface(
    engine: IptvPlayerEngine,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            PlayerView(context).apply {
                player = engine.player
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setKeepContentOnPlayerReset(true)
                keepScreenOn = true
            }
        },
        update = { view ->
            if (view.player !== engine.player) view.player = engine.player
        },
        onRelease = { view ->
            view.player = null
            view.keepScreenOn = false
        }
    )
}
