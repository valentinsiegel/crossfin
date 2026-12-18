package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.error_server_text
import dev.naison.crossfin.ui.resources.error_server_title
import dev.naison.crossfin.ui.resources.loading
import dev.naison.crossfin.ui.resources.try_again
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Grey block standing for text or a control while a screen loads. Fully round ends. */
@Composable
fun Placeholder(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(width, height).background(Colors.Placeholder, Corners.Full))
}

/** Loading spinner: a 72 px ring with a gradient arc that turns once every 1.1 s. */
@Composable
fun Spinner(modifier: Modifier = Modifier, label: String = stringResource(Res.string.loading)) {
    // Still in previews and screenshots, where an endless animation would keep the clock busy.
    val angle = if (LocalInspectionMode.current) {
        0f
    } else {
        rememberInfiniteTransition().animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        ).value
    }
    Canvas(modifier.size(72.bp).semantics { contentDescription = label }.rotate(angle)) {
        val stroke = 7.bp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawCircle(SPINNER_TRACK, radius = arcSize.width / 2, style = Stroke(stroke))
        drawArc(
            Brush.linearGradient(RingColors, start = Offset.Zero, end = Offset(size.width, size.height)),
            startAngle = 0f,
            sweepAngle = 360f * SPINNER_ARC,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** Failure: warning sign. Confirmation: check mark (board ToastOk). */
enum class ToastKind { Failure, Confirmation }

/** Where a toast shows: bottom centre, or top centre in the player while its controls show. */
enum class ToastPosition { Bottom, Top }

@Stable
class ToastData(val title: String, val message: String, val kind: ToastKind = ToastKind.Failure)

/** Holds the toast on screen. [show] replaces the current one; [ToastHost] hides it after 3 s. */
@Stable
class ToastState {
    var current by mutableStateOf<ToastData?>(null)
        private set

    fun show(toast: ToastData) {
        current = toast
    }

    internal fun dismiss(toast: ToastData) {
        if (current === toast) current = null
    }
}

/** Shows the toast of [state] at [position] of the parent box, for 3 seconds. Focus does not move. */
@Composable
fun BoxScope.ToastHost(state: ToastState, position: ToastPosition = ToastPosition.Bottom) {
    val toast = state.current ?: return
    LaunchedEffect(toast) {
        delay(TOAST_MILLIS)
        state.dismiss(toast)
    }
    Toast(
        toast,
        when (position) {
            ToastPosition.Bottom -> Modifier.align(Alignment.BottomCenter).padding(bottom = 56.bp)
            ToastPosition.Top -> Modifier.align(Alignment.TopCenter).padding(top = 54.bp)
        },
    )
}

/** The toast itself (boards ErrToast, ToastErrors, ToastOk). */
@Composable
fun Toast(toast: ToastData, modifier: Modifier = Modifier) {
    Row(
        modifier
            .windowSurface()
            // Boards: failures are role="alert", confirmations role="status".
            .semantics { liveRegion = if (toast.kind == ToastKind.Failure) LiveRegionMode.Assertive else LiveRegionMode.Polite }
            .padding(start = 24.bp, top = 18.bp, end = 32.bp, bottom = 18.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.bp),
    ) {
        Icon(if (toast.kind == ToastKind.Failure) Icons.ToastFailure else Icons.ToastConfirmation, 36.bp, Colors.Text)
        Column {
            BasicText(toast.title, style = Type.ToastTitle, maxLines = 1)
            BasicText(toast.message, style = Type.ToastText.copy(color = Colors.TextSecondary), maxLines = 1)
        }
    }
}

/**
 * Full-screen error when the server cannot be reached (board ShErr1). Focus starts on "Try again".
 */
@Composable
fun ServerError(onRetry: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val retry = remember { FocusRequester() }
    Column(
        modifier.fillMaxSize().background(Colors.Background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.ServerUnreachable, 96.bp, Colors.TextSecondary)
        BasicText(
            stringResource(Res.string.error_server_title),
            Modifier.padding(top = 28.bp),
            style = Type.ErrorTitle,
        )
        BasicText(
            stringResource(Res.string.error_server_text),
            Modifier.padding(top = 14.bp),
            style = Type.Body.copy(color = Colors.TextSecondary, textAlign = TextAlign.Center),
        )
        Row(Modifier.padding(top = 44.bp), horizontalArrangement = Arrangement.spacedBy(22.bp)) {
            Button(stringResource(Res.string.try_again), onRetry, Modifier.focusRequester(retry))
            Button(stringResource(Res.string.back), onBack)
        }
    }
    LaunchedEffect(Unit) { retry.requestFocus() }
}

/** Surface of windows, menus and toasts: #121212, 24 px corners, thin border, soft shadow. */
internal fun Modifier.windowSurface(color: Color = Colors.Window) =
    dropShadow(Corners.Window, Shadow(radius = 48.bp, color = Colors.WindowShadow, offset = DpOffset(0.bp, 16.bp)))
        .background(color, Corners.Window)
        .border(1.bp, Colors.WindowBorder, Corners.Window)

private const val TOAST_MILLIS = 3_000L
private const val SPINNER_ARC = 0.3f
private val SPINNER_TRACK = Color(0x29FFFFFF)
