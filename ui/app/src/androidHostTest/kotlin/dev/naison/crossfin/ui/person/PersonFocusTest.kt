package dev.naison.crossfin.ui.person

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.detail.PersonEntry
import dev.naison.crossfin.ui.film.FilmActions
import dev.naison.crossfin.ui.film.FilmBoardsScreenshotTest.Companion.ODYSSEY
import dev.naison.crossfin.ui.film.FilmScreen
import dev.naison.crossfin.ui.film.FilmUiState
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest.Companion.LEGUIZAMO
import dev.naison.crossfin.ui.rememberFocusMemory
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Focus on the cast detail and the film detail, with real key events. OK tells what has the focus.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class PersonFocusTest {
    private val clicks = mutableListOf<String>()

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun castDetailOpensOnTheFirstCardAndMovesRowByRow() =
        screen({
            PersonScreen(
                PersonUiState(LEGUIZAMO),
                object : PersonActions {
                    override fun open(card: ItemCard) {
                        clicks += card.id
                    }
                },
                rememberFocusMemory(""),
            )
        }) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_DOWN) // TV shows
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN) // Episodes
            press(KeyEvent.KEYCODE_DPAD_UP)
            press(KeyEvent.KEYCODE_DPAD_UP) // Films, back on the card that had the focus
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("f0", "s0", "f1"), clicks)
        }

    /**
     * A person without any card: the focus is on Back, the only element (as on the show detail).
     */
    @Test(timeout = TEST_TIMEOUT)
    fun castDetailWithoutCardsFocusesBack() =
        screen({
            PersonScreen(
                PersonUiState(LEGUIZAMO.copy(rows = emptyList())),
                object : PersonActions {
                    override fun back() {
                        clicks += "back"
                    }
                },
                rememberFocusMemory(""),
            )
        }) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("back"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun filmDetailOpensOnTheFirstButton() =
        screen({
            FilmScreen(
                FilmUiState(ODYSSEY),
                object : FilmActions {
                    override fun resume() {
                        clicks += "resume"
                    }

                    override fun toggleWatched() {
                        clicks += "mark"
                    }

                    override fun openPerson(person: PersonEntry) {
                        clicks += person.personId
                    }
                },
                rememberFocusMemory("first"),
            )
        }) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 2)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("resume", clicks[0])
            assertEquals("mark", clicks[1])
            assertEquals(true, clicks[2].startsWith("p"))
        }

    /** Changes on the server: a film added before the focused one, then the focused one removed. */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusFollowsItsCardThenGoesToTheFirstOne() {
        val state = androidx.compose.runtime.mutableStateOf(PersonUiState(LEGUIZAMO))
        fun films(change: (List<CreditCard>) -> List<CreditCard>) {
            val rows =
                state.value.person!!.rows.map { (row, cards) ->
                    row to if (row == CreditRow.Films) change(cards) else cards
                }
            state.value = PersonUiState(LEGUIZAMO.copy(rows = rows))
        }
        screen({
            PersonScreen(
                state.value,
                object : PersonActions {
                    override fun open(card: ItemCard) {
                        clicks += card.id
                    }
                },
                rememberFocusMemory(""),
            )
        }) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            films { cards -> listOf(cards[0].copy(card = cards[0].card.copy(id = "new"))) + cards }
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            films { cards -> cards.filter { it.card.id != "f1" } }
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("f1", "new"), clicks)
        }
    }

    /** The focus moved to Back while the page loads: it stays there when the cards arrive. */
    @Test(timeout = TEST_TIMEOUT)
    fun castDetailKeepsTheFocusMovedWhileLoading() {
        var state by mutableStateOf(PersonUiState(name = LEGUIZAMO.name))
        var target by mutableStateOf("")
        screen({
            val memory = rememberFocusMemory("")
            LaunchedEffect(target) { if (target.isNotEmpty()) memory.focus(target) }
            PersonScreen(
                state,
                object : PersonActions {
                    override fun open(card: ItemCard) {
                        clicks += card.id
                    }

                    override fun back() {
                        clicks += "back"
                    }
                },
                memory,
            )
        }) {
            target = "back"
            draw()
            state = PersonUiState(LEGUIZAMO)
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("back"), clicks)
        }
    }

    private fun screen(
        content: @androidx.compose.runtime.Composable () -> Unit,
        test: Remote.() -> Unit,
    ) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { content() } } }
            idle()
            Remote(scenario).test()
        }
    }
}
