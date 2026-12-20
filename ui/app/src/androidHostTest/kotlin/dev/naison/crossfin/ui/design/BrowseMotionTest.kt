package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ColorImage
import coil3.compose.AsyncImagePainter
import coil3.compose.asPainter
import coil3.decode.DataSource
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.home.HomeActions
import dev.naison.crossfin.ui.home.HomeBoardsScreenshotTest.Companion.CONTENT
import dev.naison.crossfin.ui.home.HomeScreen
import dev.naison.crossfin.ui.home.HomeUiState
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsPage
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.SettingsUiState
import dev.naison.crossfin.ui.show.ShowActions
import dev.naison.crossfin.ui.show.ShowBoardsScreenshotTest.Companion.NEW_GIRL
import dev.naison.crossfin.ui.show.ShowScreen
import dev.naison.crossfin.ui.show.ShowUiState
import dev.naison.crossfin.ui.signin.AddressMessage
import dev.naison.crossfin.ui.signin.AddressScreen
import dev.naison.crossfin.ui.signin.AddressUiState
import dev.naison.crossfin.ui.signin.ServersScreen
import dev.naison.crossfin.ui.signin.ServersUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The animations of the browsing screens (HandNew8 to HandNew12) on the test clock: while each
 * plays the picture lies between the start and the end; once its time is over it is the picture of
 * the same scene at [Motion.None]. Keys pressed meanwhile act at once; a held key does not animate;
 * nothing keeps running once the screen has gone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class BrowseMotionTest {
    private var focusedCard = -1
    private var rowState = LazyListState()
    private var loading by mutableStateOf(true)
    private var shown by mutableStateOf(true)

    /** Scenes that loop (placeholders, spinner) start after the board has opened: see [Tv]. */
    private var started by mutableStateOf(false)
    private var watched by mutableStateOf(false)
    private var tab by mutableStateOf(0)
    private var home by mutableStateOf(HomeUiState(CONTENT))
    private var show by mutableStateOf(NEW_GIRL)
    private var servers by mutableStateOf(ServersUiState())
    private var address by mutableStateOf(AddressUiState("films.local", connecting = true))
    private var settings by mutableStateOf(SettingsUiState("Alex", "Home"))

    private val homeActions = object : HomeActions {
        override fun nextSlide() {
            home = home.copy(slide = (home.slide + 1) % CONTENT.slides!!.size)
        }
    }

    private val showActions = object : ShowActions {
        override fun focusEpisode(episode: dev.naison.crossfin.ui.show.EpisodeEntry) {
            show = show.copy(current = episode, rowFocus = episode.id)
        }
    }

    private val settingsActions = object : SettingsActions {
        override fun showPage(page: SettingsPage) {
            settings = settings.copy(page = page)
        }
    }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @After
    fun tearDown() {
        HeldKey.held = false
        Keys.reset()
    }

    private fun reset() {
        focusedCard = -1
        rowState = LazyListState()
        loading = true
        shown = true
        started = false
        watched = false
        tab = 0
        home = HomeUiState(CONTENT)
        show = NEW_GIRL
        servers = ServersUiState()
        address = AddressUiState("films.local", connecting = true)
        settings = SettingsUiState("Alex", "Home")
    }

    /** The settled picture of [content] with no animation, after [change]. */
    private fun still(content: @Composable () -> Unit, change: Tv.() -> Unit = {}): Bitmap {
        reset()
        return picture(null, content, change)
    }

    /**
     * At [motion], [change] starts an animation of [millis] ms: half-way the picture is neither the
     * one before nor the one after; [millis] later it is the picture at [Motion.None].
     */
    private fun plays(motion: Motion, millis: Int, content: @Composable () -> Unit, before: Tv.() -> Unit = {}, change: Tv.() -> Unit) {
        val start = still(content, before)
        val end = still(content) { before(); change() }
        reset()
        Tv(motion, content).use { tv ->
            tv.before()
            tv.wait(1000)
            tv.change()
            tv.wait(millis / 2)
            assertBetween(start, end, tv.picture())
            tv.wait(millis / 2 + 6 * FRAME)
            assertTrue("Ends as with no animation", end.sameAs(tv.picture()))
        }
    }

    /** At [motion], [change] shows its end at once (a few frames: the screens give the focus after a frame). */
    private fun atOnce(motion: Motion, content: @Composable () -> Unit, before: Tv.() -> Unit = {}, change: Tv.() -> Unit) {
        val end = still(content) { before(); change() }
        reset()
        Tv(motion, content).use { tv ->
            tv.before()
            tv.wait(1000)
            tv.change()
            tv.wait(4 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
        }
    }

    /** No coroutine waits for a frame: nothing animates any more. */
    private fun nothingRuns(): Boolean = runBlocking { Recomposer.runningRecomposers.value.all { it.state.first() == Recomposer.State.Idle } }

    // Row scrolling (AnRowMin, AnRowNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun aRowMovesByOneCardOnlyWhenTheFocusWouldLeaveTheScreen() {
        reset()
        Tv(null) { Posters() }.use { tv ->
            repeat(7) { tv.press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            tv.wait(200)
            assertEquals(7, focusedCard)
            assertEquals("Eight posters fit: the row has not moved", 0, rowState.firstVisibleItemIndex)
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            tv.wait(200)
            assertEquals(1, rowState.firstVisibleItemIndex)
            assertEquals(0, rowState.firstVisibleItemScrollOffset)
            repeat(7) { tv.press(KeyEvent.KEYCODE_DPAD_LEFT) }
            tv.wait(200)
            assertEquals("Back on the first card shown: no move", 1, rowState.firstVisibleItemIndex)
            tv.press(KeyEvent.KEYCODE_DPAD_LEFT)
            tv.wait(200)
            assertEquals(0, rowState.firstVisibleItemIndex)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aRowSlidesAtNormal() = plays(Motion.Normal, AnRow.NORMAL, { Posters() }, { repeat(7) { press(KeyEvent.KEYCODE_DPAD_RIGHT); wait(300) } }) {
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aRowJumpsAtMinimal() = atOnce(Motion.Minimal, { Posters() }, { repeat(7) { press(KeyEvent.KEYCODE_DPAD_RIGHT); wait(300) } }) {
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyDuringTheRowSlideMovesTheFocusAtOnce() {
        val end = still({ Posters() }) { repeat(9) { press(KeyEvent.KEYCODE_DPAD_RIGHT) } }
        reset()
        Tv(Motion.Normal) { Posters() }.use { tv ->
            repeat(7) {
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.wait(300)
            }
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            tv.wait(AnRow.NORMAL / 3)
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals(9, focusedCard)
            tv.wait(AnRow.NORMAL + 3 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldKeyMovesTheRowAtOnce() {
        val end = still({ Posters() }) { repeat(9) { press(KeyEvent.KEYCODE_DPAD_RIGHT) } }
        reset()
        Tv(Motion.Normal) { Posters() }.use { tv ->
            tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
            (1..8).forEach { tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat = it) }
            assertEquals(9, focusedCard)
            tv.wait(2 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
            tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }

    // Vertical scrolling (AnDownMin, AnDownNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun homeSlidesDownAtNormal() = plays(Motion.Normal, AnDown.NORMAL, { Home() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun homeJumpsDownAtMinimal() = atOnce(Motion.Minimal, { Home() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun detailRowsSlideAtNormal() = plays(Motion.Normal, AnDown.NORMAL, { Show() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldKeyMovesThePageAtOnce() {
        val end = still({ Home() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        reset()
        Tv(Motion.Normal) { Home() }.use { tv ->
            tv.wait(1000)
            tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, repeat = 1)
            tv.wait(2 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
            tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_DOWN)
        }
    }

    // Tab, season, Settings category (AnTabMin, AnTabNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun aSettingsCategoryCrossesAtNormal() =
        plays(Motion.Normal, AnTab.NORMAL_IN_DELAY + AnTab.NORMAL_IN, { Settings() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun aSettingsCategoryCrossfadesAtMinimal() = plays(Motion.Minimal, AnTab.MINIMAL, { Settings() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyDuringACategoryChangeMovesTheFocusAtOnce() {
        val end = still({ Settings() }) { press(KeyEvent.KEYCODE_DPAD_DOWN); press(KeyEvent.KEYCODE_DPAD_UP) }
        reset()
        Tv(Motion.Normal) { Settings() }.use { tv ->
            tv.wait(1000)
            tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
            tv.wait(100)
            tv.press(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(SettingsPage.Display, settings.page)
            tv.wait(AnTab.NORMAL_IN_DELAY + AnTab.NORMAL_IN + 3 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
        }
    }

    // Loading (AnLoadMin, AnLoadNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theBandCrossesThePlaceholdersAtNormalAndStopsWithThem() {
        reset()
        Tv(Motion.Normal) { Arriving() }.use { tv ->
            started = true
            tv.wait(200)
            val one = tv.picture()
            tv.wait(300)
            assertFalse("The band moves", one.sameAs(tv.picture()))
            shown = false
            tv.wait(4 * FRAME)
            assertTrue("Nothing runs once the placeholders are gone", nothingRuns())
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun placeholdersAreStillAtMinimal() {
        reset()
        Tv(Motion.Minimal) { Arriving() }.use { tv ->
            started = true
            tv.wait(200)
            val one = tv.picture()
            tv.wait(300)
            assertTrue(one.sameAs(tv.picture()))
            assertTrue(nothingRuns())
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theContentArrivesPartByPartAtNormal() =
        plays(Motion.Normal, AnLoad.cardDelay(CARDS - 1) + AnLoad.NORMAL_PART, { Arriving() }, { started = true }) { loading = false }

    @Test(timeout = TEST_TIMEOUT)
    fun theContentFadesInOnceAtMinimal() = plays(Motion.Minimal, AnLoad.MINIMAL, { Arriving() }, { started = true }) { loading = false }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyEndsTheArrivalAtOnce() {
        // Up: nothing above the row, the focus stays; only the fades are cut.
        val end = still({ Arriving() }) { started = true; wait(FRAME); loading = false; wait(FRAME); press(KeyEvent.KEYCODE_DPAD_UP) }
        reset()
        Tv(Motion.Normal) { Arriving() }.use { tv ->
            started = true
            tv.wait(500)
            loading = false
            tv.wait(4 * FRAME)
            tv.press(KeyEvent.KEYCODE_DPAD_UP)
            tv.wait(2 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun whatTheOpenerKnewDoesNotFadeAgain() {
        reset()
        val known = ShowUiState(known = NEW_GIRL.show, titleKnown = true)
        show = known
        Tv(Motion.Normal) { if (started) Show() }.use { tv ->
            started = true
            tv.wait(500)
            val before = tv.picture()
            show = NEW_GIRL
            tv.wait(3 * FRAME)
            val during = tv.picture()
            // The title and the facts, at the top left, are where they were.
            assertTrue(before.crop(TITLE).sameAs(during.crop(TITLE)))
        }
    }

    // Late pictures (AnImgMin, AnImgNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun aLatePictureFadesInAtNormal() {
        reset()
        var fade: LateFade? = null
        var success: AsyncImagePainter.State.Success? = null
        val content = @Composable { LatePicture({ fade = it }, { success = it }) }
        val end = still(content)
        reset()
        Tv(Motion.Normal, content).use { tv ->
            tv.wait(100)
            fade!!.arrived(success!!)
            tv.wait(AnImg.NORMAL / 2)
            assertFalse(end.sameAs(tv.picture()))
            tv.wait(AnImg.NORMAL / 2 + 3 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aPictureInMemoryOrAtMinimalShowsAtOnce() {
        reset()
        var fade: LateFade? = null
        var success: AsyncImagePainter.State.Success? = null
        val content = @Composable { LatePicture({ fade = it }, { success = it }, DataSource.MEMORY_CACHE) }
        val end = still(content)
        for (motion in listOf(Motion.Normal, Motion.Minimal)) {
            reset()
            Tv(motion, content).use { tv ->
                tv.wait(100)
                fade!!.arrived(success!!)
                tv.wait(FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
        }
    }

    // Carousel (AnHeroMin, AnHeroNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theCarouselChangesSlideAtNormal() = plays(Motion.Normal, AnHero.NORMAL_PICTURE, { Home() }) { home = home.copy(slide = 1) }

    @Test(timeout = TEST_TIMEOUT)
    fun theCarouselCrossfadesAtMinimal() = plays(Motion.Minimal, AnHero.MINIMAL, { Home() }) { home = home.copy(slide = 1) }

    @Test(timeout = TEST_TIMEOUT)
    fun rightOnTheDotsDuringAChangeActsAtOnce() {
        val end = still({ Home("dots") }) { press(KeyEvent.KEYCODE_DPAD_RIGHT); press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        reset()
        Tv(Motion.Normal) { Home("dots") }.use { tv ->
            tv.wait(1000)
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            tv.wait(200)
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals(2, home.slide)
            tv.wait(AnHero.NORMAL_PICTURE + 3 * FRAME)
            assertTrue(end.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theDotFillsWhileTheCarouselMovesAndNothingRunsOnceHomeHasGone() {
        reset()
        Tv(Motion.Normal) { if (shown) Home() }.use { tv ->
            home = HomeUiState(CONTENT, carouselMoves = true)
            tv.wait(500)
            val one = tv.picture()
            tv.wait(500)
            assertFalse("The current dot fills", one.sameAs(tv.picture()))
            shown = false
            tv.wait(4 * FRAME)
            assertTrue(nothingRuns())
        }
    }

    // Show detail: header (AnHeadMin, AnHeadNorm), marked as watched (AnMarkMin, AnMarkNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theHeaderCrossfadesAtNormal() = plays(Motion.Normal, AnHead.NORMAL, { Show() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }

    @Test(timeout = TEST_TIMEOUT)
    fun theHeaderChangesAtOnceAtMinimal() = atOnce(Motion.Minimal, { Show() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }

    @Test(timeout = TEST_TIMEOUT)
    fun theHeaderChangesAtOnceForAHeldKey() = atOnce(Motion.Normal, { Show() }) {
        // Released after the check: the frames of a held key come before its release.
        key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat = 1)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun anEpisodeMarkedAsWatchedAtNormal() = plays(Motion.Normal, AnMark.NORMAL_CHECK, { Episode() }) { watched = true }

    @Test(timeout = TEST_TIMEOUT)
    fun anEpisodeMarkedAsWatchedAtMinimal() = atOnce(Motion.Minimal, { Episode() }) { watched = true }

    // Sign in (AnFindMin, AnFindNorm, AnConnectMin, AnConnectNorm, spinners)

    @Test(timeout = TEST_TIMEOUT)
    fun theServersFoundArriveAtNormal() =
        plays(Motion.Normal, AnFind.NORMAL_CHOICE_GAP + AnFind.NORMAL_CHOICE, { Servers() }, { started = true }) { servers = FOUND }

    @Test(timeout = TEST_TIMEOUT)
    fun theServersFoundShowAtOnceAtMinimal() = atOnce(Motion.Minimal, { Servers() }, { started = true }) { servers = FOUND }

    @Test(timeout = TEST_TIMEOUT)
    fun theConnectionResultCrossfadesAtNormal() = plays(Motion.Normal, AnConnect.NORMAL, { Address() }, { started = true }) { address = NOT_FOUND }

    @Test(timeout = TEST_TIMEOUT)
    fun theConnectionResultShowsAtOnceAtMinimal() = atOnce(Motion.Minimal, { Address() }, { started = true }) { address = NOT_FOUND }

    @Test(timeout = TEST_TIMEOUT)
    fun spinnersTurnAtBothLevelsAndNotWithoutAnimations() {
        for (motion in listOf(Motion.Normal, Motion.Minimal, null)) {
            reset()
            Tv(motion) { Servers() }.use { tv ->
                started = true
                tv.wait(100)
                val one = tv.picture()
                tv.wait(SPINNER_TURN / 4)
                assertEquals("Turns at $motion", motion != null, !one.sameAs(tv.picture()))
            }
        }
    }

    @Composable
    private fun Posters() {
        val state = remember { rowState }
        TitledRow("Films", (0 until 12).toList(), { it }, Modifier.padding(top = 300.bp), state = state) { i ->
            PosterCard(
                "Film $i",
                null,
                ImageKind.Film,
                {},
                Modifier.onFocusChanged { if (it.isFocused) focusedCard = i }.then(if (i == 0) Modifier.focusedAtStart() else Modifier),
            )
        }
    }

    /** Grey posters while [loading], then the posters, at the place of a Home row; nothing while not [shown]. */
    @Composable
    private fun Arriving() {
        if (!shown || !started) return
        val arrival = rememberArrival(!loading)
        Loadable(arrival, !loading, Modifier.padding(top = 300.bp), placeholder = {
            TitledRowPlaceholder(300, Modifier.padding(start = 96.bp)) { repeat(CARDS) { PosterCardPlaceholder() } }
        }) {
            TitledRow("Films", (0 until CARDS).toList(), { it }, arrival = arrival) { i ->
                PosterCard("Film $i", null, ImageKind.Film, {}, if (i == 0) Modifier.focusedAtStart() else Modifier)
            }
        }
    }

    @Composable
    private fun LatePicture(fade: (LateFade) -> Unit, success: (AsyncImagePainter.State.Success) -> Unit, source: DataSource = DataSource.NETWORK) {
        val late = rememberLateFade("picture")
        val context = LocalContext.current
        remember {
            val image = ColorImage(0xFFFFFFFF.toInt())
            val result = SuccessResult(image, ImageRequest.Builder(context).data("picture").build(), source)
            success(AsyncImagePainter.State.Success(image.asPainter(context), result))
            fade(late)
            result
        }
        Box(Modifier.offset(200.bp, 200.bp).size(400.bp).then(late.modifier).background(Color.White))
    }

    @Composable
    private fun Home(focus: String = "") = HomeScreen(home, homeActions, rememberFocusMemory(focus))

    @Composable
    private fun Show() = ShowScreen(show, showActions, rememberFocusMemory(""))

    @Composable
    private fun Settings() = SettingsScreen(settings, settingsActions, rememberFocusMemory(""))

    @Composable
    private fun Episode() = EpisodeCard("10 · Girl Fight", "22 min", null, {}, Modifier.offset(200.bp, 300.bp), progress = if (watched) null else 0.4f, watched = watched)

    @Composable
    private fun Servers() {
        if (started) ServersScreen(servers, {}, {}, {})
    }

    @Composable
    private fun Address() {
        if (started) AddressScreen(address, {}, {}, {}, {}, {})
    }

    private fun Bitmap.crop(r: IntArray): Bitmap = Bitmap.createBitmap(this, r[0], r[1], r[2], r[3])

    private companion object {
        const val CARDS = 8
        val FOUND = ServersUiState(listOf(Server("s1", "Home", "192.168.1.20")), searched = true)
        val NOT_FOUND = AddressUiState("films.local", AddressMessage.NotFound("films.local", listOf("http://films.local:8096", "https://films.local:8920")))

        /** The show detail's title and facts, left of the backdrop, in screen px: x, y, width, height. */
        val TITLE = intArrayOf(96, 150, 520, 140)
    }
}
