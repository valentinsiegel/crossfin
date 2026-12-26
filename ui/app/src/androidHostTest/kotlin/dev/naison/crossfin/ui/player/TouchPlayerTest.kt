package dev.naison.crossfin.ui.player

import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.ProvideTouch
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.touch
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING_POSITION
import java.time.Duration as JavaDuration
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The player by touch (tablet rules): what a tap, a double tap and a finger on the bar call. The
 * screen is 1280 × 800 dp at density 2: positions below are dp of the tablet boards.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET_LANDSCAPE)
class TouchPlayerTest {
    private val calls = mutableListOf<String>()
    private var state by mutableStateOf(PLAYING)

    private var rowsShown = false
    private val actions =
        object : PlayerActions {
            override fun onKey() {
                calls += "key"
            }

            override fun rowsShown(shown: Boolean) {
                rowsShown = shown
            }

            override fun showControls() {
                calls += "show"
            }

            override fun back() {
                calls += "back"
            }

            override fun jumpBack() {
                calls += "jumpBack"
            }

            override fun jumpForward() {
                calls += "jumpForward"
            }

            override fun playPause() {
                calls += "playPause"
            }

            override fun openMenu(menu: PlayerMenu) {
                calls += "open $menu"
            }

            override fun chooseSubtitle(index: Int?) {
                calls += "subtitle $index"
            }

            override fun scrubTo(time: Duration) {
                calls += "scrubTo ${time.inWholeSeconds}"
            }

            override fun chooseChapter(start: Duration) {
                calls += "chapter $start"
            }

            override fun scrubDropped() {
                calls += "dropped"
            }

            override fun setSubtitleDelay(delay: Duration) {
                calls += "delay ${delay.inWholeMilliseconds}"
            }
        }

