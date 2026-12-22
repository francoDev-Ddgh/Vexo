package io.github.francodev_ddgh.vexo.extractor

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.util.Locale

/**
 * NewPipe Extractor implementation of [StreamProvider], targeting v0.27.2.
 *
 * Vexo uses NewPipe only as an extraction library. All playback, UI, storage and download policy
 * belongs to Vexo.
 */
class NewPipeStreamProvider(
    downloader: VexoDownloader,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StreamProvider {

    private val service get() = ServiceList.YouTube

    init {
        synchronized(INIT_LOCK) {
            if (!initialized) {
                NewPipe.init(downloader, Localization.fromLocale(Locale.getDefault()))
                initialized = true
            }
        }
    }

    override suspend fun search(query: String, pageToken: String?): SearchPage {
        val extractor = service.getSearchExtractor(query)
        val page = withContext(ioDispatcher) {
            extractor.fetchPage()
            if (pageToken.isNullOrBlank()) {
                extractor.initialPage
            } else {
                extractor.getPage(pageToken.toPage())
            }
        }
        return page.toSearchPage()
    }

    override suspend fun trending(): List<VideoSummary> = withContext(ioDispatcher) {
        val combined = linkedMapOf<String, VideoSummary>()
        val kioskIds = try {
            service.kioskList.availableKiosks.toList()
        } catch (_: Exception) {
            emptyList()
        }
        val orderedKiosks = kioskIds.sortedBy { id ->
            when {
                id.equals("Trending", ignoreCase = true) -> 0
                id.contains("music", ignoreCase = true) -> 1
                id.contains("gaming", ignoreCase = true) -> 2
                id.contains("live", ignoreCase = true) -> 3
                id.contains("movies", ignoreCase = true) -> 4
                else -> 5
            }
        }
        for (kioskId in orderedKiosks) {
            if (combined.size >= TRENDING_TARGET) break
            try {
                val kiosk = service.kioskList.getExtractorById(kioskId, null)
                kiosk.fetchPage()
                kiosk.initialPage.items
                    .filterIsInstance<StreamInfoItem>()
                    .map { it.toSummary() }
                    .forEach { video -> if (video.id.isNotBlank()) combined.putIfAbsent(video.id, video) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Some kiosks can be unavailable or region-blocked; try the next one.
            }
        }
        if (combined.isEmpty()) search("tendencias").videos else combined.values.toList()
    }

    override suspend fun channel(channelUrl: String, pageToken: String?): ChannelPage {
        val channelExtractor = service.getChannelExtractor(channelUrl)
        withContext(ioDispatcher) { channelExtractor.fetchPage() }

        val channel = ChannelSummary(
            id = channelIdFromUrl(channelExtractor.url).ifBlank { channelExtractor.id },
            name = channelExtractor.name,
            url = channelExtractor.url,
            avatarUrl = channelExtractor.avatars.bestUrl(),
            description = channelExtractor.description,
            subscriberCount = channelExtractor.subscriberCount.takeIf { it >= 0 },
        )

        val videosTab = runCatching {
            channelExtractor.tabs.firstOrNull { tab ->
                tab.contentFilters.any { it.equals("videos", ignoreCase = true) }
            } ?: channelExtractor.tabs.firstOrNull()
        }.getOrNull()

        val page = if (videosTab == null) {
            null
        } else {
            withContext(ioDispatcher) {
                val tabExtractor = service.getChannelTabExtractor(videosTab)
                tabExtractor.fetchPage()
                if (pageToken.isNullOrBlank()) {
                    tabExtractor.initialPage
                } else {
                    tabExtractor.getPage(pageToken.toPage())
                }
            }
        }

        return ChannelPage(
            channel = channel,
            videos = page?.items
                ?.filterIsInstance<StreamInfoItem>()
                ?.map { it.toSummary() }
                .orEmpty(),
            nextPageToken = page?.nextPage?.toToken(),
        )
    }

    override suspend fun resolve(videoIdOrUrl: String): StreamDetails {
        val url = if (videoIdOrUrl.startsWith("http")) {
            videoIdOrUrl
        } else {
            "https://www.youtube.com/watch?v=$videoIdOrUrl"
        }
        val info = withContext(ioDispatcher) { StreamInfo.getInfo(service, url) }

        val videoTracks = (
            info.videoStreams.mapNotNull { it.toTrack(includesAudio = true) } +
                info.videoOnlyStreams.mapNotNull { it.toTrack(includesAudio = false) }
            ).distinctBy { it.url }

        val audioTracks = info.audioStreams.mapNotNull { stream ->
            if (!stream.isUrl) return@mapNotNull null
            AudioTrackOption(
                label = stream.audioTrackName ?: stream.format?.name ?: "Audio",
                languageCode = stream.audioLocale?.language,
                url = stream.content,
                bitrate = stream.averageBitrate.takeIf { it > 0 },
                mimeType = stream.format?.mimeType,
            )
        }

        val related = info.relatedItems.mapNotNull { item ->
            (item as? StreamInfoItem)?.toSummary()
        }

        return StreamDetails(
            id = info.id,
            title = info.name,
            channelName = info.uploaderName,
            channelId = info.uploaderUrl?.let { channelIdFromUrl(it).takeIf { id -> id.isNotBlank() } },
            channelUrl = info.uploaderUrl?.takeIf { it.isNotBlank() },
            channelAvatarUrl = info.uploaderAvatars.bestUrl(),
            thumbnailUrl = info.thumbnails.bestUrl(),
            durationMs = info.duration.coerceAtLeast(0L) * 1000L,
            viewCount = info.viewCount.takeIf { it >= 0 },
            uploadDateText = info.textualUploadDate?.takeIf { it.isNotBlank() },
            videoTracks = videoTracks,
            audioTracks = audioTracks,
            related = related,
        )
    }

    override suspend fun suggestions(query: String): List<String> = withContext(ioDispatcher) {
        try {
            service.suggestionExtractor.suggestionList(query)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun InfoItemsPage<InfoItem>.toSearchPage(): SearchPage = SearchPage(
        videos = items.filterIsInstance<StreamInfoItem>().map { it.toSummary() },
        channels = items.filterIsInstance<ChannelInfoItem>().map { item ->
            ChannelSummary(
                id = channelIdFromUrl(item.url),
                name = item.name,
                url = item.url,
                avatarUrl = item.thumbnails.bestUrl(),
                description = item.description,
                subscriberCount = item.subscriberCount.takeIf { it >= 0 },
            )
        },
        playlists = items.filterIsInstance<PlaylistInfoItem>().map { item ->
            PlaylistSummary(
                id = item.url.substringAfterLast('/'),
                name = item.name,
                url = item.url,
                thumbnailUrl = item.thumbnails.bestUrl(),
                uploaderName = item.uploaderName,
                itemCount = item.streamCount.toInt(),
            )
        },
        nextPageToken = nextPage?.toToken(),
    )

    private fun StreamInfoItem.toSummary(): VideoSummary = VideoSummary(
        id = videoIdFromUrl(url),
        title = name,
        channelName = uploaderName.orEmpty(),
        channelId = uploaderUrl?.let { channelIdFromUrl(it).takeIf { id -> id.isNotBlank() } },
        channelUrl = uploaderUrl?.takeIf { it.isNotBlank() },
        thumbnailUrl = thumbnails.bestUrl(),
        durationMs = duration.takeIf { it > 0 }?.times(1000L),
        viewCount = viewCount.takeIf { it >= 0 },
    )

    private fun VideoStream.toTrack(includesAudio: Boolean): VideoTrack? {
        if (!isUrl) return null
        val parsedHeight = parseHeight(resolution)
        val effectiveHeight = parsedHeight ?: height.takeIf { it > 0 }
        return VideoTrack(
            label = resolution.orEmpty().ifBlank { effectiveHeight?.let { "${it}p" } ?: "Video" },
            url = content,
            height = effectiveHeight,
            bitrate = bitrate.takeIf { it > 0 },
            mimeType = format?.mimeType,
            includesAudio = includesAudio && !isVideoOnly,
        )
    }

    private fun List<Image>.bestUrl(): String? =
        maxByOrNull { it.height }?.url ?: firstOrNull()?.url

    private fun parseHeight(resolution: String?): Int? =
        resolution?.let { Regex("(\\d{3,4})").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }

    private fun videoIdFromUrl(url: String): String {
        val uri = Uri.parse(url)
        return uri.getQueryParameter("v")
            ?: uri.pathSegments.lastOrNull().orEmpty()
    }

    private fun channelIdFromUrl(url: String): String {
        val segments = Uri.parse(url).pathSegments
        val channelIndex = segments.indexOf("channel")
        if (channelIndex >= 0 && channelIndex + 1 < segments.size) return segments[channelIndex + 1]
        return segments.lastOrNull().orEmpty()
    }

    /** Opaque token so NewPipe's Page never leaks through Vexo's own boundary. */
    private fun Page.toToken(): String {
        val bytes = ByteArrayOutputStream().use { output ->
            ObjectOutputStream(output).use { it.writeObject(this) }
            output.toByteArray()
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE)
    }

    private fun String.toPage(): Page {
        val bytes = Base64.decode(this, Base64.NO_WRAP or Base64.URL_SAFE)
        return ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() as Page }
    }

    private companion object {
        const val TRENDING_TARGET = 60
        val INIT_LOCK = Any()

        @Volatile
        var initialized = false
    }
}
