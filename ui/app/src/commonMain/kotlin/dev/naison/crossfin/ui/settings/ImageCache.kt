package dev.naison.crossfin.ui.settings

import coil3.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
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

/**
 * The disk cache of the app's image loader (Coil). It takes the loader, not a context: the view
 * model that holds it outlives the activity.
 */
class CoilImageCache(private val loader: ImageLoader) : ImageCache {
    private val disk
        get() = loader.diskCache

    override suspend fun used(): Long = withContext(Dispatchers.IO) { disk?.size ?: 0L }

    override suspend fun clear() = withContext(Dispatchers.IO) { disk?.clear() ?: Unit }
}
