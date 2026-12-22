package io.github.francodev_ddgh.vexo.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.francodev_ddgh.vexo.data.db.entity.SavedEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedDao {
    @Query("SELECT * FROM saved ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<SavedEntity>>

    @Query("SELECT * FROM saved ORDER BY savedAt DESC")
    suspend fun getAll(): List<SavedEntity>

    @Query("SELECT * FROM saved WHERE videoId = :videoId LIMIT 1")
    suspend fun find(videoId: String): SavedEntity?

    @Upsert
    suspend fun upsert(item: SavedEntity)

    @Query("DELETE FROM saved WHERE videoId = :videoId")
    suspend fun deleteById(videoId: String)

    @Query("DELETE FROM saved")
    suspend fun clear()
}
