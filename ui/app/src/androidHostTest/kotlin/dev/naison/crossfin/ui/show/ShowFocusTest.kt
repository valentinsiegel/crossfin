package dev.naison.crossfin.ui.show

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.PersonEntry
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.show.ShowBoardsScreenshotTest.Companion.NEW_GIRL
import dev.naison.crossfin.ui.show.ShowBoardsScreenshotTest.Companion.WHEN_THEY_SEE_US
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.starts
import dev.naison.crossfin.ui.testCoroutines
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The show detail's focus rules (HandNew4), with real key events. OK tells what has the focus. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class ShowFocusTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val clicks = mutableListOf<String>()

    private val actions =
        object : ShowActions {
            var state by mutableStateOf(NEW_GIRL)

            override fun focusEpisode(episode: EpisodeEntry) {
                state = state.copy(current = episode, rowFocus = episode.id)
            }

            override fun openSeason(index: Int) {
                clicks += "season ${index + 1}"
                // Season 5 opens at its second episode, its first unwatched one.
                val episodes =
                    (1..6).map {
                        ShowBoardsScreenshotTest.episode(it)
                            .copy(
                                id = "s5e$it",
                                watched = it == 1,
                                position = kotlin.time.Duration.ZERO,
                            )
                    }
                state =
                    state.copy(season = index, episodes = episodes, rowFocus = "s5e2", rowStart = 1)
            }

            override fun play(episode: EpisodeEntry) {
                clicks += episode.id
            }

            override fun hold(episode: EpisodeEntry) {
                state = state.copy(holding = episode)
            }

            override fun closeWindow() {
                state = state.copy(holding = null)
            }

            override fun apply(episode: EpisodeEntry, action: EpisodeAction) {
                clicks += "${action.name} ${episode.id}"
                closeWindow()
            }

            override fun openPerson(person: PersonEntry) {
                clicks += person.personId
            }

            override fun back() {
                clicks += "back"
            }
        }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun opensOnTheEpisodeToPlay() = show {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("s4e10"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upGoesToTheSeasonThenToBack() = show {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // 11
        press(KeyEvent.KEYCODE_DPAD_UP) // the open season, not the pill above the card
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("season 4", "back"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downFromThePillsWithoutOkGoesBackToTheCard() = show {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // 11
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // Season 5, not opened
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("s4e11"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okOnAPillThenDownGoesToItsFirstUnwatchedEpisode() = show {
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // opens Season 5, the focus stays on the pill
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("season 5", "season 5", "s5e2"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun holdOkOpensTheWindowAndTheFocusComesBackToTheCard() = show {
        hold(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("s4e10", actions.state.holding?.id)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // Start over
        press(KeyEvent.KEYCODE_DPAD_CENTER) // the card again
        hold(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("StartOver s4e10", "s4e10", "s4e10"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downToCastAndGuestsAndBackUp() = show {
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("p0", "g0", "s4e10"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun oneSeasonUpGoesToBack() =
        show(WHEN_THEY_SEE_US) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_DPAD_UP)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("w1", "back"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun noCardToOpenOnGoesToTheFirstCard() =
        show(NEW_GIRL.copy(rowFocus = "gone", current = null, rowStart = 0)) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("s4e1"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun noEpisodeGoesToTheOpenSeason() =
        show(NEW_GIRL.copy(episodes = emptyList(), rowFocus = null, current = null)) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("season 4"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun noSeasonGoesToBack() =
        show(
            NEW_GIRL.copy(
                seasons = emptyList(),
                episodes = emptyList(),
                rowFocus = null,
                current = null,
                cast = emptyList(),
            ),
        ) {
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("back"), clicks)
        }

    // With the view model: the show answers first, its episodes later.

    private val details = FakeDetailsRepository()
    private val opened = mutableListOf<Screen>()
    private val waiting = mutableMapOf<String, CompletableDeferred<Outcome<List<Episode>>>>()

    /** How many times Back left the show. */
    private var left = 0

    /** An element to put the focus on, as the user would with the remote. */
    private var target by mutableStateOf("")

    private fun real(test: Keys.(ShowViewModel, (Boolean) -> Unit) -> Unit) {
        details.episodesAnswer = { id -> waiting.getOrPut(id) { CompletableDeferred() }.await() }
        val vm = newViewModel {
            ShowViewModel(
                details,
                FakeAccounts(),
                FakeImages,
                watchChanges,
                playerStops,
                "show",
                null,
                null,
                null,
                null,
                true,
                { opened += it },
                {},
                { left++ },
            )
        }
        var shown by mutableStateOf(true)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        // As the back stack keeps a screen's state while another one is on top.
                        val holder = rememberSaveableStateHolder()
                        if (shown) {
                            holder.SaveableStateProvider("show") {
                                val state by vm.state.collectAsState()
                                val memory = rememberFocusMemory("")
                                ShowScreen(state, vm, memory)
                                LaunchedEffect(target) {
                                    if (target.isNotEmpty()) memory.focus(target)
                                }
                            }
                        }
                    }
                }
            }
            idle()
            Keys(scenario).test(vm) { shown = it }
        }
    }

    private fun Keys.answer(seasonId: String, vararg episodes: Episode) {
        waiting
            .getOrPut(seasonId) { CompletableDeferred() }
            .complete(Outcome.Success(episodes.toList()))
        draw()
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theFocusComesWithTheEpisodes() = real { _, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER) // nothing to focus yet
        answer("s2", ep(2, 1, watched = true), ep(2, 2, watched = true), ep(2, 3), ep(2, 4))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(("s2e3" to kotlin.time.Duration.ZERO)), opened.starts())
    }

    /** The focus moved to Back while the episodes load: it stays there when they arrive. */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusMovedWhileTheEpisodesLoadStays() = real { _, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        draw()
        target = "back"
        draw()
        answer("s2", ep(2, 1, watched = true), ep(2, 2, watched = true), ep(2, 3), ep(2, 4))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(1, left)
    }

    /**
     * The focus moved to Back while the show itself loads: it stays there when the show and the
     * episodes arrive.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusMovedWhileTheShowLoadsStays() = real { _, _ ->
        draw()
        target = "back"
        draw()
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        draw()
        answer("s2", ep(2, 1, watched = true), ep(2, 2, watched = true), ep(2, 3), ep(2, 4))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(1, left)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSeasonThatLoadsAfterOkThenDown() = real { _, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        answer("s2", ep(2, 1), ep(2, 2), ep(2, 3))
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // Season 1, loading
        answer("s1", ep(1, 1, watched = true), ep(1, 2), ep(1, 3))
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(("s1e2" to kotlin.time.Duration.ZERO)), opened.starts())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun rightOnTheLastCardGoesOnToTheNextSeason() = real { vm, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 2), seasons = 3)))
        answer("s1", ep(1, 1), ep(1, 2), ep(1, 3))
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // 3, the last one
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // Season 2, loading: the focus stays
        assertEquals(0, vm.state.value.season)
        answer("s2", ep(2, 1, watched = true), ep(2, 2))
        draw()
        assertEquals(1, vm.state.value.season)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("s2e1", "s2e2"), opened.starts().map { it.first })
        press(KeyEvent.KEYCODE_DPAD_UP) // the pill of season 2
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(2, vm.state.value.season)
    }

    /** Long seasons: the card to focus is not among the first ones of its row. */
    @Test(timeout = TEST_TIMEOUT)
    fun leftOnTheFirstCardGoesBackToTheLastOneOfTheSeasonBefore() = real { vm, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 1))))
        answer("s2", *Array(14) { ep(2, it + 1) })
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        answer("s1", *Array(14) { ep(1, it + 1) })
        draw()
        assertEquals(0, vm.state.value.season)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // from the cache
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        draw()
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("s1e14", "s2e1", "s1e13"), opened.starts().map { it.first })
    }

    /** The pill that had the focus last is not the open season's any more. */
    @Test(timeout = TEST_TIMEOUT)
    fun upAfterGoingOnToTheNextSeasonGoesToItsPill() = real { vm, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 2), seasons = 3)))
        answer("s1", ep(1, 1), ep(1, 2))
        press(KeyEvent.KEYCODE_DPAD_UP) // Season 1
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        answer("s2", ep(2, 1), ep(2, 2))
        draw()
        press(KeyEvent.KEYCODE_DPAD_UP) // Season 2
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(2, vm.state.value.season)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aNextSeasonThatFailsPutsTheFocusOnTryAgain() = real { _, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 2))))
        answer("s1", ep(1, 1), ep(1, 2))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        waiting
            .remove("s2")!!
            .complete(Outcome.Failure(dev.naison.crossfin.core.DataError.Unexpected))
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(2, details.calls.count { it == "episodes s2" })
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSeasonThatFailsPutsTheFocusOnTryAgainAndTheOtherSeasonsStayReachable() = real { vm, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        answer("s2", ep(2, 1), ep(2, 2), ep(2, 3))
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // Season 1
        waiting
            .getValue("s1")
            .complete(Outcome.Failure(dev.naison.crossfin.core.DataError.Unexpected))
        draw()
        // Board SdEpisodesErr: the focus on "Try again", whose OK asks the season again.
        waiting.remove("s1")
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(2, details.calls.count { it == "episodes s1" })
        answer("s1", ep(1, 1, watched = true), ep(1, 2))
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(("s1e2" to kotlin.time.Duration.ZERO)), opened.starts())
        // Up from the cards goes back to the pills: Season 2 is still there.
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(1, vm.state.value.season)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun afterATryAgainThatFailsOkOnAnotherSeasonKeepsTheFocusOnItsPill() = real { vm, _ ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        answer("s2", ep(2, 1), ep(2, 2), ep(2, 3))
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // Season 1
        waiting
            .remove("s1")!!
            .complete(Outcome.Failure(dev.naison.crossfin.core.DataError.Unexpected))
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER) // Try again, which fails too
        waiting
            .remove("s1")!!
            .complete(Outcome.Failure(dev.naison.crossfin.core.DataError.Unexpected))
        draw()
        press(KeyEvent.KEYCODE_DPAD_UP) // Season 1's pill
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // Season 2, from the cache
        draw()
        assertEquals(1, vm.state.value.season)
        // The focus stays on the pill: OK again does nothing, where on a card it would play.
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(emptyList<Pair<String, kotlin.time.Duration>>(), opened.starts())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backFromThePlayerOnTheCardPlayed() = real { vm, show ->
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        answer("s2", ep(2, 1), ep(2, 2), ep(2, 3), ep(2, 4))
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // plays episode 4
        show(false)
        draw()
        details.showAnswer = CompletableDeferred(Outcome.Success(testShow(ep(2, 4))))
        waiting.remove("s2")
        show(true)
        draw()
        vm.onShown()
        answer("s2", ep(2, 1), ep(2, 2), ep(2, 3), ep(2, 4, position = 3.minutes))
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            listOf(("s2e4" to kotlin.time.Duration.ZERO), ("s2e4" to 3.minutes)),
            opened.starts(),
        )
    }

    /**
     * Removed on the server while it has the focus: the view model gives its place to another one.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedEpisodeRemovedGivesTheFocusToTheOneAtItsPlace() = show {
        val episodes = actions.state.episodes!!
        val at = episodes.indexOfFirst { it.id == "s4e10" }
        val next = episodes[at + 1]
        actions.state =
            actions.state.copy(
                episodes = episodes - episodes[at],
                current = next,
                rowFocus = next.id,
            )
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(next.id), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSeasonAddedBeforeTheOpenOneMovesNothing() = show {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // 11
        actions.state =
            actions.state.copy(
                seasons = listOf(SeasonPill("s0", "Specials")) + actions.state.seasons,
                season = actions.state.season + 1,
            )
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("s4e11"), clicks)
    }

    private fun show(state: ShowUiState = NEW_GIRL, test: Keys.() -> Unit) {
        actions.state = state
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board { ShowScreen(actions.state, actions, rememberFocusMemory("")) }
                }
            }
            idle()
            Keys(scenario).test()
        }
    }

    private class Keys(private val scenario: ActivityScenario<ComponentActivity>) {
        fun press(code: Int) {
            send(KeyEvent(KeyEvent.ACTION_DOWN, code))
            send(KeyEvent(KeyEvent.ACTION_UP, code))
        }

        /** OK held past the long press time, with the repeats the remote sends. */
        fun hold(code: Int) {
            send(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, 0))
            Thread.sleep(700) // the long press timer runs on the real clock
            idle()
            (1..5).forEach { send(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, it)) }
            send(KeyEvent(KeyEvent.ACTION_UP, code))
            draw()
        }

        /**
         * Robolectric lays out a screen that changed only when something draws it; on a TV the next
         * frame does.
         */
        fun draw() {
            scenario.onActivity {
                val view = it.window.decorView
                view.draw(
                    Canvas(Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)),
                )
            }
            idle()
        }

        private fun send(event: KeyEvent) {
            scenario.onActivity { it.window.decorView.dispatchKeyEvent(event) }
            idle()
        }
    }
}
