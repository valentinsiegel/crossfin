package dev.naison.crossfin.ui.show

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The show detail on a phone (PhShow1), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneShowScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    fun phShow1() = captureTouchBoard { Show(TouchShowScreenshotTest.NEW_GIRL) }

    /** Touch and hold on the line of episode 10. */
    @Test(timeout = TEST_TIMEOUT)
    fun hold() = captureTouchBoard {
        Show(TouchShowScreenshotTest.NEW_GIRL.copy(holding = ShowBoardsScreenshotTest.episode(10)))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun loading() = captureTouchBoard {
        Show(ShowUiState(known = TouchShowScreenshotTest.NEW_GIRL.show))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun seasonFailed() = captureTouchBoard {
        Show(TouchShowScreenshotTest.NEW_GIRL.copy(episodes = emptyList(), seasonFailed = true))
    }

    @Composable private fun Show(state: ShowUiState) = ShowScreen(state, object : ShowActions {})
}
