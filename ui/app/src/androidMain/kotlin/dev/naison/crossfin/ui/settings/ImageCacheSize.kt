package dev.naison.crossfin.ui.settings

import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.FileSystem

/**
 * Makes the app's image loader (Coil) keep up to "Image cache size" of pictures on disk, in the folder of Coil's
 * default cache. Call it before the first picture. Coil's disk cache has a fixed size, and two caches on one folder
 * corrupt it: a new size applies at the next start of the app.
 */
fun useImageCacheSize(settings: SettingsRepository) = SingletonImageLoader.setSafe { context ->
    ImageLoader.Builder(context)
        .diskCache {
            // Built at the first use of the disk cache, which Coil makes off the main thread.
            val megabytes = runBlocking { settings.advanced.first().imageCacheMegabytes }
            DiskCache.Builder()
                .directory(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "coil3_disk_cache")
                .maxSizeBytes(megabytes * 1024L * 1024L)
                .build()
        }
        .build()
}
