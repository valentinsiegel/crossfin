package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.FormMessage
import dev.naison.crossfin.ui.design.FormNote
import dev.naison.crossfin.ui.design.FormWaiting
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.PasswordField
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TextField
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.cancel
import dev.naison.crossfin.ui.resources.sign_blocked
import dev.naison.crossfin.ui.resources.sign_expired
import dev.naison.crossfin.ui.resources.sign_in
import dev.naison.crossfin.ui.resources.sign_password
import dev.naison.crossfin.ui.resources.sign_quick_connect_off
import dev.naison.crossfin.ui.resources.sign_signing_in
import dev.naison.crossfin.ui.resources.sign_use_quick_connect
import dev.naison.crossfin.ui.resources.sign_username
import dev.naison.crossfin.ui.resources.sign_wrong_password
import org.jetbrains.compose.resources.stringResource

/**
 * Password form of a user (boards SignPass, SignPassFilled, SignPassShown, SignPassWrong,
 * SignBlocked, SignPassWait, SignExpired), or the username and password form of "Another account"
 * (boards SignCredEmpty, SignCred, SignQcOff).
 */
@Composable
fun PasswordScreen(
    state: PasswordUiState,
    onUserNameChange: (String) -> Unit,
    onPasswordChange: (Secret) -> Unit,
    onPasswordShownChange: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onCancel: () -> Unit,
    onQuickConnect: () -> Unit,
    onBack: () -> Unit,
    focus: FocusMemory = rememberFocusMemory(),
) {
    if (state.unreachable) return ServerError(onSignIn, onBack)
    val cancel = remember { FocusRequester() }
    FormScreen(
        title = if (state.askUserName) stringResource(Res.string.sign_in) else state.userName,
        avatar = {
            if (state.askUserName) AvatarIcon(Icons.UserLarge) else AvatarLetter(state.userName)
        },
        onBack = onBack,
        status =
            if (state.expired) {
                { FormMessage(stringResource(Res.string.sign_expired), error = false) }
            } else {
                null
            },
        fields = {
            if (state.askUserName) {
                TextField(
                    state.userName,
                    onUserNameChange,
                    stringResource(Res.string.sign_username),
                    Icons.User,
                    Modifier.focusMemory(focus, USERNAME),
                    enabled = !state.signingIn,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.bp)) {
                PasswordField(
                    state.password.reveal(),
                    { onPasswordChange(Secret(it)) },
                    stringResource(Res.string.sign_password),
                    state.passwordShown,
                    onPasswordShownChange,
                    Modifier.focusMemory(focus, PASS_FIELD),
                    enabled = !state.signingIn,
                )
                when (state.error) {
                    SignInError.WrongPassword ->
                        FormMessage(stringResource(Res.string.sign_wrong_password))
                    SignInError.Blocked -> FormMessage(stringResource(Res.string.sign_blocked))
                    null -> {}
                }
            }
            if (state.signingIn) FormWaiting(stringResource(Res.string.sign_signing_in))
        },
        buttons = {
            if (state.signingIn) {
                Button(
                    stringResource(Res.string.cancel),
                    onCancel,
                    Modifier.focusRequester(cancel).formButton(),
                    size = ButtonSize.Form,
                )
            } else {
                Button(
                    stringResource(Res.string.sign_in),
                    {
                        // After a refusal or Cancel the focus goes to the password (boards
                        // SignPassWrong, SignBlocked).
                        focus.select(PASS_FIELD)
                        onSignIn()
                    },
                    Modifier.focusMemory(focus, SIGN_IN).formButton(),
                    size = ButtonSize.Form,
                    enabled = state.canSignIn,
                    primary = true,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.bp),
                ) {
                    Button(
                        stringResource(Res.string.sign_use_quick_connect),
                        onQuickConnect,
                        Modifier.focusMemory(focus, QUICK_CONNECT).formButton(),
                        size = ButtonSize.Form,
                        grey = true,
                        enabled = state.quickConnect,
                    )
                    if (!state.quickConnect)
                        FormNote(stringResource(Res.string.sign_quick_connect_off))
                }
            }
        },
    )
    WaitFocus(state.signingIn, cancel) {
        if (!focus.focus()) focus.focus(if (state.askUserName) USERNAME else PASS_FIELD)
    }
}

private const val USERNAME = "username"
internal const val PASS_FIELD = "password"
internal const val SIGN_IN = "sign-in"
private const val QUICK_CONNECT = "quick-connect"
