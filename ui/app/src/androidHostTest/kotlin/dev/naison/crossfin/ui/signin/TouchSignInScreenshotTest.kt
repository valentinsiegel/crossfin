package dev.naison.crossfin.ui.signin

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.rememberFocusMemory
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Sign in on a tablet: one screenshot per board (TbLSignUsers, TbPSignUsers, TbLSignCred,
 * TbPSignCred), then the screens that have no tablet board, in portrait.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchSignInScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLSignUsers() = captureTouchBoard { Users() }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPSignUsers() = captureTouchBoard { Users() }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLSignCred() = captureTouchBoard { Credentials() }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPSignCred() = captureTouchBoard { Credentials() }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun serversPortrait() = captureTouchBoard {
        ServersScreen(
            ServersUiState(listOf(Server("1", "Home", "http://192.168.1.20:8096")), true),
            {},
            {},
            {},
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun addressPortrait() = captureTouchBoard {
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
    @Config(qualifiers = TABLET_PORTRAIT)
    fun passwordPortrait() = captureTouchBoard {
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
    @Config(qualifiers = TABLET_PORTRAIT)
    fun quickConnectPortrait() = captureTouchBoard {
        QuickConnectScreen(QuickConnectState.Expired("271904"), {}, {})
    }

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
