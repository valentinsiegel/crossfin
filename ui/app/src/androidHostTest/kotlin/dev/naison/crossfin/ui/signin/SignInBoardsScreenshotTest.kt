package dev.naison.crossfin.ui.signin

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.capture
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.start.STILL
import dev.naison.crossfin.ui.start.StartLogo
import java.time.Duration
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One screenshot per sign in and start board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class SignInBoardsScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    fun signServer() = capture { Servers(ServersUiState(listOf(HOME), searched = true)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signServerNone() = capture { Servers(ServersUiState(searched = true)) }

    @Test(timeout = TEST_TIMEOUT) fun signServerSearch() = capture { Servers(ServersUiState()) }

    @Test(timeout = TEST_TIMEOUT) fun signAddr() = capture { Address(AddressUiState()) }

    /** The keyboard is the TV's: only the field and the enabled Connect button are the app's. */
    @Test(timeout = TEST_TIMEOUT)
    fun signAddrKb() = capture { Address(AddressUiState("192.168.1.2")) }

    @Test(timeout = TEST_TIMEOUT)
    fun signAddrBad() = capture { Address(AddressUiState("home server", AddressMessage.Invalid)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signAddrWait() = capture { Address(AddressUiState("192.168.1.20", connecting = true)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signAddrErr() = capture {
        val tried =
            listOf(
                "https://192.168.1.20",
                "https://192.168.1.20:8096",
                "https://192.168.1.20:8920",
                "http://192.168.1.20",
                "http://192.168.1.20:8096",
            )
        Address(AddressUiState("192.168.1.20", AddressMessage.NotFound("192.168.1.20", tried)))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signUsers() = capture {
        UsersScreen(
            "Home",
            UsersUiState.Loaded(
                listOf("Alex", "Sam", "Charlie").mapIndexed { i, name ->
                    UserTile(User("$i", name))
                },
            ),
            {},
            {},
            {},
            {},
        )
    }

    /** "Who's watching?" opened from Home or Settings: "Signed in" under the current user. */
    @Test(timeout = TEST_TIMEOUT)
    fun swB1() = capture {
        UsersScreen(
            "Home",
            UsersUiState.Loaded(
                listOf("Alex", "Sam", "Charlie").mapIndexed { i, name ->
                    UserTile(User("$i", name), current = i == 0)
                },
            ),
            {},
            {},
            {},
            {},
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signUsersNone() = capture {
        UsersScreen("Home", UsersUiState.Loaded(emptyList()), {}, {}, {}, {})
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signCredEmpty() = capture { Password(PasswordUiState("", askUserName = true)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signCred() = capture {
        Password(
            PasswordUiState(
                "sam",
                askUserName = true,
                password = Secret("bluesky42"),
                passwordShown = true,
            ),
            focus = SIGN_IN,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signQcOff() = capture {
        Password(
            PasswordUiState("sam", askUserName = true, quickConnect = false),
            focus = PASS_FIELD,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signPass() = capture { Password(PasswordUiState("Alex", askUserName = false)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signPassFilled() = capture {
        Password(
            PasswordUiState("Alex", askUserName = false, password = Secret("bluesky42")),
            focus = SIGN_IN,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signPassLong() = capture {
        Password(
            PasswordUiState(
                "Alex",
                askUserName = false,
                password = Secret("correct horse battery staple 2024 ok"),
            ),
            focus = SIGN_IN,
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signPassShown() = capture {
        Password(
            PasswordUiState(
                "Alex",
                askUserName = false,
                password = Secret("bluesky42"),
                passwordShown = true,
            ),
        )
        MoveFocusRight()
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signPassWrong() = capture {
        Password(PasswordUiState("Alex", askUserName = false, error = SignInError.WrongPassword))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signBlocked() = capture {
        Password(PasswordUiState("Alex", askUserName = false, error = SignInError.Blocked))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signPassWait() = capture {
        Password(
            PasswordUiState(
                "Alex",
                askUserName = false,
                password = Secret("bluesky42"),
                signingIn = true,
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signExpired() = capture {
        Password(PasswordUiState("Alex", askUserName = false, expired = true))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signQuick() = capture { Quick(QuickConnectState.Waiting(CODE)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signQuickOk() = capture { Quick(QuickConnectState.Accepted(CODE)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signQuickExpired() = capture { Quick(QuickConnectState.Expired(CODE)) }

    @Test(timeout = TEST_TIMEOUT)
    fun signQuickErr() = capture { Quick(QuickConnectState.Failed(CODE, DataError.Unreachable)) }

    @Test(timeout = TEST_TIMEOUT) fun startScreen() = capture { StartLogo({ STILL }) }

    /** Board StartAnim's picture: the line growing, nothing else shown yet. */
    @Test(timeout = TEST_TIMEOUT) fun startAnim() = capture { StartLogo({ 25 }) }

    @get:Rule val test = TestName()

    /**
     * [captureBoard] with the class in the file name, so that the French subclass has its own
     * files.
     */
    private fun capture(content: @Composable BoxScope.() -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board(content) } }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            scenario.capture("${javaClass.simpleName}.${test.methodName}")
        }
    }

    @Composable private fun Servers(state: ServersUiState) = ServersScreen(state, {}, {}, {})

    @Composable
    private fun Address(state: AddressUiState) = AddressScreen(state, {}, {}, {}, {}, {})

    @Composable
    private fun Password(state: PasswordUiState, focus: String? = null) {
        val memory =
            if (focus == null)
                rememberFocusMemory(if (state.askUserName) "username" else PASS_FIELD)
            else rememberFocusMemory(focus)
        PasswordScreen(state, {}, {}, {}, {}, {}, {}, {}, memory)
    }

    @Composable private fun Quick(state: QuickConnectState) = QuickConnectScreen(state, {}, {})

    /** After the screen has put the focus on the password: Right, to the eye button. */
    @Composable
    private fun MoveFocusRight() {
        val focusManager = LocalFocusManager.current
        LaunchedEffect(Unit) {
            repeat(10) { withFrameNanos {} }
            focusManager.moveFocus(FocusDirection.Right)
        }
    }

    private companion object {
        val HOME = Server("1", "Home", "192.168.1.20")
        const val CODE = "271904"
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class SignInBoardsFrenchScreenshotTest : SignInBoardsScreenshotTest()
