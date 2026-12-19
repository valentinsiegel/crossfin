package dev.naison.crossfin.ui.player

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Keys in the player (NavKeys, NavWin), with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class PlayerFocusTest {
    private val clicks = mutableListOf<String>()

    private val actions = object : PlayerActions {
        var state by mutableStateOf(PLAYING.copy(controls = false))

        override fun showControls() {
            clicks += "controls"
            state = state.copy(controls = true)
        }

        override fun back() {
            state = state.copy(controls = false, menu = null)
        }

        override fun playPause() {
            clicks += "playPause"
        }

        override fun jumpBack() {
            clicks += "jumpBack"
        }

        override fun jumpForward() {
            clicks += "jumpForward"
        }

        override fun next() {
            clicks += "next"
        }

        override fun scrub(forward: Boolean, repeat: Boolean) {
            clicks += "scrub ${if (forward) "+" else "-"}${if (repeat) " held" else ""}"
        }

        override fun scrubReleased() {
            clicks += "released"
        }

        override fun chooseChapter(start: kotlin.time.Duration) {
            clicks += "chapter $start"
        }

        override fun skip() {
            clicks += "skip"
        }

        override fun playNow() {
            clicks += "playNow"
        }

        override fun dismissUpNext() {
            clicks += "dismiss"
        }

        override fun chooseSpeed(speed: Float) {
            clicks += "speed $speed"
        }

        override fun setSubtitleDelay(delay: kotlin.time.Duration) {
            clicks += "delay $delay"
            state = state.copy(subtitleDelay = delay)
        }

        override fun openMenu(menu: PlayerMenu) {
            if (menu == PlayerMenu.Options) clicks += "options"
            state = state.copy(menu = menu)
        }

        override fun chooseAudio(index: Int) {
            clicks += "audio $index"
            state = state.copy(controls = false, menu = null)
        }

        override fun chooseSubtitle(index: Int?) {
            clicks += "subtitle $index"
            state = state.copy(controls = false, menu = null)
        }
    }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun withNothingOnScreenAnArrowOnlyOpensTheControlsOnPlayPause() = player {
        show(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "playPause"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okAlsoOpensTheControlsAndTheRowGoesLeftAndRight() = player {
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 4)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "jumpBack", "next", "options"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun anUnavailableButtonIsSkipped() = player(PLAYING.copy(controls = false, previous = null)) {
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_LEFT, times = 2)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "jumpBack"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theAudioMenuOpensOnTheSelectedTrackAndOkApplies() = player(
        PLAYING.copy(controls = false, audio = PLAYING.audio + TrackOption(2, "Commentary", "English", "Dolby Digital Stereo")),
    ) {
        show(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "audio 1"), clicks)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "audio 1", "controls", "audio 2"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theFocusStaysInTheSubtitlesMenuAndSkipsTheDimmedDelay() = player(PLAYING.copy(controls = false, subtitleIndex = null)) {
        show(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 4)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP, times = 2)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_DOWN, times = 5)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "subtitle 3"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheButtonsGoesToTheBarWhereLeftAndRightScrub() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        hold(KeyEvent.KEYCODE_DPAD_LEFT, repeats = 2)
        assertEquals(listOf("controls", "scrub +", "released", "scrub -", "scrub - held", "scrub - held", "released"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldArrowWithNothingOnScreenOnlyOpensTheControls() = player {
        hold(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 3)
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "playPause"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheButtonsGoesToThePlayingChapterAndOkJumps() = player(PLAYING.copy(controls = false, chapters = PlayerBoardsScreenshotTest.CHAPTERS)) {
        show(KeyEvent.KEYCODE_DPAD_UP)
        show(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("controls", clicks.first())
        assertEquals("chapter ${PlayerBoardsScreenshotTest.CHAPTERS[11].start}", clicks.last())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okOnTheSkipButtonSkipsAndAnArrowOpensTheControls() = player(PLAYING.copy(controls = false, skip = SkipButton(dev.naison.crossfin.core.SegmentKind.Intro, 0f))) {
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        show(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(listOf("skip", "controls"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun leftAndRightMoveBetweenPlayNowAndDismiss() = player(PLAYING.copy(controls = false, upNext = PlayerBoardsScreenshotTest.UP_NEXT)) {
        draw()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        show(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(listOf("dismiss", "playNow", "controls"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theGearOpensItsMenuWhoseSpeedLineOpensTheSpeeds() = player(PLAYING.copy(controls = true)) {
        draw()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 5)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("options", "speed 1.25"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theDelaySliderMovesBy250MillisecondsAndResetGoesBackToZero() = player(PLAYING.copy(controls = true, menu = PlayerMenu.SubtitleDelay)) {
        draw()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        draw()
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("delay 250ms", "delay 500ms", "delay 750ms", "delay 500ms", "delay 0s"), clicks)
    }

    /** A key that changes what is on screen: Robolectric lays it out when something draws. */
    private fun Remote.show(code: Int) {
        press(code)
        draw()
    }

    private fun player(state: PlayerUiState = PLAYING.copy(controls = false), test: Remote.() -> Unit) {
        actions.state = state
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { PlayerScreen(actions.state, actions, position = { PlayerBoardsScreenshotTest.PLAYING_POSITION }) } } }
            idle()
            Remote(scenario).test()
        }
    }
}
