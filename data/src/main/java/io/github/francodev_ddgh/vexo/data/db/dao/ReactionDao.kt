package io.github.francodev_ddgh.vexo.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.francodev_ddgh.vexo.data.db.entity.DislikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.LikeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReactionDao {
    @Query("SELECT * FROM likes ORDER BY markedAt DESC")
    fun observeLikes(): Flow<List<LikeEntity>>

    @Query("SELECT * FROM dislikes ORDER BY markedAt DESC")
    fun observeDislikes(): Flow<List<DislikeEntity>>

    @Query("SELECT * FROM likes ORDER BY markedAt DESC")
    suspend fun getAllLikes(): List<LikeEntity>

    @Query("SELECT * FROM dislikes ORDER BY markedAt DESC")
    suspend fun getAllDislikes(): List<DislikeEntity>

    @Query("SELECT * FROM likes WHERE videoId = :videoId LIMIT 1")
    suspend fun findLike(videoId: String): LikeEntity?

    @Query("SELECT * FROM dislikes WHERE videoId = :videoId LIMIT 1")
    suspend fun findDislike(videoId: String): DislikeEntity?

    @Upsert
    suspend fun upsertLike(item: LikeEntity)

    @Upsert
    suspend fun upsertDislike(item: DislikeEntity)

    @Query("DELETE FROM likes WHERE videoId = :videoId")
    suspend fun deleteLike(videoId: String)

    @Query("DELETE FROM dislikes WHERE videoId = :videoId")
    suspend fun deleteDislike(videoId: String)

    @Query("DELETE FROM likes")
    suspend fun clearLikes()

    @Query("DELETE FROM dislikes")
    suspend fun clearDislikes()
}
