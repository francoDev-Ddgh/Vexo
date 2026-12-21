package io.github.francodev_ddgh.vexo.playback

import androidx.media3.common.MediaItem
import io.github.francodev_ddgh.vexo.data.LibraryRepository
import io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity
import io.github.francodev_ddgh.vexo.player.PlaybackHistorySink
import io.github.francodev_ddgh.vexo.player.EXTRA_DURATION_MS

class LocalHistorySink(private val library: LibraryRepository) : PlaybackHistorySink {
    override suspend fun onWatchStarted(item: MediaItem, positionMs: Long) {
        library.recordWatch(
            HistoryEntity(
                videoId = item.mediaId,
                title = item.mediaMetadata.title?.toString().orEmpty(),
                channelName = item.mediaMetadata.artist?.toString().orEmpty(),
                thumbnailUrl = item.mediaMetadata.artworkUri?.toString(),
                durationMs = item.requestMetadata.extras?.getLong(EXTRA_DURATION_MS) ?: 0L,
                watchedAt = System.currentTimeMillis(),
                lastPositionMs = positionMs,
                playCount = 1,
            ),
        )
    }

    override suspend fun onPositionChanged(mediaId: String, positionMs: Long) {
        library.savePlaybackPosition(mediaId, positionMs)
    }
}
