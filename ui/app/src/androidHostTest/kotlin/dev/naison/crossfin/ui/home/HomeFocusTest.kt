package dev.naison.crossfin.ui.home

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.LONG_TEST_TIMEOUT
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.cardBounds
import dev.naison.crossfin.ui.design.AnRow
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.design.FRAME
import dev.naison.crossfin.ui.design.FocusRingArea
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.ProvideMotion
import dev.naison.crossfin.ui.design.ScreenShown
import dev.naison.crossfin.ui.design.Tv
import dev.naison.crossfin.ui.design.focusedAtStart
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.home.HomeBoardsScreenshotTest.Companion.CONTENT
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.screenChange
import kotlin.math.roundToInt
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
 * Home's focus rules (boards HandBehave, NavWin), with real key events. OK tells what has the
 * focus.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class HomeFocusTest {
    private val clicks = mutableListOf<String>()

    private val actions =
        object : HomeActions {
            var state by mutableStateOf(HomeUiState(CONTENT))

            override fun play(slide: Slide) {
                clicks += "play"
            }

            override fun more(slide: Slide) {
                clicks += "more"
            }

            override fun play(entry: ContinueEntry) {
                clicks += entry.id
            }

            override fun hold(entry: ContinueEntry) {
                state = state.copy(holding = entry)
            }

            override fun apply(entry: ContinueEntry, action: EpisodeAction) {
                state = state.copy(holding = null)
                clicks += "$action ${entry.id}"
            }

            override fun open(entry: ItemCard) {
                clicks += entry.id
            }

            override fun openSearch() {
                clicks += "search"
            }

            override fun openSettings() {
                clicks += "settings"
            }

            override fun openLibrary(library: dev.naison.crossfin.core.Library) {
                clicks += library.name
            }

            override fun nextSlide() {
                state = state.copy(slide = (state.slide + 1) % CONTENT.slides!!.size)
            }

            override fun previousSlide() {
                state =
                    state.copy(
                        slide = (state.slide + CONTENT.slides!!.size - 1) % CONTENT.slides.size,
                    )
            }

            override fun back() {
                state =
                    if (state.holding != null) state.copy(holding = null)
                    else state.copy(askExit = !state.askExit)
            }

            override fun leave() {
                clicks += "leave"
            }
        }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun opensOnTheFirstContinueCard() = home {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Blade Runner 2099"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun holdOkOpensTheWindowAndTheFocusComesBackToTheCard() = home {
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        val card = CONTINUE_CARDS[1].id
        holdOk()
        assertEquals(card, actions.state.holding?.id)
        assertEquals("the release of the hold clicks nothing", emptyList<String>(), clicks)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_CENTER) // the card again
        holdOk()
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("MarkWatched $card", card, card), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheHeroButtonsReachesTheDotsThenLeftAndRightChangeTheSlide() = home {
        press(KeyEvent.KEYCODE_DPAD_UP) // first card -> dots
        press(KeyEvent.KEYCODE_DPAD_UP) // dots -> Play
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // More
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("more"), clicks)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("Left on the first slide wraps to the last", 2, actions.state.slide)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(1, actions.state.slide)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            "Down from the dots: the first row",
            listOf("more", "Blade Runner 2099"),
            clicks,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upFromARowGoesBackToTheCardFocusedInTheRowAbove() = home {
        repeat(3) { press(KeyEvent.KEYCODE_DPAD_RIGHT) } // fourth "Continue watching" card
        press(KeyEvent.KEYCODE_DPAD_DOWN) // "Recently added in Films", below it
        repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        press(KeyEvent.KEYCODE_DPAD_DOWN) // scrolled: the Films row is under the top bar
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_UP) // not the tabs, which are nearer on screen
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Nathan for You"), clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backAsksToLeaveWithTheFocusOnLeave() = home {
        press(KeyEvent.KEYCODE_BACK)
        assertTrue(actions.state.askExit)
        press(KeyEvent.KEYCODE_BACK)
        assertFalse("Back closes the window", actions.state.askExit)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("the focus is back on the card", listOf("Blade Runner 2099"), clicks)
        press(KeyEvent.KEYCODE_BACK)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Blade Runner 2099", "leave"), clicks)
    }

    /**
     * No board shows it: Down from the top bar goes to Play, or without a carousel to the first
     * row.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheTopBar() =
        home("tab:films") {
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("play"), clicks)
            actions.state = actions.state.copy(content = CONTENT.copy(slides = emptyList()))
            idle()
            press(KeyEvent.KEYCODE_DPAD_UP) // a tab
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("play", "Blade Runner 2099"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun nothingLeftOfPlayNorRightOfMore() = home {
        press(KeyEvent.KEYCODE_DPAD_UP) // dots
        press(KeyEvent.KEYCODE_DPAD_UP) // Play
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play", "more"), clicks)
        press(KeyEvent.KEYCODE_DPAD_DOWN) // dots: Left and Right change the slide, the focus stays
        repeat(4) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        assertEquals(1, actions.state.slide)
        press(KeyEvent.KEYCODE_DPAD_UP)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("play", "more", "play"), clicks)
    }

    /** Board NavBack: back on Home, the focus is on the card that was opened. */
    @Test(timeout = TEST_TIMEOUT)
    fun comingBackFocusesTheOpenedCard() {
        var shown by mutableStateOf(true)
        home(
            content = {
                val holder = rememberSaveableStateHolder()
                if (shown)
                    holder.SaveableStateProvider("home") { HomeScreen(actions.state, actions) }
            },
        ) {
            repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            val opened = clicks.single()
            shown = false
            idle()
            shown = true
            idle()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(opened, opened), clicks)
        }
    }

    /** The focused card is gone after a reload: the focus goes to the first card. */
    @Test(timeout = TEST_TIMEOUT)
    fun focusedCardGoneAfterAReload() = home {
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // "Dexter: Resurrection"
        actions.state =
            actions.state.copy(
                content =
                    CONTENT.copy(
                        continueWatching =
                            CONTENT.continueWatching!!.filter { it.id != "Dexter: Resurrection" },
                    ),
            )
        idle()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Blade Runner 2099"), clicks)
    }

    /**
     * The card played comes first in "Continue watching" after the reload, with the focus on it:
     * the row moves back to its start, so that the card shows whole.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedCardMovedFirstByAReloadShowsWhole() = home {
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 5) // "Paprika": the row has moved by two cards
        val openedCard = CONTENT.continueWatching!!.first { it.id == "Paprika" }
        actions.state =
            actions.state.copy(
                content =
                    CONTENT.copy(
                        continueWatching =
                            listOf(openedCard) + CONTENT.continueWatching.minus(openedCard),
                    ),
            )
        draw()
        val card = focusedBounds()!!
        assertTrue("$card", card.left >= ROW_START - FOCUS_GROWTH)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Paprika"), clicks)
    }

    /**
     * The card played moves left in "Continue watching", and Right is pressed before the row is
     * laid out again: the card that has the focus then, pushed right by the card played, shows
     * whole.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun aKeyPressedAsTheFocusedCardMovesShowsTheNewFocusedCardWhole() = home {
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 5) // "Paprika": the row has moved by two cards
        val cards = CONTENT.continueWatching!!
        val openedCard = cards.first { it.id == "Paprika" }
        actions.state =
            actions.state.copy(
                content =
                    CONTENT.copy(
                        continueWatching =
                            cards.minus(openedCard).toMutableList().apply { add(2, openedCard) },
                    ),
            )
        press(KeyEvent.KEYCODE_DPAD_RIGHT) // "Station Eleven"
        draw()
        draw()
        val card = focusedBounds()!!
        assertTrue(
            "$card",
            card.left >= ROW_START - FOCUS_GROWTH && card.right <= SCREEN_WIDTH + FOCUS_GROWTH,
        )
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Station Eleven"), clicks)
    }

    /**
     * Back from the player, Right is pressed before the card played comes first in "Continue
     * watching": the focused card stays where it is, and the card played shows whole at the row's
     * start, not cut at the left edge of the screen.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theRowDoesNotMoveWhenTheCardPlayedComesFirstWithTheFocusOnAnother() {
        val openedCard = CONTINUE_CARDS.first { it.id == "Dexter: Resurrection" }
        continueChanges(
            "continue:Dexter: Resurrection",
            KeyEvent.KEYCODE_DPAD_RIGHT,
            1,
            "House",
            listOf(openedCard) + CONTINUE_CARDS.minus(openedCard),
        ) {
            assertEquals(ROW_START - CARD_OFFSET, it.cardBounds(openedCard.title)!!.left, 0.5f)
        }
        assertEquals(listOf("House"), clicks)
    }

    /**
     * Back from the player, Left is pressed before the card played comes first: the focused card,
     * at the row's start, stays there. The card played goes left of it, in the margin.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedCardStaysWhenTheCardPlayedComesFirstWithTheFocusLeftOfIt() {
        val openedCard = CONTINUE_CARDS.first { it.id == "Dexter: Resurrection" }
        continueChanges(
            "continue:Dexter: Resurrection",
            KeyEvent.KEYCODE_DPAD_LEFT,
            1,
            "Blade Runner 2099",
            listOf(openedCard) + CONTINUE_CARDS.minus(openedCard),
        )
        assertEquals(listOf("Blade Runner 2099"), clicks)
    }

    /**
     * The row is at its end and a card left of the screen goes: the focused card stays where it is.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theRowAtItsEndDoesNotMoveWhenACardLeftOfTheScreenGoes() =
        endOfRowChanges(CONTINUE_CARDS.filter { it.id != "Blade Runner 2099" })

    /**
     * The row is at its end and a card on screen comes first: the focused card stays where it is.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theRowAtItsEndDoesNotMoveWhenACardOnScreenComesFirst() {
        val openedCard = CONTINUE_CARDS.first { it.id == "New Girl" }
        endOfRowChanges(listOf(openedCard) + CONTINUE_CARDS.minus(openedCard))
    }

    private fun endOfRowChanges(cards: List<ContinueEntry>) = home {
        press(KeyEvent.KEYCODE_DPAD_RIGHT, 6) // "Station Eleven", the last card
        val before = focusedBounds()!!
        actions.state = actions.state.copy(content = CONTENT.copy(continueWatching = cards))
        repeat(2) { frame ->
            draw()
            assertEquals("frame $frame", before, focusedBounds())
        }
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf("Station Eleven"), clicks)
    }

    /**
     * At Normal, the row slides for the card right of the one played, then the card played comes
     * first: the focused card stays where it is, at once and after.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theRowStaysAtAWholeCardWhenTheCardPlayedComesFirstAfterASlide() {
        Tv(Motion.Normal) {
                HomeScreen(actions.state, actions, rememberFocusMemory("continue:New Girl"))
            }
            .use { tv ->
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_DPAD_RIGHT) // "Paprika": the row slides by one card
                tv.wait(1000)
                val before = tv.withActivity { it.cardBounds("Paprika") }!!
                val openedCard = CONTINUE_CARDS.first { it.id == "New Girl" }
                actions.state =
                    actions.state.copy(
                        content =
                            CONTENT.copy(
                                continueWatching =
                                    listOf(openedCard) + CONTINUE_CARDS.minus(openedCard),
                            ),
                    )
                tv.wait(16)
                assertEquals(before.left, tv.withActivity { it.cardBounds("Paprika") }!!.left, 0.5f)
                tv.wait(1000)
                assertEquals(before.left, tv.withActivity { it.cardBounds("Paprika") }!!.left, 0.5f)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
                assertEquals(listOf("Paprika"), clicks)
            }
    }

    /**
     * At Normal, the card played comes first while the row slides: the slide ends where it would
     * have.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theCardPlayedComingFirstDuringASlideKeepsItsEnd() {
        fun paprika(reorder: Boolean) =
            Tv(Motion.Normal) {
                    HomeScreen(actions.state, actions, rememberFocusMemory("continue:New Girl"))
                }
                .use { tv ->
                    actions.state = HomeUiState(CONTENT)
                    tv.wait(1000)
                    tv.press(KeyEvent.KEYCODE_DPAD_RIGHT) // "Paprika": the row slides by one card
                    tv.wait(100)
                    val openedCard = CONTINUE_CARDS.first { it.id == "New Girl" }
                    if (reorder)
                        actions.state =
                            actions.state.copy(
                                content =
                                    CONTENT.copy(
                                        continueWatching =
                                            listOf(openedCard) + CONTINUE_CARDS.minus(openedCard),
                                    ),
                            )
                    tv.wait(1000)
                    tv.withActivity { it.cardBounds("Paprika") }!!
                }
        assertEquals(paprika(reorder = false), paprika(reorder = true))
    }

    /** The TV's timing: Back, a key 250 ms later, the reload 1 s after Back. No card is cut. */
    @Test(timeout = LONG_TEST_TIMEOUT)
    fun rightBeforeTheReloadLeavesNoCardCut() = keyBeforeTheReload(KeyEvent.KEYCODE_DPAD_RIGHT)

    @Test(timeout = LONG_TEST_TIMEOUT)
    fun leftBeforeTheReloadLeavesNoCardCut() = keyBeforeTheReload(KeyEvent.KEYCODE_DPAD_LEFT)

    @Test(timeout = LONG_TEST_TIMEOUT)
    fun noKeyBeforeTheReloadLeavesNoCardCut() = keyBeforeTheReload(null)

    /**
     * At Normal and Minimal, for the card played at 2 to 5: the focused card is where it is without
     * the reload; with no key, the card played is at the row's start. At the row's end, the row
     * stops up to [END] px short of a whole-card place.
     */
    private fun keyBeforeTheReload(key: Int?) {
        for (motion in listOf(Motion.Normal, Motion.Minimal)) {
            for (opened in 2..5) {
                val moved = backThenReload(motion, opened, key, after = 750)
                if (key == null)
                    assertEquals(
                        "$motion, played at $opened",
                        ROW_START - CARD_OFFSET,
                        moved.left,
                        0.5f,
                    )
                else
                    assertEquals(
                        "$motion, played at $opened",
                        backThenReload(motion, opened, key, after = 750, reload = false).left,
                        moved.left,
                        END,
                    )
            }
        }
    }

    /**
     * At Normal, Right slides the row, and the reload comes at any moment of the slide: the row
     * ends where it does without the reload, not one card further.
     */
    @Test(timeout = LONG_TEST_TIMEOUT)
    fun theCardPlayedComingFirstAsTheRowSlidesLeavesNoCardCut() {
        for (opened in 3..4) {
            val still =
                backThenReload(
                    Motion.Normal,
                    opened,
                    KeyEvent.KEYCODE_DPAD_RIGHT,
                    after = 0,
                    reload = false,
                )
            for (after in 0..320 step FRAME) {
                assertEquals(
                    "played at $opened, reload $after ms after Right",
                    still.left,
                    backThenReload(Motion.Normal, opened, KeyEvent.KEYCODE_DPAD_RIGHT, after).left,
                    END,
                )
            }
        }
    }

    /**
     * At Normal, the reload comes during the slide of Right: the row is at rest when the slide
     * would have ended, 250 ms after Right (and 3 frames), not after a second slide.
     */
    @Test(timeout = LONG_TEST_TIMEOUT)
    fun theCardPlayedComingFirstAsTheRowSlidesKeepsTheSlideTime() {
        for (opened in 3..4) {
            for (after in 0..224 step FRAME) {
                // The reload takes 2 frames: the checks come AnRow.NORMAL + 3 frames after Right.
                backThenReload(
                    Motion.Normal,
                    opened,
                    KeyEvent.KEYCODE_DPAD_RIGHT,
                    after,
                    settle = AnRow.NORMAL + FRAME - after,
                )
            }
        }
    }

    /**
     * Home at [motion], the card at [opened] opened (reached with Right) and the player left with
     * Back; [key] (null: none) is pressed 250 ms after Back and, when [reload], the card played
     * comes first [after] ms after the key; the checks come [settle] ms after the reload ends. At
     * rest, the cards up to the focused one sit at whole-card places from the row's start, and the
     * focused one shows whole; OK opens it. Returns where it is.
     */
    private fun backThenReload(
        motion: Motion,
        opened: Int,
        key: Int?,
        after: Int,
        reload: Boolean = true,
        settle: Int = 1500,
    ): Rect {
        val card = CONTINUE_CARDS[opened]
        val focused =
            when (key) {
                KeyEvent.KEYCODE_DPAD_RIGHT -> CONTINUE_CARDS[opened + 1]
                KeyEvent.KEYCODE_DPAD_LEFT -> CONTINUE_CARDS[opened - 1]
                else -> card
            }
        val cards = if (reload) listOf(card) + CONTINUE_CARDS.minus(card) else CONTINUE_CARDS
        val where = "$motion, played at $opened, key $key, reload $reload $after ms after it"
        actions.state = HomeUiState(CONTENT)
        clicks.clear()
        var player by mutableStateOf(false)
        val bounds =
            Tv(motion) {
                    val holder = rememberSaveableStateHolder()
                    AnimatedContent(
                        player,
                        transitionSpec = { screenChange(motion, back = !player) },
                    ) { shown ->
                        ScreenShown(shown == player) {
                            if (shown) Button("Player", {}, Modifier.focusedAtStart())
                            else
                                holder.SaveableStateProvider("home") {
                                    HomeScreen(actions.state, actions)
                                }
                        }
                    }
                }
                .use { tv ->
                    repeat(opened) {
                        tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
                        tv.wait(500)
                    }
                    tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                    tv.wait(500)
                    assertEquals(listOf(card.id), clicks)
                    clicks.clear()
                    player = true
                    tv.wait(2000)
                    player = false
                    tv.wait(250)
                    if (key != null) tv.press(key)
                    tv.wait(after)
                    // As the reload does: the carousel, "Continue watching", then the rows, one by
                    // one.
                    actions.state =
                        actions.state.copy(
                            content =
                                actions.state.content!!.copy(slides = CONTENT.slides!!.toList()),
                        )
                    tv.wait(FRAME)
                    actions.state =
                        actions.state.copy(
                            content =
                                actions.state.content!!.copy(
                                    continueWatching =
                                        cards.map {
                                            if (it == card) it.copy(progress = 0.5f) else it
                                        },
                                ),
                        )
                    tv.wait(FRAME)
                    actions.state =
                        actions.state.copy(
                            content =
                                actions.state.content!!.copy(
                                    rows = CONTENT.rows.map { it.copy(items = it.items?.toList()) },
                                ),
                        )
                    tv.wait(settle)
                    // Not the cards after the focused one: its enlargement pushes them.
                    for (entry in cards.take(cards.indexOf(focused) + 1)) {
                        val left = tv.withActivity { it.cardBounds(entry.title) }?.left ?: continue
                        val place = (left + CARD_OFFSET - ROW_START) / PITCH
                        assertEquals(
                            "$where: ${entry.title} at $left",
                            place.roundToInt().toFloat(),
                            place,
                            0.01f,
                        )
                    }
                    val bounds = tv.withActivity { it.cardBounds(focused.title) }!!
                    assertTrue(
                        "$where: ${focused.title} at $bounds",
                        bounds.left >= ROW_START - CARD_OFFSET - 0.5f &&
                            bounds.right <= SCREEN_WIDTH,
                    )
                    tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                    tv.wait(500)
                    bounds
                }
        assertEquals(where, listOf(focused.id), clicks)
        return bounds
    }

    /**
     * A reload takes away "Continue watching" while the focus is in a lower row: the page moves so
     * that the row stays under the top bar (board HomeRows).
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedRowStaysUnderTheTopBarWhenARowAboveGoes() = home {
        press(KeyEvent.KEYCODE_DPAD_DOWN, 2) // the second "Recently added" row, under the top bar
        draw()
        val before = focusedBounds()!!
        actions.state = actions.state.copy(content = CONTENT.copy(continueWatching = emptyList()))
        draw()
        draw()
        val card = focusedBounds()!!
        assertEquals(before.top, card.top, 1f)
    }

    /**
     * Without a carousel, Up from the first row goes to the top bar. "Continue watching" then
     * arrives above that row: the page does not move, and Down goes to the row under the top bar,
     * "Continue watching".
     */
    @Test(timeout = TEST_TIMEOUT)
    fun withTheFocusInTheTopBarARowArrivingAboveDoesNotMoveThePage() {
        val noContinue = CONTENT.copy(slides = emptyList(), continueWatching = emptyList())
        actions.state = HomeUiState(noContinue)
        lateinit var memory: FocusMemory
        home({
            memory = rememberFocusMemory()
            HomeScreen(actions.state, actions, memory)
        }) {
            draw()
            press(KeyEvent.KEYCODE_DPAD_UP)
            assertTrue(memory.key, memory.key.startsWith("tab:") || memory.key == "search")
            actions.state = HomeUiState(CONTENT.copy(slides = emptyList()))
            draw()
            draw()
            press(KeyEvent.KEYCODE_DPAD_DOWN)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Blade Runner 2099"), clicks)
        }
    }

    /** The libraries only: every other part loads. */
    private val partsLoading =
        CONTENT.copy(
            slides = null,
            continueWatching = null,
            rows = CONTENT.rows.map { it.copy(items = null) },
        )

    /** The first card of "Continue watching" takes the focus, whatever arrives after it. */
    @Test(timeout = TEST_TIMEOUT)
    fun theFirstContinueCardTakesTheFocusWhateverArrivesAfter() {
        actions.state = HomeUiState(partsLoading)
        home {
            actions.state =
                HomeUiState(partsLoading.copy(continueWatching = CONTENT.continueWatching))
            draw()
            actions.state =
                HomeUiState(
                    partsLoading.copy(
                        continueWatching = CONTENT.continueWatching,
                        rows = CONTENT.rows,
                    ),
                )
            draw()
            actions.state = HomeUiState(CONTENT)
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Blade Runner 2099"), clicks)
        }
    }

    /**
     * After a fresh start, the slides arriving last: the first Up from the first card reaches the
     * dots.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun firstUpAfterTheSlidesArriveLast() = firstUpAfterTheSlidesArriveLast(Animations.Minimal)

    @Test(timeout = TEST_TIMEOUT)
    fun firstUpAfterTheSlidesArriveLastAtNormal() =
        firstUpAfterTheSlidesArriveLast(Animations.Normal)

    private fun firstUpAfterTheSlidesArriveLast(level: Animations) {
        actions.state = HomeUiState(partsLoading)
        lateinit var memory: FocusMemory
        home({
            memory = rememberFocusMemory()
            ProvideMotion(level) { FocusRingArea { HomeScreen(actions.state, actions, memory) } }
        }) {
            actions.state = HomeUiState(CONTENT.copy(slides = null))
            draw()
            actions.state = HomeUiState(CONTENT)
            draw()
            press(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals("dots", memory.key)
        }
    }

    /**
     * Home opens after a sign in: the focused button of the screen before goes away while Home
     * still loads, and the TV gives the focus to the first focusable element, a tab. The first card
     * takes the focus once it is there.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun afterTheScreenBeforeLeavesTheFirstCardTakesTheFocus() {
        actions.state = HomeUiState(partsLoading)
        var home by mutableStateOf(false)
        Tv(Motion.Normal) {
                AnimatedContent(
                    home,
                    transitionSpec = { screenChange(Motion.Normal, back = false) },
                ) { shown ->
                    ScreenShown(shown == home) {
                        FocusRingArea {
                            if (shown) HomeScreen(actions.state, actions)
                            else Button("Sign in", { home = true }, Modifier.focusedAtStart())
                        }
                    }
                }
            }
            .use { tv ->
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                actions.state = HomeUiState(CONTENT)
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                assertEquals(listOf("Blade Runner 2099"), clicks)
            }
    }

    /**
     * Back while Home loads, then Back again to stay: the window closes before anything on Home had
     * the focus. The first card still takes it once it is there, not the tab the TV gave it to.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun leaveWindowClosedWhileHomeLoadsTheFirstCardTakesTheFocus() =
        leaveWindowClosedWhileLoading(HomeUiState(partsLoading))

    @Test(timeout = TEST_TIMEOUT)
    fun leaveWindowClosedBeforeHomeIsKnownTheFirstCardTakesTheFocus() =
        leaveWindowClosedWhileLoading(HomeUiState(null))

    private fun leaveWindowClosedWhileLoading(loading: HomeUiState) {
        actions.state = loading
        var home by mutableStateOf(false)
        Tv(Motion.Normal) {
                AnimatedContent(
                    home,
                    transitionSpec = { screenChange(Motion.Normal, back = false) },
                ) { shown ->
                    ScreenShown(shown == home) {
                        FocusRingArea {
                            if (shown) HomeScreen(actions.state, actions)
                            else Button("Sign in", { home = true }, Modifier.focusedAtStart())
                        }
                    }
                }
            }
            .use { tv ->
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_BACK)
                tv.wait(1000)
                assertTrue(actions.state.askExit)
                tv.press(KeyEvent.KEYCODE_BACK)
                tv.wait(1000)
                assertFalse(actions.state.askExit)
                actions.state = HomeUiState(CONTENT)
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                assertEquals(listOf("Blade Runner 2099"), clicks)
            }
    }

    /** The parts arriving later do not move the focus from the card that has it. */
    @Test(timeout = TEST_TIMEOUT)
    fun partsArrivingLaterDoNotMoveTheFocus() {
        actions.state = HomeUiState(partsLoading)
        home("continue:Dexter: Resurrection") {
            actions.state =
                HomeUiState(partsLoading.copy(continueWatching = CONTENT.continueWatching))
            draw()
            actions.state =
                HomeUiState(
                    partsLoading.copy(
                        continueWatching = CONTENT.continueWatching,
                        rows = CONTENT.rows,
                    ),
                )
            draw()
            actions.state = HomeUiState(CONTENT)
            draw()
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Dexter: Resurrection"), clicks)
        }
    }

    /**
     * Without "Continue watching", the focus waits for the rows above the first card, then does not
     * move.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun withoutContinueWatchingTheFirstPosterOnceTheRowsAboveArrived() {
        val films = CONTENT.rows.first()
        val noContinue = partsLoading.copy(continueWatching = emptyList())
        actions.state =
            HomeUiState(
                noContinue.copy(rows = listOf(films.copy(items = null)) + CONTENT.rows.drop(1)),
            )
        home { firstPosterOnceRowsAboveArrived(films, noContinue) }
    }

    private fun Remote.firstPosterOnceRowsAboveArrived(films: LatestRow, noContinue: HomeContent) {
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("nothing focused while the first row loads", emptyList<String>(), clicks)
        actions.state = HomeUiState(noContinue.copy(rows = CONTENT.rows))
        draw()
        actions.state = HomeUiState(CONTENT.copy(continueWatching = emptyList()))
        draw()
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(films.items!!.first().id), clicks)
    }

    /**
     * A move along a row composes again the card it leaves and the card it reaches, nothing else.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun aMoveAlongARowComposesOnlyTheTwoCards() = home {
        press(KeyEvent.KEYCODE_DPAD_DOWN) // "Recently added in Films"
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        draw()
        val composed = composedDuring {
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            draw()
        }
        val cards = composed.count { it.endsWith(".PosterCard") }
        assertEquals("Composed: $composed", 2, cards)
        val above = listOf(".HomeScreen", ".Loaded", ".TitledRow")
        assertTrue("Composed: $composed", composed.none { name -> above.any(name::endsWith) })
        // These names are still those of the composables: new content composes each of them.
        val all = composedDuring {
            actions.state = HomeUiState(null)
            draw()
            actions.state = HomeUiState(CONTENT)
            draw()
        }
        above.forEach { name -> assertTrue("$name in $all", all.any { it.endsWith(name) }) }
    }

    /** The composables composed while [block] runs, by name, one entry for each composition. */
    @OptIn(InternalComposeTracingApi::class)
    private fun composedDuring(block: () -> Unit): List<String> {
        val composed = mutableListOf<String>()
        Composer.setTracer(
            object : CompositionTracer {
                override fun isTraceInProgress() = true

                override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
                    composed += info.substringBefore(" (")
                }

                override fun traceEventEnd() {}
            },
        )
        try {
            block()
        } finally {
            Composer.setTracer(null)
        }
        return composed
    }

    /** Focus keys of Home's rows, top to bottom: the row's prefix and its cards. */
    private val rowKeys =
        listOf("continue:" to CONTENT.continueWatching!!.map { "continue:${it.id}" }) +
            CONTENT.rows.map { row ->
                "row:${row.library.id}:" to row.items!!.map { "row:${row.library.id}:${it.id}" }
            }

    /**
     * Up from every card of the row under [upper] goes to [upper], and Down from every card of
     * [upper] to the row under it, in every column both rows show: the row the focus leaves is
     * scrolled under the top bar, the other one is above the screen or under it (board HomeRows).
     */
    private fun upAndDownBetween(upper: Int) {
        var target by mutableStateOf("")
        lateinit var memory: FocusMemory
        home({
            memory = rememberFocusMemory()
            HomeScreen(actions.state, actions, memory)
            LaunchedEffect(target) { if (target.isNotEmpty()) memory.focus(target) }
        }) {
            val (above, aboveCards) = rowKeys[upper]
            val (below, belowCards) = rowKeys[upper + 1]
            // The columns on screen: the wide "Continue watching" cards show fewer.
            val columns = if (upper == 0) 4 else 8
            for (column in 0 until columns) {
                for ((from, to) in listOf(belowCards to above, aboveCards to below)) {
                    target = ""
                    idle()
                    target = from.first()
                    draw()
                    press(KeyEvent.KEYCODE_DPAD_RIGHT, column)
                    val start = memory.key
                    assertEquals(from[column], start)
                    press(if (to == above) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN)
                    assertTrue("from $start: ${memory.key}", memory.key.startsWith(to))
                }
            }
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upAndDownBetweenContinueWatchingAndTheFirstRow() = upAndDownBetween(0)

    @Test(timeout = TEST_TIMEOUT) fun upAndDownBetweenTheFirstAndSecondRows() = upAndDownBetween(1)

    @Test(timeout = TEST_TIMEOUT) fun upAndDownBetweenTheSecondAndThirdRows() = upAndDownBetween(2)

    @Test(timeout = TEST_TIMEOUT) fun upAndDownBetweenTheThirdAndFourthRows() = upAndDownBetween(3)

    /**
     * Nothing is above the top bar: Up from it, the page scrolled, leaves the focus where it is.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun upFromTheTopBarStays() {
        var target by mutableStateOf("")
        lateinit var memory: FocusMemory
        home({
            memory = rememberFocusMemory()
            HomeScreen(actions.state, actions, memory)
            LaunchedEffect(target) { if (target.isNotEmpty()) memory.focus(target) }
        }) {
            target = rowKeys[2].second.first()
            draw()
            for (key in listOf("tab:films", "tab:series", "search", "settings")) {
                target = key
                draw()
                press(KeyEvent.KEYCODE_DPAD_UP)
                assertEquals(key, memory.key)
            }
        }
    }

    /**
     * Marked as watched: the card goes, and the other parts of the reload arrive in the next
     * frames.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusedCardGoesWhileOtherPartsArrive() {
        Tv(null) { HomeScreen(actions.state, actions, rememberFocusMemory()) }
            .use { tv ->
                tv.wait(1000)
                var content = CONTENT.copy(continueWatching = CONTINUE_CARDS.drop(1))
                for (i in 0..3) {
                    actions.state = actions.state.copy(content = content)
                    tv.wait(FRAME)
                    content =
                        content.copy(
                            rows =
                                content.rows.mapIndexed { row, it ->
                                    if (row == i) it.copy(items = it.items!!.drop(1)) else it
                                },
                        )
                }
                tv.wait(1000)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
            }
        assertEquals("the new first card", listOf(CONTINUE_CARDS[1].id), clicks)
    }

    /**
     * Home with the focus on [focus], then [key] pressed [times] to the card [title]; then
     * "Continue watching" becomes [cards]. On the first frame after and a second later, [title] is
     * where it was and [check] holds. Then OK on the focused card.
     */
    private fun continueChanges(
        focus: String,
        key: Int,
        times: Int,
        title: String,
        cards: List<ContinueEntry>,
        check: (ComponentActivity) -> Unit = {},
    ) {
        Tv(null) { HomeScreen(actions.state, actions, rememberFocusMemory(focus)) }
            .use { tv ->
                tv.wait(1000)
                repeat(times) {
                    tv.press(key)
                    tv.wait(1000)
                }
                val before = tv.withActivity { it.cardBounds(title) }!!
                actions.state = actions.state.copy(content = CONTENT.copy(continueWatching = cards))
                for (wait in listOf(16, 1000)) {
                    tv.wait(wait)
                    assertEquals("after $wait ms", before, tv.withActivity { it.cardBounds(title) })
                    tv.withActivity(check)
                }
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
            }
    }

    private fun home(focus: String = "", test: Remote.() -> Unit) =
        home(
            {
                HomeScreen(
                    actions.state,
                    actions,
                    dev.naison.crossfin.ui.rememberFocusMemory(focus),
                )
            },
            test,
        )

    private fun home(content: @Composable () -> Unit, test: Remote.() -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { content() } } }
            idle()
            Remote(scenario).test()
        }
    }

    private companion object {
        /** Left of the first card of a row at its start, in px. */
        const val ROW_START = 96f

        /** How far left a focused "Continue watching" card's enlargement reaches, in px. */
        const val FOCUS_GROWTH = 40f
        const val SCREEN_WIDTH = 1920f

        /** A "Continue watching" card is drawn 4 px left of its place. */
        const val CARD_OFFSET = 4f

        /** A "Continue watching" card and the space after it, in px. */
        const val PITCH = 428f

        /**
         * How far from a whole-card place the row stops at its end, in px: the space between the
         * margins is not a whole number of cards.
         */
        const val END = 4f

        val CONTINUE_CARDS = CONTENT.continueWatching!!
    }
}
