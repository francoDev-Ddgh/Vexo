package io.github.francodev_ddgh.vexo.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.francodev_ddgh.vexo.data.db.entity.DislikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.LikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistVideoEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SavedEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.extractor.AudioTrackOption
import io.github.francodev_ddgh.vexo.extractor.StreamDetails
import io.github.francodev_ddgh.vexo.extractor.StreamSelector
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import io.github.francodev_ddgh.vexo.extractor.VideoTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RelatedMode(val label: String) {
    FOR_YOU("Para ti"),
    TRENDING("Tendencia"),
    CHANNEL("Del canal"),
}

data class PlayerScreenState(
    val videoId: String,
    val loading: Boolean = true,
    val error: String? = null,
    val details: StreamDetails? = null,
    val selectedHeight: Int? = null,
    val selectedLanguage: String? = null,
    val liked: Boolean = false,
    val disliked: Boolean = false,
    val subscribed: Boolean = false,
    val saved: Boolean = false,
    val relatedMode: RelatedMode = RelatedMode.FOR_YOU,
    val related: List<VideoSummary> = emptyList(),
    val relatedLoading: Boolean = false,
    val message: String? = null,
) {
    val videoTracks: List<VideoTrack> get() = details?.videoTracks.orEmpty()
    val audioTracks: List<AudioTrackOption> get() = details?.audioTracks.orEmpty()
}