    @Test(timeout = TEST_TIMEOUT)
    fun halvesLevelsAndBarTimes() {
        assertTrue(isLeftHalf(639f, 1280))
        assertFalse(isLeftHalf(640f, 1280))
        assertEquals("up a quarter of the height", 0.75f, swipedLevel(0.5f, -200f, 800), 0.001f)
        assertEquals("down", 0.25f, swipedLevel(0.5f, 200f, 800), 0.001f)
        assertEquals(1f, swipedLevel(0.9f, -400f, 800), 0f)
        assertEquals(0f, swipedLevel(0.1f, 400f, 800), 0f)
        assertEquals(15.minutes, barTime(250f, 1000, 60.minutes))
        assertEquals(Duration.ZERO, barTime(-20f, 1000, 60.minutes))
        assertEquals(60.minutes, barTime(1200f, 1000, 60.minutes))
        assertEquals(Duration.ZERO, delayAt(500f, 1000))
        assertEquals(DELAY_MAX, delayAt(1000f, 1000))
        assertEquals(-DELAY_MAX, delayAt(-5f, 1000))
        assertEquals("a whole number of steps", 5.seconds, delayAt(750.2f, 1000))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aTapOnThePictureShowsTheControlsOrHidesThemAndAnyTouchCountsAsAKey() = player {
        state = PLAYING.copy(controls = false)
        idle()
        tap(640, 400)
        assertEquals("the touch counts at once, as a key does", "key", calls[0])
        afterDoubleTapTime()
        assertEquals(listOf("key", "show"), calls)
        calls.clear()
        state = PLAYING
        idle()
        tap(640, 400)
        afterDoubleTapTime()
        assertEquals(listOf("key", "back"), calls)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aDoubleTapJumpsBackOnTheLeftHalfAndForwardOnTheRight() = player {
        state = PLAYING.copy(controls = false)
        idle()
        tap(300, 400)
        idle(100.milliseconds)
        tap(300, 400)
        idle(500.milliseconds)
        tap(900, 400)
        idle(100.milliseconds)
        tap(900, 400)
        idle(500.milliseconds)
        assertEquals(listOf("jumpBack", "jumpForward"), others())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun buttonsAndMenuLinesAnswerATapAndATapOutsideTheMenuIsBack() = player {
        tap(192, 752)
        tap(1104, 752)
        idle(500.milliseconds)
        assertEquals(listOf("playPause", "open Subtitles"), others())
        calls.clear()
        state = PLAYING.copy(menu = PlayerMenu.Subtitles, subtitleIndex = 3)
        idle(1.seconds)
        // The title of the panel: nothing. "English": chosen. The picture: Back.
        tap(1000, 450)
        idle(500.milliseconds)
        assertEquals(emptyList<String>(), others())
        tap(1000, 554)
        idle(500.milliseconds)
        assertEquals(listOf("subtitle 2"), others())
        calls.clear()
        tap(300, 300)
        afterDoubleTapTime()
        assertEquals(listOf("back"), others())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aFingerOnTheBarScrubsToItsTimeAndDropsWhenItLeaves() = player {
        // The bar goes from 48 to 1232 dp, 55:45 long: its middle is 27:52.
        val down = touch(MotionEvent.ACTION_DOWN, 640, 699)
        touch(MotionEvent.ACTION_MOVE, 936, 690, down)
        touch(MotionEvent.ACTION_UP, 936, 690, down)
        idle(500.milliseconds)
        assertEquals(listOf("scrubTo 1672", "scrubTo 2508", "dropped"), others())
    }

    /** TbPlayerInfo: the finger scrolls the rows only once the arrow has brought them up. */
    @Test(timeout = TEST_TIMEOUT)
    fun theArrowBringsTheRowsWhichThenFollowTheFinger() = player {
        swipeUp()
        tap(640, 752)
        idle(500.milliseconds)
        assertEquals("the arrow calls nothing", emptyList<String>(), others())
        assertTrue("the controls stay", rowsShown)
        // The name of the second chapter, then a guest, who does nothing.
        tap(300, 270)
        idle(500.milliseconds)
        tap(100, 420)
        idle(500.milliseconds)
        val chapter = "chapter ${PlayerBoardsScreenshotTest.CHAPTERS[11].start}"
        assertEquals(listOf(chapter), others())
        swipeUp()
        tap(300, 270)
        idle(500.milliseconds)
        assertEquals("the chapters have gone up", 1, others().count { it == chapter })
        // Beside the cards.
        calls.clear()
        tap(1200, 500)
        idle(500.milliseconds)
        assertEquals(listOf("back"), others())
    }

    private fun swipeUp() {
        val down = touch(MotionEvent.ACTION_DOWN, 1240, 600)
        for (y in 580 downTo 300 step 20) {
            idle(10.milliseconds)
            touch(MotionEvent.ACTION_MOVE, 1240, y, down)
        }
        idle(300.milliseconds)
        touch(MotionEvent.ACTION_UP, 1240, 300, down)
        idle(500.milliseconds)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aTapOnTheDelaySliderSetsTheDelay() = player {
        state = PlayerBoardsScreenshotTest.DELAY
        idle(1.seconds)
        tap(640, 706)
        idle(500.milliseconds)
        assertEquals(listOf("delay 0"), others())
    }

    private fun others() = calls.filter { it != "key" }

    /**
     * A tap on the picture acts once the time for a second tap has gone. Compose counts that time
     * on another thread, which reads the test's clock: both the clock and the thread need time.
     */
    private fun afterDoubleTapTime() =
        repeat(10) {
            idle(100.milliseconds)
            Thread.sleep(50)
        }

    private var scenario: ActivityScenario<ComponentActivity>? = null

    private fun player(test: () -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            this.scenario = scenario
            scenario.onActivity {
                it.setContent {
                    ProvideTouch(true) {
                        Board {
                            PlayerScreen(
                                state,
                                actions,
                                position = { PLAYING_POSITION },
                                // As the engine's: an Android view over the picture, which would
                                // keep the touches from a layer under it.
                                subtitles = { AndroidView(::View, Modifier.fillMaxSize()) },
                            )
                        }
                    }
                }
            }
            idle(1.seconds)
            test()
        }
    }

    private fun idle(time: Duration = Duration.ZERO) {
        shadowOf(Looper.getMainLooper()).idle()
        if (time > Duration.ZERO) {
            val looper = shadowOf(Looper.getMainLooper())
            looper.idleFor(JavaDuration.ofMillis(time.inWholeMilliseconds))
        }
    }

    private fun tap(x: Int, y: Int) {
        scenario!!.tap(x, y)
        idle()
    }

    private fun touch(action: Int, x: Int, y: Int, down: Long = SystemClock.uptimeMillis()) =
        scenario!!.touch(action, x, y, down)
}
