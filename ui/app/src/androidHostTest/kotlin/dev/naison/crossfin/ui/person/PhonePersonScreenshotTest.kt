package dev.naison.crossfin.ui.person

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest.Companion.BLACK
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest.Companion.LEGUIZAMO
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest.Companion.NOLAN
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The cast detail on a phone (PhPerson2), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhonePersonScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    fun phPerson2() = captureTouchBoard { Person(PersonUiState(LEGUIZAMO)) }

    /** A long biography, and roles in place of the characters. */
    @Test(timeout = TEST_TIMEOUT)
    fun director() = captureTouchBoard { Person(PersonUiState(NOLAN)) }

    @Test(timeout = TEST_TIMEOUT) fun noImage() = captureTouchBoard { Person(PersonUiState(BLACK)) }

    @Test(timeout = TEST_TIMEOUT) fun loading() = captureTouchBoard { Person(PersonUiState()) }

    @Composable
    private fun Person(state: PersonUiState) = PersonScreen(state, object : PersonActions {})
}
