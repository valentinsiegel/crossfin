package dev.naison.crossfin.ui.player

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING_POSITION
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.SCRUB
import kotlin.time.Duration.Companion.milliseconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * One screenshot per tablet board of the player (TbPlayer, TbPlayerMenu, TbPlayerScrub), and the
 * parts with no tablet board, which follow the TV's.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET_LANDSCAPE)
class TouchPlayerScreenshotTest {
    @Test(timeout = TEST_TIMEOUT) fun tbPlayer() = capture(PLAYING)

    @Test(timeout = TEST_TIMEOUT)
    fun tbPlayerMenu() =
        capture(
            PLAYING.copy(
                menu = PlayerMenu.Subtitles,
                subtitleIndex = 3,
                delayLine = DelayLine.Usable,
            ),
        )

    @Test(timeout = TEST_TIMEOUT) fun tbPlayerScrub() = capture(SCRUB.copy(scrub = Scrub(130, 1)))

    @Test(timeout = TEST_TIMEOUT)
    fun tbPlayerScrubStart() = capture(SCRUB.copy(scrub = Scrub(1, 1)))

    @Test(timeout = TEST_TIMEOUT)
    fun tbPlayerScrubEnd() = capture(SCRUB.copy(scrub = Scrub(334, 1)))

    @Test(timeout = TEST_TIMEOUT)
    fun tbPlayerScrubNone() = capture(PLAYING.copy(scrub = Scrub(130, 1)))

    /** The arrow button brings the rows. */
    @Test(timeout = TEST_TIMEOUT) fun tbPlayerInfo() = capture(PLAYING) { tap(640, 752) }

    /** No board: a list that scrolls, as PlSubsLong. */
    @Test(timeout = TEST_TIMEOUT)
    fun longMenu() =
        capture(
            PLAYING.copy(
                menu = PlayerMenu.Subtitles,
                subtitleIndex = 16,
                subtitles =
                    PlayerBoardsScreenshotTest.LANGUAGES.mapIndexed { i, name ->
                        TrackOption(i, name, null, "SRT")
                    },
            ),
        )

    /** No board: the gear's menu. */
    @Test(timeout = TEST_TIMEOUT) fun options() = capture(PLAYING.copy(menu = PlayerMenu.Options))

    /** No board: the TV's panel (PlayerDelay) at two thirds. */
    @Test(timeout = TEST_TIMEOUT)
    fun delay() = capture(PlayerBoardsScreenshotTest.DELAY.copy(subtitleDelay = 750.milliseconds))

    /** No board: the TV's Skip button and "Up next" card at two thirds. */
    @Test(timeout = TEST_TIMEOUT)
    fun upNext() =
        capture(PlayerBoardsScreenshotTest.SKIP.copy(upNext = PlayerBoardsScreenshotTest.UP_NEXT))

    private fun capture(
        state: PlayerUiState,
        before: ActivityScenario<ComponentActivity>.() -> Unit = {},
    ) = captureTouchBoard(before) { Player(state) }

    @Composable
    private fun Player(state: PlayerUiState) =
        PlayerScreen(
            state,
            object : PlayerActions {},
            position = { PLAYING_POSITION },
            skipFill = { 0.4f },
            upNextFill = { 0.4f },
        )
}
