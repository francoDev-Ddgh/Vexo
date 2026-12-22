package io.github.francodev_ddgh.vexo.extractor

data class VideoSummary(
    val id: String,
    val title: String,
    val channelName: String,
    val channelId: String?,
    val channelUrl: String?,
    val thumbnailUrl: String?,
    val durationMs: Long?,
    val viewCount: Long? = null,
)

data class ChannelSummary(
    val id: String,
    val name: String,
    val url: String,
    val avatarUrl: String?,
    val description: String? = null,
    val subscriberCount: Long? = null,
)

data class PlaylistSummary(
    val id: String,
    val name: String,
    val url: String,
    val thumbnailUrl: String?,
    val uploaderName: String?,
    val itemCount: Int? = null,
)

data class SearchPage(
    val videos: List<VideoSummary> = emptyList(),
    val channels: List<ChannelSummary> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList(),
    val nextPageToken: String? = null,
)

data class ChannelPage(
    val channel: ChannelSummary,
    val videos: List<VideoSummary> = emptyList(),
    val nextPageToken: String? = null,
)

data class VideoTrack(
    val label: String,
    val url: String,
    val height: Int?,
    val bitrate: Int?,
    val mimeType: String?,
    val includesAudio: Boolean,
)

data class AudioTrackOption(
    val label: String,
    val languageCode: String?,
    val url: String,
    val bitrate: Int?,
    val mimeType: String?,
)

data class StreamDetails(
    val id: String,
    val title: String,
    val channelName: String,
    val channelId: String?,
    val channelUrl: String?,
    val channelAvatarUrl: String?,
    val thumbnailUrl: String?,
    val durationMs: Long,
    val viewCount: Long?,
    val uploadDateText: String?,
    val videoTracks: List<VideoTrack>,
    val audioTracks: List<AudioTrackOption>,
    val related: List<VideoSummary> = emptyList(),
)

data class ResolvedPlayback(
    val videoId: String,
    val title: String,
    val channelName: String,
    val thumbnailUrl: String?,
    val durationMs: Long,
    val videoUrl: String,
    val audioUrl: String?,
    val videoMimeType: String?,
    val audioMimeType: String?,
    val videoHeight: Int?,
    val audioLabel: String?,
)

enum class SearchKind { ALL, VIDEOS, CHANNELS, PLAYLISTS }

/**
 * Vexo-owned boundary around the extractor implementation.
 */
interface StreamProvider {
    suspend fun search(query: String, pageToken: String? = null): SearchPage
    suspend fun trending(): List<VideoSummary>
    suspend fun channel(channelUrl: String, pageToken: String? = null): ChannelPage
    suspend fun resolve(videoIdOrUrl: String): StreamDetails
    suspend fun suggestions(query: String): List<String>
}
