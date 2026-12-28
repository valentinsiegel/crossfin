package dev.naison.crossfin.ui.show

import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One screenshot per tablet board of the show detail (TbLShow, TbPShow), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchShowScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLShow() = captureTouchBoard { Show(NEW_GIRL) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPShow() = captureTouchBoard { Show(NEW_GIRL) }

    /** The episode to play is not started: "Play S4 E11" alone. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLShowPlay() = captureTouchBoard {
        Show(NEW_GIRL.copy(next = ShowBoardsScreenshotTest.episode(11)))
    }

    /** Touch and hold on the line of episode 10. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLShowHold() = captureTouchBoard {
        Show(NEW_GIRL.copy(holding = ShowBoardsScreenshotTest.episode(10)))
    }

    /** One season: no pill; Cast comes under the last line. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLShowOneSeason() = captureTouchBoard {
        val state = ShowBoardsScreenshotTest.WHEN_THEY_SEE_US
        Show(state.copy(next = state.current))
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPShowLoad() = captureTouchBoard { Show(ShowUiState(known = NEW_GIRL.show)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPShowSeasonLoads() = captureTouchBoard { Show(NEW_GIRL.copy(episodes = null)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPShowSeasonFailed() = captureTouchBoard {
        Show(NEW_GIRL.copy(episodes = emptyList(), seasonFailed = true))
    }

    @Composable private fun Show(state: ShowUiState) = ShowScreen(state, object : ShowActions {})

    internal companion object {
        /** The boards' texts: the show's summary, and the list from episode 9. */
        val NEW_GIRL =
            ShowBoardsScreenshotTest.NEW_GIRL.let { state ->
                state.copy(
                    show =
                        state.show!!.copy(
                            overview =
                                "After a bad break-up, Jess, an offbeat teacher, moves into a loft with three single men she " +
                                    "found online. They turn out to be the friends she needed.",
                        ),
                    episodes = state.episodes!!.drop(8),
                    next = state.current,
                )
            }
    }
}
