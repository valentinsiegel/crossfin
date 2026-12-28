package dev.naison.crossfin.ui.home

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.signin.SwitchUserWindow
import dev.naison.crossfin.ui.signin.UserTile
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One screenshot per phone board of Home (PhNavA, PhLibPick), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneHomeScreenshotTest {
    @Test(timeout = TEST_TIMEOUT) fun phNavA() = captureTouchBoard { Home() }

    /** The libraries, in the island. */
    @Test(timeout = TEST_TIMEOUT) fun phLibPick() = captureTouchBoard({ tap(211, 742) }) { Home() }

    @Test(timeout = TEST_TIMEOUT)
    fun loading() = captureTouchBoard { HomeScreen(HomeUiState(), object : HomeActions {}) }

    @Test(timeout = TEST_TIMEOUT) fun switchUser() = captureTouchBoard { SwitchUser() }

    @Composable
    private fun Home() =
        HomeScreen(
            HomeUiState(HomeBoardsScreenshotTest.CONTENT, userName = "Alex"),
            object : HomeActions {},
        )

    @Composable
    private fun SwitchUser() {
        Home()
        val names = listOf("Alex", "Sam", "A name that is much too long for one line of the window")
        SwitchUserWindow(
            "Home",
            names.mapIndexed { i, name -> UserTile(User("$i", name), current = i == 0) },
            {},
            {},
        )
    }
}
