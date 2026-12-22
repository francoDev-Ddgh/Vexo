package io.github.francodev_ddgh.vexo.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.francodev_ddgh.vexo.data.db.dao.HistoryDao
import io.github.francodev_ddgh.vexo.data.db.dao.PlaylistDao
import io.github.francodev_ddgh.vexo.data.db.dao.ReactionDao
import io.github.francodev_ddgh.vexo.data.db.dao.SavedDao
import io.github.francodev_ddgh.vexo.data.db.dao.SearchHistoryDao
import io.github.francodev_ddgh.vexo.data.db.dao.SubscriptionDao
import io.github.francodev_ddgh.vexo.data.db.entity.DislikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.HistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.LikeEntity
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistEntity
import io.github.francodev_ddgh.vexo.data.db.entity.PlaylistVideoEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SavedEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SearchHistoryEntity
import io.github.francodev_ddgh.vexo.data.db.entity.SubscriptionEntity

@Database(
    entities = [
        HistoryEntity::class,
        LikeEntity::class,
        DislikeEntity::class,
        SubscriptionEntity::class,
        SearchHistoryEntity::class,
        SavedEntity::class,
        PlaylistEntity::class,
        PlaylistVideoEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class VexoDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun reactionDao(): ReactionDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun savedDao(): SavedDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        const val NAME = "vexo.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved` (" +
                        "`videoId` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`channelName` TEXT NOT NULL, " +
                        "`thumbnailUrl` TEXT, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`savedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`videoId`))",
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlists` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `playlist_videos` (" +
                        "`playlistId` INTEGER NOT NULL, " +
                        "`videoId` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`channelName` TEXT NOT NULL, " +
                        "`thumbnailUrl` TEXT, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`addedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`playlistId`, `videoId`), " +
                        "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_videos_playlistId` " +
                        "ON `playlist_videos` (`playlistId`)",
                )
            }
        }

        fun build(context: Context): VexoDatabase =
            Room.databaseBuilder(context.applicationContext, VexoDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
