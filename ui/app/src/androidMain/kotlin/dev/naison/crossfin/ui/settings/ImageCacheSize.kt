package dev.naison.crossfin.ui.settings

import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import okio.FileSystem

/**
 * Makes the app's image loader (Coil) keep up to "Image cache size" of pictures on disk, in the
 * folder of Coil's default cache. Call it when the app starts, before the first picture: it starts
 * reading the setting. Coil's disk cache has a fixed size, and two caches on one folder corrupt it:
 * a new size applies at the next start of the app.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun useImageCacheSize(settings: SettingsRepository, coroutines: AppCoroutines) {
    val megabytes =
        coroutines.scope.async(coroutines.io) { settings.advanced.first().imageCacheMegabytes }
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .diskCache {
                // Built at the first use of the disk cache, for a picture of the server. The
                // setting is read by then: the server's address is kept in the same file, and a
                // request to the server comes between its reading and the picture. If it is
                // not, this start of the app uses the default size.
                val size =
                    if (megabytes.isCompleted) megabytes.getCompleted()
                    else AdvancedSettings().imageCacheMegabytes
                DiskCache.Builder()
                    .directory(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "coil3_disk_cache")
                    .maxSizeBytes(size * MEGABYTE)
                    .build()
            }
            .build()
    }
}
