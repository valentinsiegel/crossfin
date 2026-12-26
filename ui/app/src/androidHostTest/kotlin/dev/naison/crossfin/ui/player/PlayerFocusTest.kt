package dev.naison.crossfin.ui.player

import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.cardBounds
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.FocusRingArea
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.ScreenShown
import dev.naison.crossfin.ui.design.Tv
import dev.naison.crossfin.ui.design.focusedAtStart
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING
import dev.naison.crossfin.ui.screenChange
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.testCoroutines
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Keys in the player (NavKeys, NavWin), with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class PlayerFocusTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val clicks = mutableListOf<String>()

    private var rowsShown = false
    private val actions =
        object : PlayerActions {
            var state by mutableStateOf(PLAYING.copy(controls = false))

            override fun rowsShown(shown: Boolean) {
                rowsShown = shown
            }

            override fun showControls() {
                clicks += "controls"
                state = state.copy(controls = true)
            }

            /**
             * As the view model: out of a list to its menu, out of a menu to the controls, then the
             * controls hide.
             */
            override fun back() {
                clicks += "back"
                state =
                    when (state.menu) {
                        PlayerMenu.Speed,
                        PlayerMenu.Quality -> state.copy(menu = PlayerMenu.Options)
                        PlayerMenu.SubtitleDelay -> state.copy(controls = false, menu = null)
                        null -> state.copy(controls = false)
                        else -> state.copy(menu = null)
                    }
            }

            override fun leavePlayer() {
                clicks += "leave"
            }

            override fun playPause() {
                clicks += "playPause"
            }

            override fun resume() {
                clicks += "resume"
            }

            override fun pause() {
                clicks += "pause"
            }

            override fun jumpBack() {
                clicks += "jumpBack"
            }

            override fun jumpForward() {
                clicks += "jumpForward"
            }

            override fun next() {
                clicks += "next"
            }

            override fun scrub(forward: Boolean, repeat: Boolean) {
                clicks += "scrub ${if (forward) "+" else "-"}${if (repeat) " held" else ""}"
            }

            override fun scrubReleased() {
                clicks += "released"
            }

            override fun chooseChapter(start: kotlin.time.Duration) {
                clicks += "chapter $start"
            }

            override fun skip() {
                clicks += "skip"
            }

            override fun playNow() {
                clicks += "playNow"
            }

            override fun dismissUpNext() {
                clicks += "dismiss"
            }

            override fun chooseSpeed(speed: Float) {
                clicks += "speed $speed"
            }

            override fun setSubtitleDelay(delay: kotlin.time.Duration) {
                clicks += "delay $delay"
                state = state.copy(subtitleDelay = delay)
            }

            override fun moveSubtitleDelay(later: Boolean, repeat: Boolean) {
                clicks += "delay ${if (later) "+" else "-"}${if (repeat) " held" else ""}"
            }

            override fun subtitleDelayReleased() {
                clicks += "delay released"
            }

            override fun openMenu(menu: PlayerMenu) {
                clicks += "menu $menu"
                state = state.copy(menu = menu)
            }

            override fun chooseAudio(index: Int) {
                clicks += "audio $index"
                state = state.copy(controls = false, menu = null)
            }

            override fun chooseSubtitle(index: Int?) {
                clicks += "subtitle $index"
                state = state.copy(controls = false, menu = null)
            }
        }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun withNothingOnScreenUpOrDownOnlyOpensTheControlsOnPlayPause() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        show(KeyEvent.KEYCODE_BACK)
        show(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "playPause", "back", "controls", "playPause"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun withNothingOnScreenLeftOrRightOnlyOpensTheControlsOnTheProgressBar() = player {
        show(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        show(KeyEvent.KEYCODE_BACK)
        show(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals(
            listOf("controls", "scrub +", "released", "back", "controls", "scrub -", "released"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backHidesTheControlsWhateverKeyOpenedThemAndTheNextKeyOpensThemAgain() = player {
        for (key in
            listOf(
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_DPAD_LEFT,
            )) {
            show(key)
            show(KeyEvent.KEYCODE_BACK)
        }
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            List(4) { listOf("controls", "back") }.flatten() + listOf("controls", "playPause"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromTheSpeedOrQualityListGoesToItsLineThenToTheGear() =
        player(PLAYING.copy(controls = true)) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 6)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            show(KeyEvent.KEYCODE_BACK)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_BACK)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_BACK)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_BACK)
            show(KeyEvent.KEYCODE_BACK)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                listOf(
                    "menu Options",
                    "menu Speed",
                    "back",
                    "menu Speed",
                    "back",
                    "menu Quality",
                    "back",
                    "menu Quality",
                    "back",
                    "back",
                    "menu Options",
                ),
                clicks,
            )
        }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromTheDelayPanelHidesTheControls() =
        player(PlayerBoardsScreenshotTest.DELAY.copy(subtitleDelay = 750.milliseconds)) {
            draw()
            show(KeyEvent.KEYCODE_BACK)
            show(KeyEvent.KEYCODE_DPAD_UP)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("back", "controls", "playPause"), clicks)
            assertEquals(750.milliseconds, actions.state.subtitleDelay)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theBackCaretLeavesThePlayer() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP, times = 2)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "leave"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun mediaKeysPlayPauseAndJumpWithTheControlsHiddenOrShown() = player {
        press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        press(KeyEvent.KEYCODE_MEDIA_PAUSE)
        press(KeyEvent.KEYCODE_MEDIA_PLAY)
        press(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        press(KeyEvent.KEYCODE_MEDIA_REWIND)
        draw()
        assertEquals(
            "the controls stay hidden",
            listOf("playPause", "pause", "resume", "jumpForward", "jumpBack"),
            clicks,
        )
        clicks.clear()
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
        press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            "the focus stays on Play/Pause",
            listOf("controls", "jumpForward", "playPause", "playPause"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldMediaKeyActsOnce() = player {
        hold(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, repeats = 3)
        hold(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, repeats = 3)
        hold(KeyEvent.KEYCODE_MEDIA_REWIND, repeats = 3)
        assertEquals(listOf("playPause", "jumpForward", "jumpBack"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun mediaKeysDoNothingWhileLoadingOnAFullScreenCardOrWhileAScrubJumpWaits() {
        val states =
            listOf(
                PLAYING.copy(controls = false, loading = true),
                PLAYING.copy(
                    controls = false,
                    stillWatching =
                        StillWatching(
                            PlayerBoardsScreenshotTest.UP_NEXT.episode,
                            "Black Sails",
                            null,
                            45.seconds,
                        ),
                ),
                PLAYING.copy(
                    controls = false,
                    upNext = PlayerBoardsScreenshotTest.UP_NEXT.copy(full = true),
                ),
                PlayerBoardsScreenshotTest.SCRUB.copy(scrub = Scrub(130, 1)),
            )
        for (state in states) player(state) {
            draw()
            press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            press(KeyEvent.KEYCODE_MEDIA_PLAY)
            press(KeyEvent.KEYCODE_MEDIA_PAUSE)
            press(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
            press(KeyEvent.KEYCODE_MEDIA_REWIND)
        }
        assertEquals(emptyList<String>(), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromTheChaptersHidesTheControls() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        show(KeyEvent.KEYCODE_DPAD_DOWN)
        show(KeyEvent.KEYCODE_BACK)
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "back", "controls", "playPause"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromTheSkipButtonOrTheSmallCardReachesTheBackHandler() {
        player(
            PLAYING.copy(
                controls = false,
                skip = SkipButton(dev.naison.crossfin.core.SegmentKind.Intro),
            ),
        ) {
            draw()
            show(KeyEvent.KEYCODE_BACK)
        }
        player(PLAYING.copy(controls = false, upNext = PlayerBoardsScreenshotTest.UP_NEXT)) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            show(KeyEvent.KEYCODE_BACK)
        }
        assertEquals(listOf("back", "back"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backOnTheBackCaretHidesTheControlsAndOkLeaves() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP, times = 2)
        show(KeyEvent.KEYCODE_BACK)
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP, times = 2)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "back", "controls", "leave"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun mediaKeysDoNothingInAMenu() =
        player(PLAYING.copy(controls = true, menu = PlayerMenu.Speed)) {
            draw()
            press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            press(KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
            press(KeyEvent.KEYCODE_MEDIA_REWIND)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("speed 1.0"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun okAlsoOpensTheControlsAndTheRowGoesLeftAndRight() = player {
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 5)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("controls", "jumpBack", "next", "menu Options"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun anUnavailableButtonIsSkipped() =
        player(PLAYING.copy(controls = false, previous = null)) {
            show(KeyEvent.KEYCODE_DPAD_UP)
            press(KeyEvent.KEYCODE_DPAD_LEFT, times = 2)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("controls", "jumpBack"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theAudioMenuOpensOnTheSelectedTrackAndOkApplies() =
        player(
            PLAYING.copy(
                controls = false,
                audio =
                    PLAYING.audio + TrackOption(2, "Commentary", "English", "Dolby Digital Stereo"),
            ),
        ) {
            show(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 4)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("controls", "menu Audio", "audio 1"), clicks)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 4)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                listOf("controls", "menu Audio", "audio 1", "controls", "menu Audio", "audio 2"),
                clicks,
            )
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theFocusStaysInTheSubtitlesMenuAndSkipsTheDimmedDelay() =
        player(PLAYING.copy(controls = false, subtitleIndex = null)) {
            show(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 5)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_UP, times = 2)
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_DOWN, times = 5)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("controls", "menu Subtitles", "subtitle 3"), clicks)
        }

    /**
     * A long subtitles menu opens on its selected line near the end: that line shows (board
     * PlSubsLong).
     */
    @Test(timeout = TEST_TIMEOUT)
    fun aLongSubtitlesMenuShowsItsSelectedLineNearTheEnd() =
        player(
            PLAYING.copy(
                controls = true,
                menu = PlayerMenu.Subtitles,
                subtitleIndex = 42,
                subtitles =
                    PlayerBoardsScreenshotTest.LANGUAGES.mapIndexed { i, name ->
                        TrackOption(i, name, null, "SRT")
                    },
            ),
        ) {
            draw()
            val line = focusedBounds()!!
            assertTrue("$line", line.top >= 0f && line.bottom <= 1080f)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("subtitle 42"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theDelayLineOfAPictureTrackIsSkipped() =
        player(
            PLAYING.copy(
                controls = true,
                menu = PlayerMenu.Subtitles,
                subtitles =
                    listOf(PLAYING.subtitles.first(), TrackOption(6, "French", null, "PGS")),
                subtitleIndex = 6,
                delayLine = DelayLine.ImageSize,
            ),
        ) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_DOWN, times = 2)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("subtitle 6"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheButtonsGoesToTheBarWhereLeftAndRightScrub() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        hold(KeyEvent.KEYCODE_DPAD_LEFT, repeats = 2)
        assertEquals(
            listOf(
                "controls",
                "scrub +",
                "released",
                "scrub -",
                "scrub - held",
                "scrub - held",
                "released",
            ),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldArrowWithNothingOnScreenOnlyOpensTheControls() = player {
        hold(KeyEvent.KEYCODE_DPAD_RIGHT, repeats = 3)
        draw()
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(
            "no scrub before the next press",
            listOf("controls", "scrub +", "released"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheButtonsGoesToThePlayingChapterAndOkJumps() =
        player(PLAYING.copy(controls = false, chapters = PlayerBoardsScreenshotTest.CHAPTERS)) {
            show(KeyEvent.KEYCODE_DPAD_UP)
            show(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("controls", clicks.first())
            assertEquals("chapter ${PlayerBoardsScreenshotTest.CHAPTERS[11].start}", clicks.last())
        }

    @Test(timeout = TEST_TIMEOUT)
    fun downGoesRowByRowUnderTheControlsAndUpComesBack() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        val tops =
            List(4) {
                show(KeyEvent.KEYCODE_DPAD_DOWN)
                focusedBounds()!!.top.roundToInt()
            }
        // PlayerChapters, PlGuests, PlCast; then nothing further down. A focused card is larger.
        assertEquals(listOf(638, 548, 708, 708), tops)
        assertTrue("the controls stay", rowsShown)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        show(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(tops[1], focusedBounds()!!.top.roundToInt())
        show(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals(tops[0], focusedBounds()!!.top.roundToInt())
        assertEquals("OK on a person does nothing", listOf("controls"), clicks)
        show(KeyEvent.KEYCODE_DPAD_UP)
        assertTrue("on the buttons", focusedBounds()!!.top in 960f..980f)
        assertFalse(rowsShown)
    }

    /** The guests are fewer than the buttons above them are wide. */
    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheLastButtonGoesToTheFirstRowWhateverItsLength() =
        player(PLAYING.copy(controls = true, chapters = emptyList())) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 6)
            show(KeyEvent.KEYCODE_DPAD_DOWN)
            val guest = focusedBounds()!!
            assertTrue("$guest", guest.left < 100f)
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            assertEquals("Left stops at the end of the row", guest, focusedBounds())
        }

    @Test(timeout = TEST_TIMEOUT)
    fun okOnTheArrowGoesToTheFirstRow() = player {
        show(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 3)
        show(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            listOf("controls", "chapter ${PlayerBoardsScreenshotTest.CHAPTERS[10].start}"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okOnTheSkipButtonSkipsAndAnArrowOpensTheControls() =
        player(
            PLAYING.copy(
                controls = false,
                skip = SkipButton(dev.naison.crossfin.core.SegmentKind.Intro),
            ),
        ) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(listOf("skip", "controls"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun leftAndRightMoveBetweenPlayNowAndDismiss() =
        player(PLAYING.copy(controls = false, upNext = PlayerBoardsScreenshotTest.UP_NEXT)) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(listOf("dismiss", "playNow", "controls"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theGearOpensItsMenuWhoseSpeedLineOpensTheSpeeds() =
        player(PLAYING.copy(controls = true)) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_RIGHT, times = 6)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("menu Options", "menu Speed", "speed 1.25"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theDelaySliderSendsPressesHeldKeysAndReleasesAndResetGoesBackToZero() =
        player(
            PLAYING.copy(
                controls = true,
                menu = PlayerMenu.SubtitleDelay,
                subtitleDelay = 100.milliseconds,
            ),
        ) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            hold(KeyEvent.KEYCODE_DPAD_LEFT, repeats = 2)
            press(KeyEvent.KEYCODE_DPAD_UP)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                listOf(
                    "delay +",
                    "delay released",
                    "delay -",
                    "delay - held",
                    "delay - held",
                    "delay released",
                    "delay 0s",
                ),
                clicks,
            )
        }

    // The Skip button and the small card over an open menu (owner's rule): the menu keeps the keys.

    @Test(timeout = TEST_TIMEOUT)
    fun theSmallCardShowsOverAnOpenMenuWhichKeepsOkAndBack() {
        val state =
            PLAYING.copy(
                controls = true,
                menu = PlayerMenu.Subtitles,
                upNext = PlayerBoardsScreenshotTest.UP_NEXT,
            )
        player(state) {
            draw()
            assertNotNull("the card shows over the menu", shown("Up next"))
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            show(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        player(state) {
            draw()
            show(KeyEvent.KEYCODE_BACK)
        }
        assertEquals(
            "OK and Back act in the menu, not on the card",
            listOf("subtitle 2", "back"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theSkipButtonShowsOverAnOpenMenuWhichKeepsOkAndBack() {
        val state =
            PLAYING.copy(
                controls = true,
                menu = PlayerMenu.Audio,
                skip = SkipButton(SegmentKind.Intro),
            )
        player(state) {
            draw()
            assertNotNull("the button shows over the menu", shown("Skip intro"))
            show(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        player(PlayerBoardsScreenshotTest.DELAY.copy(skip = SkipButton(SegmentKind.Intro))) {
            draw()
            assertNotNull("the button shows over the delay panel", shown("Skip intro"))
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            show(KeyEvent.KEYCODE_BACK)
        }
        assertEquals(
            "OK, Down and Back act in the menu, not on the button",
            listOf("audio 1", "delay +", "delay released", "back"),
            clicks,
        )
    }

    // The Skip button and the small card over the controls (owner's rule): the controls keep the
    // keys; once they hide, OK is theirs.

    @Test(timeout = TEST_TIMEOUT)
    fun theSkipButtonShowsOverTheControlsWhichKeepOkAndBack() {
        player(PLAYING.copy(controls = true, skip = SkipButton(SegmentKind.Intro))) {
            draw()
            assertNotNull("the button shows over the controls", shown("Skip intro"))
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_BACK)
            assertNotNull("the button stays once the controls hide", shown("Skip intro"))
            press(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        assertEquals(
            "OK on Play/Pause, Back hides the controls, OK on the button",
            listOf("playPause", "back", "skip"),
            clicks,
        )
        clicks.clear()
        player(
            PLAYING.copy(
                controls = true,
                menu = PlayerMenu.Audio,
                skip = SkipButton(SegmentKind.Intro),
            ),
        ) {
            draw()
            show(KeyEvent.KEYCODE_BACK)
            assertNotNull("the button shows over the controls", shown("Skip intro"))
            show(KeyEvent.KEYCODE_BACK)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        assertEquals(
            "Back: menu, then controls, then OK on the button",
            listOf("back", "back", "skip"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theSmallCardShowsOverTheControlsWhichKeepOkAndBack() {
        player(PLAYING.copy(controls = true, upNext = PlayerBoardsScreenshotTest.UP_NEXT)) {
            draw()
            assertNotNull("the card shows over the controls", shown("Up next"))
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            show(KeyEvent.KEYCODE_BACK)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
        }
        assertEquals(
            "OK on Play/Pause, Back hides the controls, OK on Play now",
            listOf("playPause", "back", "playNow"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theControlsShownWhenTheCreditsStartShowTheCardWhoseCountdownPlaysTheNext() {
        val (vm, playback, engine) =
            playingViewModel(MediaSegment(SegmentKind.Credits, 50.minutes, 55.minutes))
        Tv(Motion.Normal) {
                PlayerScreen(
                    vm.state.collectAsState().value,
                    vm,
                    position = { PlayerBoardsScreenshotTest.PLAYING_POSITION },
                )
            }
            .use { tv ->
                vm.showControls()
                tv.wait(500)
                engine.position = 50.minutes
                tv.wait(1000)
                assertTrue(vm.state.value.controls)
                assertNotNull(
                    "the card shows over the controls",
                    tv.withActivity { it.cardBounds("Up next") },
                )
                tv.wait(PlaybackSettings.SKIP_BUTTON_TIME.inWholeMilliseconds.toInt())
                assertEquals(
                    "prepare e7 0s a=null s=null",
                    playback.calls.last { it.startsWith("prepare") },
                )
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theControlsShownWhenAnIntroStartsShowTheSkipButtonWithItsCountdown() {
        val (vm, _, engine) =
            playingViewModel(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes))
        Tv(Motion.Normal) {
                PlayerScreen(
                    vm.state.collectAsState().value,
                    vm,
                    position = { PlayerBoardsScreenshotTest.PLAYING_POSITION },
                )
            }
            .use { tv ->
                vm.showControls()
                tv.wait(500)
                engine.position = 11.minutes
                tv.wait(1000)
                assertTrue(vm.state.value.controls)
                assertNotNull(
                    "the button shows over the controls",
                    tv.withActivity { it.cardBounds("Skip intro") },
                )
                tv.press(KeyEvent.KEYCODE_BACK)
                assertFalse("Back hides the controls", vm.state.value.controls)
                tv.wait(4000)
                assertNotNull("the button stays", tv.withActivity { it.cardBounds("Skip intro") })
                assertEquals(0.5f, vm.skipFill.value, 0.1f)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aMenuOpenWhenTheCreditsStartShowsTheCardWhoseCountdownPlaysTheNext() {
        val (vm, playback, engine) =
            playingViewModel(MediaSegment(SegmentKind.Credits, 50.minutes, 55.minutes))
        Tv(Motion.Normal) {
                PlayerScreen(
                    vm.state.collectAsState().value,
                    vm,
                    position = { PlayerBoardsScreenshotTest.PLAYING_POSITION },
                )
            }
            .use { tv ->
                vm.showControls()
                vm.openMenu(PlayerMenu.Audio)
                tv.wait(500)
                engine.position = 50.minutes
                tv.wait(1000)
                assertEquals(PlayerMenu.Audio, vm.state.value.menu)
                assertNotNull(
                    "the card shows over the menu",
                    tv.withActivity { it.cardBounds("Up next") },
                )
                tv.wait(PlaybackSettings.SKIP_BUTTON_TIME.inWholeMilliseconds.toInt())
                assertEquals(
                    "prepare e7 0s a=null s=null",
                    playback.calls.last { it.startsWith("prepare") },
                )
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aMenuOpenWhenAnIntroStartsShowsTheSkipButtonWithItsCountdown() {
        val (vm, _, engine) =
            playingViewModel(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes))
        Tv(Motion.Normal) {
                PlayerScreen(
                    vm.state.collectAsState().value,
                    vm,
                    position = { PlayerBoardsScreenshotTest.PLAYING_POSITION },
                )
            }
            .use { tv ->
                vm.showControls()
                vm.openMenu(PlayerMenu.Audio)
                tv.wait(500)
                engine.position = 11.minutes
                tv.wait(1000)
                assertNotNull(
                    "the button shows over the menu",
                    tv.withActivity { it.cardBounds("Skip intro") },
                )
                tv.wait(4000)
                assertEquals(0.5f, vm.skipFill.value, 0.1f)
                tv.press(KeyEvent.KEYCODE_BACK)
                assertEquals("Back closes the menu", null, vm.state.value.menu)
                assertTrue(vm.state.value.controls)
            }
    }

    private val store = ViewModelStore()

    /** e6 plays at [PlayerBoardsScreenshotTest.PLAYING_POSITION] with [segment]; e7 comes next. */
    private fun playingViewModel(
        segment: MediaSegment,
    ): Triple<PlayerViewModel, FakePlayback, FakeEngine> {
        val playback =
            FakePlayback().apply {
                neighboursAnswer = Outcome.Success(Neighbours(null, neighbour("e7")))
            }
        val engine = FakeEngine()
        val accounts = playerAccounts()
        val plan = playback.plan()
        val vm =
            newViewModel(store) {
                PlayerViewModel(
                    playback,
                    accounts,
                    FakeSettings(),
                    FakeImages,
                    playerStops,
                    engine,
                    "e6",
                    PlayerBoardsScreenshotTest.PLAYING_POSITION,
                    OPENING,
                    {},
                ) {}
            }
        shadowOf(Looper.getMainLooper()).idle()
        plan.complete(Outcome.Success(plan("p1")))
        playback
            .item("e6")
            .complete(Outcome.Success(playerItem("e6").copy(segments = listOf(segment))))
        shadowOf(Looper.getMainLooper()).idle()
        engine.ready()
        shadowOf(Looper.getMainLooper()).idle()
        return Triple(vm, playback, engine)
    }

    private var activity: ComponentActivity? = null

    /** Where the node whose first text is [text] is laid out, null when it is not on screen. */
    private fun shown(text: String) = activity!!.cardBounds(text)

    /** A key that changes what is on screen: Robolectric lays it out when something draws. */
    private fun Remote.show(code: Int) {
        press(code)
        draw()
    }

    /** Every text on screen. */
    private fun texts(): List<String> {
        fun roots(view: View): List<ViewRootForTest> =
            when (view) {
                is ViewRootForTest -> listOf(view)
                is ViewGroup -> (0 until view.childCount).flatMap { roots(view.getChildAt(it)) }
                else -> emptyList()
            }
        fun texts(node: SemanticsNode): List<String> =
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.children.flatMap(::texts)
        return roots(activity!!.window.decorView).flatMap {
            texts(it.semanticsOwner.rootSemanticsNode)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun thePlayingMarkOfTheChaptersFollowsThePlayback() {
        val chapters = PlayerBoardsScreenshotTest.CHAPTERS
        var position by mutableStateOf(chapters[2].start)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                activity = it
                it.setContent {
                    Board {
                        PlayerScreen(
                            PLAYING.copy(chapters = chapters),
                            actions,
                            position = { position },
                        )
                    }
                }
            }
            idle()
            fun playing() = texts().filter { "Playing" in it }
            assertEquals(listOf("${positionText(chapters[2].start)} · Playing"), playing())
            position = chapters[3].start
            idle()
            assertEquals(listOf("${positionText(chapters[3].start)} · Playing"), playing())
        }
    }

    /**
     * The player closes with a menu open (playback ends): the screen below takes the focus, the
     * menu does not keep it while the player leaves.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun closingWithAMenuOpenLetsTheScreenBelowTakeTheFocus() {
        actions.state = PLAYING.copy(controls = true, menu = PlayerMenu.Audio)
        var closed by mutableStateOf(false)
        Tv(Motion.Normal) {
                AnimatedContent(
                    closed,
                    transitionSpec = { screenChange(Motion.Normal, back = true) },
                ) { gone ->
                    ScreenShown(gone == closed) {
                        FocusRingArea {
                            if (gone) {
                                Button("Play", { clicks += "below" }, Modifier.focusedAtStart())
                            } else {
                                PlayerScreen(
                                    actions.state,
                                    actions,
                                    position = { PlayerBoardsScreenshotTest.PLAYING_POSITION },
                                )
                            }
                        }
                    }
                }
            }
            .use { tv ->
                tv.wait(500)
                closed = true
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
                assertEquals(listOf("below"), clicks)
            }
    }

    private fun player(
        state: PlayerUiState = PLAYING.copy(controls = false),
        test: Remote.() -> Unit,
    ) {
        actions.state = state
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                activity = it
                it.setContent {
                    Board {
                        PlayerScreen(
                            actions.state,
                            actions,
                            position = { PlayerBoardsScreenshotTest.PLAYING_POSITION },
                        )
                    }
                }
            }
            idle()
            Remote(scenario).test()
        }
    }
}
