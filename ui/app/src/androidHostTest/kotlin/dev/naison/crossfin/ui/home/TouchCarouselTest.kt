package dev.naison.crossfin.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.ProvideTouch
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.design.touch
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The carousel under a finger, on a tablet of 1280 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET_LANDSCAPE)
class TouchCarouselTest {
    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(HomeUiState(HomeBoardsScreenshotTest.CONTENT))
    private val actions =
        object : HomeActions {
            override fun nextSlide() = move("next", 1)

            override fun previousSlide() = move("previous", -1)

            override fun onCarouselFocus(focused: Boolean) {
                calls += if (focused) "held" else "free"
            }

            override fun play(slide: Slide) {
                calls += "play ${slide.id}"
            }

            private fun move(name: String, step: Int) {
                calls += name
                state = state.copy(slide = (state.slide + step).mod(SLIDES.size))
            }
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aDragPastHalfShowsTheNextSlideAndTheOtherWayThePreviousOne() = home {
        drag(from = 1000, to = 200)
        assertEquals(listOf("held", "next", "free"), calls)
        calls.clear()
        drag(from = 200, to = 1000)
        assertEquals(listOf("held", "previous", "free"), calls)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSlowShortDragComesBack() = home {
        drag(from = 800, to = 500)
        assertEquals(listOf("held", "free"), calls)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aFlingChangesTheSlideHoweverShort() = home {
        drag(from = 800, to = 600, stepMillis = 10)
        assertEquals(listOf("held", "next", "free"), calls)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aDragThatStartsOnPlayDoesNotPlay() = home {
        drag(from = 100, to = 900, y = PLAY_Y)
        assertEquals(listOf("held", "previous", "free"), calls)
        calls.clear()
        val down = touch(MotionEvent.ACTION_DOWN, 100, PLAY_Y)
        touch(MotionEvent.ACTION_UP, 100, PLAY_Y, down)
        idle(500)
        assertEquals(listOf("play ${SLIDES.last().id}"), calls)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSlideThatAFingerBroughtDoesNotCrossfade() {
        // A snapshot of its own, never applied: a global write here would leave Compose waiting,
        // in the next tests, for a notice that this test's main looper took with it.
        val snapshot = Snapshot.takeMutableSnapshot()
        try {
            snapshot.enter(::landThenChange)
        } finally {
            snapshot.dispose()
        }
    }

    private fun landThenChange() {
        val carousel = CarouselMotion(SLIDES[0], CoroutineScope(Dispatchers.Unconfined))
        val layer = carousel.neighbour(SLIDES[1]).image
        carousel.land(SLIDES[1])
        assertEquals("the state is late", 0, carousel.show(SLIDES[0], Motion.Normal))
        assertEquals(0, carousel.show(SLIDES[1], Motion.Normal))
        assertEquals(listOf(layer), carousel.images.toList())
        assertEquals("back by itself: a crossfade", 1, carousel.show(SLIDES[0], Motion.Normal))
    }

    private fun home(test: ActivityScenario<ComponentActivity>.() -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent { ProvideTouch(true) { Board { HomeScreen(state, actions) } } }
            }
            idle(1000)
            // Drawing lays the screen out: before, no touch reaches it.
            val frame = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            scenario.onActivity { it.window.decorView.draw(Canvas(frame)) }
            calls.clear()
            scenario.test()
        }
    }

    private fun ActivityScenario<ComponentActivity>.drag(
        from: Int,
        to: Int,
        y: Int = 200,
        stepMillis: Int = 200,
    ) {
        val down = touch(MotionEvent.ACTION_DOWN, from, y)
        for (i in 1..10) {
            idle(stepMillis)
            touch(MotionEvent.ACTION_MOVE, from + (to - from) * i / 10, y, down)
        }
        touch(MotionEvent.ACTION_UP, to, y, down)
        idle(1000)
    }

    private fun idle(millis: Int) =
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis.toLong()))

    private companion object {
        val SLIDES = HomeBoardsScreenshotTest.CONTENT.slides!!

        /** The middle of the Play button (TbLHome). */
        const val PLAY_Y = 362
    }
}
