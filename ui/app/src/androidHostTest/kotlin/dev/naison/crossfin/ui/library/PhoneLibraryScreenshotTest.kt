package dev.naison.crossfin.ui.library

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_OPENING
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_STATE
import dev.naison.crossfin.ui.library.LibraryBoards.LIBRARIES
import dev.naison.crossfin.ui.library.LibraryBoards.SHOWS_STATE
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The library on a phone (PhLibrary), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneLibraryScreenshotTest {
    @Test(timeout = TEST_TIMEOUT) fun phLibrary() = captureTouchBoard { Library(FILMS_STATE) }

    @Test(timeout = TEST_TIMEOUT) fun shows() = captureTouchBoard { Library(SHOWS_STATE) }

    @Test(timeout = TEST_TIMEOUT) fun loading() = captureTouchBoard { Library(FILMS_OPENING) }

    @Test(timeout = TEST_TIMEOUT)
    fun empty() = captureTouchBoard { Library(LibraryUiState("crime", LIBRARIES, emptyList())) }

    @Test(timeout = TEST_TIMEOUT)
    fun failed() = captureTouchBoard { Library(FILMS_STATE.copy(unreachable = true)) }

    @Composable
    private fun Library(state: LibraryUiState) = LibraryScreen(state, object : LibraryActions {})
}
