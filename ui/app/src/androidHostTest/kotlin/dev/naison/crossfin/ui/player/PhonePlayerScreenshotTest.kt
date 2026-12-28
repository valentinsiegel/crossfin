package dev.naison.crossfin.ui.player

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.ui.PHONE_LANDSCAPE
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.IMAGE
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING_POSITION
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.SCRUB
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The player on a phone (PhPlay1, PhPlayMenu, PhPlayScrub), and the parts with no phone board. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_LANDSCAPE)
class PhonePlayerScreenshotTest {
    @Test(timeout = TEST_TIMEOUT) fun phPlay1() = capture(PLAYING)

    @Test(timeout = TEST_TIMEOUT)
    fun phPlayMenu() =
        capture(
            PLAYING.copy(
                menu = PlayerMenu.Subtitles,
                subtitleIndex = 3,
                delayLine = DelayLine.Usable,
            ),
        )

    @Test(timeout = TEST_TIMEOUT) fun phPlayScrub() = capture(SCRUB.copy(scrub = Scrub(130, 1)))

    @Test(timeout = TEST_TIMEOUT) fun scrubStart() = capture(SCRUB.copy(scrub = Scrub(1, 1)))

    @Test(timeout = TEST_TIMEOUT) fun scrubEnd() = capture(SCRUB.copy(scrub = Scrub(334, 1)))

    @Test(timeout = TEST_TIMEOUT) fun scrubNone() = capture(PLAYING.copy(scrub = Scrub(130, 1)))

    /** The arrow button brings the rows. */
    @Test(timeout = TEST_TIMEOUT) fun rows() = capture(PLAYING) { tap(400, 320) }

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

    /** No board: the TV's panel (PlayerDelay). */
    @Test(timeout = TEST_TIMEOUT)
    fun delay() = capture(PlayerBoardsScreenshotTest.DELAY.copy(subtitleDelay = 750.milliseconds))

    /** No board: the TV's Skip button and "Up next" card. */
    @Test(timeout = TEST_TIMEOUT)
    fun upNext() =
        capture(PlayerBoardsScreenshotTest.SKIP.copy(upNext = PlayerBoardsScreenshotTest.UP_NEXT))

    /** No board: the whole screen's "Up next" card. */
    @Test(timeout = TEST_TIMEOUT)
    fun upNextFull() =
        capture(
            PLAYING.copy(
                controls = false,
                upNext = PlayerBoardsScreenshotTest.UP_NEXT.copy(full = true),
            ),
        )

    /** No board: "Are you still watching?". */
    @Test(timeout = TEST_TIMEOUT)
    fun stillWatching() =
        capture(
            PLAYING.copy(
                controls = false,
                stillWatching =
                    StillWatching(
                        PlayerBoardsScreenshotTest.UP_NEXT.episode,
                        "Black Sails",
                        IMAGE,
                        45.seconds,
                    ),
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun upNextAlone() =
        capture(PLAYING.copy(controls = false, upNext = PlayerBoardsScreenshotTest.UP_NEXT))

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
