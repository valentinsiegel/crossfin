package dev.naison.crossfin.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.ui.design.AnOsd
import dev.naison.crossfin.ui.design.AnSkip
import dev.naison.crossfin.ui.design.AnTitle
import dev.naison.crossfin.ui.design.FocusRingNode
import dev.naison.crossfin.ui.design.LocalLeaving
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalRingTrail
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.WindowAnimation
import dev.naison.crossfin.ui.design.animationDelay
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease

/*
 * The player's animations (HandNew9, HandNew11, HandNew12; numbers in Motion.kt). A part that goes keeps
 * its last state while it fades and takes neither the focus nor a key: keys act on what the state says
 * is on screen.
 */

/**
 * A part shown while its value is not null ([rememberPresence]), as one composition sees it.
 * [value]: the value to draw, the last one while the part goes ([leaving]). [progress]: 0 gone, 1
 * shown; read it in a layer, not in composition.
 */
@Stable
internal data class Presence<T : Any>(
    val value: T?,
    val leaving: Boolean,
    private val instantIn: Boolean,
    private val animatable: Animatable<Float, AnimationVector1D>,
) {
    val progress: Float
        get() = if (instantIn && !leaving) 1f else animatable.value
}

/**
 * [value] shown in [inSpec] and gone in [outSpec]; a null spec is at once (and a part gone at once
 * is not kept). A change while it moves starts from where it is.
 */
@Composable
internal fun <T : Any> rememberPresence(
    value: T?,
    inSpec: FiniteAnimationSpec<Float>?,
    outSpec: FiniteAnimationSpec<Float>?,
): Presence<T> {
    val animatable = remember { Animatable(if (value != null) 1f else 0f) }
    var kept by remember { mutableStateOf(value) }
    SideEffect { if (value != null) kept = value }
    val drawn = if (outSpec != null) value ?: kept else value
    val shown = value != null
    LaunchedEffect(shown) {
        val spec = if (shown) inSpec else outSpec
        if (spec == null) animatable.snapTo(if (shown) 1f else 0f)
        else animatable.animateTo(if (shown) 1f else 0f, spec)
        if (!shown) kept = null
    }
    return Presence(drawn, value == null && drawn != null, inSpec == null, animatable)
}

/** The controls' presence (AnOsdMin, AnOsdNorm). */
@Composable
internal fun <T : Any> rememberControlsPresence(value: T?): Presence<T> {
    val motion = LocalMotion.current
    return rememberPresence(
        value,
        when (motion) {
            Motion.Normal -> ease(AnOsd.NORMAL_IN)
            Motion.Minimal -> ease(AnOsd.MINIMAL_IN)
            Motion.None -> null
        },
        when (motion) {
            Motion.Normal -> ease(AnOsd.NORMAL_OUT)
            Motion.Minimal -> ease(AnOsd.MINIMAL_OUT)
            Motion.None -> null
        },
    )
}

/**
 * The layer of a part of the controls: it fades with [presence] and, at Normal, slides
 * [AnOsd.NORMAL_SLIDE] px from above ([top]) or below. [cheap]: a part drawn in one go (a shade),
 * faded without a buffer of its own. Nothing at None.
 */
