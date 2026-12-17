package dev.naison.crossfin.ui.signin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.captureBoard
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.start.STILL
import dev.naison.crossfin.ui.start.StartLogo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One screenshot per sign in and start board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class SignInScreenshotTest {
    @Test
    fun signServer() = captureBoard { Servers(ServersUiState(listOf(HOME), searched = true)) }

    @Test
    fun signServerNone() = captureBoard { Servers(ServersUiState(searched = true)) }

    @Test
    fun signAddr() = captureBoard { Address(AddressUiState()) }

    /** The keyboard is the TV's: only the field and the enabled Connect button are the app's. */
    @Test
    fun signAddrKb() = captureBoard { Address(AddressUiState("192.168.1.2")) }

    @Test
    fun signAddrBad() = captureBoard { Address(AddressUiState("home server", AddressMessage.Invalid)) }

    @Test
    fun signAddrWait() = captureBoard { Address(AddressUiState("192.168.1.20", connecting = true)) }

    @Test
    fun signAddrErr() = captureBoard {
        val tried = listOf("https://192.168.1.20", "https://192.168.1.20:8096", "https://192.168.1.20:8920", "http://192.168.1.20", "http://192.168.1.20:8096")
        Address(AddressUiState("192.168.1.20", AddressMessage.NotFound("192.168.1.20", tried)))
    }

    @Test
    fun signUsers() = captureBoard {
        UsersScreen("Home", UsersUiState.Loaded(listOf(User("1", "Alex"), User("2", "Sam"), User("3", "Charlie"))), {}, {}, {}, {})
    }

    @Test
    fun signUsersNone() = captureBoard { UsersScreen("Home", UsersUiState.Loaded(emptyList()), {}, {}, {}, {}) }

    @Test
    fun signCredEmpty() = captureBoard { Password(PasswordUiState("", askUserName = true)) }

    @Test
    fun signCred() = captureBoard {
        Password(PasswordUiState("sam", askUserName = true, password = "bluesky42", passwordShown = true), focus = SIGN_IN)
    }

    @Test
    fun signQcOff() = captureBoard { Password(PasswordUiState("sam", askUserName = true, quickConnect = false), focus = PASSWORD) }

    @Test
    fun signPass() = captureBoard { Password(PasswordUiState("Alex", askUserName = false)) }

    @Test
    fun signPassFilled() = captureBoard { Password(PasswordUiState("Alex", askUserName = false, password = "bluesky42"), focus = SIGN_IN) }

    @Test
    fun signPassShown() = captureBoard {
        Password(PasswordUiState("Alex", askUserName = false, password = "bluesky42", passwordShown = true))
        MoveFocusRight()
    }

    @Test
    fun signPassWrong() = captureBoard { Password(PasswordUiState("Alex", askUserName = false, error = SignInError.WrongPassword)) }

    @Test
    fun signBlocked() = captureBoard { Password(PasswordUiState("Alex", askUserName = false, error = SignInError.Blocked)) }

    @Test
    fun signPassWait() = captureBoard { Password(PasswordUiState("Alex", askUserName = false, password = "bluesky42", signingIn = true)) }

    @Test
    fun signExpired() = captureBoard { Password(PasswordUiState("Alex", askUserName = false, expired = true)) }

    @Test
    fun signQuick() = captureBoard { Quick(QuickConnectStep.Waiting) }

    @Test
    fun signQuickOk() = captureBoard { Quick(QuickConnectStep.Accepted) }

    @Test
    fun signQuickExpired() = captureBoard { Quick(QuickConnectStep.Expired) }

    @Test
    fun signQuickErr() = captureBoard { Quick(QuickConnectStep.Failed) }

    @Test
    fun startScreen() = captureBoard { StartLogo(STILL) }

    /** Board StartAnim's picture: the line growing, nothing else shown yet. */
    @Test
    fun startAnim() = captureBoard { StartLogo(25) }

    @Composable
    private fun Servers(state: ServersUiState) = ServersScreen(state, {}, {}, {})

    @Composable
    private fun Address(state: AddressUiState) = AddressScreen(state, {}, {}, {}, {}, {})

    @Composable
    private fun Password(state: PasswordUiState, focus: String? = null) {
        val memory = if (focus == null) rememberFocusMemory(if (state.askUserName) "username" else PASSWORD) else rememberFocusMemory(focus)
        PasswordScreen(state, {}, {}, {}, {}, {}, {}, {}, memory)
    }

    @Composable
    private fun Quick(step: QuickConnectStep) = QuickConnectScreen(QuickConnectUiState(step, "271904"), {}, {})

    /** After the screen has put the focus on the password: Right, to the eye button. */
    @Composable
    private fun MoveFocusRight() {
        val focusManager = LocalFocusManager.current
        LaunchedEffect(Unit) {
            repeat(10) { withFrameNanos { } }
            focusManager.moveFocus(FocusDirection.Right)
        }
    }

    private companion object {
        val HOME = Server("1", "Home", "192.168.1.20")
    }
}
