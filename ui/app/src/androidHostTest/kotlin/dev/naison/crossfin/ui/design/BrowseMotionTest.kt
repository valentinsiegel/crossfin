package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import dev.naison.crossfin.ui.film.FilmActions
import dev.naison.crossfin.ui.film.FilmBoardsScreenshotTest.Companion.ODYSSEY
import dev.naison.crossfin.ui.film.FilmScreen
import dev.naison.crossfin.ui.film.FilmUiState
import dev.naison.crossfin.ui.home.HeroMotion
import dev.naison.crossfin.ui.home.HomeActions
import dev.naison.crossfin.ui.home.HomeBoardsScreenshotTest.Companion.CONTENT
import dev.naison.crossfin.ui.home.HomeScreen
import dev.naison.crossfin.ui.home.HomeUiState
import dev.naison.crossfin.ui.home.SLIDE_TIME
import dev.naison.crossfin.ui.library.LibraryActions
import dev.naison.crossfin.ui.library.LibraryBoards.FILMS_STATE
import dev.naison.crossfin.ui.library.LibraryScreen
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.search.SearchActions
import dev.naison.crossfin.ui.search.SearchBoardsScreenshotTest.Companion.ROWS as SEARCH_ROWS
import dev.naison.crossfin.ui.search.SearchScreen
import dev.naison.crossfin.ui.search.SearchUiState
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
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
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
    private var library by mutableStateOf(FILMS_STATE)
    private var search by mutableStateOf(SearchUiState("black", SEARCH_ROWS))
    private var crossed by mutableStateOf(0)
    private var tick by mutableStateOf(0)

    /** The values the content of [Crossing] was composed with while it was going away. */
    private val leaving = mutableListOf<Int>()

    private val homeActions =
        object : HomeActions {
            override fun nextSlide() {
                home = home.copy(slide = (home.slide + 1) % CONTENT.slides!!.size)
            }
        }

    private val showActions =
        object : ShowActions {
            override fun focusEpisode(episode: dev.naison.crossfin.ui.show.EpisodeEntry) {
                show = show.copy(current = episode, rowFocus = episode.id)
            }
        }

    private val settingsActions =
        object : SettingsActions {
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
        releasePictures()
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
        library = FILMS_STATE
        search = SearchUiState("black", SEARCH_ROWS)
        crossed = 0
        tick = 0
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
    private fun plays(
        motion: Motion,
        millis: Int,
        content: @Composable () -> Unit,
        before: Tv.() -> Unit = {},
        region: IntArray = WHOLE,
        settle: Int = 0,
        change: Tv.() -> Unit,
    ) {
        val start = still(content, before).crop(region)
        val end =
            still(content) {
                    before()
                    change()
                }
                .crop(region)
        reset()
        Tv(motion, content).use { tv ->
            tv.before()
            tv.wait(1000)
            tv.change()
            tv.wait(millis / 2)
            assertBetween(start, end, tv.picture().crop(region))
            tv.wait(millis / 2 + 6 * FRAME + settle)
            assertTrue("Ends as with no animation", end.sameAs(tv.picture().crop(region)))
        }
    }

    /**
     * At [motion], [change] shows its end at once (a few frames: the screens give the focus after a
     * frame).
     */
    private fun atOnce(
        motion: Motion,
        content: @Composable () -> Unit,
        before: Tv.() -> Unit = {},
        change: Tv.() -> Unit,
    ) {
        val end =
            still(content) {
                before()
                change()
            }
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
    private fun nothingRuns(): Boolean = runBlocking {
        Recomposer.runningRecomposers.value.all { it.state.first() == Recomposer.State.Idle }
    }

    // Row scrolling (AnRowMin, AnRowNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun aRowMovesByOneCardOnlyWhenTheFocusWouldLeaveTheScreen() {
        reset()
        Tv(null) { Posters() }
            .use { tv ->
                repeat(7) { tv.press(KeyEvent.KEYCODE_DPAD_RIGHT) }
                tv.wait(200)
                assertEquals(7, focusedCard)
                assertEquals(
                    "Eight posters fit: the row has not moved",
                    0,
                    rowState.firstVisibleItemIndex,
                )
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.wait(200)
                assertEquals(1, rowState.firstVisibleItemIndex)
                assertEquals(0, rowState.firstVisibleItemScrollOffset)
                repeat(7) { tv.press(KeyEvent.KEYCODE_DPAD_LEFT) }
                tv.wait(200)
                assertEquals(
                    "Back on the first card shown: no move",
                    1,
                    rowState.firstVisibleItemIndex,
                )
                tv.press(KeyEvent.KEYCODE_DPAD_LEFT)
                tv.wait(200)
                assertEquals(0, rowState.firstVisibleItemIndex)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aRowSlidesAtNormal() =
        plays(
            Motion.Normal,
            AnRow.NORMAL,
            { Posters() },
            {
                repeat(7) {
                    press(KeyEvent.KEYCODE_DPAD_RIGHT)
                    wait(300)
                }
            },
        ) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aRowJumpsAtMinimal() =
        atOnce(
            Motion.Minimal,
            { Posters() },
            {
                repeat(7) {
                    press(KeyEvent.KEYCODE_DPAD_RIGHT)
                    wait(300)
                }
            },
        ) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyDuringTheRowSlideMovesTheFocusAtOnce() {
        val end = still({ Posters() }) { repeat(9) { press(KeyEvent.KEYCODE_DPAD_RIGHT) } }
        reset()
        Tv(Motion.Normal) { Posters() }
            .use { tv ->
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
        Tv(Motion.Normal) { Posters() }
            .use { tv ->
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
                (1..8).forEach {
                    tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat = it)
                }
                assertEquals(9, focusedCard)
                tv.wait(2 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
                tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT)
            }
    }

    // Vertical scrolling (AnDownMin, AnDownNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun homeSlidesDownAtNormal() =
        plays(Motion.Normal, AnDown.NORMAL, { Home() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun homeJumpsDownAtMinimal() =
        atOnce(Motion.Minimal, { Home() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun detailRowsSlideAtNormal() =
        plays(Motion.Normal, AnDown.NORMAL, { Show() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldKeyMovesThePageAtOnce() {
        val end = still({ Home() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        reset()
        Tv(Motion.Normal) { Home() }
            .use { tv ->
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
        plays(Motion.Normal, AnTab.NORMAL_IN_DELAY + AnTab.NORMAL_IN, { Settings() }) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aSettingsCategoryCrossfadesAtMinimal() =
        plays(Motion.Minimal, AnTab.MINIMAL, { Settings() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyDuringACategoryChangeMovesTheFocusAtOnce() {
        val end =
            still({ Settings() }) {
                press(KeyEvent.KEYCODE_DPAD_DOWN)
                press(KeyEvent.KEYCODE_DPAD_UP)
            }
        reset()
        Tv(Motion.Normal) { Settings() }
            .use { tv ->
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                tv.wait(100)
                tv.press(KeyEvent.KEYCODE_DPAD_UP)
                assertEquals(SettingsPage.Playback, settings.page)
                tv.wait(AnTab.NORMAL_IN_DELAY + AnTab.NORMAL_IN + 3 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    // Loading (AnLoadMin, AnLoadNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theBandCrossesThePlaceholdersAtNormalAndStopsWithThem() {
        reset()
        Tv(Motion.Normal) { Arriving() }
            .use { tv ->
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
        Tv(Motion.Minimal) { Arriving() }
            .use { tv ->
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
        plays(
            Motion.Normal,
            AnLoad.cardDelay(CARDS - 1) + AnLoad.NORMAL_PART,
            { Arriving() },
            { started = true },
        ) {
            loading = false
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theContentFadesInOnceAtMinimal() =
        plays(Motion.Minimal, AnLoad.MINIMAL, { Arriving() }, { started = true }) {
            loading = false
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyEndsTheArrivalAtOnce() {
        // Up: nothing above the row, the focus stays; only the fades are cut.
        val end =
            still({ Arriving() }) {
                started = true
                wait(FRAME)
                loading = false
                wait(FRAME)
                press(KeyEvent.KEYCODE_DPAD_UP)
            }
        reset()
        Tv(Motion.Normal) { Arriving() }
            .use { tv ->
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
        Tv(Motion.Normal) { if (started) Show() }
            .use { tv ->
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
        val content =
            @Composable { LatePicture({ fade = it }, { success = it }, DataSource.MEMORY_CACHE) }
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
    fun theCarouselChangesSlideAtNormal() =
        // Focus on the dots: at Normal the current dot of a carousel that does not move is its
        // timer, stopped.
        plays(Motion.Normal, AnHero.NORMAL_PICTURE, { Home("dots") }) {
            home = home.copy(slide = 1)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theCarouselCrossfadesAtMinimal() =
        plays(Motion.Minimal, AnHero.MINIMAL, { Home() }) { home = home.copy(slide = 1) }

    @Test(timeout = TEST_TIMEOUT)
    fun rightOnTheDotsDuringAChangeActsAtOnce() {
        val end =
            still({ Home("dots") }) {
                press(KeyEvent.KEYCODE_DPAD_RIGHT)
                press(KeyEvent.KEYCODE_DPAD_RIGHT)
            }
        reset()
        Tv(Motion.Normal) { Home("dots") }
            .use { tv ->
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
        Tv(Motion.Normal) { if (shown) Home() }
            .use { tv ->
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
    fun theHeaderCrossfadesAtNormal() =
        plays(Motion.Normal, AnHead.NORMAL, { Show() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }

    @Test(timeout = TEST_TIMEOUT)
    fun theHeaderChangesAtOnceAtMinimal() =
        atOnce(Motion.Minimal, { Show() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }

    @Test(timeout = TEST_TIMEOUT)
    fun theHeaderChangesAtOnceForAHeldKey() =
        atOnce(Motion.Normal, { Show() }) {
            // Released after the check: the frames of a held key come before its release.
            key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat = 1)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun anEpisodeMarkedAsWatchedAtNormal() =
        plays(Motion.Normal, AnMark.NORMAL_CHECK, { Episode() }) { watched = true }

    @Test(timeout = TEST_TIMEOUT)
    fun anEpisodeMarkedAsWatchedAtMinimal() =
        atOnce(Motion.Minimal, { Episode() }) { watched = true }

    // Sign in (AnFindMin, AnFindNorm, AnConnectMin, AnConnectNorm, spinners)

    @Test(timeout = TEST_TIMEOUT)
    fun theServersFoundArriveAtNormal() =
        plays(
            Motion.Normal,
            AnFind.NORMAL_CHOICE_GAP + AnFind.NORMAL_CHOICE,
            { Servers() },
            { started = true },
        ) {
            servers = FOUND
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theServersFoundShowAtOnceAtMinimal() =
        atOnce(Motion.Minimal, { Servers() }, { started = true }) { servers = FOUND }

    @Test(timeout = TEST_TIMEOUT)
    fun theConnectionResultCrossfadesAtNormal() =
        plays(Motion.Normal, AnConnect.NORMAL, { Address() }, { started = true }) {
            address = NOT_FOUND
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theConnectionResultShowsAtOnceAtMinimal() =
        atOnce(Motion.Minimal, { Address() }, { started = true }) { address = NOT_FOUND }

    @Test(timeout = TEST_TIMEOUT)
    fun spinnersTurnAtBothLevelsAndNotWithoutAnimations() {
        for (motion in listOf(Motion.Normal, Motion.Minimal, null)) {
            reset()
            Tv(motion) { Servers() }
                .use { tv ->
                    started = true
                    tv.wait(100)
                    val one = tv.picture()
                    tv.wait(SPINNER_TURN / 4)
                    assertEquals("Turns at $motion", motion != null, !one.sameAs(tv.picture()))
                }
        }
    }

    // Library grid and Search results (AnDownNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theLibraryGridSlidesAtNormal() =
        plays(Motion.Normal, AnDown.NORMAL, { Library() }, { downs(2) }) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theLibraryGridJumpsAtMinimal() =
        atOnce(Motion.Minimal, { Library() }, { downs(2) }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyDuringTheGridSlideMovesTheFocusAtOnce() {
        val end = still({ Library() }) { downs(4) }
        reset()
        Tv(Motion.Normal) { Library() }
            .use { tv ->
                tv.downs(2)
                tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                tv.wait(AnDown.NORMAL / 3)
                tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                tv.wait(AnDown.NORMAL + 6 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldKeyMovesTheGridAtOnce() {
        val end = still({ Library() }) { downs(4) }
        reset()
        Tv(Motion.Normal) { Library() }
            .use { tv ->
                tv.downs(1)
                tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)
                (1..2).forEach {
                    tv.wait(FRAME)
                    tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, repeat = it)
                }
                // Less than a slide (AnDown), the time the pictures of the rows that came in take
                // to fade in (AnImg).
                tv.wait(AnImg.NORMAL + 2 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
                tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_DOWN)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aPageArrivingDuringTheGridSlide() {
        val more =
            FILMS_STATE.copy(
                posters = FILMS_STATE.posters!!.take(40).let { it + it + List(220) { null } },
            )
        val end =
            still({ Library() }) {
                downs(3)
                library = more
            }
        reset()
        Tv(Motion.Normal) { Library() }
            .use { tv ->
                tv.downs(2)
                tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                tv.wait(AnDown.NORMAL / 2)
                library = more
                tv.wait(AnDown.NORMAL / 2 + 6 * FRAME)
                assertTrue(end.sameAs(tv.picture()))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theBandStopsOnAScrolledGrid() {
        reset()
        Tv(Motion.Normal) { Library() }
            .use { tv ->
                // Down to the third row: the grid moves by one row, the first one goes under the
                // top bar.
                tv.downs(3)
                tv.wait(1000)
                assertTrue("Nothing runs for the posters hidden under the top bar", nothingRuns())
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun searchResultsSlideAtNormal() =
        plays(Motion.Normal, AnDown.NORMAL, { Search("Movies:Black Bear") }) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun searchResultsJumpAtMinimal() =
        atOnce(Motion.Minimal, { Search("Movies:Black Bear") }) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
        }

    // Home: the top strip while the page slides (AnDownNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun homeDownKeepsTheTopStripAndFadesTheHeroOut() = topStripCrossfades {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun homeUpKeepsTheTopStripAndFadesTheHeroIn() =
        topStripCrossfades(before = { press(KeyEvent.KEYCODE_DPAD_DOWN) }) {
            press(KeyEvent.KEYCODE_DPAD_UP)
        }

    /**
     * Half-way through a page slide, the top strip shows nothing of the page moving: it is the
     * strip before the key crossfading with the strip after it (each pixel between the two).
     */
    private fun topStripCrossfades(
        content: @Composable () -> Unit = { Home() },
        before: Tv.() -> Unit = {},
        change: Tv.() -> Unit,
    ) {
        val start = still(content, before)
        val end =
            still(content) {
                before()
                change()
            }
        reset()
        Tv(Motion.Normal, content).use { tv ->
            tv.before()
            tv.wait(1000)
            tv.change()
            tv.wait(AnDown.NORMAL / 2)
            val now = tv.picture()
            assertBetween(start.crop(STRIP), end.crop(STRIP), now.crop(STRIP))
            assertBlend(start, end, now, STRIP)
            // Under the strip the page moves.
            assertFalse(end.crop(UNDER_STRIP).sameAs(now.crop(UNDER_STRIP)))
        }
    }

    // Detail screens: the header slides with the page (AnDownNorm, HandNew9)

    @Test(timeout = TEST_TIMEOUT)
    fun theShowHeaderSlidesWithThePage() {
        val start = still({ Show() })
        val end = still({ Show() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        reset()
        Tv(Motion.Normal) { Show() }
            .use { tv ->
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                tv.wait(AnDown.NORMAL / 3)
                val now = tv.picture()
                assertBetween(start.crop(HEADER), end.crop(HEADER), now.crop(HEADER))
                // Not the header left at its place, nor gone: moved up.
                assertBetween(start.crop(TITLE), end.crop(TITLE), now.crop(TITLE))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theShowHeaderJumpsAtMinimal() =
        atOnce(Motion.Minimal, { Show() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun theShowHeaderComesBackSlidingAtNormal() =
        plays(Motion.Normal, AnDown.NORMAL, { Show() }, { press(KeyEvent.KEYCODE_DPAD_DOWN) }) {
            press(KeyEvent.KEYCODE_DPAD_UP)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theFilmHeaderSlidesWithThePageAtNormal() =
        plays(Motion.Normal, AnDown.NORMAL, { Film() }, region = HEADER) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theFilmHeaderJumpsAtMinimal() {
        val start = still({ Film() })
        val end = still({ Film() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        assertFalse("The header goes", start.crop(HEADER).sameAs(end.crop(HEADER)))
        atOnce(Motion.Minimal, { Film() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theFilmHeaderComesBackSlidingAtNormal() =
        plays(
            Motion.Normal,
            AnDown.NORMAL,
            { Film() },
            { press(KeyEvent.KEYCODE_DPAD_DOWN) },
            region = HEADER,
        ) {
            press(KeyEvent.KEYCODE_DPAD_UP)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theFilmHeaderComesBackAtOnceAtMinimal() {
        val down = still({ Film() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }
        val up =
            still({ Film() }) {
                press(KeyEvent.KEYCODE_DPAD_DOWN)
                press(KeyEvent.KEYCODE_DPAD_UP)
            }
        assertFalse("The header comes back", down.crop(HEADER).sameAs(up.crop(HEADER)))
        atOnce(Motion.Minimal, { Film() }, { press(KeyEvent.KEYCODE_DPAD_DOWN) }) {
            press(KeyEvent.KEYCODE_DPAD_UP)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun filmDownKeepsTheTopStrip() =
        topStripCrossfades({ Film() }) { press(KeyEvent.KEYCODE_DPAD_DOWN) }

    @Test(timeout = TEST_TIMEOUT)
    fun filmUpKeepsTheTopStrip() =
        topStripCrossfades({ Film() }, before = { press(KeyEvent.KEYCODE_DPAD_DOWN) }) {
            press(KeyEvent.KEYCODE_DPAD_UP)
        }

    // Continue watching (AnFocusNorm, AnRowNorm)

    @Test(timeout = TEST_TIMEOUT)
    fun theContinueRowSlidesAtNormal() =
        plays(
            Motion.Normal,
            AnRow.NORMAL,
            { Home() },
            {
                repeat(3) {
                    press(KeyEvent.KEYCODE_DPAD_RIGHT)
                    wait(300)
                }
            },
            ROWS_AREA,
            // The card that comes in loads its picture late: it fades in (AnImgNorm).
            settle = AnImg.NORMAL,
        ) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theContinueCardsArePushedAtNormal() =
        plays(Motion.Normal, AnFocus.NORMAL, { Home() }, region = ROWS_AREA) {
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aRowStopsAtItsEndsWhateverTheKeys() {
        // Right faster than the slides, to the last card and past it, then back to the first. Each
        // key of the reference after the frame of the one before, as on the TV.
        val keys = { tv: Tv, code: Int ->
            repeat(9) {
                tv.press(code)
                tv.wait(2 * FRAME)
            }
        }
        val right = still({ Home() }) { keys(this, KeyEvent.KEYCODE_DPAD_RIGHT) }.crop(ROWS_AREA)
        val left =
            still({ Home() }) {
                    keys(this, KeyEvent.KEYCODE_DPAD_RIGHT)
                    keys(this, KeyEvent.KEYCODE_DPAD_LEFT)
                }
                .crop(ROWS_AREA)
        reset()
        Tv(Motion.Normal) { Home() }
            .use { tv ->
                tv.wait(1000)
                repeat(9) {
                    tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                    tv.wait(AnRow.NORMAL / 3)
                }
                // The cards that came in load their pictures late: they fade in (AnImgNorm).
                tv.wait(AnRow.NORMAL + AnImg.NORMAL + 6 * FRAME)
                assertTrue("At the last card", right.sameAs(tv.picture().crop(ROWS_AREA)))
                repeat(9) {
                    tv.press(KeyEvent.KEYCODE_DPAD_LEFT)
                    tv.wait(AnRow.NORMAL / 3)
                }
                tv.wait(AnRow.NORMAL + AnImg.NORMAL + 6 * FRAME)
                assertTrue("Back at the first card", left.sameAs(tv.picture().crop(ROWS_AREA)))
            }
    }

    // Carousel: a change during another, the pause (AnHeroNorm, HandNew10, owner's rule)

    @Test(timeout = TEST_TIMEOUT)
    fun aSecondChangeDuringTheTextsFadeKeepsThemFading() {
        reset()
        Tv(Motion.Normal) { Home("dots") }
            .use { tv ->
                tv.wait(1000)
                val shown = tv.picture().light(HERO_TEXTS)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.wait(AnHero.NORMAL_TEXT_OUT / 3)
                val fading = tv.picture().light(HERO_TEXTS)
                assertTrue("The texts fade out", fading < shown)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                tv.wait(FRAME)
                assertTrue(
                    "They do not vanish at the second change",
                    tv.picture().light(HERO_TEXTS) > fading / 2,
                )
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSecondChangeDuringTheCrossfadeKeepsThePictureThatShowsMore() {
        val (one, two, three) = CONTENT.slides!!
        // In a snapshot of its own: a write to the global one would wait for a frame that never
        // comes.
        val snapshot = androidx.compose.runtime.snapshots.Snapshot.takeMutableSnapshot()
        try {
            snapshot.enter { secondChange(one, two, three) }
        } finally {
            snapshot.dispose()
        }
    }

    private fun secondChange(
        one: dev.naison.crossfin.ui.home.Slide,
        two: dev.naison.crossfin.ui.home.Slide,
        three: dev.naison.crossfin.ui.home.Slide,
    ) {
        val hero =
            HeroMotion(
                one,
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
            )
        hero.show(two, Motion.Normal)
        hero.pictures.last().alpha = 0.3f
        hero.show(three, Motion.Normal)
        assertEquals(
            "Before half-way the picture coming in goes",
            listOf(one.id, three.id),
            hero.pictures.map { it.slide.id },
        )
        assertEquals(listOf(1f, 0f), hero.pictures.map { it.alpha })
        hero.pictures.last().alpha = 0.7f
        hero.show(one, Motion.Normal)
        assertEquals(
            "Past half-way it stays, opaque",
            listOf(three.id, one.id),
            hero.pictures.map { it.slide.id },
        )
        assertEquals(listOf(1f, 0f), hero.pictures.map { it.alpha })
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theDotFillStopsWhileTheCarouselPausesAndGoesOnFromThere() {
        val dot =
            still({ Home() })
                .diff(
                    run {
                        reset()
                        Tv(Motion.Normal) { Home() }
                            .use {
                                it.wait(1000)
                                it.picture()
                            }
                    },
                )
        reset()
        Tv(Motion.Normal) { Home() }
            .use { tv ->
                tv.wait(500)
                home = home.copy(carouselMoves = true)
                tv.wait(3000)
                val moving = tv.picture().white(dot)
                home = home.copy(carouselMoves = false, slideShown = 3.seconds)
                tv.wait(2 * FRAME)
                val paused = tv.picture().white(dot)
                assertTrue(moving > 0 && paused >= moving)
                tv.wait(2000)
                assertEquals("Paused, the fill stays", paused, tv.picture().white(dot))
                home = home.copy(carouselMoves = true)
                tv.wait(2 * FRAME)
                val again = tv.picture().white(dot)
                assertTrue(
                    "It goes on from where it was: $paused, $again",
                    again >= paused && again - paused <= paused / 10 + 2,
                )
                tv.wait(2000)
                assertTrue("And fills on", tv.picture().white(dot) > again + paused / 3)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theZoomStopsWhileTheCarouselPausesAndRunsOnRealTime() {
        var hero: HeroMotion? = null
        var moving by mutableStateOf(true)
        var shown by mutableStateOf(kotlin.time.Duration.ZERO)
        val span = (SLIDE_TIME.inWholeMilliseconds + AnHero.NORMAL_PICTURE).toFloat()
        val zoomAt = { ms: Int -> 1f + (AnHero.NORMAL_ZOOM - 1f) * ms / span }
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        // The TV's animation scale at 0.5: other animations run twice as fast, not the slide's
        // time.
        android.provider.Settings.Global.putFloat(
            resolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            0.5f,
        )
        try {
            Tv(Motion.Normal) {
                    val scope = rememberCoroutineScope()
                    val h = remember {
                        HeroMotion(CONTENT.slides!!.first(), scope).also { hero = it }
                    }
                    androidx.compose.runtime.LaunchedEffect(started, moving, shown) {
                        if (started) h.zoom(Motion.Normal, moving, shown)
                    }
                }
                .use { tv ->
                    started = true
                    tv.wait(FRAME)
                    val zoom = { hero!!.pictures.last().zoom }
                    tv.wait(2000)
                    assertEquals(zoomAt(2000), zoom(), 0.002f)
                    moving = false
                    shown = 2000.milliseconds
                    tv.wait(2 * FRAME)
                    val paused = zoom()
                    tv.wait(3000)
                    assertEquals("Paused, the zoom stays", paused, zoom(), 0f)
                    moving = true
                    tv.wait(1000)
                    assertEquals("It goes on from where it was", zoomAt(3000), zoom(), 0.002f)
                }
        } finally {
            android.provider.Settings.Global.putFloat(
                resolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }
    }

    // Crossfade, header, placeholders, loading band

    @Test(timeout = TEST_TIMEOUT)
    fun aRecompositionDuringACrossfadeKeepsTheFade() {
        reset()
        Tv(Motion.Normal) { Crossing() }
            .use { tv ->
                tv.wait(500)
                crossed = 1
                tv.wait(CROSSING / 2)
                // The caller passes no crossing any more: the fade goes on.
                tick++
                tv.wait(FRAME)
                val now = tv.picture()
                assertTrue(
                    "The old content is fading out",
                    android.graphics.Color.red(now.getPixel(400, 500)) < 250,
                )
                assertTrue(
                    "The new one is fading in",
                    android.graphics.Color.red(now.getPixel(1200, 500)) < 250,
                )
                assertEquals("The content going away keeps its value", listOf(0), leaving)
                tv.wait(CROSSING)
                assertEquals(0, android.graphics.Color.red(tv.picture().getPixel(400, 500)))
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theHeaderChangesAtOnceForProgress() =
        atOnce(Motion.Normal, { Show() }) {
            show = show.copy(current = show.current!!.copy(played = false, position = 10.minutes))
        }

    @Test(timeout = TEST_TIMEOUT)
    fun theHeaderCrossfadesWhenMarkedAsWatched() =
        plays(
            Motion.Normal,
            AnMark.NORMAL_REST,
            { Show() },
            {
                show =
                    show.copy(current = show.current!!.copy(played = false, position = 10.minutes))
            },
        ) {
            show =
                show.copy(
                    current =
                        show.current!!.copy(played = true, position = kotlin.time.Duration.ZERO),
                )
        }

    @Test(timeout = TEST_TIMEOUT)
    fun eachPlaceholderStaysUntilItsCardHasFadedIn() {
        reset()
        Tv(Motion.Normal) { Arriving() }
            .use { tv ->
                started = true
                tv.wait(500)
                loading = false
                // The last card starts to fade in at cardDelay(7): its placeholder is still there.
                tv.wait(AnLoad.cardDelay(CARDS - 1) - FRAME)
                val grey =
                    android.graphics.Color.red(tv.picture().getPixel(LAST_CARD[0], LAST_CARD[1]))
                assertTrue("The last card's place is grey, not black: $grey", grey >= 0x18)
            }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theBandWaitsWithoutFramesBetweenCrossings() {
        reset()
        Tv(Motion.Normal) { Arriving() }
            .use { tv ->
                started = true
                tv.wait(FRAME)
                tv.wait(AnLoad.NORMAL_BAND + 6 * FRAME)
                assertTrue("Between two crossings nothing asks for frames", nothingRuns())
                tv.wait(AnLoad.NORMAL_BAND_EVERY - AnLoad.NORMAL_BAND)
                assertFalse("The next crossing runs", nothingRuns())
            }
    }

    /** From the tab, [n] times Down, each move over. */
    private fun Tv.downs(n: Int) {
        wait(1000)
        repeat(n) {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            wait(500)
        }
    }

    /**
     * Each pixel of [now] in [r] lies between its values in [a] and [b], to within 3 per channel.
     */
    private fun assertBlend(a: Bitmap, b: Bitmap, now: Bitmap, r: IntArray) {
        for (y in r[1] until r[1] + r[3]) for (x in r[0] until r[0] + r[2]) {
            val pa = a.getPixel(x, y)
            val pb = b.getPixel(x, y)
            val pn = now.getPixel(x, y)
            for (shift in intArrayOf(16, 8, 0)) {
                val ca = pa shr shift and 0xFF
                val cb = pb shr shift and 0xFF
                val cn = pn shr shift and 0xFF
                assertTrue(
                    "Pixel $x, $y is not a blend of before and after",
                    cn >= minOf(ca, cb) - 3 && cn <= maxOf(ca, cb) + 3,
                )
            }
        }
    }

    /** The box around the pixels that differ between this and [other]: x, y, width, height. */
    private fun Bitmap.diff(other: Bitmap): IntArray {
        var x0 = width
        var y0 = height
        var x1 = -1
        var y1 = -1
        for (y in 0 until height) for (x in 0 until width) {
            if (getPixel(x, y) != other.getPixel(x, y)) {
                x0 = minOf(x0, x)
                y0 = minOf(y0, y)
                x1 = maxOf(x1, x)
                y1 = maxOf(y1, y)
            }
        }
        return intArrayOf(x0, y0, x1 - x0 + 1, y1 - y0 + 1)
    }

    /** Pixels nearly white in [r]. */
    private fun Bitmap.white(r: IntArray): Int {
        var n = 0
        for (y in r[1] until r[1] + r[3]) for (x in r[0] until r[0] + r[2]) if (
            android.graphics.Color.red(getPixel(x, y)) > 200
        )
            n++
        return n
    }

    /** Sum of the red channel in [r]: how much light the texts there give. */
    private fun Bitmap.light(r: IntArray): Long {
        var n = 0L
        for (y in r[1] until r[1] + r[3]) for (x in r[0] until r[0] + r[2]) n +=
            android.graphics.Color.red(getPixel(x, y))
        return n
    }

    @Composable
    private fun Library() =
        LibraryScreen(library, object : LibraryActions {}, rememberFocusMemory(""))

    @Composable
    private fun Search(focus: String) =
        SearchScreen(search, object : SearchActions {}, rememberFocusMemory(focus))

    /**
     * Two white squares, left for [crossed] 0, right for 1; the crossing only in the frame of the
     * change, as the screens pass it.
     */
    @Composable
    private fun Crossing() {
        val before = remember { intArrayOf(crossed) }
        val crossing = if (before[0] != crossed) Crossing(CROSSING, CROSSING) else null
        before[0] = crossed
        tick
        Crossfade(crossed, { it }, crossing) { v ->
            if (LocalLeaving.current && v !in leaving) leaving += v
            Box(
                Modifier.offset(if (v == 0) 200.bp else 1000.bp, 300.bp)
                    .size(400.bp)
                    .background(Color.White),
            )
        }
    }

    @Composable
    private fun Posters() {
        val state = remember { rowState }
        TitledRow(
            "Films",
            (0 until 12).toList(),
            { it },
            Modifier.padding(top = 300.bp),
            state = state,
        ) { i ->
            PosterCard(
                "Film $i",
                null,
                ImageKind.Film,
                {},
                Modifier.onFocusChanged { if (it.isFocused) focusedCard = i }
                    .then(if (i == 0) Modifier.focusedAtStart() else Modifier),
            )
        }
    }

    /**
     * Grey posters while [loading], then the posters, at the place of a Home row; nothing while not
     * [shown].
     */
    @Composable
    private fun Arriving() {
        if (!shown || !started) return
        val arrival = rememberArrival(!loading)
        Loadable(
            arrival,
            !loading,
            Modifier.padding(top = 300.bp),
            placeholder = {
                TitledRowPlaceholder(300, CARDS, Modifier.padding(start = 96.bp)) {
                    PosterCardPlaceholder()
                }
            },
        ) {
            TitledRow("Films", (0 until CARDS).toList(), { it }, arrival = arrival) { i ->
                PosterCard(
                    "Film $i",
                    null,
                    ImageKind.Film,
                    {},
                    if (i == 0) Modifier.focusedAtStart() else Modifier,
                )
            }
        }
    }

    @Composable
    private fun LatePicture(
        fade: (LateFade) -> Unit,
        success: (AsyncImagePainter.State.Success) -> Unit,
        source: DataSource = DataSource.NETWORK,
    ) {
        val late = rememberLateFade("picture")
        val context = LocalContext.current
        remember {
            val image = ColorImage(0xFFFFFFFF.toInt())
            val result =
                SuccessResult(image, ImageRequest.Builder(context).data("picture").build(), source)
            success(AsyncImagePainter.State.Success(image.asPainter(context), result))
            fade(late)
            result
        }
        Box(
            Modifier.offset(200.bp, 200.bp)
                .size(400.bp)
                .then(late.modifier)
                .background(Color.White),
        )
    }

    @Composable
    private fun Home(focus: String = "") = HomeScreen(home, homeActions, rememberFocusMemory(focus))

    @Composable private fun Show() = ShowScreen(show, showActions, rememberFocusMemory(""))

    @Composable
    private fun Film() =
        FilmScreen(FilmUiState(ODYSSEY), object : FilmActions {}, rememberFocusMemory(""))

    @Composable
    private fun Settings() = SettingsScreen(settings, settingsActions, rememberFocusMemory(""))

    @Composable
    private fun Episode() =
        EpisodeCard(
            "10 · Girl Fight",
            "22 min",
            null,
            {},
            Modifier.offset(200.bp, 300.bp),
            progress = if (watched) null else 0.4f,
            watched = watched,
        )

    @Composable
    private fun Servers() {
        if (started) ServersScreen(servers, {}, {}, {})
    }

    @Composable
    private fun Address() {
        if (started) AddressScreen(address, {}, {}, {}, {}, {})
    }

    private companion object {
        const val CARDS = 8
        val FOUND = ServersUiState(listOf(Server("s1", "Home", "192.168.1.20")), searched = true)
        val NOT_FOUND =
            AddressUiState(
                "films.local",
                AddressMessage.NotFound(
                    "films.local",
                    listOf("http://films.local:8096", "https://films.local:8920"),
                ),
            )

        /**
         * The show detail's title and facts, left of the backdrop, in screen px: x, y, width,
         * height.
         */
        val TITLE = intArrayOf(96, 150, 520, 140)

        /**
         * The show detail's header with the top of its backdrop; the film detail's title and facts.
         */
        val HEADER = intArrayOf(0, 126, 1920, 430)

        /** The top strip that stays while a page slides (AnDownNorm), and the band under it. */
        val STRIP = intArrayOf(0, 0, 1920, 126)
        val UNDER_STRIP = intArrayOf(0, 126, 1920, 300)

        /** Title, facts and summary of the carousel. */
        val HERO_TEXTS = intArrayOf(96, 161, 780, 325)

        /** The middle of the last card's picture in [Arriving]. */
        val LAST_CARD = intArrayOf(96 + (CARDS - 1) * 228 + 104, 300 + 58 + 156)

        const val CROSSING = 300

        val WHOLE = intArrayOf(0, 0, 1920, 1080)

        /** Home under the carousel: the rows. */
        val ROWS_AREA = intArrayOf(0, 700, 1920, 380)
    }
}
