package io.github.francodev_ddgh.vexo.image

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Two Coil loaders: the normal one has a bounded disk cache; the private one is memory-only and
 * is used while Incognito is active.
 */
class VexoImageLoaders(context: Context) {
    val normal: ImageLoader = ImageLoader.Builder(context)
        .crossfade(true)
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("vexo_image_cache"))
                .maxSizeBytes(50L * 1024L * 1024L)
                .build()
        }
        .build()

    val private: ImageLoader = ImageLoader.Builder(context)
        .crossfade(true)
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(0.15)
                .build()
        }
        .diskCache(null)
        .build()
}
