package dev.naison.crossfin.ui.library

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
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

/** The library on a phone (PhLib2), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneLibraryScreenshotTest {
    @Test(timeout = TEST_TIMEOUT) fun phLib2() = captureTouchBoard { Library(FILMS_STATE) }

    @Test(timeout = TEST_TIMEOUT) fun shows() = captureTouchBoard { Library(SHOWS_STATE) }

    @Test(timeout = TEST_TIMEOUT) fun loading() = captureTouchBoard { Library(FILMS_OPENING) }

    @Test(timeout = TEST_TIMEOUT)
    fun empty() = captureTouchBoard { Library(LibraryUiState("crime", LIBRARIES, emptyList())) }

    @Test(timeout = TEST_TIMEOUT)
    fun failed() = captureTouchBoard { Library(FILMS_STATE.copy(unreachable = true)) }

    /** PhSortBtn, sorted by date added: no rail. */
    @Test(timeout = TEST_TIMEOUT) fun phSortBtn() = captureTouchBoard { Library(SORTED_STATE) }

    @Test(timeout = TEST_TIMEOUT)
    fun phSortOpen() = captureTouchBoard { Library(SORTED_STATE.copy(sortPage = SortPage.Main)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = "fr-$PHONE_PORTRAIT")
    fun phSortOpenFrench() = captureTouchBoard {
        Library(SORTED_STATE.copy(sortPage = SortPage.Main))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun phSortBy() = captureTouchBoard { Library(SORTED_STATE.copy(sortPage = SortPage.Sort)) }

    @Test(timeout = TEST_TIMEOUT)
    fun phSortGenre() = captureTouchBoard {
        Library(
            SORTED_STATE.copy(
                sortPage = SortPage.Genre,
                view = LibraryView(genres = setOf("Adventure", "Comedy")),
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun phSortNone() = captureTouchBoard { Library(SORTED_STATE.copy(posters = emptyList())) }

    @Composable
    private fun Library(state: LibraryUiState) = LibraryScreen(state, object : LibraryActions {})
}
