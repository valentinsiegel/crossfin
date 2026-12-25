package dev.naison.crossfin.ui.settings

import androidx.test.core.app.ApplicationProvider
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import dev.naison.crossfin.core.AdvancedSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Image cache size" (SetAdvCache) is the size of Coil's disk cache. */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
class ImageCacheSizeTest {
    @After fun reset() = SingletonImageLoader.reset()

    @Test
    fun theDiskCacheHasTheSizeOfTheSetting() {
        SingletonImageLoader.reset()
        val settings =
            FakeSettings().apply { advanced.value = AdvancedSettings(imageCacheMegabytes = 100) }
        useImageCacheSize(settings)
        val cache = SingletonImageLoader.get(ApplicationProvider.getApplicationContext()).diskCache
        // In megabytes of 1 000 000 bytes, as "… MB used" counts them.
        assertEquals(100_000_000L, cache?.maxSize)
    }
}
