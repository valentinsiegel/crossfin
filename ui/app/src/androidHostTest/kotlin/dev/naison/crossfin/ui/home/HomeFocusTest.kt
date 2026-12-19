package dev.naison.crossfin.ui.home

import dev.naison.crossfin.ui.ItemCard
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.home.HomeBoardsScreenshotTest.Companion.CONTENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home's focus rules (boards HandBehave, NavWin), with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class HomeFocusTest {
    private val clicks = mutableListOf<String>()

    private val actions = object : HomeActions {
        var state by mutableStateOf(HomeUiState(CONTENT))

        override fun play(slide: Slide) {
            clicks += "play"
        }

        override fun more(slide: Slide) {
            clicks += "more"
        }

        override fun play(entry: ContinueEntry) {
            clicks += entry.id
        }

        override fun open(entry: ItemCard) {
            clicks += entry.id
        }

        override fun openSearch() {
            clicks += "search"
        }

        override fun openSettings() {
            clicks += "settings"
        }

        override fun openLibrary(library: dev.naison.crossfin.core.Library) {
            clicks += library.name
        }

        override fun nextSlide() {
            state = state.copy(slide = (state.slide + 1) % CONTENT.slides!!.size)
        }

        override fun previousSlide() {
            state = state.copy(slide = (state.slide + CONTENT.slides!!.size - 1) % CONTENT.slides.size)
        }

        override fun back() {
            state = state.copy(askExit = !state.askExit)
        }

        override fun leave() {
            clicks += "leave"
        }
    }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun opensOnTheFirstContinueCard() = home {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Blade Runner 2099"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheHeroButtonsReachesTheDotsThenLeftAndRightChangeTheSlide() = home {
        press(KeyEvent.KEYCODE_DPAD_UP) // first card -> dots
        press(KeyEvent.KEYCODE_DPAD_UP) // dots -> Play
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // More
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("more"), clicks)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("Left on the first slide wraps to the last", 2, actions.state.slide)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(1, actions.state.slide)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("Down from the dots: the first row", listOf("more", "Blade Runner 2099"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromARowGoesBackToTheCardFocusedInTheRowAbove() = home {
        repeat(3) { press(KeyEvent.KEYCODE_DPAD_RIGHT) } // fourth "Continue watching" card
        press(KeyEvent.KEYCODE_DPAD_DOWN) // "Recently added in Films", below it
        repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        press(KeyEvent.KEYCODE_DPAD_DOWN) // scrolled: the Films row is under the top bar
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP) // not the tabs, which are nearer on screen
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Nathan for You"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backAsksToLeaveWithTheFocusOnLeave() = home {
        press(KeyEvent.KEYCODE_BACK)
        assertTrue(actions.state.askExit)
        press(KeyEvent.KEYCODE_BACK)
        assertFalse("Back closes the window", actions.state.askExit)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("the focus is back on the card", listOf("Blade Runner 2099"), clicks)
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Blade Runner 2099", "leave"), clicks)
    }

    /** No board shows it: Down from the top bar goes to Play, or without a carousel to the first row. */
    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheTopBar() = home("tab:films") {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play"), clicks)
        actions.state = actions.state.copy(content = CONTENT.copy(slides = emptyList()))
        idle()
        press(KeyEvent.KEYCODE_DPAD_UP) // a tab
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play", "Blade Runner 2099"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun nothingLeftOfPlayNorRightOfMore() = home {
        press(KeyEvent.KEYCODE_DPAD_UP) // dots
        press(KeyEvent.KEYCODE_DPAD_UP) // Play
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play", "more"), clicks)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // dots: Left and Right change the slide, the focus stays
        repeat(4) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        assertEquals(1, actions.state.slide)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play", "more", "play"), clicks)
    }

    /** Board NavBack: back on Home, the focus is on the card that was opened. */
    @Test(timeout = TEST_TIMEOUT)
    fun comingBackFocusesTheOpenedCard() {
        var shown by mutableStateOf(true)
        home(content = {
            val holder = rememberSaveableStateHolder()
            if (shown) holder.SaveableStateProvider("home") { HomeScreen(actions.state, actions) }
        }) {
            repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            val opened = clicks.single()
            shown = false
            idle()
            shown = true
            idle()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(opened, opened), clicks)
        }
    }

    /** The focused card is gone after a reload: the focus goes to the first card. */
    @Test(timeout = TEST_TIMEOUT)
    fun focusedCardGoneAfterAReload() = home {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // "Dexter: Resurrection"
        actions.state = actions.state.copy(content = CONTENT.copy(continueWatching = CONTENT.continueWatching!!.filter { it.id != "Dexter: Resurrection" }))
        idle()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Blade Runner 2099"), clicks)
    }

    /** The libraries only: every other part loads. */
    private val partsLoading = CONTENT.copy(slides = null, continueWatching = null, rows = CONTENT.rows.map { it.copy(items = null) })

    /** The first card of "Continue watching" takes the focus, whatever arrives after it. */
    @Test(timeout = TEST_TIMEOUT)
    fun theFirstContinueCardTakesTheFocusWhateverArrivesAfter() {
        actions.state = HomeUiState(partsLoading)
        home {
            actions.state = HomeUiState(partsLoading.copy(continueWatching = CONTENT.continueWatching))
            draw()
            actions.state = HomeUiState(partsLoading.copy(continueWatching = CONTENT.continueWatching, rows = CONTENT.rows))
            draw()
            actions.state = HomeUiState(CONTENT)
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Blade Runner 2099"), clicks)
        }
    }

    /** The parts arriving later do not move the focus from the card that has it. */
    @Test(timeout = TEST_TIMEOUT)
    fun partsArrivingLaterDoNotMoveTheFocus() {
        actions.state = HomeUiState(partsLoading)
        home("continue:Dexter: Resurrection") {
            actions.state = HomeUiState(partsLoading.copy(continueWatching = CONTENT.continueWatching))
            draw()
            actions.state = HomeUiState(partsLoading.copy(continueWatching = CONTENT.continueWatching, rows = CONTENT.rows))
            draw()
            actions.state = HomeUiState(CONTENT)
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Dexter: Resurrection"), clicks)
        }
    }

    /** Without "Continue watching", the focus waits for the rows above the first card, then does not move. */
    @Test(timeout = TEST_TIMEOUT)
    fun withoutContinueWatchingTheFirstPosterOnceTheRowsAboveArrived() {
        val films = CONTENT.rows.first()
        val noContinue = partsLoading.copy(continueWatching = emptyList())
        actions.state = HomeUiState(noContinue.copy(rows = listOf(films.copy(items = null)) + CONTENT.rows.drop(1)))
        home { firstPosterOnceRowsAboveArrived(films, noContinue) }
    }

    private fun Remote.firstPosterOnceRowsAboveArrived(films: LatestRow, noContinue: HomeContent) {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("nothing focused while the first row loads", emptyList<String>(), clicks)
        actions.state = HomeUiState(noContinue.copy(rows = CONTENT.rows))
        draw()
        actions.state = HomeUiState(CONTENT.copy(continueWatching = emptyList()))
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(films.items!!.first().id), clicks)
    }

    /** A move along a row composes again the card it leaves and the card it reaches, nothing else. */
    @OptIn(InternalComposeTracingApi::class)
    @Test(timeout = TEST_TIMEOUT)
    fun aMoveAlongARowComposesOnlyTheTwoCards() = home {
        press(KeyEvent.KEYCODE_DPAD_DOWN) // "Recently added in Films"
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        draw()
        val composed = mutableListOf<String>()
        Composer.setTracer(object : CompositionTracer {
            override fun isTraceInProgress() = true

            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                composed += info.substringBefore(" (")
            }

            override fun traceEventEnd() {}
        })
        try {
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            draw()
        } finally {
            Composer.setTracer(null)
        }
        val cards = composed.count { it.endsWith(".PosterCard") }
        assertEquals("Composed: $composed", 2, cards)
        assertTrue("Composed: $composed", composed.none { it.endsWith(".HomeScreen") || it.endsWith(".Loaded") || it.endsWith(".TitledRow") })
    }

    private fun home(focus: String = "", test: Remote.() -> Unit) =
        home({ HomeScreen(actions.state, actions, dev.naison.crossfin.ui.rememberFocusMemory(focus)) }, test)

    private fun home(content: @Composable () -> Unit, test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { content() } } }
            idle()
            Remote(scenario).test()
        }
    }
}

