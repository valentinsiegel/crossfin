package dev.naison.crossfin.ui.signin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.bsp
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
 * password instead" and Cancel go back to the password form. Before the server gives a code, the code
 * and its line are left out.
 */
@Composable
fun QuickConnectScreen(state: QuickConnectUiState, onNewCode: () -> Unit, onBack: () -> Unit) {
    val first = remember { FocusRequester() }
    Box(Modifier.fillMaxSize()) {
        SignInBack(onBack)
        Column(Modifier.fillMaxWidth().padding(top = 150.bp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(stringResource(Res.string.sign_quick_title), style = Type.ErrorTitle)
            Column(Modifier.padding(top = 56.bp), verticalArrangement = Arrangement.spacedBy(14.bp)) {
                Step(1, stringResource(Res.string.sign_quick_step_1))
                Step(2, stringResource(Res.string.sign_quick_step_2))
                Step(3, stringResource(Res.string.sign_quick_step_3))
            }
            val code = state.code
            val stale = state.step == QuickConnectStep.Expired || state.step == QuickConnectStep.Failed
            if (code != null) {
                val shown = code.chunked(3).joinToString(" ")
                val label = stringResource(Res.string.sign_quick_code, shown)
                BasicText(
                    shown,
                    Modifier.padding(top = 40.bp).semantics { contentDescription = label },
                    style = codeStyle().copy(color = if (stale) CODE_STALE else Colors.Text),
                )
            }
            Box(Modifier.padding(top = 8.bp)) { Line(state.step) }
            Row(Modifier.padding(top = 56.bp), horizontalArrangement = Arrangement.spacedBy(28.bp)) {
                val focusFirst = Modifier.focusRequester(first)
                when (state.step) {
                    QuickConnectStep.Starting, QuickConnectStep.Waiting ->
                        Button(stringResource(Res.string.sign_use_password), onBack, focusFirst, size = ButtonSize.Wide)
                    QuickConnectStep.Accepted ->
                        Button(stringResource(Res.string.cancel), onBack, focusFirst, size = ButtonSize.Wide)
                    QuickConnectStep.Expired, QuickConnectStep.Failed -> {
                        val retry = if (state.step == QuickConnectStep.Expired) Res.string.sign_quick_new_code else Res.string.try_again
                        Button(stringResource(retry), onNewCode, focusFirst, size = ButtonSize.Wide)
                        Button(stringResource(Res.string.sign_use_password), onBack, size = ButtonSize.Wide)
                    }
                }
            }
        }
    }
    LaunchedEffect(state.step) {
        withFrameNanos { }
        first.requestFocus()
    }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(18.bp)) {
        Box(Modifier.size(36.bp).background(TILE, CircleShape), contentAlignment = Alignment.Center) {
            BasicText(number.toString(), style = Type.Letter)
        }
        BasicText(text, style = Type.Body.copy(lineHeight = 36.bsp))
    }
}

/** Line under the code. */
@Composable
private fun Line(step: QuickConnectStep) {
    val style = Type.WindowText.copy(textAlign = TextAlign.Center)
    when (step) {
        QuickConnectStep.Starting -> {}
        QuickConnectStep.Waiting ->
            BasicText(stringResource(Res.string.sign_quick_waiting), style = style.copy(color = Colors.TextSecondary))
        QuickConnectStep.Expired -> BasicText(stringResource(Res.string.sign_quick_expired), style = style)
        QuickConnectStep.Failed -> BasicText(
            stringResource(Res.string.sign_quick_unreachable),
            style = style.copy(color = Colors.Error, fontWeight = FontWeight.SemiBold),
        )
        QuickConnectStep.Accepted -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.bp)) {
            Icon(Icons.FormWaiting, 26.bp, Colors.Text)
            BasicText(stringResource(Res.string.sign_quick_accepted), style = style.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun codeStyle() = Type.HeroTitle.copy(
    fontSize = 136.bsp,
    lineHeight = 150.bsp,
    letterSpacing = 10.bsp,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private val CODE_STALE = Color(0xFF6E6E6E)
