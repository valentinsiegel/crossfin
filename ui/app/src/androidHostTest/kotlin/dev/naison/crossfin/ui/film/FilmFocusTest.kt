package dev.naison.crossfin.ui.film

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.detail.PersonEntry
import dev.naison.crossfin.ui.film.FilmBoardsScreenshotTest.Companion.ODYSSEY
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.rememberFocusMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The film detail's cast row, with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class FilmFocusTest {
    private val clicks = mutableListOf<String>()
    private var shown by mutableStateOf(true)

    private val actions = object : FilmActions {
        override fun resume() {
            clicks += "resume"
        }

        override fun toggleWatched() {
            clicks += "mark"
        }

        override fun openPerson(person: PersonEntry) {
            clicks += person.personId
        }
    }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedCastCardIsWhole() = film {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFocusedWhole()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 9) // the last card
        assertFocusedWhole()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("p9"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheCastGoesBackToTheTopAndToTheButtonThatHadTheFocus() = film {
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 2) // Mark as watched
        val mark = focusedBounds()!!
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertFocusedWhole()
        press(KeyEvent.KEYCODE_DPAD_UP)
        draw()
        assertEquals(mark, focusedBounds())
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("mark"), clicks)
    }

    /** Back from a person's page: the card that had the focus has it again, whole. */
    @Test(timeout = TEST_TIMEOUT)
    fun backFromAPersonOnTheCardOpened() = film {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // opens p1
        shown = false
        draw()
        shown = true
        draw()
        assertFocusedWhole()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("p1", "p1"), clicks)
    }

    /** Draws the screen first: Robolectric lays it out again only when something draws it. */
    private fun Remote.assertFocusedWhole() {
        draw()
        val card = focusedBounds()!!
        assertTrue("$card is cut", card.top >= 0f && card.bottom <= 1080f)
    }

    private fun film(test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        // As the back stack keeps a screen's state while another one is on top.
                        val holder = rememberSaveableStateHolder()
                        if (shown) holder.SaveableStateProvider("film") { FilmScreen(FilmUiState(ODYSSEY), actions, rememberFocusMemory("")) }
                    }
                }
            }
            idle()
            Remote(scenario).test()
        }
    }
}
