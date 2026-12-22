package io.github.francodev_ddgh.vexo.data

import androidx.room.withTransaction
import io.github.francodev_ddgh.vexo.data.db.VexoDatabase
import io.github.francodev_ddgh.vexo.data.db.entity.DislikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.LikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistEntity
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistVideoEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SavedEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SearchHistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Local library facade. Every write goes through the incognito and pause gates.
 */
class LibraryRepository(
    private val database: VexoDatabase,
    private val incognito: IncognitoState,
    private val tracking: TrackingPolicy,
) {
    private val historyDao = database.historyDao()
    private val reactionDao = database.reactionDao()
    private val subscriptionDao = database.subscriptionDao()
    private val searchDao = database.searchHistoryDao()
    private val savedDao = database.savedDao()
    private val playlistDao = database.playlistDao()

    val history: Flow<List<HistoryEntity>> = historyDao.observeAll()
    val likes: Flow<List<LikeEntity>> = reactionDao.observeLikes()
    val dislikes: Flow<List<DislikeEntity>> = reactionDao.observeDislikes()
    val subscriptions: Flow<List<SubscriptionEntity>> = subscriptionDao.observeAll()
    val recentSearches: Flow<List<SearchHistoryEntity>> = searchDao.observeRecent(20)
    val saved: Flow<List<SavedEntity>> = savedDao.observeAll()
    val playlists: Flow<List<PlaylistEntity>> = playlistDao.observePlaylists()

    suspend fun recordWatch(item: HistoryEntity, now: Long = System.currentTimeMillis()) {
        if (!tracking.canRecord(TrackedList.HISTORY, incognito)) return
        val previous = historyDao.find(item.videoId)
        historyDao.upsert(
            item.copy(
                watchedAt = now,
                playCount = (previous?.playCount ?: 0) + 1,
                lastPositionMs = maxOf(previous?.lastPositionMs ?: 0L, item.lastPositionMs),
            ),
        )
    }

    suspend fun savePlaybackPosition(videoId: String, positionMs: Long) {
        if (!tracking.canRecord(TrackedList.HISTORY, incognito)) return
        val previous = historyDao.find(videoId) ?: return
        historyDao.upsert(previous.copy(lastPositionMs = positionMs, watchedAt = System.currentTimeMillis()))
    }

    suspend fun deleteHistory(videoId: String) = historyDao.deleteById(videoId)

    suspend fun clearHistory() = historyDao.clear()

    suspend fun findLike(videoId: String): LikeEntity? = reactionDao.findLike(videoId)

    suspend fun findDislike(videoId: String): DislikeEntity? = reactionDao.findDislike(videoId)

    /** Returns true when the like is active afterwards, false when removed or blocked. */
    suspend fun toggleLike(item: LikeEntity): Boolean {
        if (incognito.isEnabled) return false
        return database.withTransaction {
            val existing = reactionDao.findLike(item.videoId)
            if (existing != null) {
                reactionDao.deleteLike(item.videoId)
                false
            } else {
                reactionDao.deleteDislike(item.videoId)
                reactionDao.upsertLike(item)
                true
            }
        }
    }

    /** Returns true when the dislike is active afterwards, false when removed or blocked. */
    suspend fun toggleDislike(item: DislikeEntity): Boolean {
        if (incognito.isEnabled) return false
        return database.withTransaction {
            val existing = reactionDao.findDislike(item.videoId)
            if (existing != null) {
                reactionDao.deleteDislike(item.videoId)
                false
            } else {
                reactionDao.deleteLike(item.videoId)
                reactionDao.upsertDislike(item)
                true
            }
        }
    }

    suspend fun clearLikes() = reactionDao.clearLikes()

    suspend fun clearDislikes() = reactionDao.clearDislikes()

    suspend fun findSaved(videoId: String): SavedEntity? = savedDao.find(videoId)

    /** Returns true when the item is saved afterwards, false when removed or blocked. */
    suspend fun toggleSaved(item: SavedEntity): Boolean {
        if (incognito.isEnabled) return false
        return database.withTransaction {
            val existing = savedDao.find(item.videoId)
            if (existing != null) {
                savedDao.deleteById(item.videoId)
                false
            } else {
                savedDao.upsert(item)
                true
            }
        }
    }

    suspend fun clearSaved() = savedDao.clear()

    fun playlistVideos(playlistId: Long): Flow<List<PlaylistVideoEntity>> =
        playlistDao.observeVideos(playlistId)

    suspend fun createPlaylist(name: String, now: Long = System.currentTimeMillis()): Long {
        if (incognito.isEnabled) return 0L
        val clean = name.trim()
        if (clean.isEmpty()) return 0L
        return playlistDao.insertPlaylist(PlaylistEntity(name = clean, createdAt = now))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        if (incognito.isEnabled) return
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addToPlaylist(item: PlaylistVideoEntity): Boolean {
        if (incognito.isEnabled) return false
        playlistDao.upsertVideo(item)
        return true
    }

    suspend fun removeFromPlaylist(playlistId: Long, videoId: String) {
        if (incognito.isEnabled) return
        playlistDao.removeVideo(playlistId, videoId)
    }

    /** Returns true when subscribed afterwards. */
    suspend fun toggleSubscription(item: SubscriptionEntity): Boolean {
        if (incognito.isEnabled) return false
        return database.withTransaction {
            val existing = subscriptionDao.find(item.channelId)
            if (existing != null) {
                subscriptionDao.deleteById(item.channelId)
                false
            } else {
                subscriptionDao.upsert(item)
                true
            }
        }
    }

    suspend fun findSubscription(channelId: String): SubscriptionEntity? =
        subscriptionDao.find(channelId)

    suspend fun markSubscriptionChecked(channelId: String, now: Long = System.currentTimeMillis()) {
        val existing = subscriptionDao.find(channelId) ?: return
        subscriptionDao.upsert(existing.copy(lastCheckedAt = now))
    }

    suspend fun recordSearch(query: String, now: Long = System.currentTimeMillis()) {
        val clean = query.trim()
        if (clean.isEmpty() || !tracking.canRecord(TrackedList.SEARCH_HISTORY, incognito)) return
        searchDao.upsert(SearchHistoryEntity(query = clean, searchedAt = now))
    }

    suspend fun deleteSearch(query: String) = searchDao.delete(query)

    suspend fun clearSearches() = searchDao.clear()
}
