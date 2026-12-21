package io.github.francodev_ddgh.vexo.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import io.github.francodev_ddgh.vexo.extractor.ResolvedPlayback
import io.github.francodev_ddgh.vexo.player.VexoPlayerService
import io.github.francodev_ddgh.vexo.player.toMediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class QueueEntry(
    val index: Int,
    val mediaId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
)

data class PlayerUiState(
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val artworkUrl: String? = null,
    val positionMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val currentIndex: Int = 0,
    val queue: List<QueueEntry> = emptyList(),
    val error: String? = null,
) {
    val hasMedia: Boolean get() = mediaId != null
}

/**
 * App-side MediaController connection. The actual playback lives in VexoPlayerService and keeps
 * running while the UI navigates or the screen is off.
 */
class PlaybackConnection(context: Context, private val scope: CoroutineScope) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var controller: MediaController? = null
    val mediaController: MediaController? get() = controller
    private var tickerJob: Job? = null
    private val pendingActions = ArrayDeque<(MediaController) -> Unit>()

    private val controllerFuture = MediaController.Builder(
        appContext,
        SessionToken(appContext, ComponentName(appContext, VexoPlayerService::class.java)),
    ).buildAsync()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            updateState(player)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) startTicker() else stopTicker()
            updateState(controller)
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(error = "No se pudo reproducir este contenido.") }
        }
    }

    init {
        controllerFuture.addListener(
            {
                runCatching { controllerFuture.get() }.onSuccess { connected ->
                    controller = connected
                    connected.addListener(listener)
                    updateState(connected)
                    if (connected.isPlaying) startTicker()
                    while (pendingActions.isNotEmpty()) pendingActions.removeFirst().invoke(connected)
                }.onFailure {
                    _state.update { it.copy(error = "No se pudo conectar con el reproductor.") }
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun playNow(
        playback: ResolvedPlayback,
        queue: List<ResolvedPlayback> = emptyList(),
        startPositionMs: Long = 0L,
    ) {
        _state.update { it.copy(error = null) }
        withController { player ->
            val items = (listOf(playback) + queue).map { it.toMediaItem() }
            player.setMediaItems(items, 0, startPositionMs.coerceAtLeast(0L))
            player.prepare()
            player.play()
        }
    }

    fun addToQueue(playback: ResolvedPlayback) = withController { player ->
        if (player.mediaItemCount == 0) {
            player.setMediaItem(playback.toMediaItem())
            player.prepare()
        } else {
            player.addMediaItem(playback.toMediaItem())
        }
    }

    fun playQueueIndex(index: Int) = withController { player ->
        if (index in 0 until player.mediaItemCount) {
            player.seekTo(index, 0L)
            player.play()
        }
    }

    fun removeQueueIndex(index: Int) = withController { player ->
        if (index != player.currentMediaItemIndex && index in 0 until player.mediaItemCount) {
            player.removeMediaItem(index)
        }
    }

    fun togglePlayPause() = withController { player ->
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
        if (player.isPlaying) player.pause() else player.play()
    }

    fun play() = withController { it.play() }
    fun pause() = withController { it.pause() }

    fun seekTo(positionMs: Long) = withController { player ->
        player.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun seekBy(deltaMs: Long) = withController { player ->
        player.seekTo((player.currentPosition + deltaMs).coerceAtLeast(0L))
    }

    fun skipNext() = withController { player ->
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun skipPrevious() = withController { player ->
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0L)
    }

    fun setSpeed(speed: Float) = withController { player ->
        player.setPlaybackSpeed(speed.coerceIn(0.25f, 2f))
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun release() {
        stopTicker()
        controller?.removeListener(listener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
    }

    private fun withController(action: (MediaController) -> Unit) {
        val current = controller
        if (current == null) pendingActions.addLast(action) else action(current)
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                updateState(controller)
                delay(POSITION_TICK_MS)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun updateState(player: Player?) {
        val item: MediaItem? = player?.currentMediaItem
        val duration = player?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        val queue = if (player == null) {
            emptyList()
        } else {
            (0 until player.mediaItemCount).map { index ->
                val queued = player.getMediaItemAt(index)
                QueueEntry(
                    index = index,
                    mediaId = queued.mediaId,
                    title = queued.mediaMetadata.title?.toString().orEmpty(),
                    artist = queued.mediaMetadata.artist?.toString().orEmpty(),
                    artworkUrl = queued.mediaMetadata.artworkUri?.toString(),
                )
            }
        }
        _state.update { previous ->
            previous.copy(
                connected = player != null,
                isPlaying = player?.isPlaying == true,
                isBuffering = player?.playbackState == Player.STATE_BUFFERING,
                mediaId = item?.mediaId,
                title = item?.mediaMetadata?.title?.toString(),
                artist = item?.mediaMetadata?.artist?.toString(),
                artworkUrl = item?.mediaMetadata?.artworkUri?.toString(),
                positionMs = player?.currentPosition?.coerceAtLeast(0L) ?: 0L,
                bufferedMs = player?.bufferedPosition?.coerceAtLeast(0L) ?: 0L,
                durationMs = duration,
                speed = player?.playbackParameters?.speed ?: 1f,
                hasNext = player?.hasNextMediaItem() == true,
                hasPrevious = player?.hasPreviousMediaItem() == true,
                currentIndex = player?.currentMediaItemIndex ?: 0,
                queue = queue,
            )
        }
    }

    private companion object {
        const val POSITION_TICK_MS = 500L
    }
}
