package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.deviceText
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.cancel
import dev.naison.crossfin.ui.resources.sign_quick_accepted
import dev.naison.crossfin.ui.resources.sign_quick_code
import dev.naison.crossfin.ui.resources.sign_quick_expired
import dev.naison.crossfin.ui.resources.sign_quick_new_code
import dev.naison.crossfin.ui.resources.sign_quick_step_1
import dev.naison.crossfin.ui.resources.sign_quick_step_2
import dev.naison.crossfin.ui.resources.sign_quick_step_3
import dev.naison.crossfin.ui.resources.sign_quick_title
import dev.naison.crossfin.ui.resources.sign_quick_unreachable
import dev.naison.crossfin.ui.resources.sign_quick_waiting
import dev.naison.crossfin.ui.resources.sign_use_password
import dev.naison.crossfin.ui.resources.try_again
import org.jetbrains.compose.resources.stringResource

/**
 * Quick Connect code screen (boards SignQuick, SignQuickOk, SignQuickExpired, SignQuickErr). "Use a
 * password instead" and Cancel go back to the password form. Before the server gives a code, the
 * code and its line are left out.
 */
@Composable
fun QuickConnectScreen(state: QuickConnectState?, onNewCode: () -> Unit, onBack: () -> Unit) {
    val first = remember { FocusRequester() }
    val phone = LocalPhone.current
    Box(Modifier.fillMaxSize()) {
        Column(
            if (phone)
                Modifier.fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.tdp)
                    .padding(top = 120.tdp, bottom = 32.tdp)
            else Modifier.fillMaxWidth().padding(top = 150.bp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                stringResource(Res.string.sign_quick_title),
                style =
                    if (phone) Type.ErrorTitle.sized(28, 36).copy(textAlign = TextAlign.Center)
                    else Type.ErrorTitle,
            )
            Column(
                Modifier.padding(top = 56.bp),
                verticalArrangement = Arrangement.spacedBy(14.bp),
            ) {
                Step(1, stringResource(Res.string.sign_quick_step_1))
                Step(2, stringResource(Res.string.sign_quick_step_2))
                Step(3, stringResource(Res.string.sign_quick_step_3))
            }
            val code =
                when (state) {
                    is QuickConnectState.Waiting -> state.code
                    is QuickConnectState.Accepted -> state.code
                    is QuickConnectState.Expired -> state.code
                    is QuickConnectState.Failed -> state.code
                    is QuickConnectState.SignedIn,
                    null -> null
                }
            val ended = state is QuickConnectState.Expired || state is QuickConnectState.Failed
            if (code != null) {
                val shown = code.chunked(3).joinToString(" ")
                val label = stringResource(Res.string.sign_quick_code, shown)
                BasicText(
                    shown,
                    // CSS line-height 150 px, smaller than the font's own height: centred,
                    // overflowing.
                    Modifier.padding(top = 40.bp)
                        .height(if (phone) 72.tdp else 150.bp)
                        .wrapContentHeight(unbounded = true)
                        .semantics { contentDescription = label },
                    style =
                        (if (phone) Type.QuickConnectCode.copy(fontSize = 56.tsp)
                            else Type.QuickConnectCode)
                            .copy(
                                color = if (ended) Colors.CodeStale else Colors.Text,
                            ),
                )
            }
            Box(Modifier.padding(top = 8.bp)) { Line(state) }
            Buttons {
                val focusFirst = Modifier.focusRequester(first)
                when (state) {
                    is QuickConnectState.Accepted ->
                        Button(
                            stringResource(Res.string.cancel),
                            onBack,
                            focusFirst,
                            size = ButtonSize.Wide,
                        )
                    is QuickConnectState.Expired,
                    is QuickConnectState.Failed -> {
                        val retry =
                            if (state is QuickConnectState.Expired) Res.string.sign_quick_new_code
                            else Res.string.try_again
                        Button(stringResource(retry), onNewCode, focusFirst, size = ButtonSize.Wide)
                        Button(
                            stringResource(Res.string.sign_use_password),
                            onBack,
                            size = ButtonSize.Wide,
                        )
                    }
                    is QuickConnectState.Waiting,
                    is QuickConnectState.SignedIn,
                    null ->
                        Button(
                            stringResource(Res.string.sign_use_password),
                            onBack,
                            focusFirst,
                            size = ButtonSize.Wide,
                        )
                }
            }
        }
        SignInBack(onBack)
    }
    LaunchedEffect(state?.let { it::class }) {
        withFrameNanos {}
        first.requestFocus()
    }
}

/** The buttons, side by side; on a phone one under the other. */
@Composable
private fun Buttons(buttons: @Composable () -> Unit) {
    if (LocalPhone.current)
        Column(
            Modifier.padding(top = 32.tdp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.tdp),
        ) {
            buttons()
        }
    else
        Row(
            Modifier.padding(top = 56.bp),
            horizontalArrangement = Arrangement.spacedBy(28.bp),
        ) {
            buttons()
        }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(18.bp)) {
        Box(
            Modifier.size(36.bp).background(Colors.FieldFocused, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(number.toString(), style = Type.Letter)
        }
        BasicText(
            text,
            style =
                if (LocalPhone.current) Type.QuickConnectStep.sized(16, 24)
                else Type.QuickConnectStep,
        )
    }
}

/** Line under the code. */
@Composable
private fun Line(state: QuickConnectState?) {
    val style = Type.WindowText.copy(textAlign = TextAlign.Center)
    when (state) {
        is QuickConnectState.Waiting ->
            BasicText(
                stringResource(Res.string.sign_quick_waiting),
                style = style.copy(color = Colors.TextSecondary),
            )
        is QuickConnectState.Expired ->
            BasicText(stringResource(Res.string.sign_quick_expired), style = style)
        is QuickConnectState.Failed ->
            BasicText(
                stringResource(deviceText(Res.string.sign_quick_unreachable)),
                style = style.copy(color = Colors.Error, fontWeight = FontWeight.SemiBold),
            )
        is QuickConnectState.Accepted ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.bp),
            ) {
                Icon(Icons.FormWaiting, 26.bp, Colors.Text)
                BasicText(
                    stringResource(Res.string.sign_quick_accepted),
                    style = style.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        is QuickConnectState.SignedIn,
        null -> {}
    }
}
