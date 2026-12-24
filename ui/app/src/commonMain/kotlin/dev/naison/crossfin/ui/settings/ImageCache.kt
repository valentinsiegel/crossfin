package dev.naison.crossfin.ui.settings

import coil3.PlatformContext
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** The pictures kept on this TV: "Clear image cache" (boards SetAdv, SetAdvClear). */
interface ImageCache {
    /** The space used, in bytes. */
    suspend fun used(): Long

    suspend fun clear()
}

/** The disk cache of the app's image loader (Coil). */
class CoilImageCache(private val context: PlatformContext) : ImageCache {
    private val disk
        get() = SingletonImageLoader.get(context).diskCache

    override suspend fun used(): Long = withContext(Dispatchers.IO) { disk?.size ?: 0L }

    override suspend fun clear() = withContext(Dispatchers.IO) { disk?.clear() ?: Unit }
}
