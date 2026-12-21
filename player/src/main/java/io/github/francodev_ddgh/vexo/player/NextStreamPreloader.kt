package io.github.francodev_ddgh.vexo.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer

/**
 * Warms the next queue item in a muted secondary player. Both players share [PlaybackCache],
 * so buffered bytes are available to the main player when the transition happens.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class NextStreamPreloader(context: Context, dataSourceFactory: DataSource.Factory) : AutoCloseable {
    private val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(VexoMediaSourceFactory(context, dataSourceFactory))
        .build()
        .apply {
            volume = 0f
            playWhenReady = false
        }

    fun preload(item: MediaItem) {
        if (player.currentMediaItem?.mediaId == item.mediaId) return
        player.setMediaItem(item)
        player.prepare()
    }

    fun clear() {
        player.stop()
        player.clearMediaItems()
    }

    override fun close() {
        player.release()
    }
}
