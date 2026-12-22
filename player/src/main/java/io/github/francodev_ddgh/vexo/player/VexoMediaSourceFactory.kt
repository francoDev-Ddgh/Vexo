package io.github.francodev_ddgh.vexo.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * Builds a merged video + audio source when the extractor selected a video-only track.
 * Media3's DASH manifest would also work, but merging progressive tracks is the equivalent,
 * lighter strategy used by Vexo v1.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class VexoMediaSourceFactory(
    context: Context,
    dataSourceFactory: DataSource.Factory = DefaultDataSource.Factory(context),
) : MediaSource.Factory {

    private val delegate = DefaultMediaSourceFactory(dataSourceFactory)
    private val progressive = ProgressiveMediaSource.Factory(dataSourceFactory)

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val audioUrl = mediaItem.audioUrl
        if (audioUrl.isNullOrBlank()) return delegate.createMediaSource(mediaItem)

        val videoSource = progressive.createMediaSource(mediaItem)
        val audioBuilder = MediaItem.Builder().setUri(audioUrl)
        mediaItem.audioMimeType?.let { audioBuilder.setMimeType(it) }
        val audioSource = progressive.createMediaSource(audioBuilder.build())
        return MergingMediaSource(videoSource, audioSource)
    }

    override fun getSupportedTypes(): IntArray = delegate.supportedTypes

    override fun setDrmSessionManagerProvider(
        drmSessionManagerProvider: DrmSessionManagerProvider,
    ): MediaSource.Factory = apply {
        delegate.setDrmSessionManagerProvider(drmSessionManagerProvider)
    }

    override fun setLoadErrorHandlingPolicy(
        loadErrorHandlingPolicy: LoadErrorHandlingPolicy,
    ): MediaSource.Factory = apply {
        delegate.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
    }
}
