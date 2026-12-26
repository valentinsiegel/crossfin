package dev.naison.crossfin.ui.screensaver

import android.os.Looper
import androidx.compose.ui.unit.IntSize
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SaverImage
import dev.naison.crossfin.ui.FILMS
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.SHOWS
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.runQueued
import dev.naison.crossfin.ui.settings.FakeScreensaver
import dev.naison.crossfin.ui.settings.FakeSettings
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Clock corners, the choice of pictures, and the screensaver's timing on the main looper's clock.
 */
@RunWith(RobolectricTestRunner::class)
class ScreensaverTest {
    @Test
    fun theClockGoesClockwiseAndSkipsBottomLeftWhileTheLogoShows() {
        assertEquals(ClockCorner.BottomRight, ClockCorner.TopRight.next(logo = false))
        assertEquals(ClockCorner.BottomLeft, ClockCorner.BottomRight.next(logo = false))
        assertEquals(ClockCorner.TopLeft, ClockCorner.BottomLeft.next(logo = false))
        assertEquals(ClockCorner.TopRight, ClockCorner.TopLeft.next(logo = false))
        assertEquals(ClockCorner.TopLeft, ClockCorner.BottomRight.next(logo = true))
    }

    @Test
    fun onlyPicturesAsLargeAsTheScreenOnePerTitle() {
        val chosen =
            chooseImages(
                listOf(
                    image("a", 1920, 1080),
                    image("a", 3840, 2160, 1),
                    image("b", 3840, 1600),
                ),
                UHD,
            )
        assertEquals(listOf(image("a", 3840, 2160, 1)), chosen)
    }

    @Test
    fun withNoLargePictureEveryPictureIsUsed() {
        val images = listOf(image("a", 1920, 1080), image("b", 1280, 720))
        assertEquals(setOf("a", "b"), chooseImages(images, UHD).map { it.itemId }.toSet())
        assertEquals(2, chooseImages(images, null).size)
    }

    @Test
    fun aPictureOfUnknownSizeIsKeptOnlyWithoutTheRule() {
        val images = listOf(image("a", null, null), image("b", 3840, 2160))
        assertEquals(listOf("b"), chooseImages(images, UHD).map { it.itemId })
        assertEquals(setOf("a", "b"), chooseImages(images, null).map { it.itemId }.toSet())
    }

    @Test
    fun aPictureEvery30SecondsAndTheClockMovesEvery5Minutes() {
        val settings =
            FakeSettings().apply {
                screensaver.value =
                    screensaver.value.copy(logo = true, excludedLibraries = setOf(SHOWS.id))
            }
        val home =
            FakeHome().apply { librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS))) }
        val saver =
            FakeScreensaver(
                Outcome.Success(listOf(image("a", 3840, 2160), image("b", 3840, 2160))),
            )
        val model = ScreensaverModel(home, saver, settings, FakeImages)
        val scope = CoroutineScope(Dispatchers.Main)
        scope.launch { model.run(UHD) }
        runQueued()
        assertEquals(
            "Only the libraries used, up to the age chosen",
            listOf(listOf(FILMS.id) to 12),
            saver.requests,
        )
        val first = model.state.value.slide!!.name
        advance(Duration.ofSeconds(30))
        val second = model.state.value.slide!!.name
        assertEquals(setOf("a", "b"), setOf(first, second))
        advance(Duration.ofSeconds(30))
        assertEquals("A new batch after the last picture", 2, saver.requests.size)
        assertEquals(ClockCorner.TopRight, model.state.value.corner)
        advance(Duration.ofMinutes(4))
        assertEquals(ClockCorner.BottomRight, model.state.value.corner)
        advance(Duration.ofMinutes(5))
        assertEquals(
            "Bottom left is skipped: the logo shows",
            ClockCorner.TopLeft,
            model.state.value.corner,
        )
        scope.cancel()
    }

    @Test
    fun theClockStaysWhenItDoesNotMove() {
        val settings =
            FakeSettings().apply { screensaver.value = screensaver.value.copy(moveClock = false) }
        val home = FakeHome().apply { librariesAnswer.complete(Outcome.Success(listOf(FILMS))) }
        val model = ScreensaverModel(home, FakeScreensaver(), settings, FakeImages)
        val scope = CoroutineScope(Dispatchers.Main)
        scope.launch { model.run(UHD) }
        advance(Duration.ofMinutes(11))
        assertEquals(ClockCorner.TopRight, model.state.value.corner)
        scope.cancel()
    }

    private fun advance(time: Duration) = shadowOf(Looper.getMainLooper()).idleFor(time)

    private fun image(id: String, width: Int?, height: Int?, index: Int = 0) =
        SaverImage(id, id, Image(id, ImageType.Backdrop, "t$index", index), width, height, null)

    private companion object {
        val UHD = IntSize(3840, 2160)
    }
}
