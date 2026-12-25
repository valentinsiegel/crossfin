package dev.naison.crossfin.ui.settings

import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okio.FileSystem

/**
 * Makes the app's image loader (Coil) keep up to "Image cache size" of pictures on disk, in the
 * folder of Coil's default cache. Call it when the app starts: the loader is set once the setting
 * is read from this device, which comes before the first picture, as a picture's address needs an
 * answer of the server. Coil's disk cache has a fixed size, and two caches on one folder corrupt
 * it: a new size applies at the next start of the app.
 */
internal fun useImageCacheSize(settings: SettingsRepository, coroutines: AppCoroutines) =
    coroutines.scope.launch {
        val megabytes = settings.advanced.first().imageCacheMegabytes
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .diskCache {
                    DiskCache.Builder()
                        .directory(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "coil3_disk_cache")
                        .maxSizeBytes(megabytes * MEGABYTE)
                        .build()
                }
                .build()
        }
    }
