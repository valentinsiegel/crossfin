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
import com.github.takahirom.roborazzi.captureRoboImage
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.LIBRARIES
import dev.naison.crossfin.ui.library.LibraryBoards.SHOWS_GRID
import dev.naison.crossfin.ui.rememberFocusMemory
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
open class LibraryScreenshotTest {
    @Before
    fun setUp() {
        Settings.System.putString(RuntimeEnvironment.getApplication().contentResolver, Settings.System.TIME_12_24, "24")
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun libraryFilms() = capture(FILMS_STATE, "poster:0")

    @Test(timeout = TEST_TIMEOUT)
    fun library() = capture(LibraryUiState("series", LIBRARIES, SHOWS_GRID), "poster:0")

    /** The board has no focus; the screen opens with the focus on the tab. */
    @Test(timeout = TEST_TIMEOUT)
    fun shLoad1() = capture(FILMS_STATE.copy(grid = null), "tab:films")

    @Test(timeout = TEST_TIMEOUT)
    fun shTabs1() = capture(FILMS_STATE, "tab:series")

    /** Down three times from the third poster: Alita, the grid two rows down. */
    @Test(timeout = TEST_TIMEOUT)
    fun liScrolled() = capture(FILMS_STATE, "poster:2") { press(KeyEvent.KEYCODE_DPAD_DOWN, 3) }

    /** Left to the rail (#), Down to A, OK: the grid jumps to the first title under A. */
    @Test(timeout = TEST_TIMEOUT)
    fun liLetter() = capture(FILMS_STATE, "poster:0") {
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun liEmpty() = capture(LibraryUiState("crime", LIBRARIES, LibraryGrid(emptyList(), Letters(List(27) { 0 }, 0))), "tab:crime")

    @Test(timeout = TEST_TIMEOUT)
    fun shFocusBack() = capture(FILMS_STATE, "tab:films") { press(KeyEvent.KEYCODE_DPAD_LEFT) }

    @Test(timeout = TEST_TIMEOUT)
    fun liNextErr() = capture(FILMS_STATE, "poster:2") {
        press(KeyEvent.KEYCODE_DPAD_DOWN, 3)
        state = state.copy(nextPageFailed = true)
        idle()
    }

    @get:Rule
    val test = TestName()

    private var state by mutableStateOf(FILMS_STATE)

    private fun capture(initial: LibraryUiState, focus: String, keys: Remote.() -> Unit = {}) {
        state = initial
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { LibraryScreen(state, object : LibraryActions {}, rememberFocusMemory(focus)) } } }
            idle()
            Remote(scenario).keys()
            idle()
            scenario.onActivity { it.window.decorView.captureRoboImage("build/outputs/roborazzi/${javaClass.simpleName}.${test.methodName}.png") }
        }
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class LibraryFrenchScreenshotTest : LibraryScreenshotTest()
