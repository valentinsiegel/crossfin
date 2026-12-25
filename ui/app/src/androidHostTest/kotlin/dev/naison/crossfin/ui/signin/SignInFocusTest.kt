package dev.naison.crossfin.ui.signin

import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.FocusRingArea
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.ScreenShown
import dev.naison.crossfin.ui.design.Tv
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.screenChange
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsPage
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * First focus of "Who's watching?" (boards SignUsers, SignUsersNone), with real key events on a
 * screen laid out at each frame as on the TV. OK tells what has the focus.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class SignInFocusTest {
    private val clicks = mutableListOf<String>()

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Composable
    private fun Users(state: UsersUiState) =
        UsersScreen(
            "Home",
            state,
            onUser = { clicks += it.user.name },
            onAnotherAccount = { clicks += "sign in" },
            onRetry = {},
            onBack = { clicks += "back" },
        )

    /** Board SignUsersNone: the focus is on "Sign in", the only tile, not on Back. */
    @Test(timeout = TEST_TIMEOUT)
    fun noUsersFocusesSignIn() =
        Tv(Motion.Normal) { Users(UsersUiState.Loaded(emptyList())) }
            .use { tv ->
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                assertEquals(listOf("sign in"), clicks)
            }

    /** The list arrives after the screen opened: the focus goes to the first tile. */
    @Test(timeout = TEST_TIMEOUT)
    fun usersArrivingLaterTakeTheFocus() {
        var state by mutableStateOf<UsersUiState>(UsersUiState.Loading)
        Tv(Motion.Normal) { Users(state) }
            .use { tv ->
                state = UsersUiState.Loaded(listOf(UserTile(ACCOUNT.user)))
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                assertEquals(listOf("Alex"), clicks)
            }
    }

    /**
     * After "Sign out" (board SetSignOutAsk), "Who's watching?" opens while the "Sign out?" window
     * of Settings is still drawn, in the screen change. The focus goes to the main tile, not to
     * Back.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun afterSignOutTheFocusIsOnSignIn() = afterSignOut(UsersUiState.Loaded(emptyList()), "sign in")

    @Test(timeout = TEST_TIMEOUT)
    fun afterSignOutTheFocusIsOnTheFirstUser() =
        afterSignOut(UsersUiState.Loaded(listOf(UserTile(ACCOUNT.user))), "Alex")

    /**
     * "Switch user" (no window): the list still loads when Settings has gone. The focus is not
     * given to Back meanwhile; the first tile takes it once the list is there.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun usersArrivingAfterSettingsLeftTakeTheFocus() {
        var state by mutableStateOf<UsersUiState>(UsersUiState.Loading)
        switchUser({ Users(state) }) { tv ->
            state = UsersUiState.Loaded(listOf(UserTile(ACCOUNT.user)))
            tv.wait(500)
            tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
            tv.wait(1000)
            assertEquals(listOf("Alex"), clicks)
        }
    }

    /**
     * While the list loads, an arrow key still moves the focus into the screen: to Back, the only
     * element.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun anArrowWhileTheListLoadsReachesBack() =
        switchUser({ Users(UsersUiState.Loading) }) { tv ->
            tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
            tv.wait(500)
            assertEquals("nothing focused", emptyList<String>(), clicks)
            tv.press(KeyEvent.KEYCODE_DPAD_UP)
            tv.wait(500)
            tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
            tv.wait(500)
            assertEquals(listOf("back"), clicks)
        }

    /**
     * Settings with the focus on "Switch user", then OK: "Who's watching?" opens and Settings
     * leaves.
     */
    private fun switchUser(users: @Composable () -> Unit, test: (Tv) -> Unit) {
        var switched by mutableStateOf(false)
        val settings =
            object : SettingsActions {
                override fun switchUser() {
                    switched = true
                }
            }
        val state = SettingsUiState("Alex", "Home", page = SettingsPage.Account)
        Tv(Motion.Normal) {
                AnimatedContent(
                    switched,
                    transitionSpec = { screenChange(Motion.Normal, back = false) },
                ) { out ->
                    ScreenShown(out == switched) {
                        FocusRingArea {
                            if (out) users()
                            else SettingsScreen(state, settings, rememberFocusMemory("switch-user"))
                        }
                    }
                }
            }
            .use { tv ->
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                assertTrue(switched)
                test(tv)
            }
    }

    private fun afterSignOut(users: UsersUiState, expected: String) {
        var signedOut by mutableStateOf(false)
        val settings =
            object : SettingsActions {
                // The window stays open: the view model replaces the back stack.
                override fun confirmSignOut() {
                    signedOut = true
                }
            }
        val state = SettingsUiState("Alex", "Home", page = SettingsPage.Account, askSignOut = true)
        Tv(Motion.Normal) {
                AnimatedContent(
                    signedOut,
                    transitionSpec = { screenChange(Motion.Normal, back = false) },
                ) { out ->
                    ScreenShown(out == signedOut) {
                        FocusRingArea {
                            if (out) Users(users)
                            else SettingsScreen(state, settings, rememberFocusMemory("sign-out"))
                        }
                    }
                }
            }
            .use { tv ->
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER) // "Sign out" in the window
                tv.wait(1000)
                assertTrue(signedOut)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(1000)
                assertEquals(listOf(expected), clicks)
            }
    }

    /**
     * Board SignAddr: OK on the address opens the keyboard. A keyboard that reports no insets (none
     * does in this test) closes unseen: Down then still leaves the field, for Connect.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun downLeavesTheAddressFieldAfterTyping() =
        Tv(Motion.Normal) {
                AddressScreen(
                    AddressUiState("192.168.1.20"),
                    onAddressChange = {},
                    onKeyboardClosed = { clicks += "closed" },
                    onConnect = { clicks += "connect" },
                    onCancel = {},
                    onBack = { clicks += "back" },
                )
            }
            .use { tv ->
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
                assertEquals(listOf("closed", "connect"), clicks)
            }

    /**
     * Board SignAddr: the keyboard's Done closes it, the address is checked and the focus is back
     * on the field.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun doneOnTheKeyboardEndsTyping() =
        Tv(Motion.Normal) {
                AddressScreen(
                    AddressUiState("192.168.1.20"),
                    onAddressChange = {},
                    onKeyboardClosed = { clicks += "closed" },
                    onConnect = { clicks += "connect" },
                    onCancel = {},
                    onBack = { clicks += "back" },
                )
            }
            .use { tv ->
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
                tv.imeAction(EditorInfo.IME_ACTION_DONE)
                tv.wait(500)
                assertEquals(listOf("closed"), clicks)
                tv.press(KeyEvent.KEYCODE_DPAD_DOWN)
                tv.wait(500)
                tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
                tv.wait(500)
                assertEquals(listOf("closed", "connect"), clicks)
            }
}
