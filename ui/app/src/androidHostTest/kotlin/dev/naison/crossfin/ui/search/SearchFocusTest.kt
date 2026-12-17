package dev.naison.crossfin.ui.search

import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.search.SearchBoardsScreenshotTest.Companion.ROWS
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Focus on the key grid and between the keys and the results, with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class SearchFocusTest {
    private val clicks = mutableListOf<String>()

    private val actions = object : SearchActions {
        override fun type(text: String) {
            clicks += text
        }

        override fun delete() {
            clicks += "delete"
        }

        override fun open(card: ResultCard) {
            clicks += card.name
        }
    }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test
    fun opensOnA() = search(SearchUiState()) {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("a"), clicks)
    }

    @Test
    fun edgesOfTheGrid() = search(SearchUiState()) {
        press(KeyEvent.KEYCODE_DPAD_LEFT) // nothing at the left of A
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP) // Back
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        repeat(5) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // nothing at the right of F before typing
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        repeat(7) { press(KeyEvent.KEYCODE_DPAD_DOWN) } // the last Down does nothing
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("a", "back", "f", "delete", " "), clicks)
    }

    @Test
    fun deleteOnAnEmptyTextKeepsTheFocus() = search(SearchUiState()) {
        repeat(6) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("delete", "delete"), clicks)
    }

    @Test
    fun rightFromTheKeysToTheResultsAndBackToTheSameKey() = search(SearchUiState("black", ROWS), "key:L") {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // the first film
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // TV shows
        press(KeyEvent.KEYCODE_DPAD_DOWN) // Episodes, now at the top
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT) // back to L, not the key beside the row
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Black Bear", "Black Spots in the Garage", "l"), clicks)
    }

    @Test
    fun upFromTheFirstRowGoesToBack() = search(SearchUiState("black", ROWS), "Movies:Black Dog") {
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("back"), clicks)
    }

    private fun search(state: SearchUiState, focus: String = KEY_A, test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { SearchScreen(state, actions, { clicks += "back" }, rememberFocusMemory(focus)) } } }
            idle()
            Remote(scenario).test()
        }
    }

    private class Remote(private val scenario: ActivityScenario<ComponentActivity>) {
        fun press(code: Int) {
            send(KeyEvent(KeyEvent.ACTION_DOWN, code))
            send(KeyEvent(KeyEvent.ACTION_UP, code))
        }

        private fun send(event: KeyEvent) {
            scenario.onActivity { it.window.decorView.dispatchKeyEvent(event) }
            idle()
        }
    }
}

private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
