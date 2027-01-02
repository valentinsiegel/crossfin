package dev.naison.crossfin.ui.library

import android.view.MotionEvent
import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.design.touch
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_OPENING
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.LIBRARIES
import dev.naison.crossfin.ui.library.LibraryBoards.SHOWS_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.SORTED_STATE
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * One screenshot per tablet board of the library (TbLLibrary, TbPLibrary), then the states that
 * follow the TV boards: shows with their badges and letters without titles, loading, empty.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchLibraryScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLLibrary() = captureTouchBoard { Library(FILMS_STATE) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPLibrary() = captureTouchBoard { Library(FILMS_STATE) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLLibraryShows() = captureTouchBoard { Library(SHOWS_STATE) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLLibraryLoading() = captureTouchBoard { Library(FILMS_OPENING) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPLibraryLoading() = captureTouchBoard { Library(FILMS_OPENING) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPLibraryEmpty() = captureTouchBoard {
        Library(LibraryUiState("crime", LIBRARIES, emptyList()))
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLSortWin() = captureTouchBoard { Library(SORTED_STATE.copy(sortPage = SortPage.Main)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPSortGenre() = captureTouchBoard {
        Library(
            SORTED_STATE.copy(
                sortPage = SortPage.Genre,
                view = LibraryView(genres = setOf("Adventure", "Comedy")),
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPSorted() = captureTouchBoard { Library(SORTED_STATE) }

    /** TbAnRailL, TbAnLetter: the finger from # to A. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun fingerOnTheRail() =
        captureTouchBoard({
            val down = touch(MotionEvent.ACTION_DOWN, 1192, 100)
            touch(MotionEvent.ACTION_MOVE, 1192, 124, down)
        }) {
            LibraryScreen(
                FILMS_STATE,
                object : LibraryActions {
                    override suspend fun indexOfLetter(letter: Char) =
                        FILMS_STATE.letters?.indexOf(letter)
                },
            )
        }

    @Composable
    private fun Library(state: LibraryUiState) = LibraryScreen(state, object : LibraryActions {})
}
