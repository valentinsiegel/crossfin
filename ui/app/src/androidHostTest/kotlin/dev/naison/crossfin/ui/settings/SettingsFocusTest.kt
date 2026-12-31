package dev.naison.crossfin.ui.settings

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.rememberFocusMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings with real key events (board NavWin: Back closes a window). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class SettingsFocusTest {
    private var asks = 0
    private val actions =
        object : SettingsActions {
            var state by
                mutableStateOf(SettingsUiState("Alex", "Home", page = SettingsPage.Account))

            override fun signOut() {
                asks++
                state = state.copy(askSignOut = true)
            }

            override fun cancelSignOut() {
                state = state.copy(askSignOut = false)
            }
        }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backClosesTheSignOutWindowAndTheFocusComesBackToSignOut() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        SettingsScreen(actions.state, actions, rememberFocusMemory("sign-out"))
                    }
                }
            }
            idle()
            fun press(code: Int) {
                scenario.onActivity {
                    it.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                }
                idle()
                scenario.onActivity {
                    it.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
                }
                idle()
            }
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue(actions.state.askSignOut)
            press(KeyEvent.KEYCODE_BACK)
            assertFalse(actions.state.askSignOut)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("OK on Sign out again", 2, asks)
        }
    }

    /**
     * Board SetNav: Left from the page goes to the category shown, not to the one beside the row.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun leftFromThePageGoesToTheCategoryShown() {
        val pages = mutableListOf<SettingsPage>()
        val account =
            object : SettingsActions {
                override fun showPage(page: SettingsPage) {
                    pages += page
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        SettingsScreen(actions.state, account, rememberFocusMemory("sign-out"))
                    }
                }
            }
            idle()
            Remote(scenario).press(KeyEvent.KEYCODE_DPAD_LEFT)
            assertEquals(listOf(SettingsPage.Account), pages)
        }
    }

    /**
     * Board SetNav: Down from the top bar's Back goes to the category shown, not to the first one.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun downFromTheTopBarGoesToTheCategoryShown() {
        val pages = mutableListOf<SettingsPage>()
        val account =
            object : SettingsActions {
                override fun showPage(page: SettingsPage) {
                    pages += page
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        SettingsScreen(
                            actions.state,
                            account,
                            rememberFocusMemory("category:Playback"),
                        )
                    }
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.press(KeyEvent.KEYCODE_DPAD_UP)
            pages.clear()
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN)
            assertEquals(listOf(SettingsPage.Account), pages)
        }
    }

    /**
     * Boards SetAnim, SetAnimPick; NavWin: OK on a choice applies it and closes the window, Back
     * changes nothing.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun okOnAnimationsOpensItsChoicesAndOkOnOneAppliesIt() {
        val chosen = mutableListOf<Animations>()
        val display =
            object : SettingsActions {
                var state by
                    mutableStateOf(SettingsUiState("Alex", "Home", page = SettingsPage.Display))

                override fun pickAnimations() {
                    state = state.copy(pickAnimations = true)
                }

                override fun chooseAnimations(animations: Animations) {
                    chosen += animations
                    state = state.copy(animations = animations, pickAnimations = false)
                }

                override fun closeAnimations() {
                    state = state.copy(pickAnimations = false)
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        SettingsScreen(display.state, display, rememberFocusMemory("animations"))
                    }
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue(display.state.pickAnimations)
            remote.press(KeyEvent.KEYCODE_BACK)
            assertFalse("Back closes the window", display.state.pickAnimations)
            assertEquals(emptyList<Animations>(), chosen)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(Animations.Minimal), chosen)
            assertFalse(display.state.pickAnimations)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue("The focus is back on Animations", display.state.pickAnimations)
        }
    }

    /**
     * Boards SetAdvHdr, SetAdvHdrPick; HandKeys "Window over a window": OK on a choice closes the
     * top window only.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun hdrFormatsOpenOneFormatsChoicesOverTheirWindow() {
        val chosen = mutableListOf<Pair<HdrSetting, HdrChoice>>()
        val advanced =
            object : SettingsActions {
                var state by
                    mutableStateOf(SettingsUiState("Alex", "Home", page = SettingsPage.Advanced))

                override fun openHdr() {
                    state = state.copy(hdrWindow = true)
                }

                override fun closeHdr() {
                    state = state.copy(hdrWindow = false, hdrPick = null)
                }

                override fun pickHdr(format: HdrSetting) {
                    state = state.copy(hdrPick = format)
                }

                override fun chooseHdr(format: HdrSetting, choice: HdrChoice) {
                    chosen += format to choice
                    state = state.copy(hdr = state.hdr + (format to choice), hdrPick = null)
                }

                override fun closeHdrPick() {
                    state = state.copy(hdrPick = null)
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board { SettingsScreen(advanced.state, advanced, rememberFocusMemory("hdr")) }
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue(advanced.state.hdrWindow)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "Focus starts on HDR10: Down is HDR10+",
                HdrSetting.Hdr10Plus,
                advanced.state.hdrPick,
            )
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN)
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(HdrSetting.Hdr10Plus to HdrChoice.Off), chosen)
            assertTrue("The HDR formats window stays", advanced.state.hdrWindow)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "The focus is back on HDR10+",
                HdrSetting.Hdr10Plus,
                advanced.state.hdrPick,
            )
            remote.press(KeyEvent.KEYCODE_BACK)
            assertEquals("Back closes the top window only", null, advanced.state.hdrPick)
            assertTrue(advanced.state.hdrWindow)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_BACK)
            assertFalse(advanced.state.hdrWindow)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue("The focus is back on HDR formats", advanced.state.hdrWindow)
        }
    }

    /**
     * Settings › Playback › Picture fit; NavWin: OK opens the choices, Back closes them, OK on a
     * choice applies it and closes.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun okOnAChoiceRowOpensItsWindowAndOkOnAChoiceAppliesIt() {
        val playback =
            object : SettingsActions {
                var state by
                    mutableStateOf(SettingsUiState("Alex", "Home", page = SettingsPage.Playback))

                override fun openWindow(window: SettingWindow) {
                    state = state.copy(window = window)
                }

                override fun closeWindow() {
                    state = state.copy(window = null)
                }

                override fun changePlayback(change: (PlaybackSettings) -> PlaybackSettings) {
                    state = state.copy(playback = change(state.playback))
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board { SettingsScreen(playback.state, playback, rememberFocusMemory("fit")) }
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(SettingWindow.PictureFit, playback.state.window)
            remote.press(KeyEvent.KEYCODE_BACK)
            assertEquals("Back closes the window", null, playback.state.window)
            assertEquals(PictureFit.Fit, playback.state.playback.pictureFit)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "The focus starts on the current choice",
                PictureFit.AutoCrop,
                playback.state.playback.pictureFit,
            )
            assertEquals(null, playback.state.window)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "The focus is back on Picture fit",
                SettingWindow.PictureFit,
                playback.state.window,
            )
        }
    }

    /** Settings › Playback; board SetPlay: OK on an on/off row turns it over on the row. */
    @Test(timeout = TEST_TIMEOUT)
    fun okOnASwitchTurnsItOver() {
        val playback =
            object : SettingsActions {
                var state by
                    mutableStateOf(SettingsUiState("Alex", "Home", page = SettingsPage.Playback))

                override fun changePlayback(change: (PlaybackSettings) -> PlaybackSettings) {
                    state = state.copy(playback = change(state.playback))
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        SettingsScreen(playback.state, playback, rememberFocusMemory("play-next"))
                    }
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertFalse(playback.state.playback.playNextByItself)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue(playback.state.playback.playNextByItself)
        }
    }

    /**
     * Boards SetRows1, SetRowsSwitch: the arrows move a row, the switch hides it, at once; Back
     * closes the window.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun theRowsWindowMovesAndHidesRowsAndBackClosesIt() {
        val moves = mutableListOf<Pair<String, Int>>()
        val home =
            object : SettingsActions {
                var state by
                    mutableStateOf(
                        SettingsUiState(
                            "Alex",
                            "Home",
                            page = SettingsPage.Home,
                            libraries = LIBRARIES,
                            window = SettingWindow.Rows,
                        ),
                    )

                fun rows() = state.homeRows

                override fun moveRow(id: String, by: Int) {
                    moves += id to by
                    val rows = rows().toMutableList()
                    val from = rows.indexOfFirst { it.id == id }
                    rows.add(from + by, rows.removeAt(from))
                    state = state.copy(home = HomeSettings(rows = rows))
                }

                override fun toggleRow(id: String) {
                    state =
                        state.copy(
                            home =
                                HomeSettings(
                                    rows =
                                        rows().map {
                                            if (it.id == id) it.copy(shown = !it.shown) else it
                                        },
                                ),
                        )
                }

                override fun closeWindow() {
                    state = state.copy(window = null)
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board { SettingsScreen(home.state, home, rememberFocusMemory("rows")) }
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "The focus starts on the first line's down arrow",
                listOf(HomeRow.CONTINUE_WATCHING to 1),
                moves,
            )
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "The focus follows the row",
                HomeRow.CONTINUE_WATCHING,
                home.rows().last().id,
            )
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "On the last line, the focus went to the up arrow",
                HomeRow.CONTINUE_WATCHING to -1,
                moves.last(),
            )
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            remote.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertFalse(home.rows().first { it.id == HomeRow.CONTINUE_WATCHING }.shown)
            assertEquals(SettingWindow.Rows, home.state.window)
            remote.press(KeyEvent.KEYCODE_BACK)
            assertEquals(null, home.state.window)
        }
    }
}

private val LIBRARIES =
    listOf(
        Library("films", "Films", LibraryKind.Films),
        Library("shows", "Séries", LibraryKind.Shows),
    )
