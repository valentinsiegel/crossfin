package dev.naison.crossfin.ui.show

import android.view.KeyEvent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.show.ShowBoardsScreenshotTest.Companion.NEW_GIRL
import dev.naison.crossfin.ui.show.ShowBoardsScreenshotTest.Companion.WHEN_THEY_SEE_US
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The show detail's focus rules (HandNew4), with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class ShowFocusTest {
    private val clicks = mutableListOf<String>()

    private val actions = object : ShowActions {
        var state by mutableStateOf(NEW_GIRL)

        override fun focusEpisode(episode: EpisodeEntry) {
            state = state.copy(current = episode, rowFocus = episode.id)
        }

        override fun openSeason(index: Int) {
            clicks += "season ${index + 1}"
            // Season 5 opens at its second episode, its first unwatched one.
            val episodes = (1..6).map { ShowBoardsScreenshotTest.episode(it).copy(id = "s5e$it", played = it == 1, position = kotlin.time.Duration.ZERO) }
            state = state.copy(season = index, episodes = episodes, rowFocus = "s5e2", rowStart = 1)
        }

        override fun play(episode: EpisodeEntry) {
            clicks += episode.id
        }

        override fun hold(episode: EpisodeEntry) {
            state = state.copy(holding = episode)
        }

        override fun closeWindow() {
            state = state.copy(holding = null)
        }

        override fun apply(episode: EpisodeEntry, action: EpisodeAction) {
            clicks += "${action.name} ${episode.id}"
            closeWindow()
        }

        override fun openPerson(person: PersonEntry) {
            clicks += person.personId
        }

        override fun back() {
            clicks += "back"
        }
    }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun opensOnTheEpisodeToPlay() = show {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("s4e10"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upGoesToTheSeasonThenToBack() = show {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // 11
        press(KeyEvent.KEYCODE_DPAD_UP) // the open season, not the pill above the card
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("season 4", "back"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downFromThePillsWithoutOkGoesBackToTheCard() = show {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // 11
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // Season 5, not opened
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("s4e11"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okOnAPillThenDownGoesToItsFirstUnwatchedEpisode() = show {
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // opens Season 5, the focus stays on the pill
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("season 5", "season 5", "s5e2"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun holdOkOpensTheWindowAndTheFocusComesBackToTheCard() = show {
        hold(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("s4e10", actions.state.holding?.id)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // Start over
        press(KeyEvent.KEYCODE_DPAD_CENTER) // the card again
        hold(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("StartOver s4e10", "s4e10", "s4e10"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downToCastAndGuestsAndBackUp() = show {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("p0", "g0", "s4e10"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun oneSeasonUpGoesToBack() = show(WHEN_THEY_SEE_US) {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("w1", "back"), clicks)
    }

    private fun show(state: ShowUiState = NEW_GIRL, test: Keys.() -> Unit) {
        actions.state = state
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { ShowScreen(actions.state, actions, rememberFocusMemory("")) } } }
            idle()
            Keys(scenario).test()
        }
    }

    private class Keys(private val scenario: ActivityScenario<ComponentActivity>) {
        fun press(code: Int) {
            send(KeyEvent(KeyEvent.ACTION_DOWN, code))
            send(KeyEvent(KeyEvent.ACTION_UP, code))
        }

        /** OK held past the long press time, with the repeats the remote sends. */
        fun hold(code: Int) {
            send(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, 0))
            Thread.sleep(700) // the long press timer runs on the real clock
            idle()
            (1..5).forEach { send(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, it)) }
            send(KeyEvent(KeyEvent.ACTION_UP, code))
            // Under Robolectric the window that just opened is laid out only when the screen draws;
            // until then a move of the focus inside it finds nothing.
            scenario.onActivity {
                val view = it.window.decorView
                view.draw(Canvas(Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)))
            }
        }

        private fun send(event: KeyEvent) {
            scenario.onActivity { it.window.decorView.dispatchKeyEvent(event) }
            idle()
        }
    }
}
