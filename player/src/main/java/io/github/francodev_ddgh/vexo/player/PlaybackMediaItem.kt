package io.github.francodev_ddgh.vexo.player

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import io.github.francodev_ddgh.vexo.extractor.ResolvedPlayback

const val EXTRA_AUDIO_URL = "io.github.francodev_ddgh.vexo.extra.AUDIO_URL"
const val EXTRA_AUDIO_MIME = "io.github.francodev_ddgh.vexo.extra.AUDIO_MIME"
const val EXTRA_VIDEO_HEIGHT = "io.github.francodev_ddgh.vexo.extra.VIDEO_HEIGHT"
const val EXTRA_AUDIO_LABEL = "io.github.francodev_ddgh.vexo.extra.AUDIO_LABEL"
const val EXTRA_DURATION_MS = "io.github.francodev_ddgh.vexo.extra.DURATION_MS"

fun ResolvedPlayback.toMediaItem(): MediaItem {
    val extras = Bundle().apply {
        audioUrl?.let { putString(EXTRA_AUDIO_URL, it) }
        audioMimeType?.let { putString(EXTRA_AUDIO_MIME, it) }
        videoHeight?.let { putInt(EXTRA_VIDEO_HEIGHT, it) }
        audioLabel?.let { putString(EXTRA_AUDIO_LABEL, it) }
        putLong(EXTRA_DURATION_MS, durationMs)
    }
    val videoUri = Uri.parse(videoUrl)
    return MediaItem.Builder()
        .setUri(videoUri)
        .setMediaId(videoId)
        .setMimeType(videoMimeType)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(channelName)
                .setArtworkUri(thumbnailUrl?.let { Uri.parse(it) })
                .build(),
        )
        .setRequestMetadata(
            MediaItem.RequestMetadata.Builder()
                .setMediaUri(videoUri)
                .setExtras(extras)
                .build(),
        )
        .build()
}

val MediaItem.audioUrl: String?
    get() = requestMetadata.extras?.getString(EXTRA_AUDIO_URL)

val MediaItem.audioMimeType: String?
    get() = requestMetadata.extras?.getString(EXTRA_AUDIO_MIME)

val MediaItem.videoHeight: Int?
    get() = requestMetadata.extras?.let { if (it.containsKey(EXTRA_VIDEO_HEIGHT)) it.getInt(EXTRA_VIDEO_HEIGHT) else null }
