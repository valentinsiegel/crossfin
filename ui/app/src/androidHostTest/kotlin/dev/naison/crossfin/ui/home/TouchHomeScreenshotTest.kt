package dev.naison.crossfin.ui.home

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.signin.SwitchUserWindow
import dev.naison.crossfin.ui.signin.UserTile
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One screenshot per tablet board of Home (TbLHome, TbPHome). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchHomeScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLHome() = captureTouchBoard { Home() }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPHome() = captureTouchBoard { Home() }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun swTbL2() = captureTouchBoard { SwitchUser() }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun swTbP2() = captureTouchBoard { SwitchUser() }

    /** No board: the library tabs keep a place beside the three buttons of a phone. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun phonePortrait() = captureTouchBoard { Home() }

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
