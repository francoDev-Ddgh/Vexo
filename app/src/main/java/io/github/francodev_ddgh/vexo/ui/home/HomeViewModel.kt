package io.github.francodev_ddgh.vexo.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val feed: List<VideoSummary> = emptyList(),
    val trending: List<VideoSummary> = emptyList(),
    val feedLoading: Boolean = false,
    val trendingLoading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val feedError: String? = null,
    val trendingError: String? = null,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    val incognito = container.incognito.enabled

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    private val pool = ArrayDeque<VideoSummary>()
    private val seenIds = mutableSetOf<String>()
    private var topicIndex = 0
    private var refreshJob: Job? = null
    private var moreJob: Job? = null

    init {
        refresh()
    }

    fun toggleIncognito() {
        container.incognito.setEnabled(!container.incognito.isEnabled)
        refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    refreshing = true,
                    feedLoading = it.feed.isEmpty(),
                    trendingLoading = it.trending.isEmpty(),
                    feedError = null,
                    trendingError = null,
                )
            }

            val trendingResult = attempt { container.streamProvider.trending() }
            val trending = trendingResult ?: _state.value.trending
            val subscriptions = if (container.incognito.isEnabled) {
                emptyList()
            } else {
                attempt { container.libraryRepository.subscriptions.first() }.orEmpty()
            }
            val history = if (container.incognito.isEnabled) {
                emptyList()
            } else {
                attempt { container.libraryRepository.history.first() }.orEmpty()
            }

            val mixed = buildFeed(trending, subscriptions, history).toMutableList()
            if (mixed.size < INITIAL_PAGE) {
                val historyIds = history.map { it.videoId }.toSet()
                for (topic in TOPICS) {
                    if (mixed.size >= INITIAL_PAGE) break
                    attempt { container.streamProvider.search(topic) }
                        ?.videos
                        ?.forEach { video ->
                            if (video.id !in historyIds &&
                                mixed.none { it.id == video.id } &&
                                mixed.size < INITIAL_PAGE
                            ) {
                                mixed += video
                            }
                        }
                }
            }
            seenIds.clear()
            seenIds += history.map { it.videoId }
            seenIds += mixed.map { it.id }
            pool.clear()
            pool.addAll(mixed.drop(INITIAL_PAGE))
            topicIndex = 0

            val effectiveTrending = trending.ifEmpty { mixed }
            _state.update {
                it.copy(
                    feed = mixed.take(INITIAL_PAGE),
                    trending = effectiveTrending,
                    refreshing = false,
                    feedLoading = false,
                    trendingLoading = false,
                    feedError = if (mixed.isEmpty()) "No se pudieron cargar recomendaciones." else null,
                    trendingError = if (effectiveTrending.isEmpty()) "No se pudieron cargar tendencias." else null,
                )
            }
        }
    }

    fun loadMore() {
        if (moreJob?.isActive == true) return
        if (_state.value.feed.isEmpty() || _state.value.loadingMore) return
        moreJob = viewModelScope.launch {
            _state.update { it.copy(loadingMore = true) }
            val next = mutableListOf<VideoSummary>()

            while (next.size < PAGE_SIZE && pool.isNotEmpty()) {
                val video = pool.removeFirst()
                if (seenIds.add(video.id)) next += video
            }

            if (next.size < PAGE_SIZE) {
                val query = TOPICS[topicIndex % TOPICS.size]
                topicIndex++
                val page = attempt { container.streamProvider.search(query) }
                page?.videos?.forEach { video ->
                    if (next.size < PAGE_SIZE && seenIds.add(video.id)) next += video
                }
            }

            _state.update {
                it.copy(feed = it.feed + next, loadingMore = false)
            }
        }
    }

    private suspend fun buildFeed(
        trending: List<VideoSummary>,
        subscriptions: List<io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity>,
        history: List<io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity>,
    ): List<VideoSummary> {
        val subscriptionVideos = mutableListOf<VideoSummary>()
        for (subscription in subscriptions.shuffled().take(3)) {
            subscriptionVideos += attempt {
                container.streamProvider.channel(subscription.channelUrl).videos.take(4)
            }.orEmpty()
        }

        val historyRelated = mutableListOf<VideoSummary>()
        for (entry in history.take(2)) {
            historyRelated += attempt {
                container.streamProvider.resolve(entry.videoId).related.take(6)
            }.orEmpty()
        }

        val historyIds = history.map { it.videoId }.toSet()
        val mixed = interleave(
            listOf(
                trending,
                subscriptionVideos,
                historyRelated,
            ),
        )

        val unique = linkedMapOf<String, VideoSummary>()
        mixed.forEach { video ->
            if (video.id.isNotBlank() && video.id !in historyIds) {
                if (!unique.containsKey(video.id)) unique[video.id] = video
            }
        }
        return unique.values.toList()
    }

    private fun interleave(lists: List<List<VideoSummary>>): List<VideoSummary> {
        val result = mutableListOf<VideoSummary>()
        val maxSize = lists.maxOfOrNull { it.size } ?: 0
        for (index in 0 until maxSize) {
            lists.forEach { list -> list.getOrNull(index)?.let(result::add) }
        }
        return result
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val INITIAL_PAGE = 14
        const val PAGE_SIZE = 10
        val TOPICS = listOf(
            "música",
            "videojuegos",
            "tecnología",
            "noticias",
            "en directo",
            "deportes",
            "ciencia",
            "películas",
        )
    }
}
