package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.AnConnect
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.FormMessage
import dev.naison.crossfin.ui.design.FormNote
import dev.naison.crossfin.ui.design.FormWaiting
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.TOUCH_FORM_WIDTH
import dev.naison.crossfin.ui.design.TextField
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.normalCrossing
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.cancel
import dev.naison.crossfin.ui.resources.sign_address_invalid
import dev.naison.crossfin.ui.resources.sign_address_not_found
import dev.naison.crossfin.ui.resources.sign_addresses_tried
import dev.naison.crossfin.ui.resources.sign_connect
import dev.naison.crossfin.ui.resources.sign_connect_title
import dev.naison.crossfin.ui.resources.sign_connecting
import dev.naison.crossfin.ui.resources.sign_server_address
import dev.naison.crossfin.ui.resources.sign_server_address_example
import org.jetbrains.compose.resources.stringResource

/** Server address form (boards SignAddr, SignAddrKb, SignAddrBad, SignAddrWait, SignAddrErr). */
@Composable
fun AddressScreen(
    state: AddressUiState,
    onAddressChange: (String) -> Unit,
    onKeyboardClosed: () -> Unit,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    focus: FocusMemory = rememberFocusMemory(),
) {
    val cancel = remember { FocusRequester() }
    // The wait ends: at Normal the waiting form and the result crossfade (AnConnectNorm).
    val waited = remember { booleanArrayOf(state.connecting) }
    val crossing =
        if (waited[0] && !state.connecting) LocalMotion.current.normalCrossing(AnConnect.NORMAL)
        else null
    SideEffect { waited[0] = state.connecting }
    Crossfade(state, { it.connecting }, crossing, Modifier.fillMaxSize()) { shown ->
        Form(
            shown,
            onAddressChange,
            onKeyboardClosed = onKeyboardClosed,
            onConnect = onConnect,
            onCancel = onCancel,
            onBack = onBack,
            cancel,
            focus,
        )
    }
    WaitFocus(state.connecting, cancel) {
        // Board SignAddrErr: back on the field. Coming back from "Who's watching?": the focus of
        // before.
        if (state.message is AddressMessage.NotFound || !focus.focus()) focus.focus(FIELD)
    }
}

@Composable
private fun Form(
    state: AddressUiState,
    onAddressChange: (String) -> Unit,
    onKeyboardClosed: () -> Unit,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    cancel: FocusRequester,
    focus: FocusMemory,
) {
    FormScreen(
        title = stringResource(Res.string.sign_connect_title),
        avatar = { AvatarIcon(Icons.ServerLarge) },
        onBack = onBack,
        fields = {
            Column(verticalArrangement = Arrangement.spacedBy(8.bp)) {
                TextField(
                    state.address,
                    onAddressChange,
                    stringResource(Res.string.sign_server_address),
                    Icons.Server,
                    Modifier.focusMemory(focus, FIELD),
                    placeholder = stringResource(Res.string.sign_server_address_example),
                    enabled = !state.connecting,
                    keyboardType = KeyboardType.Uri,
                    onKeyboardClosed = onKeyboardClosed,
                )
                when (state.message) {
                    AddressMessage.Invalid ->
                        FormMessage(stringResource(Res.string.sign_address_invalid))
                    is AddressMessage.NotFound ->
                        FormMessage(stringResource(Res.string.sign_address_not_found))
                    null -> {}
                }
            }
            val message = state.message
            if (message is AddressMessage.NotFound) AddressesTried(message.tried)
            if (state.connecting)
                FormWaiting(
                    stringResource(Res.string.sign_connecting, state.address),
                    spinning = true,
                )
        },
        buttons = {
            if (state.connecting) {
                Button(
                    stringResource(Res.string.cancel),
                    onCancel,
                    Modifier.focusRequester(cancel).formButton(),
                    size = ButtonSize.Form,
                )
            } else {
                Button(
                    stringResource(Res.string.sign_connect),
                    onConnect,
                    Modifier.focusMemory(focus, CONNECT).formButton(),
                    size = ButtonSize.Form,
                    enabled = state.canConnect,
                    primary = true,
                )
            }
        },
    )
}

/** Board SignAddrErr: the addresses tried, without a reason for each. */
@Composable
private fun AddressesTried(addresses: List<String>) {
    Column(
        Modifier.width(if (LocalTouch.current) TOUCH_FORM_WIDTH else 640.bp)
            .background(Colors.TriedAddresses, Corners.Card)
            .padding(start = 22.bp, top = 16.bp, end = 22.bp, bottom = 14.bp),
    ) {
        FormNote(stringResource(Res.string.sign_addresses_tried), Modifier.padding(bottom = 4.bp))
        addresses.forEach { BasicText(it, style = Type.AddressTried, maxLines = 1) }
    }
}

private const val FIELD = "field"
private const val CONNECT = "connect"
