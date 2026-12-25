package dev.naison.crossfin.ui.settings

import coil3.ImageLoader
import dev.naison.crossfin.core.AppCoroutines
import kotlinx.coroutines.withContext

/**
 * A megabyte of "Image cache size" and of the space used: 1 000 000 bytes, as the TV's own storage
 * settings count them.
 */
internal const val MEGABYTE = 1_000_000L

/** The pictures kept on this TV: "Clear image cache" (boards SetAdv, SetAdvClear). */
interface ImageCache {
    /** The space used, in bytes. */
    suspend fun used(): Long

    suspend fun clear()
}

/** The disk cache of the app's image loader (Coil), which [loader] gives when the cache is used. */
class CoilImageCache(
    private val loader: () -> ImageLoader,
    private val coroutines: AppCoroutines,
) : ImageCache {
    private val disk
        get() = loader().diskCache

    override suspend fun used(): Long = withContext(coroutines.io) { disk?.size ?: 0L }

    override suspend fun clear() = withContext(coroutines.io) { disk?.clear() ?: Unit }
}
