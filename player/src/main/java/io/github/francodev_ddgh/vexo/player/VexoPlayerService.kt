package io.github.francodev_ddgh.vexo.player

import android.content.Intent
import android.content.SharedPreferences
import android.app.PendingIntent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import io.github.francodev_ddgh.vexo.extractor.StreamSelector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground media service. Playback continues with the screen off thanks to the media
 * foreground service and WAKE_MODE_NETWORK. Audio focus and headphone disconnection are handled
 * by ExoPlayer.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class VexoPlayerService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private lateinit var preferences: PlaybackPreferences
    private lateinit var cache: PlaybackCache
    private var preloader: NextStreamPreloader? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var autoplayJob: Job? = null
    private var positionJob: Job? = null

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                PlaybackPreferences.KEY_AUDIO_ONLY -> applyAudioOnly()
                PlaybackPreferences.KEY_PRELOAD -> {
                    if (preferences.preloadNext) {
                        preloadNext()
                    } else {
                        preloader?.close()
                        preloader = null
                    }
                }
            }
        }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (mediaItem == null) return
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
                autoplayJob?.cancel()
            }
            val position = player.currentPosition
            persistHistory {
                PlaybackDependencies.historySink.onWatchStarted(mediaItem, position)
            }
            preloadNext()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) maybeAutoplay()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                player.currentMediaItem?.let { item ->
                    val position = player.currentPosition
                    persistHistory {
                        PlaybackDependencies.historySink.onPositionChanged(item.mediaId, position)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = PlaybackPreferences(this)
        cache = PlaybackCache(this)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(VexoMediaSourceFactory(this, cache.dataSourceFactory))
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                setWakeMode(C.WAKE_MODE_NETWORK)
                addListener(playerListener)
            }

        mediaSession = MediaSession.Builder(this, player)
            .apply {
                packageManager.getLaunchIntentForPackage(packageName)?.let { launchIntent ->
                    setSessionActivity(
                        PendingIntent.getActivity(
                            this@VexoPlayerService,
                            0,
                            launchIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        ),
                    )
                }
            }
            .build()
        preferences.register(preferenceListener)
        applyAudioOnly()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        preferences.unregister(preferenceListener)
        scope.cancel()
        preloader?.close()
        preloader = null
        mediaSession?.release()
        mediaSession = null
        player.release()
        cache.release()
        super.onDestroy()
    }

    private fun applyAudioOnly() {
        val parameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, preferences.audioOnly)
            .build()
        player.trackSelectionParameters = parameters
    }

    private fun preloadNext() {
        if (!preferences.preloadNext) return
        val index = player.currentMediaItemIndex + 1
        if (index >= player.mediaItemCount) {
            preloader?.clear()
            return
        }
        val next = player.getMediaItemAt(index)
        val activePreloader = preloader
            ?: NextStreamPreloader(this, cache.dataSourceFactory).also { preloader = it }
        activePreloader.preload(next)
    }

    private fun maybeAutoplay() {
        if (!preferences.autoplay || autoplayJob?.isActive == true) return
        if (player.currentMediaItemIndex < player.mediaItemCount - 1) return
        val provider = PlaybackDependencies.streamProvider ?: return
        val mediaId = player.currentMediaItem?.mediaId ?: return

        autoplayJob = scope.launch {
            try {
                val current = provider.resolve(mediaId)
                val nextSummary = current.related.firstOrNull { it.id != mediaId } ?: return@launch
                val nextDetails = provider.resolve(nextSummary.id)
                val next = StreamSelector.selectPlayback(
                    details = nextDetails,
                    preferredHeight = preferences.preferredHeight,
                    preferredAudioLanguage = preferences.preferredAudioLanguage,
                ) ?: return@launch
                val alreadyQueued = (0 until player.mediaItemCount).any {
                    player.getMediaItemAt(it).mediaId == next.videoId
                }
                if (!alreadyQueued) {
                    player.addMediaItem(next.toMediaItem())
                    if (player.playbackState == Player.STATE_ENDED) {
                        player.seekToNextMediaItem()
                        player.play()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Autoplay is best-effort; a failed extraction must not interrupt playback.
            }
        }
    }

    private fun startPositionTicker() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                val item = player.currentMediaItem
                if (item != null && player.isPlaying) {
                    try {
                        PlaybackDependencies.historySink.onPositionChanged(
                            item.mediaId,
                            player.currentPosition,
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // A local database failure must not kill playback.
                    }
                }
                delay(POSITION_INTERVAL_MS)
            }
        }
    }

    private fun stopPositionTicker() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun persistHistory(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // History persistence is best-effort and must not stop media playback.
            }
        }
    }

    private companion object {
        const val POSITION_INTERVAL_MS = 10_000L
    }
}
