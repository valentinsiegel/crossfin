package dev.naison.crossfin.ui.search

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.search.SearchBoardsScreenshotTest.Companion.ROWS
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * One screenshot per tablet board of Search (TbLSearch, TbPSearch), then the states that follow the
 * TV boards: the hint before typing, with the field being typed in, searching, no result.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchSearchScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLSearch() = captureTouchBoard { Search(SearchUiState("black", ROWS)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPSearch() = captureTouchBoard { Search(SearchUiState("black", ROWS)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLSearchHint() = captureTouchBoard { Search(SearchUiState()) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPSearchSearching() = captureTouchBoard { Search(SearchUiState("black", null)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLSearchNone() = captureTouchBoard { Search(SearchUiState("blackx", emptyList())) }

    @Composable
    private fun Search(state: SearchUiState) = SearchScreen(state, object : SearchActions {})
}
