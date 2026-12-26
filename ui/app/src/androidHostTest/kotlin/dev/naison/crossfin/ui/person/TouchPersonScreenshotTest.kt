package dev.naison.crossfin.ui.person

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.IMAGE
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest.Companion.BLACK
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest.Companion.LEGUIZAMO
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest.Companion.NOLAN
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * One screenshot per tablet board of the cast detail (TbLPerson, TbPPerson), and its other states.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchPersonScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLPerson() = captureTouchBoard { Person(PersonUiState(LEGUIZAMO)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPPerson() = captureTouchBoard { Person(PersonUiState(LEGUIZAMO)) }

    /** A long biography, and roles in place of the characters. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPPersonDirector() = captureTouchBoard { Person(PersonUiState(NOLAN)) }

    /** No photo and no biography. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLPersonNoImg() = captureTouchBoard { Person(PersonUiState(BLACK)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLPersonLoad() = captureTouchBoard { Person(PersonUiState()) }

    /** Opened from a card that knows the name and the photo. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPPersonLoadKnown() = captureTouchBoard {
        Person(PersonUiState(name = "John Leguizamo", image = IMAGE))
    }

    @Composable
    private fun Person(state: PersonUiState) = PersonScreen(state, object : PersonActions {})
}
