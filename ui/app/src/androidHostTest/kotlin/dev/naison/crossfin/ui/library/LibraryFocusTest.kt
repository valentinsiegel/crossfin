package dev.naison.crossfin.ui.library

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryFilters
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.FILMS
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.SHOWS
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.focusAtStart
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.item
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.SORTED_STATE
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The library's focus rules, with real key events. OK tells what has the focus. Each test opens the
 * screen as the app does: tabs only, focus on the tab, then the titles arrive.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class LibraryFocusTest {
    private val watchChanges = WatchChanges()
    private val clicks = mutableListOf<String>()

    private var state by
        mutableStateOf(LibraryUiState(FILMS_STATE.libraryId, FILMS_STATE.libraries))

    private val actions =
        object : LibraryActions {
            override fun open(poster: ItemCard) {
                clicks += poster.title
            }

            override fun openLibrary(library: Library) {
                clicks += library.name
            }

            override fun back() {
                clicks += "back"
            }

            override suspend fun indexOfLetter(letter: Char) = state.letters?.indexOf(letter)
        }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun opensWithTheFocusOnItsTabThenDownGoesToTheFirstTitle() =
        library(loaded = false) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("the tab has the focus before the titles arrive", listOf("Films"), clicks)
            state = FILMS_STATE
            draw()
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Films", "3 Billboards : Les Panneaux de la vengeance"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun leftFromTheFirstColumnGoesToTheLetterAndRightComesBack() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN, 2) // "90's"
        press(KeyEvent.KEYCODE_DPAD_LEFT) // the rail, on "#": the letter of "90's"
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("90's"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theFocusOnALetterMovesTheGridThenRightGoesToItsFirstTitle() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // A, without OK (HandNew13)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("À couteaux tirés"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okOnALetterKeepsTheFocusThenRightGoesToItsFirstTitle() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // A
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("À couteaux tirés"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheFirstRowGoesToTheLibrarysTab() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 5)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // back to the title that had the focus
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Films", "28 Ans plus tard : Le Temple des morts"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromALowerRowStaysInTheGrid() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
        press(KeyEvent.KEYCODE_DPAD_DOWN, 3) // scrolled two rows down
        press(KeyEvent.KEYCODE_DPAD_UP, 3)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("6 Days to Air : Le Making-of de South Park"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromTheScrolledGridGoesToTheTabAndDownComesBackThenBackLeaves() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN, 4) // scrolled
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        val title = clicks.single()
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(title, "Films", title), clicks)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("from the rail", listOf(title, "Films", title, "Films"), clicks)
        press(KeyEvent.KEYCODE_BACK)
        assertEquals("from the tab: leaves", "left", clicks.last())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromTheTopOfTheGridLeaves() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_BACK)
        assertEquals(listOf("left"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backButtonLeftOfTheTabs() = library {
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("back"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downIntoAPartialLastRowGoesToItsLastTitle() {
        // 12 titles: a full row of 8, then 4.
        val twelve =
            FILMS_STATE.copy(
                posters = FILMS_STATE.posters!!.take(12),
                letters = LibraryBoards.letters(listOf(0) + List(26) { 12 }, 12),
            )
        library(loaded = false) {
            state = twelve
            draw()
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, 6) // the 7th title, above no title
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(twelve.posters!![11]!!.title), clicks)
        }
    }

    /**
     * Back from a detail screen: the poster that was opened has the focus again, the grid where it
     * was.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun backFromADetailScreenRestoresTheFocus() {
        state = FILMS_STATE
        var detail by mutableStateOf(false)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        val holder = rememberSaveableStateHolder()
                        if (detail) Box(Modifier.focusable().focusRequester(focusAtStart()))
                        else
                            holder.SaveableStateProvider("library") {
                                LibraryScreen(state, actions)
                            }
                    }
                }
            }
            idle()
            Remote(scenario).run {
                press(KeyEvent.KEYCODE_DPAD_DOWN)
                press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
                press(KeyEvent.KEYCODE_DPAD_DOWN, 3) // Alita, two rows down
                press(KeyEvent.KEYCODE_DPAD_CENTER)
                detail = true
                idle()
                detail = false
                idle()
                press(KeyEvent.KEYCODE_DPAD_CENTER)
            }
            assertEquals(listOf("Alita : Battle Angel", "Alita : Battle Angel"), clicks)
        }
    }

    /**
     * The focused poster shows whole, also in a row the grid cannot bring to the top at the end of
     * the library: 51 titles, the last row of 3 at the bottom of the screen.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheEndOfTheLibraryShowsEachFocusedPosterWhole() {
        val titles = FILMS_STATE.posters!!.filterNotNull()
        val all = List(51) { titles[it % titles.size].copy(id = "f$it") }
        library(loaded = false) {
            state =
                FILMS_STATE.copy(
                    posters = all,
                    letters = LibraryBoards.letters(listOf(0) + List(26) { 51 }, 51),
                )
            draw()
            press(KeyEvent.KEYCODE_DPAD_DOWN, 8) // the last row
            draw()
            for (row in 6 downTo 0) {
                val poster = focusedBounds()!!
                assertTrue(
                    "row $row: $poster",
                    poster.top >= GRID_TOP - FOCUS_GROWTH && poster.bottom <= SCREEN_HEIGHT,
                )
                if (row == 0) break
                press(KeyEvent.KEYCODE_DPAD_UP)
                draw()
            }
        }
    }

    // With the real view model: 1000 titles, "a000" to "z999", whose pages answer when the test
    // says.

    private val films =
        (0 until 1000).map { i ->
            "${'a' + i * 26 / 1000}${i.toString().padStart(3, '0')}"
                .let { item("f$i").copy(name = it) }
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldDownStopsAtTheLastLoadedRowUntilTheNextPageIsThere() {
        val library = FakeLibrary(films)
        val slow = CompletableDeferred<Unit>()
        library.pageGates[PAGE] = slow
        withViewModel(library) {
            press(KeyEvent.KEYCODE_DPAD_DOWN) // first title
            hold(KeyEvent.KEYCODE_DPAD_DOWN, 30)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("the last row of the first page", films[PAGE - 8].name, clicks.last())
            assertEquals(
                "no page asked past the one loading",
                listOf(0, PAGE),
                library.asked.distinct(),
            )
            slow.complete(Unit)
            idle()
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(films[PAGE].name, clicks.last())
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun afterAFarJumpRightWaitsForItsPageAndUpStopsAtThePageBefore() {
        val library = FakeLibrary(films)
        val atS = films.indexOfFirst { it.name.startsWith("s") }
        val page = atS / PAGE
        val target = CompletableDeferred<Unit>()
        val before = CompletableDeferred<Unit>()
        library.pageGates[page * PAGE] = target
        library.pageGates[(page - 1) * PAGE] = before
        withViewModel(library) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_LEFT) // the rail, on A
            hold(KeyEvent.KEYCODE_DPAD_DOWN, 17) // held down to S: one jump, at the release
            press(KeyEvent.KEYCODE_DPAD_RIGHT) // its page is not there: nothing
            target.complete(Unit)
            idle()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("Right waited on the letter", listOf(films[atS].name), clicks)
            press(KeyEvent.KEYCODE_DPAD_UP, 6) // up to the first row of the page, then stops
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            val firstRow = page * PAGE + (atS - page * PAGE) % 8
            assertEquals(films[firstRow].name, clicks.last())
            assertTrue(
                "nothing past the page before",
                library.asked.none { it in PAGE until (page - 1) * PAGE },
            )
        }
    }

    /**
     * Titles removed on the server while the last row has the focus: the last title left gets it,
     * and is on screen.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedTitleRemovedGivesTheFocusToTheLastOne() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN, 6) // the sixth row, scrolled
        val left = FILMS_STATE.posters!!.take(20)
        state = FILMS_STATE.copy(posters = left)
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(left.last()!!.title), clicks)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("the rows above are posters again", left[11]!!.title, clicks.last())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun everyTitleRemovedGivesTheFocusToTheTab() = library {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        state = FILMS_STATE.copy(posters = emptyList())
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Films"), clicks)
    }

    /** Without the sort by name there is no rail: Left from the first column does nothing. */
    @Test(timeout = TEST_TIMEOUT)
    fun withoutTheRailUpStillGoesToTheLibrarysTab() = library {
        state = SORTED_STATE
        draw()
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 4) // "Sort and filter"
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("5 septembre", "5 septembre", "Films"), clicks)
    }

    /** The window's lines, the choices of one, the checkboxes, then the grid of what matches. */
    @Test(timeout = TEST_TIMEOUT)
    fun sortAndFilterWithTheRemote() {
        val films = ('a'..'z').mapIndexed { i, c -> item("f$i").copy(name = "$c film") }
        val library = FakeLibrary(films)
        library.filters =
            Outcome.Success(LibraryFilters(listOf("Action", "Comedy", "Drama"), listOf(2010)))
        library.matching = { view ->
            when {
                "Drama" in view.genres -> emptyList()
                "Comedy" in view.genres -> films.takeLast(3)
                else -> films
            }
        }
        withViewModel(library) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT, 2) // the other tab, then "Sort and filter"
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // "Sort by", where the focus starts
            press(KeyEvent.KEYCODE_DPAD_DOWN) // from Name to "Recently added"
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(LibrarySort.RecentlyAdded, library.askedViews.last().sort)
            press(KeyEvent.KEYCODE_DPAD_DOWN, 2) // from "Sort by" to Genre
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // Comedy
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // Drama: the window stayed
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // off again
            assertEquals(setOf("Comedy"), library.askedViews.last().genres)
            pressAndDraw(KeyEvent.KEYCODE_BACK) // the lines, on Genre
            pressAndDraw(KeyEvent.KEYCODE_BACK) // closed, on its button
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("the first title", listOf("x film"), clicks)
            press(KeyEvent.KEYCODE_DPAD_LEFT) // no rail: the focus stays
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("x film", "x film"), clicks)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromTheChoicesComesBackToTheirLine() {
        val library = FakeLibrary(listOf(item("a").copy(name = "a film")))
        withViewModel(library) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN) // Watched
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            pressAndDraw(KeyEvent.KEYCODE_BACK)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // Watched again
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // "Not watched"
            assertEquals(LibraryView(watched = false), library.askedViews.last())
            pressAndDraw(KeyEvent.KEYCODE_BACK)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // the button has the focus: the window opens
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN, 3)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(LibraryView(LibrarySort.Rating, false), library.askedViews.last())
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun nothingMatchesGivesTheFocusToResetTheFilters() {
        val library = FakeLibrary(listOf(item("a").copy(name = "a film")))
        library.matching = { if (it.filterCount > 0) emptyList() else library.items }
        withViewModel(library) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT, 2)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // "Not watched"
            pressAndDraw(KeyEvent.KEYCODE_BACK)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER) // "Reset the filters"
            assertEquals(LibraryView(), library.askedViews.last())
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            pressAndDraw(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("a film"), clicks)
        }
    }

    /** What the key opens or closes is laid out before the next one. */
    private fun Remote.pressAndDraw(code: Int) {
        press(code)
        draw()
    }

    private fun withViewModel(library: FakeLibrary, test: Remote.() -> Unit) {
        val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
        val vm =
            LibraryViewModel(
                library,
                accounts,
                FakeImages,
                watchChanges,
                FakeSettings(),
                FILMS.id,
                listOf(FILMS, SHOWS),
                {},
                {},
                {},
            )
        val recording =
            object : LibraryActions by vm {
                override fun open(poster: ItemCard) {
                    clicks += poster.title
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board { LibraryScreen(vm.state.collectAsState().value, recording) }
                }
            }
            idle()
            Remote(scenario).test()
        }
    }

    /** Opens the Films library with its tabs only; with [loaded], its titles then arrive. */
    private fun library(loaded: Boolean = true, test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        // As the app, which then leaves the screen.
                        NavigationBackHandler(
                            rememberNavigationEventState(NavigationEventInfo.None),
                            onBackCompleted = { clicks += "left" },
                        )
                        LibraryScreen(state, actions)
                    }
                }
            }
            idle()
            val remote = Remote(scenario)
            if (loaded) {
                state = FILMS_STATE
                remote.draw()
            }
            remote.test()
        }
    }

    private companion object {
        /** Top of the grid's first row shown, under the top bar, in px. */
        const val GRID_TOP = 134f

        /** How far up a focused poster's enlargement reaches, in px. */
        const val FOCUS_GROWTH = 20f
        const val SCREEN_HEIGHT = 1080f
    }
}
