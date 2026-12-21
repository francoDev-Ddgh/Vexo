package io.github.francodev_ddgh.vexo.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.extractor.SearchKind
import io.github.francodev_ddgh.vexo.extractor.SearchPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val results: SearchPage = SearchPage(),
    val suggestions: List<String> = emptyList(),
    val filter: SearchKind = SearchKind.ALL,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {
    val incognito = container.incognito.enabled
    val recentSearches = container.libraryRepository.recentSearches
    val searchPaused = container.tracking.searchHistoryPaused

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    private val _state = MutableStateFlow(SearchUiState())
    val state = _state.asStateFlow()

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null
    private var nextPageToken: String? = null
    private var activeQuery: String = ""

    fun onQueryChange(value: String) {
        _query.value = value
        suggestionJob?.cancel()
        if (value.length < 2) {
            _state.update { it.copy(suggestions = emptyList()) }
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(300)
            val suggestions = try {
                container.streamProvider.suggestions(value)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            _state.update { it.copy(suggestions = suggestions.take(8)) }
        }
    }

    fun setFilter(filter: SearchKind) {
        _state.update { it.copy(filter = filter) }
    }

    fun search(query: String = _query.value) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        _query.value = clean
        activeQuery = clean
        searchJob?.cancel()
        nextPageToken = null
        searchJob = viewModelScope.launch {
            _state.update {
                it.copy(loading = true, error = null, suggestions = emptyList())
            }
            try {
                val page = container.streamProvider.search(clean)
                container.libraryRepository.recordSearch(clean)
                nextPageToken = page.nextPageToken
                _state.update {
                    it.copy(
                        results = page,
                        loading = false,
                        hasMore = page.nextPageToken != null,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(loading = false, error = "No se pudo completar la búsqueda.")
                }
            }
        }
    }

    fun loadMore() {
        val token = nextPageToken ?: return
        if (_state.value.loadingMore) return
        val query = activeQuery
        if (query.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(loadingMore = true) }
            try {
                val page = container.streamProvider.search(query, token)
                nextPageToken = page.nextPageToken
                _state.update { current ->
                    val old = current.results
                    current.copy(
                        results = old.copy(
                            videos = old.videos + page.videos,
                            channels = old.channels + page.channels,
                            playlists = old.playlists + page.playlists,
                            nextPageToken = page.nextPageToken,
                        ),
                        loadingMore = false,
                        hasMore = page.nextPageToken != null,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(loadingMore = false) }
            }
        }
    }

    fun useSuggestion(suggestion: String) {
        _query.value = suggestion
        search(suggestion)
    }

    fun removeRecent(query: String) {
        viewModelScope.launch { container.libraryRepository.deleteSearch(query) }
    }

    fun clearRecent() {
        viewModelScope.launch { container.libraryRepository.clearSearches() }
    }
}
