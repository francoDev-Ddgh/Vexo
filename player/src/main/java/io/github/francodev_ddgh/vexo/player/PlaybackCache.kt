package io.github.francodev_ddgh.vexo.player

import android.content.Context
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Small shared media cache. The main player and the next-stream preloader use the same cache so
 * preloaded bytes can be reused instead of downloaded twice.
 *
 * The cache is created lazily and is completely bypassed while Incognito is active.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackCache(context: Context) {
    private val appContext = context.applicationContext
    private var cacheInitialized = false

    private val databaseProvider by lazy { StandaloneDatabaseProvider(appContext) }

    private val simpleCache: SimpleCache by lazy {
        cacheInitialized = true
        SimpleCache(
            File(appContext.cacheDir, CACHE_DIR),
            LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
            databaseProvider,
        )
    }

    private val upstreamDataSourceFactory =
        DefaultHttpDataSource.Factory().setUserAgent(USER_AGENT)

    private val cacheDataSourceFactory: CacheDataSource.Factory by lazy {
        CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstreamDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * Incognito bypasses the disk cache completely (both reads and writes); it only uses the
     * network source. The image loader has the same policy.
     */
    val dataSourceFactory: DataSource.Factory = DataSource.Factory {
        if (PlaybackDependencies.isIncognito()) {
            upstreamDataSourceFactory.createDataSource()
        } else {
            cacheDataSourceFactory.createDataSource()
        }
    }

    fun release() {
        if (cacheInitialized) {
            simpleCache.release()
            databaseProvider.close()
        }
    }

    private companion object {
        const val CACHE_DIR = "vexo_media_cache"
        const val MAX_CACHE_BYTES = 128L * 1024L * 1024L
        const val USER_AGENT = "Vexo/1.0 (Android)"
    }
}
