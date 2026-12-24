package dev.naison.crossfin.ui.film

import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import org.junit.Assert.assertFalse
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
    private var state by mutableStateOf(FilmUiState(ODYSSEY))

    /** An element to put the focus on, as the user would with the remote. */
    private var target by mutableStateOf("")
    private lateinit var scenario: ActivityScenario<ComponentActivity>

    private val actions =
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

    /** With the focus on Cast, the film's name is beside Back; Up takes it away. */
    @Test(timeout = TEST_TIMEOUT)
    fun theTitleIsBesideBackOnTheCast() = film {
        assertFalse(besideBack())
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        draw()
        assertTrue("The title is not beside Back", besideBack())
        press(KeyEvent.KEYCODE_DPAD_UP)
        draw()
        assertFalse(besideBack())
    }

    /** A text with the film's name in the top bar, right of Back. */
    private fun besideBack(): Boolean {
        var found = false
        scenario.onActivity { activity ->
            fun roots(view: View): List<ViewRootForTest> =
                when {
                    view is ViewRootForTest -> listOf(view)
                    view is ViewGroup ->
                        (0 until view.childCount).flatMap { roots(view.getChildAt(it)) }
                    else -> emptyList()
                }
            fun texts(node: SemanticsNode): List<SemanticsNode> =
                listOfNotNull(
                    node.takeIf {
                        it.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text ==
                            ODYSSEY.name
                    },
                ) + node.children.flatMap { texts(it) }
            found =
                roots(activity.window.decorView)
                    .flatMap { texts(it.semanticsOwner.unmergedRootSemanticsNode) }
                    .any {
                        it.positionInRoot.x in 160f..180f &&
                            it.positionInRoot.y + it.size.height <= 126f
                    }
        }
        return found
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

    /** The focus moved to Back while the film loads: it stays there when the film arrives. */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusMovedWhileLoadingStays() {
        state = FilmUiState()
        film {
            target = "back"
            draw()
            state = FilmUiState(ODYSSEY)
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("back"), clicks)
        }
    }

    /** Draws the screen first: Robolectric lays it out again only when something draws it. */
    private fun Remote.assertFocusedWhole() {
        draw()
        val card = focusedBounds()!!
        assertTrue("$card is cut", card.top >= 0f && card.bottom <= 1080f)
    }

    private fun film(test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            this.scenario = scenario
            scenario.onActivity {
                it.setContent {
                    Board {
                        // As the back stack keeps a screen's state while another one is on top.
                        val holder = rememberSaveableStateHolder()
                        if (shown) {
                            holder.SaveableStateProvider("film") {
                                val memory = rememberFocusMemory("")
                                FilmScreen(state, actions, memory)
                                LaunchedEffect(target) {
                                    if (target.isNotEmpty()) memory.focus(target)
                                }
                            }
                        }
                    }
                }
            }
            idle()
            Remote(scenario).test()
        }
    }
}