class PlayerViewModel(
    private val container: AppContainer,
    initialVideoId: String,
) : ViewModel() {
    private val repository = container.libraryRepository
    private val connection = container.playbackConnection
    private val preferences = container.playbackPreferences

    val playlists = repository.playlists

    private var details: StreamDetails? = null
    private var currentVideoId: String = initialVideoId
    private var initialLoadComplete = false

    private val _state = MutableStateFlow(
        PlayerScreenState(
            videoId = initialVideoId,
            selectedHeight = preferences.preferredHeight,
            selectedLanguage = preferences.preferredAudioLanguage,
        ),
    )
    val state = _state.asStateFlow()

    init {
        load(initialVideoId, play = true)
        viewModelScope.launch {
            connection.state
                .map { it.mediaId }
                .distinctUntilChanged()
                .collect { mediaId ->
                    if (initialLoadComplete && mediaId != null && mediaId != currentVideoId) {
                        syncDetails(mediaId)
                    }
                }
        }
    }

    fun load(videoId: String, play: Boolean = true, startPositionMs: Long = 0L) {
        currentVideoId = videoId
        _state.update {
            it.copy(videoId = videoId, loading = true, error = null)
        }
        viewModelScope.launch {
            try {
                val loaded = container.streamProvider.resolve(videoId)
                details = loaded
                val resolved = StreamSelector.selectPlayback(
                    loaded,
                    preferences.preferredHeight,
                    preferences.preferredAudioLanguage,
                ) ?: error("Sin formatos reproducibles")
                val alreadyCurrent = connection.state.value.mediaId == videoId
                if (play && !alreadyCurrent) {
                    connection.playNow(resolved, startPositionMs = startPositionMs)
                }
                val like = repository.findLike(videoId)
                val dislike = repository.findDislike(videoId)
                val saved = repository.findSaved(videoId)
                val subscription = loaded.channelId?.let { repository.findSubscription(it) }
                _state.update {
                    it.copy(
                        loading = false,
                        details = loaded,
                        liked = like != null,
                        disliked = dislike != null,
                        subscribed = subscription != null,
                        saved = saved != null,
                        related = loaded.related.filterNot { video -> video.id == videoId },
                        selectedHeight = preferences.preferredHeight,
                        selectedLanguage = preferences.preferredAudioLanguage,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(loading = false, error = "No se pudo cargar este video.")
                }
            } finally {
                initialLoadComplete = true
            }
        }
    }

    fun selectQuality(height: Int?) {
        preferences.preferredHeight = height
        _state.update { it.copy(selectedHeight = height) }
        restartWithCurrentPosition()
    }

    fun selectAudioLanguage(language: String?) {
        preferences.preferredAudioLanguage = language
        _state.update { it.copy(selectedLanguage = language) }
        restartWithCurrentPosition()
    }

    fun selectSpeed(speed: Float) {
        connection.setSpeed(speed)
    }

    fun toggleLike() {
        val current = details ?: return
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "No disponible en modo incógnito.") }
            return
        }
        viewModelScope.launch {
            val active = repository.toggleLike(
                LikeEntity(
                    videoId = current.id,
                    title = current.title,
                    channelName = current.channelName,
                    thumbnailUrl = current.thumbnailUrl,
                    durationMs = current.durationMs,
                    markedAt = System.currentTimeMillis(),
                ),
            )
            _state.update {
                it.copy(liked = active, disliked = if (active) false else it.disliked)
            }
        }
    }

    fun toggleDislike() {
        val current = details ?: return
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "No disponible en modo incógnito.") }
            return
        }
        viewModelScope.launch {
            val active = repository.toggleDislike(
                DislikeEntity(
                    videoId = current.id,
                    title = current.title,
                    channelName = current.channelName,
                    thumbnailUrl = current.thumbnailUrl,
                    durationMs = current.durationMs,
                    markedAt = System.currentTimeMillis(),
                ),
            )
            _state.update {
                it.copy(disliked = active, liked = if (active) false else it.liked)
            }
        }
    }

    fun toggleSaved() {
        val current = details ?: return
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "No disponible en modo incógnito.") }
            return
        }
        viewModelScope.launch {
            val active = repository.toggleSaved(
                SavedEntity(
                    videoId = current.id,
                    title = current.title,
                    channelName = current.channelName,
                    thumbnailUrl = current.thumbnailUrl,
                    durationMs = current.durationMs,
                    savedAt = System.currentTimeMillis(),
                ),
            )
            _state.update { it.copy(saved = active) }
        }
    }

    fun createPlaylist(name: String) {
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "No disponible en modo incógnito.") }
            return
        }
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            _state.update {
                it.copy(message = if (id > 0) "Lista creada." else "No se pudo crear la lista.")
            }
        }
    }

    fun addToPlaylist(playlistId: Long) {
        val current = details ?: return
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "No disponible en modo incógnito.") }
            return
        }
        viewModelScope.launch {
            val added = repository.addToPlaylist(
                PlaylistVideoEntity(
                    playlistId = playlistId,
                    videoId = current.id,
                    title = current.title,
                    channelName = current.channelName,
                    thumbnailUrl = current.thumbnailUrl,
                    durationMs = current.durationMs,
                    addedAt = System.currentTimeMillis(),
                ),
            )
            _state.update {
                it.copy(message = if (added) "Añadido a la lista." else "No se pudo añadir a la lista.")
            }
        }
    }

    fun toggleSubscription() {        val current = details ?: return
        if (container.incognito.isEnabled) {
            _state.update { it.copy(message = "No disponible en modo incógnito.") }
            return
        }
        val channelId = current.channelId ?: current.channelUrl ?: return
        val channelUrl = current.channelUrl ?: "https://www.youtube.com/channel/$channelId"
        viewModelScope.launch {
            val active = repository.toggleSubscription(
                SubscriptionEntity(
                    channelId = channelId,
                    channelUrl = channelUrl,
                    name = current.channelName,
                    avatarUrl = null,
                    subscribedAt = System.currentTimeMillis(),
                ),
            )
            _state.update { it.copy(subscribed = active) }
        }
    }

    fun loadRelated(mode: RelatedMode) {
        _state.update { it.copy(relatedMode = mode, relatedLoading = mode != RelatedMode.FOR_YOU) }
        val current = details
        if (current == null) {
            _state.update { it.copy(relatedLoading = false) }
            return
        }
        if (mode == RelatedMode.FOR_YOU) {
            _state.update {
                it.copy(related = current.related.filterNot { video -> video.id == currentVideoId })
            }
            return
        }
        viewModelScope.launch {
            val related = try {
                when (mode) {
                    RelatedMode.TRENDING -> container.streamProvider.trending()
                    RelatedMode.CHANNEL -> current.channelUrl
                        ?.let { container.streamProvider.channel(it).videos }
                        .orEmpty()

                    RelatedMode.FOR_YOU -> current.related
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            _state.update {
                it.copy(
                    related = related.filterNot { video -> video.id == currentVideoId },
                    relatedLoading = false,
                )
            }
        }
    }

    fun enqueue(video: VideoSummary) {
        viewModelScope.launch {
            try {
                val loaded = container.streamProvider.resolve(video.id)
                val resolved = StreamSelector.selectPlayback(
                    loaded,
                    preferences.preferredHeight,
                    preferences.preferredAudioLanguage,
                ) ?: return@launch
                connection.addToQueue(resolved)
                _state.update { it.copy(message = "Añadido a la cola.") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(message = "No se pudo añadir a la cola.") }
            }
        }
    }

    fun clearMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun restartWithCurrentPosition() {
        val current = details ?: return
        val position = connection.state.value.positionMs
        viewModelScope.launch {
            try {
                val resolved = StreamSelector.selectPlayback(
                    current,
                    preferences.preferredHeight,
                    preferences.preferredAudioLanguage,
                ) ?: return@launch
                connection.playNow(resolved, startPositionMs = position)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(message = "No se pudo cambiar la calidad o el idioma.") }
            }
        }
    }

    private suspend fun syncDetails(mediaId: String) {
        currentVideoId = mediaId
        try {
            val loaded = container.streamProvider.resolve(mediaId)
            details = loaded
            val like = repository.findLike(mediaId)
            val dislike = repository.findDislike(mediaId)
            val saved = repository.findSaved(mediaId)
            val subscription = loaded.channelId?.let { repository.findSubscription(it) }
            _state.update {
                it.copy(
                    videoId = mediaId,
                    loading = false,
                    error = null,
                    details = loaded,
                    liked = like != null,
                    disliked = dislike != null,
                    subscribed = subscription != null,
                    saved = saved != null,
                    related = loaded.related.filterNot { video -> video.id == mediaId },
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Autoplay can move to the next item while the details request is in flight.
        }
    }
}
