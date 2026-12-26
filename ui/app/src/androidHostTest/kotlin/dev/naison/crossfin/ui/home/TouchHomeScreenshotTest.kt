package dev.naison.crossfin.ui.home

import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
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

    @androidx.compose.runtime.Composable
    private fun Home() =
        HomeScreen(HomeUiState(HomeBoardsScreenshotTest.CONTENT), object : HomeActions {})
}
