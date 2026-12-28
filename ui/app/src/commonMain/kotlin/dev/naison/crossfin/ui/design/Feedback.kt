package dev.naison.crossfin.ui.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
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
import org.jetbrains.compose.resources.stringResource

/**
 * Grey block standing for text or a control while a screen loads. Fully round ends. [band]: see
 * [placeholderFill].
 */
@Composable
fun Placeholder(width: Dp, height: Dp, modifier: Modifier = Modifier, band: Boolean = true) {
    Box(modifier.size(width, height).placeholderFill(Corners.Full, band))
}

/** Flow (PlLoad2, PlBuffer). The gradient turns steadily while the two ends of the arc move. */
@Composable
fun Spinner(modifier: Modifier = Modifier, label: String = stringResource(Res.string.loading)) {
    val cycle =
        if (LocalMotion.current == Motion.None) null
        else
            rememberInfiniteTransition()
                .animateFloat(
                    0f,
                    1f,
                    infiniteRepeatable(tween(FLOW_CYCLE, easing = LinearEasing)),
                )
    Spacer(
        modifier
            .size(72.bp)
            .semantics { contentDescription = label }
            .graphicsLayer {
                rotationZ = 360f * (cycle?.value ?: 0f)
            }
            .drawWithCache {
                val gradient =
                    Brush.linearGradient(
                        RingColors,
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    )
                val inset = 4.bp.toPx()
                val diameter = size.width - 2 * inset
                val line = Stroke(7.bp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    val phase = cycle?.value ?: 0.5f
                    val growing = phase < 0.5f
                    val t = FlowEase.transform(if (growing) phase * 2f else (1f - phase) * 2f)
                    // The trailing end moves 50° as the arc grows, then catches up over the
                    // remaining 310°.
                    drawArc(
                        gradient,
                        startAngle = if (growing) 50f * t else 360f - 310f * t,
                        sweepAngle = 21f + 242f * t,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(diameter, diameter),
                        style = line,
                    )
                }
            },
    )
}

/**
 * Turns this element once every [SPINNER_TURN], linearly, at both levels (SignServerSearch,
 * AnFind*, AnConnect*); still at None. The angle is read in the layer: no new composition per
 * frame.
 */
@Composable
fun Modifier.spin(): Modifier {
    if (LocalMotion.current == Motion.None) return this
    val angle =
        rememberInfiniteTransition()
            .animateFloat(
                0f,
                360f,
                infiniteRepeatable(tween(SPINNER_TURN, easing = LinearEasing), RepeatMode.Restart),
            )
    return graphicsLayer { rotationZ = angle.value }
}

/**
 * Failure: warning sign. Confirmation: check mark (board ToastOk). Update: arrow down (board
 * HoUpdateReady).
 */
enum class ToastKind {
    Failure,
    Confirmation,
    Update,
}

/** Where a toast shows: bottom centre, or top centre in the player while its controls show. */
enum class ToastPosition {
    Bottom,
    Top,
}

@Stable
class ToastData(val title: String, val message: String, val kind: ToastKind = ToastKind.Failure)

/**
 * Holds the toast on screen. [show] replaces the current one; [ToastHost] hides it after
 * [AnToast.STAY].
 */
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

/**
 * Shows the toast of [state] at [position] of the parent box for [AnToast.STAY], after it has faded
 * in (AnToastMin), and rises in at Normal (AnToastNorm). Focus does not move.
 */
@Composable
fun BoxScope.ToastHost(state: ToastState, position: ToastPosition = ToastPosition.Bottom) {
    val motion = LocalMotion.current
    val toast = state.current
    // A toast that replaces one on screen shows at once, with no fade in.
    val before = remember { arrayOfNulls<ToastData>(1) }
    val replacing = before[0] != null && before[0] !== toast
    SideEffect { before[0] = toast }
    LaunchedEffect(toast) {
        if (toast == null) return@LaunchedEffect
        val fadeIn =
            when {
                replacing -> 0
                motion == Motion.Normal -> AnToast.NORMAL_IN
                motion == Motion.Minimal -> AnToast.MINIMAL_IN
                else -> 0
            }
        animationDelay(fadeIn)
        mainDelay(AnToast.STAY.toLong())
        state.dismiss(toast)
    }
    val place =
        when (position) {
            ToastPosition.Bottom ->
                // Above the island of a phone.
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = if (LocalPhone.current) islandRoom() else 56.bp)
            ToastPosition.Top -> Modifier.align(Alignment.TopCenter).padding(top = 54.bp)
        }
    if (motion == Motion.None) {
        if (toast != null) Toast(toast, place)
        return
    }
    // The toast fading out, once the state has let it go.
    val kept = remember { mutableStateOf<ToastData?>(null) }
    SideEffect { if (toast != null) kept.value = toast }
    AnimatedVisibility(
        toast != null,
        place,
        enter = fadeIn(motion.spec(ease(AnToast.NORMAL_IN), ease(AnToast.MINIMAL_IN))),
        exit = fadeOut(motion.spec(ease(AnToast.NORMAL_OUT), ease(AnToast.MINIMAL_OUT))),
    ) {
        val rise by
            transition.animateFloat({ ease(AnToast.NORMAL_IN) }) {
                if (it == EnterExitState.PreEnter && motion == Motion.Normal) 1f else 0f
            }
        val shown = toast ?: kept.value ?: return@AnimatedVisibility
        Toast(shown, Modifier.graphicsLayer { translationY = rise * AnToast.NORMAL_RISE.bp.toPx() })
    }
}

