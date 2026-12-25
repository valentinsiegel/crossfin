package dev.naison.crossfin.ui.search

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.focusAtStart
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.search.SearchBoardsScreenshotTest.Companion.ROWS
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Focus on the key grid and between the keys and the results, with real key events. OK tells what
 * has the focus.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class SearchFocusTest {
    private val clicks = mutableListOf<String>()

    private val actions =
        object : SearchActions {
            override fun type(text: String) {
                clicks += text
            }

            override fun delete() {
                clicks += "delete"
            }

            override fun open(card: ItemCard) {
                clicks += card.title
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
    fun opensOnA() =
        search(SearchUiState()) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("a"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun edgesOfTheGrid() =
        search(SearchUiState()) {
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

    @Test(timeout = TEST_TIMEOUT)
    fun deleteOnAnEmptyTextKeepsTheFocus() =
        search(SearchUiState()) {
            repeat(6) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("delete", "delete"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun rightFromTheKeysToTheResultsAndBackToTheSameKey() =
        search(SearchUiState("black", ROWS), "key:L") {
            press(KeyEvent.KEYCODE_DPAD_RIGHT) // the first film
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN) // TV shows
            press(KeyEvent.KEYCODE_DPAD_DOWN) // Episodes, now at the top
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_LEFT) // back to L, not the key beside the row
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Black Bear", "Black Spots in the Garage", "l"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheFirstRowGoesToBack() =
        search(SearchUiState("black", ROWS), "Movies:Black Dog") {
            press(KeyEvent.KEYCODE_DPAD_UP)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("back"), clicks)
        }

    /** The focused result removed on the server: the first result gets the focus. */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedResultRemovedGivesTheFocusToTheFirstOne() {
        var state by mutableStateOf(SearchUiState("black", ROWS))
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board { SearchScreen(state, actions, rememberFocusMemory("Movies:Black Dog")) }
                }
            }
            idle()
            state =
                state.copy(
                    rows =
                        ROWS.map { row ->
                            row.copy(cards = row.cards.filter { it.id != "Black Dog" })
                        },
                )
            Remote(scenario).run {
                draw()
                press(KeyEvent.KEYCODE_DPAD_CENTER)
            }
            assertEquals(listOf("Black Bear"), clicks)
        }
    }

    /** Back from a detail screen: the card that was opened has the focus again. */
    @Test(timeout = TEST_TIMEOUT)
    fun backFromADetailScreenRestoresTheFocus() {
        var detail by mutableStateOf(false)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        val holder = rememberSaveableStateHolder()
                        if (detail) Box(Modifier.focusable().focusRequester(focusAtStart()))
                        else
                            holder.SaveableStateProvider("search") {
                                SearchScreen(SearchUiState("black", ROWS), actions)
                            }
                    }
                }
            }
            idle()
            Remote(scenario).run {
                press(KeyEvent.KEYCODE_DPAD_DOWN, 2) // M
                press(KeyEvent.KEYCODE_DPAD_RIGHT, 6) // the results
                press(KeyEvent.KEYCODE_DPAD_DOWN) // TV shows
                press(KeyEvent.KEYCODE_DPAD_CENTER)
                detail = true
                idle()
                detail = false
                idle()
                press(KeyEvent.KEYCODE_DPAD_CENTER)
            }
            assertEquals(2, clicks.size)
            assertEquals("the same card", clicks[0], clicks[1])
        }
    }

    private fun search(state: SearchUiState, focus: String = KEY_A, test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent { Board { SearchScreen(state, actions, rememberFocusMemory(focus)) } }
            }
            idle()
            Remote(scenario).test()
        }
    }
}
