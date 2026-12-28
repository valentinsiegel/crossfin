package dev.naison.crossfin.ui.search

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.search.SearchBoardsScreenshotTest.Companion.ROWS
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Search on a phone (PhSearch2, PhSearch2Idle), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneSearchScreenshotTest {
    /** A tap on the words opens the field again. */
    @Test(timeout = TEST_TIMEOUT)
    fun phSearch2() = captureTouchBoard({ tap(270, 750) }) { Search(SearchUiState("black", ROWS)) }

    @Test(timeout = TEST_TIMEOUT)
    fun phSearch2Idle() = captureTouchBoard { Search(SearchUiState("black", ROWS)) }

    @Test(timeout = TEST_TIMEOUT) fun hint() = captureTouchBoard { Search(SearchUiState()) }

    @Test(timeout = TEST_TIMEOUT)
    fun searching() = captureTouchBoard { Search(SearchUiState("black", null)) }

    @Test(timeout = TEST_TIMEOUT)
    fun noResult() = captureTouchBoard { Search(SearchUiState("blackx", emptyList())) }

    @Composable
    private fun Search(state: SearchUiState) = SearchScreen(state, object : SearchActions {})
}
