package dev.naison.crossfin.ui.library

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_STATE
import dev.naison.crossfin.ui.rememberFocusMemory
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The library's focus rules, with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class LibraryFocusTest {
    private val clicks = mutableListOf<String>()

    private val actions = object : LibraryActions {
        override fun open(poster: Poster) {
            clicks += poster.title
        }

        override fun openLibrary(library: Library) {
            clicks += library.name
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
    fun opensWithTheFocusOnItsTabThenDownGoesToTheFirstTitle() = library {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Films", "3 Billboards : Les Panneaux de la vengeance"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun leftFromTheFirstColumnGoesToTheLetterAndRightComesBack() = library("poster:8") {
        press(KeyEvent.KEYCODE_DPAD_LEFT) // the rail, on "#": the letter of "90's"
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("90's"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okOnALetterKeepsTheFocusThenRightGoesToItsFirstTitle() = library("poster:0") {
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // A
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("À couteaux tirés"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheFirstRowGoesToTheLibrarysTab() = library("poster:5") {
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // back to the title that had the focus
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Films", "28 Ans plus tard : Le Temple des morts"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromALowerRowStaysInTheGrid() = library("poster:2") {
        press(KeyEvent.KEYCODE_DPAD_DOWN, 3) // scrolled two rows down
        press(KeyEvent.KEYCODE_DPAD_UP, 3)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("6 Days to Air : Le Making-of de South Park"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backButtonLeftOfTheTabs() = library("tab:films") {
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("back"), clicks)
    }

    private fun library(focus: String = "tab:films", test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { LibraryScreen(FILMS_STATE, actions, rememberFocusMemory(focus)) } } }
            idle()
            Remote(scenario).test()
        }
    }
}
