package io.github.francodev_ddgh.vexo.player

import androidx.media3.common.MediaItem
import io.github.francodev_ddgh.vexo.extractor.StreamProvider

/**
 * App-provided dependencies for the media service. Kept deliberately small to avoid a
 * dependency cycle between :player, :data and :app.
 */
object PlaybackDependencies {
    @Volatile
    var streamProvider: StreamProvider? = null

    @Volatile
    var historySink: PlaybackHistorySink = NoOpHistorySink

    @Volatile
    var isIncognito: () -> Boolean = { false }
}

interface PlaybackHistorySink {
    suspend fun onWatchStarted(item: MediaItem, positionMs: Long)
    suspend fun onPositionChanged(mediaId: String, positionMs: Long)
}

object NoOpHistorySink : PlaybackHistorySink {
    override suspend fun onWatchStarted(item: MediaItem, positionMs: Long) = Unit
    override suspend fun onPositionChanged(mediaId: String, positionMs: Long) = Unit
}
