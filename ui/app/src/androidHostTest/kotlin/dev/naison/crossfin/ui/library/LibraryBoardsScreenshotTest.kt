package dev.naison.crossfin.ui.library

import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.capture
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_OPENING
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.GENRES
import dev.naison.crossfin.ui.library.LibraryBoards.LIBRARIES
import dev.naison.crossfin.ui.library.LibraryBoards.SHOWS_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.SORTED_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.letters
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One screenshot per Library board, with the boards' example texts. Focus moves with real keys. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class LibraryBoardsScreenshotTest {
    @Before
    fun setUp() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    // Every board starts as the screen opens: tabs only, focus on the tab; then the titles arrive.

    @Test(timeout = TEST_TIMEOUT)
    fun libraryFilms() = capture(FILMS_STATE) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun library() = capture(SHOWS_STATE) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    /** The board has no focus; the screen opens with the focus on the tab. */
    @Test(timeout = TEST_TIMEOUT) fun shLoad1() = capture(FILMS_OPENING)

    @Test(timeout = TEST_TIMEOUT)
    fun shTabs1() = capture(FILMS_STATE) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }

    /** The third poster, then Down three times: Alita, the grid two rows down. */
    @Test(timeout = TEST_TIMEOUT)
    fun liScrolled() =
        capture(FILMS_STATE) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
            press(KeyEvent.KEYCODE_DPAD_DOWN, 3)
        }

    /** Left to the rail (#), Down to A, OK: the grid jumps to the first title under A. */
    @Test(timeout = TEST_TIMEOUT)
    fun liLetter() =
        capture(FILMS_STATE) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            press(KeyEvent.KEYCODE_DPAD_DOWN) // A: the focus alone moves the grid (HandNew13)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun liEmpty() =
        capture(LibraryUiState("crime", LIBRARIES, emptyList(), letters(List(27) { 0 }, 0)))

    @Test(timeout = TEST_TIMEOUT)
    fun shFocusBack() = capture(FILMS_STATE) { press(KeyEvent.KEYCODE_DPAD_LEFT) }

    @Test(timeout = TEST_TIMEOUT)
    fun liNextErr() =
        capture(FILMS_STATE) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
            press(KeyEvent.KEYCODE_DPAD_DOWN, 3)
            state = state.copy(nextPageFailed = true)
            idle()
        }

    /** LiSortBtn: sorted by date added, one filter on; the focus on the button. */
    @Test(timeout = TEST_TIMEOUT)
    fun liSortBtn() = capture(SORTED_STATE) { press(KeyEvent.KEYCODE_DPAD_RIGHT, 4) }

    @Test(timeout = TEST_TIMEOUT) fun liSortWin() = capture(SORTED_STATE) { open(SortPage.Main) }

    /** Long values are cut, and the lines that load are dimmed. */
    @Test(timeout = TEST_TIMEOUT)
    fun liSortWinLong() =
        capture(SORTED_STATE.copy(view = LibraryView(genres = GENRES.take(6).toSet()))) {
            open(SortPage.Main)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun liSortWinLoading() = capture(SORTED_STATE.copy(filters = null)) { open(SortPage.Main) }

    @Test(timeout = TEST_TIMEOUT) fun liSortBy() = capture(SORTED_STATE) { open(SortPage.Sort) }

    @Test(timeout = TEST_TIMEOUT)
    fun liSortGenre() =
        capture(SORTED_STATE.copy(view = LibraryView(genres = setOf("Adventure", "Comedy")))) {
            open(SortPage.Genre)
            press(KeyEvent.KEYCODE_DPAD_DOWN, 2)
        }

    /** The list scrolled: a fade on both sides. */
    @Test(timeout = TEST_TIMEOUT)
    fun liSortGenreScrolled() =
        capture(SORTED_STATE) {
            open(SortPage.Genre)
            press(KeyEvent.KEYCODE_DPAD_DOWN, 9)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun liSortDecade() = capture(SORTED_STATE) { open(SortPage.Decade) }

    @Test(timeout = TEST_TIMEOUT)
    fun liSortNone() = capture(SORTED_STATE.copy(posters = emptyList()))

    private fun Remote.open(page: SortPage) {
        state = state.copy(sortPage = page)
        draw()
    }

    @get:Rule val test = TestName()

    private var state by mutableStateOf(FILMS_STATE)

    private val actions =
        object : LibraryActions {
            override suspend fun indexOfLetter(letter: Char) = state.letters?.indexOf(letter)
        }

    /**
     * Opens the screen on [loaded]'s library with its tabs only, then gives it [loaded], then
     * presses [keys].
     */
    private fun capture(loaded: LibraryUiState, keys: Remote.() -> Unit = {}) {
        state = LibraryUiState(loaded.libraryId, loaded.libraries)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { LibraryScreen(state, actions) } } }
            idle()
            state = loaded
            val remote = Remote(scenario)
            remote.draw()
            remote.keys()
            idle()
            scenario.capture("${javaClass.simpleName}.${test.methodName}")
        }
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class LibraryBoardsFrenchScreenshotTest : LibraryBoardsScreenshotTest()
