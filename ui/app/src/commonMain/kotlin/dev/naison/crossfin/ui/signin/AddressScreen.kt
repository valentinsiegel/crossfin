package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.FormMessage
import dev.naison.crossfin.ui.design.FormNote
import dev.naison.crossfin.ui.design.FormWaiting
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.TextField
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.bsp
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
    focus: FocusMemory = rememberFocusMemory(FIELD),
) {
    val cancel = remember { FocusRequester() }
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
                    AddressMessage.Invalid -> FormMessage(stringResource(Res.string.sign_address_invalid))
                    is AddressMessage.NotFound -> FormMessage(stringResource(Res.string.sign_address_not_found))
                    null -> {}
                }
            }
            val message = state.message
            if (message is AddressMessage.NotFound) AddressesTried(message.tried)
            if (state.connecting) FormWaiting(stringResource(Res.string.sign_connecting, state.address))
        },
        buttons = {
            if (state.connecting) {
                Button(stringResource(Res.string.cancel), onCancel, Modifier.focusRequester(cancel), size = ButtonSize.Form)
            } else {
                Button(
                    stringResource(Res.string.sign_connect),
                    onConnect,
                    Modifier.focusMemory(focus, CONNECT),
                    size = ButtonSize.Form,
                    enabled = state.canConnect,
                )
            }
        },
    )
    LaunchedEffect(state.connecting) {
        when {
            state.connecting -> {
                withFrameNanos { }
                cancel.requestFocus()
            }
            // Board SignAddrErr: back on the field. Coming back from "Who's watching?": the focus of before.
            state.message is AddressMessage.NotFound -> focus.focus(FIELD)
            !focus.focus() -> focus.focus(FIELD)
        }
    }
}

/** Board SignAddrErr: the addresses tried, without a reason for each. */
@Composable
private fun AddressesTried(addresses: List<String>) {
    Column(
        Modifier
            .width(640.bp)
            .background(TRIED_BACKGROUND, Corners.Card)
            .padding(start = 22.bp, top = 16.bp, end = 22.bp, bottom = 14.bp),
    ) {
        FormNote(stringResource(Res.string.sign_addresses_tried), Modifier.padding(bottom = 4.bp))
        val style = Type.FormLine.copy(fontWeight = FontWeight.Medium, lineHeight = 34.bsp)
        addresses.forEach { BasicText(it, style = style, maxLines = 1) }
    }
}

private const val FIELD = "field"
private const val CONNECT = "connect"
private val TRIED_BACKGROUND = Color(0x0FFFFFFF)
