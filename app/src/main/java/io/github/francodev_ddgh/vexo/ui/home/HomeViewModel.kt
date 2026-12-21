package io.github.francodev_ddgh.vexo.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.francodev_ddgh.vexo.di.AppContainer
import io.github.francodev_ddgh.vexo.extractor.VideoSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val trending: List<VideoSummary> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    val incognito = container.incognito.enabled
    val subscriptions = container.libraryRepository.subscriptions
    val history = container.libraryRepository.history

    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()

    init {
        refreshTrending()
    }

    fun toggleIncognito() {
        container.incognito.setEnabled(!container.incognito.isEnabled)
    }

    fun refreshTrending() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val trending = container.streamProvider.trending()
                _state.update { it.copy(trending = trending, loading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = "No se pudieron cargar las tendencias.",
                    )
                }
            }
        }
    }
}
