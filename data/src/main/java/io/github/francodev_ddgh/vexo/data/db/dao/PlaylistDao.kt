package io.github.francodev_ddgh.vexo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistEntity
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistVideoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun getPlaylists(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_videos WHERE playlistId = :playlistId ORDER BY addedAt DESC")
    fun observeVideos(playlistId: Long): Flow<List<PlaylistVideoEntity>>

    @Query("SELECT * FROM playlist_videos WHERE playlistId = :playlistId ORDER BY addedAt DESC")
    suspend fun getVideos(playlistId: Long): List<PlaylistVideoEntity>

    @Query("SELECT COUNT(*) FROM playlist_videos WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun contains(playlistId: Long, videoId: String): Int

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Upsert
    suspend fun upsertVideo(item: PlaylistVideoEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_videos WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeVideo(playlistId: Long, videoId: String)
}
