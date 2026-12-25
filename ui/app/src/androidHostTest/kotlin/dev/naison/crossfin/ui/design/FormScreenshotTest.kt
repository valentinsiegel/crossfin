package dev.naison.crossfin.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sign in boards: fields, error and information lines, form buttons. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class FormScreenshotTest {
    /** Board SignPass: empty password, focus on the field. */
    @Test(timeout = TEST_TIMEOUT)
    fun passwordEmpty() = captureBoard {
        Form {
            PasswordField(
                "",
                {},
                "Password",
                shown = false,
                onShownChange = {},
                modifier = Modifier.focusedAtStart(),
            )
            Buttons()
        }
    }

    /** Board SignPassFilled: password hidden, focus on Sign in. */
    @Test(timeout = TEST_TIMEOUT)
    fun passwordFilled() = captureBoard {
        Form {
            PasswordField("bluesky42", {}, "Password", shown = false, onShownChange = {})
            Buttons(focusSignIn = true)
        }
    }

    /** Board SignPassShown: focus on the eye button, password shown. */
    @Test(timeout = TEST_TIMEOUT)
    fun passwordShown() = captureBoard {
        Form {
            PasswordField(
                "bluesky42",
                {},
                "Password",
                shown = true,
                onShownChange = {},
                modifier = Modifier.focusedAtStart(1),
            )
            Buttons()
        }
    }

    /** Board SignPassWrong: error line under the field. */
    @Test(timeout = TEST_TIMEOUT)
    fun passwordWrong() = captureBoard {
        Form {
            Column(verticalArrangement = Arrangement.spacedBy(8.bp)) {
                PasswordField(
                    "",
                    {},
                    "Password",
                    shown = false,
                    onShownChange = {},
                    modifier = Modifier.focusedAtStart(),
                )
                FormMessage("Could not sign in. Check your password.")
            }
            Buttons()
        }
    }

    /** Boards SignAddr and SignExpired: placeholder, Connect unavailable, grey information line. */
    @Test(timeout = TEST_TIMEOUT)
    fun address() = captureBoard {
        Form {
            FormMessage("The server signed you out. Enter your password.", error = false)
            TextField(
                "",
                {},
                "Server address",
                Icons.Server,
                Modifier.focusedAtStart(),
                placeholder = "For example 192.168.1.20",
            )
            Button("Connect", {}, size = ButtonSize.Form, enabled = false)
        }
    }

    /** Board SignQcOff: username filled, Quick Connect unavailable with its reason. */
    @Test(timeout = TEST_TIMEOUT)
    fun quickConnectOff() = captureBoard {
        Form {
            TextField("sam", {}, "Username", Icons.User)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.bp),
            ) {
                Button("Sign in", {}, size = ButtonSize.Form)
                Button(
                    "Use Quick Connect",
                    {},
                    size = ButtonSize.Form,
                    grey = true,
                    enabled = false,
                )
                FormNote("Quick Connect is turned off on this server", Modifier.padding(top = 0.bp))
            }
        }
    }

    /** Board SignPassWait: the form waits, Cancel focused. */
    @Test(timeout = TEST_TIMEOUT)
    fun waiting() = captureBoard {
        Form {
            PasswordField(
                "bluesky42",
                {},
                "Password",
                shown = false,
                onShownChange = {},
                enabled = false,
            )
            FormWaiting("Signing in…")
            Button("Cancel", {}, Modifier.focusedAtStart(), size = ButtonSize.Form)
        }
    }

    @Composable
    private fun Form(content: @Composable () -> Unit) =
        Box(Modifier.fillMaxSize()) {
            IconButton(Icons.Back, "Back", {}, Modifier.offset(x = 96.bp, y = 54.bp))
            Column(
                Modifier.offset(x = 640.bp, y = 340.bp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(32.bp),
            ) {
                content()
            }
        }

    @Composable
    private fun Buttons(focusSignIn: Boolean = false) {
        Column(verticalArrangement = Arrangement.spacedBy(16.bp)) {
            Button(
                "Sign in",
                {},
                if (focusSignIn) Modifier.focusedAtStart() else Modifier,
                size = ButtonSize.Form,
            )
            Button("Use Quick Connect", {}, size = ButtonSize.Form, grey = true)
        }
    }
}
