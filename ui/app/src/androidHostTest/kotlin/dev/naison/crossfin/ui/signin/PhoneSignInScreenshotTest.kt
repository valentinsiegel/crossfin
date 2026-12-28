package dev.naison.crossfin.ui.signin

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.rememberFocusMemory
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Sign in on a phone (PhSignServer, PhSignUsers1, PhSignForm), and the screens with no phone board.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneSignInScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    fun phSignServer() = captureTouchBoard {
        Servers(ServersUiState(listOf(Server("1", "Home", "http://192.168.1.20:8096")), true))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun serversNone() = captureTouchBoard { Servers(ServersUiState(emptyList(), true)) }

    @Test(timeout = TEST_TIMEOUT)
    fun serversLooking() = captureTouchBoard { Servers(ServersUiState()) }

    @Test(timeout = TEST_TIMEOUT) fun phSignUsers1() = captureTouchBoard { Users() }

    @Test(timeout = TEST_TIMEOUT) fun phSignForm() = captureTouchBoard { Credentials() }

    @Test(timeout = TEST_TIMEOUT)
    fun address() = captureTouchBoard {
        val tried = listOf("https://192.168.1.20", "http://192.168.1.20:8096")
        AddressScreen(
            AddressUiState("192.168.1.20", AddressMessage.NotFound("192.168.1.20", tried)),
            {},
            {},
            {},
            {},
            {},
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun password() = captureTouchBoard {
        Password(
            PasswordUiState(
                "Alex",
                askUserName = false,
                error = SignInError.WrongPassword,
                quickConnect = false,
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun quickConnect() = captureTouchBoard {
        QuickConnectScreen(QuickConnectState.Expired("271904"), {}, {})
    }

    @Test(timeout = TEST_TIMEOUT)
    fun quickConnectWaiting() = captureTouchBoard {
        QuickConnectScreen(QuickConnectState.Waiting("271904"), {}, {})
    }

    @Composable private fun Servers(state: ServersUiState) = ServersScreen(state, {}, {}, {})

    @Composable
    private fun Users() =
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

    /** The board's state: the password is being typed in. */
    @Composable
    private fun Credentials() =
        Password(PasswordUiState("sam", askUserName = true, password = Secret("bluesky42")))

    @Composable
    private fun Password(state: PasswordUiState) =
        PasswordScreen(state, {}, {}, {}, {}, {}, {}, {}, rememberFocusMemory(PASS_FIELD))
}
