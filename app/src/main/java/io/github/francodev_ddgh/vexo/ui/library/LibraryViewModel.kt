package io.github.francodev_ddgh.vexo.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.francodev_ddgh.vexo.data.TrackedList
import io.github.francodev_ddgh.vexo.data.backup.BackupList
import io.github.francodev_ddgh.vexo.data.backup.ImportResult
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistVideoEntity
import io.github.francodev_ddgh.vexo.di.AppContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

enum class LibrarySection(val label: String, val backupList: BackupList?) {
    HISTORY("Historial", BackupList.HISTORY),
    LIKES("Me gusta", BackupList.LIKES),
    DISLIKES("No me gusta", BackupList.DISLIKES),
    PLAYLISTS("Listas", null),
    SAVED("Guardados", BackupList.SAVED),
}

class LibraryViewModel(private val container: AppContainer) : ViewModel() {
    val history = container.libraryRepository.history
    val likes = container.libraryRepository.likes
    val dislikes = container.libraryRepository.dislikes
    val saved = container.libraryRepository.saved
    val playlists = container.libraryRepository.playlists
    val historyPaused = container.tracking.historyPaused
    val searchPaused = container.tracking.searchHistoryPaused

    fun setHistoryPaused(paused: Boolean) {
        container.tracking.setPaused(TrackedList.HISTORY, paused)
    }

    fun setSearchPaused(paused: Boolean) {
        container.tracking.setPaused(TrackedList.SEARCH_HISTORY, paused)
    }

    fun clear(section: LibrarySection) {
        viewModelScope.launch {
            when (section) {
                LibrarySection.HISTORY -> container.libraryRepository.clearHistory()
                LibrarySection.LIKES -> container.libraryRepository.clearLikes()
                LibrarySection.DISLIKES -> container.libraryRepository.clearDislikes()
                LibrarySection.SAVED -> container.libraryRepository.clearSaved()
                LibrarySection.PLAYLISTS -> Unit
            }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { container.libraryRepository.clearSearches() }
    }

    fun export(list: BackupList, onReady: (String) -> Unit) {
        viewModelScope.launch { onReady(container.backupRepository.export(list)) }
    }

    fun import(text: String, onResult: (ImportResult) -> Unit) {
        viewModelScope.launch { onResult(container.backupRepository.importList(text)) }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { container.libraryRepository.createPlaylist(name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { container.libraryRepository.deletePlaylist(playlistId) }
    }

    fun playlistVideos(playlistId: Long): Flow<List<PlaylistVideoEntity>> =
        container.libraryRepository.playlistVideos(playlistId)

    fun removeFromPlaylist(playlistId: Long, videoId: String) {
        viewModelScope.launch {
            container.libraryRepository.removeFromPlaylist(playlistId, videoId)
        }
    }
}