@Composable
internal fun Modifier.controlsLayer(
    presence: Presence<*>,
    top: Boolean,
    cheap: Boolean = false,
): Modifier {
    val motion = LocalMotion.current
    if (motion == Motion.None) return this
    return graphicsLayer {
        val p = presence.progress
        alpha = p
        if (motion == Motion.Normal)
            translationY = (1 - p) * AnOsd.NORMAL_SLIDE.bp.toPx() * if (top) -1 else 1
        if (cheap) compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/**
 * While [leaving], this part takes no focus, and gives the focus it has to [fallback] at once: a
 * key then acts as if it had gone. The screen gives the focus where it belongs a frame later, as it
 * did when the part left at once.
 */
@Composable
internal fun Modifier.goingAway(leaving: Boolean, fallback: FocusRequester): Modifier {
    val inside = remember { booleanArrayOf(false) }
    SideEffect {
        if (leaving && inside[0]) {
            inside[0] = false
            fallback.requestFocus()
        }
    }
    return onFocusChanged { inside[0] = it.hasFocus }
        .then(
            if (leaving) Modifier.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()
            else Modifier,
        )
}

@Stable
private class MenuEntry(val menu: PlayerMenu, val opener: FocusRingNode?, byKey: Boolean) {
    val animation = WindowAnimation(byKey, dims = false)
    var origin by mutableStateOf(TransformOrigin.Center)
    var leaving by mutableStateOf(false)
}

/**
 * The player's menus and the subtitle delay panel, as windows with no dark layer (AnWinMin,
 * AnWinNorm): at Normal a menu grows out of the centre of the element focused when it opened and
 * closes towards it; the gear's menu, back from its Speed or Quality list (a key opened it, not an
 * element), grows out of its own centre (AnWinKeyNorm). A menu that replaces another opens while
 * the other closes. [content] draws [menu] with the layer it is given on its panel.
 */
@Composable
internal fun MenuHost(
    menu: PlayerMenu?,
    fallback: FocusRequester,
    content: @Composable BoxScope.(PlayerMenu, Modifier) -> Unit,
) {
    val motion = LocalMotion.current
    if (motion == Motion.None) {
        if (menu != null) Box(Modifier.fillMaxSize()) { content(menu, Modifier) }
        return
    }
    val trail = LocalRingTrail.current
    val phone = LocalPhone.current
    val entries = remember { mutableStateListOf<MenuEntry>() }
    // Written in composition, so that a menu shows in the frame its state says so, and a key then
    // acts on it. Safe: these are snapshot states, written in the composition's snapshot, which is
    // thrown away with it; the write only makes this run once more, which then changes nothing.
    val live = entries.lastOrNull()?.takeIf { !it.leaving }
    if (live?.menu != menu) {
        live?.leaving = true
        if (menu != null) {
            val byKey =
                menu == PlayerMenu.Options &&
                    (live?.menu == PlayerMenu.Speed || live?.menu == PlayerMenu.Quality)
            entries += MenuEntry(menu, trail?.last.takeIf { !byKey }, byKey)
        }
        while (entries.size > 2) entries.removeAt(0)
    }
    entries.forEach { entry ->
        key(entry) {
            LaunchedEffect(entry.leaving) {
                if (entry.leaving) {
                    entry.animation.close(motion)
                    entries.remove(entry)
                } else {
                    entry.animation.open(motion)
                }
            }
            Box(Modifier.fillMaxSize().goingAway(entry.leaving, fallback)) {
                CompositionLocalProvider(LocalLeaving provides entry.leaving) {
                    content(
                        entry.menu,
                        Modifier.onPlaced { panel ->
                                val centre = entry.opener?.centreIn(panel) ?: return@onPlaced
                                entry.origin =
                                    TransformOrigin(
                                        centre.x / panel.size.width,
                                        centre.y / panel.size.height,
                                    )
                            }
                            .graphicsLayer {
                                alpha = entry.animation.alpha.value
                                // The panel of a phone stays on the edge of the screen.
                                if (phone && entry.menu != PlayerMenu.SubtitleDelay)
                                    return@graphicsLayer
                                scaleX = entry.animation.scale.value
                                scaleY = entry.animation.scale.value
                                transformOrigin = entry.origin
                            },
                    )
                }
            }
        }
    }
}

/**
 * The player's title on one line, at most 1400 px (HandNew6). At Normal a longer one has both edges
 * faded and, [AnTitle.NORMAL_DELAY] after the controls show (each [show] is one), scrolls linearly
 * to its end in [AnTitle.NORMAL_SCROLL] (hidden length ÷ 2 s) and stays there (AnTitleNorm,
 * PlTitleLong). Else it ends with "…".
 */
@Composable
internal fun PlayerTitleText(title: String, style: TextStyle, show: Int) {
    if (LocalMotion.current != Motion.Normal) {
        BasicText(
            title,
            style = style,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    var box by remember { mutableIntStateOf(0) }
    var text by remember { mutableIntStateOf(0) }
    val hidden = (text - box).coerceAtLeast(0)
    val scroll = remember(show) { Animatable(0f) }
    LaunchedEffect(show, hidden > 0) {
        if (hidden == 0) return@LaunchedEffect
        animationDelay(AnTitle.NORMAL_DELAY)
        scroll.animateTo(1f, tween(AnTitle.NORMAL_SCROLL, easing = LinearEasing))
    }
    Box(
        Modifier.widthIn(max = 1400.bp)
            .clipToBounds()
            .onSizeChanged { box = it.width }
            .then(if (hidden > 0) Modifier.fadedEdges() else Modifier),
    ) {
        BasicText(
            title,
            Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                .onSizeChanged { text = it.width }
                .graphicsLayer { translationX = -scroll.value * hidden },
            style = style,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** CSS mask-image: linear-gradient(90deg, transparent 0, #000 6%, #000 94%, transparent 100%). */
private fun Modifier.fadedEdges() =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Transparent,
                AnTitle.NORMAL_EDGE to Color.Black,
                1 - AnTitle.NORMAL_EDGE to Color.Black,
                1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/** The Skip button's or the small "Up next" card's presence (AnSkipMin, AnSkipNorm). */
@Composable
internal fun <T : Any> rememberOverlayPresence(value: T?): Presence<T> {
    val motion = LocalMotion.current
    return rememberPresence(
        value,
        when (motion) {
            Motion.Normal -> ease(AnSkip.NORMAL_IN)
            Motion.Minimal -> ease(AnSkip.MINIMAL)
            Motion.None -> null
        },
        when (motion) {
            Motion.Normal -> ease(AnSkip.NORMAL_OUT)
            Motion.Minimal -> ease(AnSkip.MINIMAL)
            Motion.None -> null
        },
    )
}

/**
 * The place of the Skip button and of the small card: bottom right, 96 px from the right, 54 px
 * from the bottom. It fades with [presence] and, at Normal, slides in from the right
 * [AnSkip.NORMAL_SLIDE] px. Its layer reaches [GLOW] px further out, so that the focus glow is not
 * cut while it moves. Not [focusable]: the focus cannot come in, so that it stays in the controls
 * or the menu the box shows over.
 */
@Composable
internal fun BoxScope.OverlayBox(
    presence: Presence<*>,
    fallback: FocusRequester,
    focusable: Boolean = true,
    content: @Composable () -> Unit,
) {
    val motion = LocalMotion.current
    Box(
        Modifier.align(Alignment.BottomEnd)
            .padding(end = (96 - GLOW).bp, bottom = (54 - GLOW).bp)
            .then(
                if (motion == Motion.None) {
                    Modifier
                } else {
                    Modifier.graphicsLayer {
                        val p = presence.progress
                        alpha = p
                        if (motion == Motion.Normal)
                            translationX = (1 - p) * AnSkip.NORMAL_SLIDE.bp.toPx()
                    }
                },
            )
            .goingAway(presence.leaving, fallback)
            .then(
                if (focusable) Modifier
                else Modifier.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup(),
            )
            .padding(GLOW.bp),
    ) {
        content()
    }
}

/** The glow (36 px) and the ring (4 px) around a focused element, enlarged. */
private const val GLOW = 48
