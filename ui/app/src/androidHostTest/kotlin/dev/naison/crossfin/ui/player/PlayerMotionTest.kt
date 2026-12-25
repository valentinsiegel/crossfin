package dev.naison.crossfin.ui.player

import android.graphics.Bitmap
import android.os.Looper
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.cardBounds
import dev.naison.crossfin.ui.design.AnOsd
import dev.naison.crossfin.ui.design.AnPlay
import dev.naison.crossfin.ui.design.AnPress
import dev.naison.crossfin.ui.design.AnScrub
import dev.naison.crossfin.ui.design.AnSkip
import dev.naison.crossfin.ui.design.AnStep
import dev.naison.crossfin.ui.design.AnTitle
import dev.naison.crossfin.ui.design.AnWin
import dev.naison.crossfin.ui.design.FLOW_CYCLE
import dev.naison.crossfin.ui.design.FRAME
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.Tv
import dev.naison.crossfin.ui.design.assertBetween
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.crop
import dev.naison.crossfin.ui.design.picture
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.design.releasePictures
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.PLAYING_POSITION
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.SCRUB
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest.Companion.UP_NEXT
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.testCoroutines
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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

/**
 * The player's animations (HandNew9, HandNew11, HandNew12) on the test clock: while each plays the
 * picture lies between the start and the end; once its time is over it is the picture of the same
 * scene with no animation. Keys pressed meanwhile act on what the state says is on screen; a held
 * key does not animate; nothing keeps running once the player has gone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class PlayerMotionTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val clicks = mutableListOf<String>()
    private var open by mutableStateOf(true)

    /**
     * As the view model, for the keys: Back steps out, then hides the controls, then does nothing
     * (the leave is not tested here).
     */
    private val actions =
        object : PlayerActions {
            var state by mutableStateOf(PLAYING.copy(controls = false))

            override fun showControls() {
                clicks += "controls"
                state = state.copy(controls = true)
            }

            override fun back() {
                clicks += "back"
                state =
                    when (state.menu) {
                        PlayerMenu.Speed,
                        PlayerMenu.Quality -> state.copy(menu = PlayerMenu.Options)
                        PlayerMenu.SubtitleDelay -> state.copy(controls = false, menu = null)
                        null -> state.copy(controls = false, scrub = null)
                        else -> state.copy(menu = null)
                    }
            }

            override fun playPause() {
                clicks += "playPause"
            }

            override fun jumpForward() {
                clicks += "jumpForward"
            }

            override fun skip() {
                clicks += "skip"
                state = state.copy(skip = null)
            }

            override fun openMenu(menu: PlayerMenu) {
                clicks += "menu $menu"
                state = state.copy(menu = menu)
            }

            override fun chooseAudio(index: Int) {
                clicks += "audio $index"
                state = state.copy(controls = false, menu = null)
            }

            override fun scrub(forward: Boolean, repeat: Boolean) {
                clicks += "scrub${if (repeat) " held" else ""}"
                val step = if (repeat) 3 else 1
                val from = state.scrub?.index ?: 104
                state = state.copy(scrub = Scrub(from + if (forward) step else -step, step))
            }

            override fun scrubReleased() {
                state = state.copy(scrub = state.scrub?.copy(step = 1))
            }
        }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @After
    fun tearDown() {
        releasePictures()
    }

    @Composable
    private fun Player() {
        if (open) PlayerScreen(actions.state, actions, position = { PLAYING_POSITION })
    }

    /**
     * The player with a fake subtitle: a magenta block at the left edge, where nothing else is
     * drawn.
     */
    @Composable
    private fun PlayerWithSubtitle() {
        PlayerScreen(actions.state, actions, position = { PLAYING_POSITION }) { bottom ->
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.align(Alignment.BottomStart)
                        .padding(bottom = bottom.bp)
                        .size(40.bp)
                        .background(androidx.compose.ui.graphics.Color.Magenta),
                )
            }
        }
    }

    /**
     * The bottom edge of the fake subtitle on screen, px from the top: the column of pixels at x 10
     * is enough.
     */
    private fun Tv.subtitleBottom(): Int {
        val column = picture(intArrayOf(10, 0, 1, 1080))
        val bottom =
            (column.height - 1 downTo 0).first { y ->
                val c = column.getPixel(0, y)
                android.graphics.Color.red(c) > 128 &&
                    android.graphics.Color.blue(c) > 128 &&
                    android.graphics.Color.green(c) < 64
            }
        column.recycle()
        return bottom
    }

    /** The bottom edge of the fake subtitle at each frame of [millis]. */
    private fun Tv.subtitleFrames(millis: Int): List<Int> =
        (0 until millis / FRAME).map {
            wait(FRAME)
            subtitleBottom()
        }

    /** The settled picture with no animation of [state], after [keys]. */
    private fun still(state: PlayerUiState, keys: Tv.() -> Unit = {}): Bitmap {
        actions.state = state
        return picture(null, { Player() }, keys)
    }

    /**
     * At [motion], from [from], [change] starts an animation of [millis]: half-way between, then
     * the still end.
     */
    private fun plays(
        motion: Motion,
        millis: Int,
        from: PlayerUiState,
        before: Tv.() -> Unit = {},
        change: Tv.() -> Unit,
    ) {
        val start = still(from, before)
        val end =
            still(from) {
                before()
                wait(1000)
                change()
            }
        actions.state = from
        Tv(motion) { Player() }
            .use { tv ->
                tv.before()
                tv.wait(1000)
                tv.change()
                tv.wait(millis / 2)
                assertBetween(start, end, tv.picture())
                tv.wait(millis / 2 + 6 * FRAME)
                assertTrue("Ends as with no animation", end.sameAs(tv.picture()))
            }
    }

    /** At [motion], from [from], [change] shows its end at once. */
    private fun atOnce(
        motion: Motion,
        from: PlayerUiState,
        before: Tv.() -> Unit = {},
        change: Tv.() -> Unit,
    ) {
        val end =
            still(from) {
                before()
                wait(1000)
                change()
            }
        actions.state = from
        Tv(motion) { Player() }
            .use { tv ->
                tv.before()
                tv.wait(1000)
                tv.change()
                tv.wait(3 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    private fun nothingRuns(): Boolean = runBlocking {
        Recomposer.runningRecomposers.value.all { it.state.first() == Recomposer.State.Idle }
    }

    // Controls (AnOsdMin, AnOsdNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theControlsSlideInAndOutAtNormal() {
        plays(Motion.Normal, AnOsd.NORMAL_IN, PLAYING.copy(controls = false)) {
            press(KeyEvent.KEYCODE_DPAD_UP)
        }
        plays(Motion.Normal, AnOsd.NORMAL_OUT, PLAYING) { press(KeyEvent.KEYCODE_BACK) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theControlsFadeInAndOutAtMinimal() {
        plays(Motion.Minimal, AnOsd.MINIMAL_IN, PLAYING.copy(controls = false)) {
            press(KeyEvent.KEYCODE_DPAD_UP)
        }
        plays(Motion.Minimal, AnOsd.MINIMAL_OUT, PLAYING) { press(KeyEvent.KEYCODE_BACK) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun keysDuringTheFadeOutActAsIfTheControlsHadGone() {
        for (motion in listOf(Motion.Normal, Motion.Minimal)) {
            val shown = still(PLAYING)
            clicks.clear()
            actions.state = PLAYING
            Tv(motion) { Player() }
                .use { tv ->
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(AnOsd.NORMAL_OUT / 3)
                    tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                    assertEquals(
                        "OK opens the controls, it does not press Play/Pause",
                        listOf("back", "controls"),
                        clicks,
                    )
                    tv.wait(AnOsd.NORMAL_IN + 6 * FRAME)
                    assertTrue(
                        "Back where they were, focus on Play/Pause",
                        shown.sameAs(tv.picture()),
                    )
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(AnOsd.NORMAL_OUT / 3)
                    tv.press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                    tv.press(KeyEvent.KEYCODE_BACK)
                    assertEquals(listOf("back", "controls", "back", "playPause", "back"), clicks)
                    assertFalse(
                        "Back during the fade-out does not bring them back",
                        actions.state.controls,
                    )
                    tv.wait(AnOsd.NORMAL_OUT / 3)
                    tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                    assertEquals("controls", clicks.last())
                }
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun arrowsAndOkDuringTheFadeInActOnTheButtons() {
        actions.state = PLAYING.copy(controls = false)
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(4 * FRAME)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(OK_DONE)
                assertEquals(listOf("controls", "jumpForward"), clicks)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theSubtitleMovesWithTheControlsAndNeverJumpsBack() {
        val low = 1080 - subtitleBottom(SubtitlePosition.Low) - 1
        val high = 1080 - PlaybackDefaults.SUBTITLE_BOTTOM_RAISED - 1
        for (motion in listOf(Motion.Normal, Motion.Minimal)) {
            actions.state = PLAYING.copy(controls = false)
            Tv(motion) { PlayerWithSubtitle() }
                .use { tv ->
                    assertEquals(low, tv.subtitleBottom())
                    tv.press(KeyEvent.KEYCODE_DPAD_UP)
                    val show = tv.subtitleFrames(AnOsd.NORMAL_OUT + 6 * FRAME)
                    assertEquals("$motion: up with the controls $show", high, show.last())
                    assertTrue(
                        "$motion: show $show",
                        show.zipWithNext().all { (a, b) -> b <= a } && show.all { it in high..low },
                    )
                    tv.press(KeyEvent.KEYCODE_BACK)
                    val hide = tv.subtitleFrames(AnOsd.NORMAL_OUT + 6 * FRAME)
                    assertEquals("$motion: down once they have gone $hide", low, hide.last())
                    assertTrue(
                        "$motion: hide $hide",
                        hide.zipWithNext().all { (a, b) -> b >= a } && hide.all { it in high..low },
                    )
                }
        }
    }

    // The 1 s after the controls hide by themselves (owner's rule), at both levels, with the view
    // model.

    @Test(timeout = TEST_TIMEOUT)
    fun backIsIgnoredForOneSecondAfterTheControlsHideByThemselvesAndOtherKeysShowThem() {
        for (motion in listOf(Motion.Normal, Motion.Minimal)) {
            val exits = mutableListOf<PlayerExit>()
            val vm = playingViewModel(exits)
            Tv(motion) {
                    PlayerScreen(
                        vm.state.collectAsState().value,
                        vm,
                        position = { PLAYING_POSITION },
                    )
                }
                .use { tv ->
                    tv.press(KeyEvent.KEYCODE_DPAD_UP)
                    tv.wait(PlayerViewModel.CONTROLS_TIME.inWholeMilliseconds.toInt() + FRAME)
                    assertFalse("hidden by the timer", vm.state.value.controls)
                    tv.wait(AnOsd.NORMAL_OUT / 3)
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(FRAME)
                    assertFalse(
                        "Back during the fade-out does not bring them back",
                        vm.state.value.controls,
                    )
                    tv.wait(800)
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(FRAME)
                    assertTrue("0.9 s after: ignored", exits.isEmpty())
                    tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                    tv.wait(FRAME)
                    assertTrue(
                        "An arrow during the second shows the controls",
                        vm.state.value.controls,
                    )
                    tv.wait(PlayerViewModel.CONTROLS_TIME.inWholeMilliseconds.toInt() + FRAME)
                    tv.wait(300)
                    tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                    tv.wait(FRAME)
                    assertTrue("OK during the second shows the controls", vm.state.value.controls)
                    tv.wait(PlayerViewModel.CONTROLS_TIME.inWholeMilliseconds.toInt() + 1100)
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(FRAME)
                    assertEquals("1.1 s after: Back leaves", 1, exits.size)
                }
            store.clear()
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aBackPressedWithinTheSecondIsIgnoredWhateverTheTimeOfItsRelease() {
        val exits = mutableListOf<PlayerExit>()
        val vm = playingViewModel(exits)
        Tv(Motion.Normal) {
                PlayerScreen(vm.state.collectAsState().value, vm, position = { PLAYING_POSITION })
            }
            .use { tv ->
                val controlsTime = PlayerViewModel.CONTROLS_TIME.inWholeMilliseconds.toInt()
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(controlsTime)
                assertFalse("hidden by the timer", vm.state.value.controls)
                tv.wait(950)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
                tv.wait(100)
                tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)
                tv.wait(FRAME)
                assertTrue("pressed at 0.95 s, released at 1.05 s: ignored", exits.isEmpty())
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(controlsTime)
                assertFalse(vm.state.value.controls)
                tv.wait(500)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
                tv.wait(1000)
                tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)
                tv.wait(FRAME)
                assertTrue("held across the second: ignored", exits.isEmpty())
                tv.press(KeyEvent.KEYCODE_BACK)
                tv.wait(FRAME)
                assertEquals("pressed after the second: leaves", 1, exits.size)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theHalfSecondAfterAHideByBackCountsFromThePress() {
        val exits = mutableListOf<PlayerExit>()
        val vm = playingViewModel(exits)
        Tv(Motion.Normal) {
                PlayerScreen(vm.state.collectAsState().value, vm, position = { PLAYING_POSITION })
            }
            .use { tv ->
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(AnOsd.NORMAL_IN)
                tv.press(KeyEvent.KEYCODE_BACK)
                assertFalse(vm.state.value.controls)
                tv.wait(450)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
                tv.wait(100)
                tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)
                tv.wait(FRAME)
                assertTrue("pressed at 0.45 s, released at 0.55 s: ignored", exits.isEmpty())
                tv.press(KeyEvent.KEYCODE_BACK)
                tv.wait(FRAME)
                assertEquals("pressed at 0.57 s: leaves", 1, exits.size)
            }
    }

    private val store = ViewModelStore()

    private fun playingViewModel(exits: MutableList<PlayerExit>): PlayerViewModel {
        val playback = FakePlayback()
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
                    PLAYING_POSITION,
                    OPENING,
                    {},
                ) {
                    exits += it
                }
            }
        shadowOf(Looper.getMainLooper()).idle()
        plan.complete(Outcome.Success(plan("p1")))
        playback.item("e6").complete(Outcome.Success(playerItem("e6")))
        shadowOf(Looper.getMainLooper()).idle()
        engine.ready()
        shadowOf(Looper.getMainLooper()).idle()
        return vm
    }

    // Menus (AnWinMin, AnWinNorm, AnWinKeyNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun aMenuGrowsOutOfItsButtonAtNormal() {
        plays(Motion.Normal, AnWin.NORMAL_IN, PLAYING) { actions.openMenu(PlayerMenu.Audio) }
        plays(Motion.Normal, AnWin.NORMAL_OUT, PLAYING.copy(menu = PlayerMenu.Audio)) {
            press(KeyEvent.KEYCODE_BACK)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aMenuFadesAtMinimal() {
        plays(Motion.Minimal, AnWin.MINIMAL, PLAYING) { actions.openMenu(PlayerMenu.Subtitles) }
        plays(Motion.Minimal, AnWin.MINIMAL, PLAYING.copy(menu = PlayerMenu.Subtitles)) {
            press(KeyEvent.KEYCODE_BACK)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theDelayPanelOpensAndClosesAsAMenu() {
        plays(
            Motion.Normal,
            AnWin.NORMAL_IN,
            PLAYING.copy(menu = PlayerMenu.Subtitles, delayLine = DelayLine.Usable),
        ) {
            actions.openMenu(PlayerMenu.SubtitleDelay)
        }
        plays(Motion.Normal, AnOsd.NORMAL_OUT, PlayerBoardsScreenshotTest.DELAY) {
            press(KeyEvent.KEYCODE_BACK)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okAndBackActAtOnceWhileAMenuOpens() {
        val controls =
            still(PLAYING) {
                press(KeyEvent.KEYCODE_DPAD_RIGHT)
                press(KeyEvent.KEYCODE_DPAD_RIGHT)
                press(KeyEvent.KEYCODE_DPAD_RIGHT)
            }
        clicks.clear()
        actions.state = PLAYING
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                repeat(3) { tv.press(KeyEvent.KEYCODE_DPAD_RIGHT) }
                tv.wait(AnWin.NORMAL_OUT)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(OK_DONE)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(OK_DONE)
                assertEquals(
                    "OK on the menu's line while it grows",
                    listOf("menu Audio", "audio 1"),
                    clicks,
                )
                tv.wait(AnOsd.NORMAL_OUT)
                clicks.clear()
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(AnOsd.NORMAL_IN)
                repeat(3) { tv.press(KeyEvent.KEYCODE_DPAD_RIGHT) }
                tv.wait(AnWin.NORMAL_OUT)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(OK_DONE)
                tv.press(KeyEvent.KEYCODE_BACK)
                assertEquals(null, actions.state.menu)
                tv.wait(AnWin.NORMAL_OUT + 6 * FRAME)
                assertTrue("Closed, focus back on its button", controls.sameAs(tv.picture()))
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(OK_DONE)
                assertEquals(listOf("controls", "menu Audio", "back", "menu Audio"), clicks)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun keysWhileAMenuClosesGoToTheControls() {
        actions.state = PLAYING.copy(menu = PlayerMenu.Audio)
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                tv.wait(AnWin.NORMAL_IN)
                tv.press(KeyEvent.KEYCODE_BACK)
                tv.wait(4 * FRAME)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(OK_DONE)
                assertEquals(listOf("back", "menu Subtitles"), clicks)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theSpeedListReplacesTheGearsMenuAndBackReopensIt() {
        plays(Motion.Normal, AnWin.NORMAL_IN, PLAYING.copy(menu = PlayerMenu.Options)) {
            actions.openMenu(PlayerMenu.Speed)
        }
        plays(Motion.Normal, AnWin.NORMAL_IN, PLAYING.copy(menu = PlayerMenu.Speed)) {
            press(KeyEvent.KEYCODE_BACK)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theControlsGoWhenTheDelayPanelOpens() {
        for ((motion, millis) in
            listOf(Motion.Normal to AnOsd.NORMAL_OUT, Motion.Minimal to AnOsd.MINIMAL_OUT)) {
            val from = PLAYING.copy(menu = PlayerMenu.Subtitles, delayLine = DelayLine.Usable)
            val start = still(from).topPart()
            val end = still(from) { actions.openMenu(PlayerMenu.SubtitleDelay) }.topPart()
            actions.state = from
            Tv(motion) { Player() }
                .use { tv ->
                    tv.wait(1000)
                    actions.openMenu(PlayerMenu.SubtitleDelay)
                    tv.wait(millis / 2)
                    assertBetween(start, end, tv.picture().topPart())
                    tv.wait(millis / 2 + 6 * FRAME)
                    assertTrue(
                        "$motion: ends as with no animation",
                        end.sameAs(tv.picture().topPart()),
                    )
                }
        }
    }

    /** The top part of the controls: title, clock, back caret. */
    private fun Bitmap.topPart() = crop(intArrayOf(0, 0, width, 260))

    // Skip button and small card (AnSkipMin, AnSkipNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theSkipButtonSlidesInAndOutAtNormal() {
        val skip = SkipButton(SegmentKind.Intro)
        plays(Motion.Normal, AnSkip.NORMAL_IN, PLAYING.copy(controls = false)) {
            actions.state = actions.state.copy(skip = skip)
        }
        plays(Motion.Normal, AnSkip.NORMAL_OUT, PLAYING.copy(controls = false, skip = skip)) {
            actions.state = actions.state.copy(skip = null)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theSkipButtonAndTheCardFadeAtMinimal() {
        plays(Motion.Minimal, AnSkip.MINIMAL, PLAYING.copy(controls = false)) {
            actions.state = actions.state.copy(skip = SkipButton(SegmentKind.Intro))
        }
        plays(Motion.Minimal, AnSkip.MINIMAL, PLAYING.copy(controls = false)) {
            actions.state = actions.state.copy(upNext = UP_NEXT)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theSmallCardSlidesInAtNormal() =
        plays(Motion.Normal, AnSkip.NORMAL_IN, PLAYING.copy(controls = false)) {
            actions.state = actions.state.copy(upNext = UP_NEXT)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun keysDuringTheSkipButtonsSlideActAtOnce() {
        actions.state = PLAYING.copy(controls = false)
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                actions.state = actions.state.copy(skip = SkipButton(SegmentKind.Intro))
                tv.wait(AnSkip.NORMAL_IN / 3)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(OK_DONE)
                assertEquals(listOf("skip"), clicks)
                actions.state = actions.state.copy(skip = SkipButton(SegmentKind.Credits))
                tv.wait(AnSkip.NORMAL_IN / 3)
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                assertEquals(listOf("skip", "controls"), clicks)
                tv.wait(AnOsd.NORMAL_IN + FRAME)
                tv.press(KeyEvent.KEYCODE_BACK)
                tv.wait(AnSkip.NORMAL_IN / 3)
                tv.press(KeyEvent.KEYCODE_BACK)
                assertEquals(
                    "Back reaches the screen over the button",
                    listOf("skip", "controls", "back", "back"),
                    clicks,
                )
            }
    }

    /**
     * The controls show and hide over the Skip button and the small card: these stay, and come back
     * to their focused place (owner's rule).
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theSkipButtonAndTheCardStayWhileTheControlsShowAndHide() {
        for (motion in listOf(Motion.Normal, Motion.Minimal)) {
            for ((state, text) in
                listOf(
                    PLAYING.copy(controls = false, skip = SkipButton(SegmentKind.Intro)) to
                        "Skip intro",
                    PLAYING.copy(controls = false, upNext = UP_NEXT) to "Up next",
                )) {
                actions.state = state
                Tv(motion) { Player() }
                    .use { tv ->
                        tv.wait(1000)
                        val place = tv.withActivity { it.cardBounds(text) }
                        assertNotNull(place)
                        tv.press(KeyEvent.KEYCODE_DPAD_UP)
                        tv.wait(AnOsd.NORMAL_IN + AnSkip.NORMAL_OUT + 6 * FRAME)
                        assertTrue(actions.state.controls)
                        // Not focused: its bounds differ from the focused ones.
                        assertNotNull(
                            "$text over the controls at $motion",
                            tv.withActivity { it.cardBounds(text) },
                        )
                        tv.press(KeyEvent.KEYCODE_BACK)
                        tv.wait(AnOsd.NORMAL_OUT + 6 * FRAME)
                        assertEquals(
                            "$text once the controls hide at $motion",
                            place,
                            tv.withActivity { it.cardBounds(text) },
                        )
                    }
            }
        }
    }

    // Playback starts (AnPlayMin, AnPlayNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theVideoFadesInOverTheLoadingScreenAtNormal() {
        open = false
        val loading = PLAYING.copy(controls = false, loading = true)
        val start =
            still(loading) {
                open = true
                wait(FRAME)
            }
        val end =
            still(loading) {
                open = true
                wait(FRAME)
                actions.state = actions.state.copy(loading = false)
            }
        open = false
        actions.state = loading
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                open = true
                tv.wait(500)
                actions.state = actions.state.copy(loading = false)
                tv.wait(AnPlay.NORMAL / 2)
                assertFalse(start.sameAs(tv.picture()) || end.sameAs(tv.picture()))
                tv.wait(AnPlay.NORMAL / 2 + 6 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theVideoReplacesTheLoadingScreenAtOnceAtMinimal() {
        open = false
        val loading = PLAYING.copy(controls = false, loading = true)
        val end =
            still(loading) {
                open = true
                wait(FRAME)
                actions.state = actions.state.copy(loading = false)
            }
        open = false
        actions.state = loading
        Tv(Motion.Minimal) { Player() }
            .use { tv ->
                open = true
                tv.wait(500)
                actions.state = actions.state.copy(loading = false)
                tv.wait(3 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theLoadingArcGrowsAndShrinksOnlyWithAnimations() {
        for (motion in listOf(Motion.Normal, Motion.Minimal, null)) {
            open = false
            actions.state = PLAYING.copy(controls = false, loading = true, title = null)
            Tv(motion) { Player() }
                .use { tv ->
                    fun arcPixels(): Int {
                        val arc = tv.picture(intArrayOf(924, 504, 72, 72))
                        val pixels = IntArray(72 * 72)
                        arc.getPixels(pixels, 0, 72, 0, 0, 72, 72)
                        arc.recycle()
                        return pixels.count { android.graphics.Color.blue(it) > 100 }
                    }
                    open = true
                    tv.wait(100)
                    val start = arcPixels()
                    tv.wait(FLOW_CYCLE / 2)
                    val middle = arcPixels()
                    tv.wait(FLOW_CYCLE / 2)
                    val end = arcPixels()
                    assertTrue("Visible at $motion", start > 0)
                    if (motion == null) {
                        assertEquals(start, middle)
                        assertEquals(start, end)
                    } else {
                        assertTrue("Grows at $motion", middle > 2 * start)
                        assertTrue("Shrinks at $motion", middle > 2 * end)
                    }
                }
        }
    }

    // Scrubbing (AnScrubMin, AnScrubNorm, AnStepMin, AnStepNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun scrubbingStartsAndEndsAtNormal() {
        // Scrubbing starts on the progress bar.
        plays(Motion.Normal, AnScrub.NORMAL, SCRUB, { press(KeyEvent.KEYCODE_DPAD_UP) }) {
            actions.state = actions.state.copy(scrub = Scrub(130, 1))
        }
        plays(Motion.Normal, AnScrub.NORMAL, SCRUB.copy(scrub = Scrub(130, 1))) {
            actions.state = actions.state.copy(scrub = null)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun scrubbingStartsAndEndsAtOnceAtMinimal() {
        atOnce(Motion.Minimal, SCRUB, { press(KeyEvent.KEYCODE_DPAD_UP) }) {
            actions.state = actions.state.copy(scrub = Scrub(130, 1))
        }
        atOnce(Motion.Minimal, SCRUB.copy(scrub = Scrub(130, 1))) {
            actions.state = actions.state.copy(scrub = null)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theBarAndTheTimesFadeToTheirScrubbingPlaceAtNormal() {
        val start = still(SCRUB) { press(KeyEvent.KEYCODE_DPAD_UP) }.scrubTimes()
        val end =
            still(SCRUB) {
                    press(KeyEvent.KEYCODE_DPAD_UP)
                    wait(1000)
                    actions.state = actions.state.copy(scrub = Scrub(130, 1))
                }
                .scrubTimes()
        actions.state = SCRUB
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(1000)
                actions.state = actions.state.copy(scrub = Scrub(130, 1))
                tv.wait(AnScrub.NORMAL / 2)
                assertBetween(start, end, tv.picture().scrubTimes())
            }
    }

    /** Where the playing position shows while scrubbing (ScrubB). */
    private fun Bitmap.scrubTimes() = crop(intArrayOf(96, 934, 200, 30))

    @Test(timeout = TEST_TIMEOUT)
    fun withoutPicturesScrubbingStartsAndEndsAtOnceAtNormal() {
        atOnce(Motion.Normal, PLAYING, { press(KeyEvent.KEYCODE_DPAD_UP) }) {
            actions.state = actions.state.copy(scrub = Scrub(104, 1))
        }
        atOnce(Motion.Normal, PLAYING.copy(scrub = Scrub(104, 1))) {
            actions.state = actions.state.copy(scrub = null)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theFirstPressAfterAHeldKeySlides() {
        val start = still(SCRUB.copy(scrub = Scrub(134, 1)))
        val end = still(SCRUB.copy(scrub = Scrub(135, 1)))
        actions.state = SCRUB.copy(scrub = Scrub(130, 1))
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                tv.wait(FRAME)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat = 1)
                tv.wait(2 * FRAME)
                tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.wait(AnStep.NORMAL + 4 * FRAME)
                assertEquals(Scrub(134, 1), actions.state.scrub)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                assertEquals(Scrub(135, 1), actions.state.scrub)
                tv.wait(FRAME)
                assertFalse("No jump to the end first", end.sameAs(tv.picture()))
                tv.wait(AnStep.NORMAL / 2 - FRAME)
                assertBetween(start, end, tv.picture())
                tv.wait(AnStep.NORMAL / 2 + 4 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun oneStepSlidesThePicturesAtNormal() {
        val from = SCRUB.copy(scrub = Scrub(130, 1))
        val start = still(from)
        val end = still(from) { actions.state = actions.state.copy(scrub = Scrub(131, 1)) }
        actions.state = from
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                actions.state = actions.state.copy(scrub = Scrub(131, 1))
                tv.wait(FRAME)
                assertFalse("No jump to the end first", end.sameAs(tv.picture()))
                tv.wait(AnStep.NORMAL / 2 - FRAME)
                assertBetween(start, end, tv.picture())
                tv.wait(AnStep.NORMAL / 2 + 4 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun oneStepJumpsAtMinimal() =
        atOnce(Motion.Minimal, SCRUB.copy(scrub = Scrub(130, 1))) {
            actions.state = actions.state.copy(scrub = Scrub(131, 1))
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldKeyStepsAtOnceAndAPressDuringAStepActsAtOnce() {
        val held = still(SCRUB.copy(scrub = Scrub(134, 3)))
        val twice = still(SCRUB.copy(scrub = Scrub(132, 1)))
        actions.state = SCRUB.copy(controls = false)
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.wait(AnOsd.NORMAL_IN + FRAME)
                actions.state = actions.state.copy(scrub = Scrub(130, 1))
                tv.wait(AnScrub.NORMAL + FRAME)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.wait(AnStep.NORMAL / 3)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                assertEquals(132, actions.state.scrub?.index)
                tv.wait(AnStep.NORMAL + 4 * FRAME)
                assertTrue(twice.sameAs(tv.picture()))
                actions.state = actions.state.copy(scrub = Scrub(131, 1))
                tv.wait(AnStep.NORMAL + 4 * FRAME)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat = 1)
                assertEquals(Scrub(135, 3), actions.state.scrub)
                actions.state = actions.state.copy(scrub = Scrub(134, 3))
                tv.wait(2 * FRAME)
                assertTrue("A held key: no slide", held.sameAs(tv.picture()))
                tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT)
            }
    }

    // Long title (AnTitleMin, AnTitleNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun aLongTitleScrollsOnceToItsEndAtNormalAndAgainWhenTheControlsShowAgain() {
        actions.state = LONG.copy(controls = false)
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(AnOsd.NORMAL_IN + 6 * FRAME)
                val start = tv.picture()
                tv.wait(AnTitle.NORMAL_DELAY - AnOsd.NORMAL_IN - 7 * FRAME)
                assertTrue("It waits", start.sameAs(tv.picture()))
                tv.wait(AnTitle.NORMAL_SCROLL / 2)
                val middle = tv.picture()
                tv.wait(AnTitle.NORMAL_SCROLL / 2 + 4 * FRAME)
                val end = tv.picture()
                assertBetween(start, end, middle)
                tv.wait(1000)
                assertTrue("It stays at its end", end.sameAs(tv.picture()))
                tv.press(KeyEvent.KEYCODE_BACK)
                tv.wait(AnOsd.NORMAL_OUT + FRAME)
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(AnOsd.NORMAL_IN + 6 * FRAME)
                assertTrue("From its start again", start.sameAs(tv.picture()))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aLongTitleEndsWithDotsAtMinimalAndAShortOneIsTheSameAtNormal() {
        atOnce(Motion.Minimal, LONG) { wait(AnTitle.NORMAL_DELAY + AnTitle.NORMAL_SCROLL) }
        atOnce(Motion.Normal, PLAYING) { wait(AnTitle.NORMAL_DELAY + AnTitle.NORMAL_SCROLL) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun nothingRunsOnceThePlayerHasGone() {
        actions.state = LONG.copy(controls = false, skip = SkipButton(SegmentKind.Intro))
        Tv(Motion.Normal) { Player() }
            .use { tv ->
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                tv.wait(AnTitle.NORMAL_DELAY + 100)
                actions.openMenu(PlayerMenu.Audio)
                tv.wait(50)
                open = false
                tv.wait(4 * FRAME)
                assertTrue(nothingRuns())
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun nothingRunsOnceEachAnimationHasEnded() {
        for (motion in listOf(Motion.Normal, Motion.Minimal)) {
            open = false
            actions.state = SCRUB.copy(controls = false, loading = true)
            Tv(motion) { Player() }
                .use { tv ->
                    open = true
                    tv.wait(200)
                    actions.state = actions.state.copy(loading = false)
                    tv.wait(1000)
                    assertTrue("after playback starts at $motion", nothingRuns())
                    tv.press(KeyEvent.KEYCODE_DPAD_UP)
                    tv.wait(1000)
                    assertTrue("controls shown at $motion", nothingRuns())
                    actions.openMenu(PlayerMenu.Options)
                    tv.wait(1000)
                    actions.openMenu(PlayerMenu.Speed)
                    tv.wait(1000)
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(1000)
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(1000)
                    assertTrue("menus at $motion", nothingRuns())
                    actions.state = actions.state.copy(scrub = Scrub(130, 1))
                    tv.wait(500)
                    actions.state = actions.state.copy(scrub = Scrub(131, 1))
                    tv.wait(500)
                    actions.state = actions.state.copy(scrub = null)
                    tv.wait(1000)
                    assertTrue("scrubbing at $motion", nothingRuns())
                    tv.press(KeyEvent.KEYCODE_BACK)
                    tv.wait(1000)
                    assertTrue("controls hidden at $motion", nothingRuns())
                    actions.state = actions.state.copy(skip = SkipButton(SegmentKind.Intro))
                    tv.wait(1000)
                    actions.state = actions.state.copy(skip = null)
                    tv.wait(1000)
                    assertTrue("skip at $motion", nothingRuns())
                }
        }
    }

    private companion object {
        /**
         * OK's press at Normal (AnPressNorm), its frames on the test clock, and the frame or two
         * the screen takes to answer.
         */
        const val OK_DONE = AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + 8 * FRAME

        val LONG =
            PLAYING.copy(
                title =
                    PlayerTitle(
                        "Hunger Games - La ballade du serpent et de l'oiseau chanteur · Version longue commentée par toute l’équipe du film, avec les scènes coupées",
                        "VI.",
                        1,
                        6,
                    ),
            )
    }
}
