package io.github.francodev_ddgh.vexo.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.francodev_ddgh.vexo.data.TrackedList
import io.github.francodev_ddgh.vexo.data.backup.BackupList
import io.github.francodev_ddgh.vexo.data.backup.ImportResult
import io.github.francodev_ddgh.vexo.di.AppContainer
import kotlinx.coroutines.launch

enum class LibraryTab(val label: String, val backupList: BackupList) {
    HISTORY("Historial", BackupList.HISTORY),
    LIKES("Likes", BackupList.LIKES),
    DISLIKES("Dislikes", BackupList.DISLIKES),
}

class LibraryViewModel(private val container: AppContainer) : ViewModel() {
    val history = container.libraryRepository.history
    val likes = container.libraryRepository.likes
    val dislikes = container.libraryRepository.dislikes
    val historyPaused = container.tracking.historyPaused
    val searchPaused = container.tracking.searchHistoryPaused

    fun setHistoryPaused(paused: Boolean) {
        container.tracking.setPaused(TrackedList.HISTORY, paused)
    }

    fun setSearchPaused(paused: Boolean) {
        container.tracking.setPaused(TrackedList.SEARCH_HISTORY, paused)
    }

    fun clear(tab: LibraryTab) {
        viewModelScope.launch {
            when (tab) {
                LibraryTab.HISTORY -> container.libraryRepository.clearHistory()
                LibraryTab.LIKES -> container.libraryRepository.clearLikes()
                LibraryTab.DISLIKES -> container.libraryRepository.clearDislikes()
            }
        }
    }

    fun deleteHistory(videoId: String) {
        viewModelScope.launch { container.libraryRepository.deleteHistory(videoId) }
    }

    fun export(tab: LibraryTab, onReady: (String) -> Unit) {
        viewModelScope.launch {
            onReady(container.backupRepository.export(tab.backupList))
        }
    }

    fun importList(text: String, onResult: (ImportResult) -> Unit) {
        viewModelScope.launch {
            onResult(container.backupRepository.importList(text))
        }
    }
}