/**
 * Shows the toast [toast] gives for [event] once, when [event] is set, then calls [onShown], which
 * clears it in the screen's state.
 */
@Composable
fun <T : Any> BoxScope.EventToast(
    event: T?,
    toast: (T) -> ToastData?,
    onShown: () -> Unit,
    position: ToastPosition = ToastPosition.Bottom,
) {
    val state = remember { ToastState() }
    val data by rememberUpdatedState(toast)
    LaunchedEffect(event) {
        if (event == null) return@LaunchedEffect
        data(event)?.let(state::show)
        onShown()
    }
    ToastHost(state, position)
}

/** The toast itself (boards ErrToast, ToastErrors, ToastOk). */
@Composable
fun Toast(toast: ToastData, modifier: Modifier = Modifier) {
    val phone = LocalPhone.current
    Row(
        (if (phone) modifier.padding(horizontal = 16.tdp) else modifier)
            .windowSurface()
            // Boards: failures are role="alert", confirmations role="status".
            .semantics {
                liveRegion =
                    if (toast.kind == ToastKind.Failure) LiveRegionMode.Assertive
                    else LiveRegionMode.Polite
            }
            .padding(start = 24.bp, top = 18.bp, end = 32.bp, bottom = 18.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.bp),
    ) {
        val icon =
            when (toast.kind) {
                ToastKind.Failure -> Icons.ToastFailure
                ToastKind.Confirmation -> Icons.ToastConfirmation
                ToastKind.Update -> Icons.ToastUpdate
            }
        Icon(icon, 36.bp, Colors.Text)
        Column {
            val lines = if (phone) 3 else 1
            BasicText(
                toast.title,
                style = if (phone) Type.ToastTitle.sized(15, 20) else Type.ToastTitle,
                maxLines = lines,
            )
            BasicText(
                toast.message,
                style =
                    (if (phone) Type.ToastText.sized(13, 18) else Type.ToastText).copy(
                        color = Colors.TextSecondary,
                    ),
                maxLines = lines,
            )
        }
    }
}

/**
 * Full-screen error when the server cannot be reached (board ShErr1). Focus starts on "Try again".
 */
@Composable
fun ServerError(onRetry: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val retry = remember { FocusRequester() }
    Message(
        Icons.ServerUnreachable,
        stringResource(Res.string.error_server_title),
        stringResource(deviceText(Res.string.error_server_text)),
        modifier.fillMaxSize().background(Colors.Background),
    ) {
        Row(Modifier.padding(top = 44.bp), horizontalArrangement = Arrangement.spacedBy(22.bp)) {
            Button(stringResource(Res.string.try_again), onRetry, Modifier.focusRequester(retry))
            Button(stringResource(Res.string.back), onBack)
        }
    }
    LaunchedEffect(Unit) { retry.requestFocus() }
}

/**
 * A message in the middle of [modifier]'s box: grey icon, title and grey text, then [content]
 * (boards ShErr1, LiEmpty, SearchNoneMsg). [boxed]: in a box narrower than the screen
 * (SearchNoneMsg), the title wraps centred and the text stays on one line; else the text wraps
 * centred. On a phone both wrap centred, smaller, between the margins of the screen.
 */
@Composable
fun Message(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    boxed: Boolean = false,
    content: @Composable () -> Unit = {},
) {
    val phone = LocalPhone.current
    val wrap = !boxed || phone
    Column(
        if (phone) modifier.padding(horizontal = 32.tdp) else modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, if (phone) 56.tdp else 96.bp, Colors.TextSecondary)
        BasicText(
            title,
            Modifier.padding(top = 28.bp),
            style =
                when {
                    phone -> Type.ErrorTitle.sized(24, 30).copy(textAlign = TextAlign.Center)
                    boxed -> Type.ErrorTitle.copy(textAlign = TextAlign.Center)
                    else -> Type.ErrorTitle
                },
        )
        BasicText(
            text,
            Modifier.padding(top = 14.bp),
            style =
                (if (phone) Type.Body.sized(15, 22) else Type.Body).copy(
                    color = Colors.TextSecondary,
                    textAlign = if (wrap) TextAlign.Center else TextAlign.Unspecified,
                ),
            maxLines = if (wrap) Int.MAX_VALUE else 1,
        )
        content()
    }
}

/** Surface of windows, menus and toasts: #121212, 24 px corners, thin border, soft shadow. */
internal fun Modifier.windowSurface(color: Color = Colors.Window) =
    dropShadow(
            Corners.Window,
            Shadow(radius = 48.bp, color = Colors.WindowShadow, offset = DpOffset(0.bp, 16.bp)),
        )
        .background(color, Corners.Window)
        .border(1.bp, Colors.WindowBorder, Corners.Window)

private val FlowEase = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
