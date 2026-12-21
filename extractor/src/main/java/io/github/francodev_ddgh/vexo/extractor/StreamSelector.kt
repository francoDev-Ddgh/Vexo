package io.github.francodev_ddgh.vexo.extractor

/**
 * Picks a moderate stream by default (480p when available) so low-end devices do not start with
 * a 4K video-only track plus a high-bitrate audio track.
 */
object StreamSelector {
    const val DEFAULT_HEIGHT = 480

    fun selectPlayback(
        details: StreamDetails,
        preferredHeight: Int? = null,
        preferredAudioLanguage: String? = null,
    ): ResolvedPlayback? {
        if (details.videoTracks.isEmpty()) return null

        val target = preferredHeight ?: DEFAULT_HEIGHT
        val muxed = chooseVideo(details.videoTracks.filter { it.includesAudio }, target)
        val videoOnly = chooseVideo(details.videoTracks.filterNot { it.includesAudio }, target)
        val audio = chooseAudio(details.audioTracks, preferredAudioLanguage)

        val selected = when {
            muxed == null -> videoOnly
            videoOnly == null || audio == null -> muxed
            else -> {
                val muxedDistance = kotlin.math.abs((muxed.height ?: target) - target)
                val videoOnlyDistance = kotlin.math.abs((videoOnly.height ?: target) - target)
                if (videoOnlyDistance < muxedDistance) videoOnly else muxed
            }
        } ?: details.videoTracks.first()

        val needsSeparateAudio = !selected.includesAudio
        val selectedAudio = if (needsSeparateAudio) audio else null
        if (needsSeparateAudio && selectedAudio == null) {
            val fallback = muxed ?: return null
            return details.toPlayback(fallback, null)
        }

        return details.toPlayback(selected, selectedAudio)
    }

    private fun chooseVideo(tracks: List<VideoTrack>, target: Int): VideoTrack? {
        val withHeight = tracks.filter { it.height != null }
        if (withHeight.isEmpty()) return tracks.maxByOrNull { it.bitrate ?: 0 }
        return withHeight.filter { (it.height ?: 0) <= target }.maxByOrNull { it.height ?: 0 }
            ?: withHeight.minByOrNull { it.height ?: Int.MAX_VALUE }
    }

    private fun chooseAudio(
        tracks: List<AudioTrackOption>,
        language: String?,
    ): AudioTrackOption? {
        if (tracks.isEmpty()) return null
        val matching = if (language.isNullOrBlank()) {
            emptyList()
        } else {
            tracks.filter { it.languageCode.equals(language, ignoreCase = true) }
        }
        return (matching.ifEmpty { tracks }).maxByOrNull { it.bitrate ?: 0 }
    }

    private fun StreamDetails.toPlayback(
        video: VideoTrack,
        audio: AudioTrackOption?,
    ): ResolvedPlayback = ResolvedPlayback(
        videoId = id,
        title = title,
        channelName = channelName,
        thumbnailUrl = thumbnailUrl,
        durationMs = durationMs,
        videoUrl = video.url,
        audioUrl = audio?.url,
        videoMimeType = video.mimeType,
        audioMimeType = audio?.mimeType,
        videoHeight = video.height,
        audioLabel = audio?.label,
    )
}
