package io.github.francodev_ddgh.vexo.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import io.github.francodev_ddgh.vexo.data.db.dao.HistoryDao
import io.github.francodev_ddgh.vexo.data.db.dao.ReactionDao
import io.github.francodev_ddgh.vexo.data.db.dao.SearchHistoryDao
import io.github.francodev_ddgh.vexo.data.db.dao.SubscriptionDao
import io.github.francodev_ddgh.vexo.data.db.entity.DislikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.LikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SearchHistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity

@Database(
    entities = [
        HistoryEntity::class,
        LikeEntity::class,
        DislikeEntity::class,
        SubscriptionEntity::class,
        SearchHistoryEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class VexoDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun reactionDao(): ReactionDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        const val NAME = "vexo.db"

        fun build(context: Context): VexoDatabase =
            Room.databaseBuilder(context.applicationContext, VexoDatabase::class.java, NAME)
                .build()
    }
}
