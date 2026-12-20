package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.selects.select
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.Layout
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.coroutineContext
import kotlin.math.cos
import kotlin.math.sin

/*
 * Loading (AnLoadMin, AnLoadNorm, AnSearchMin, AnSearchNorm). At Normal a light band crosses the
 * placeholders; at Minimal they stay still. When the content of a part arrives, what takes the place
 * of its placeholders fades in: one fade at Minimal; at Normal the top part first, then the cards
 * from left to right ([AnLoad.cardDelay]). What the screen showed already (data the opener knew)
 * does not fade again.
 */

/**
 * The light band of AnLoadNorm, one for the whole app: it moves while at least one placeholder is on
 * screen, and stops when the last one goes.
 */
@Stable
internal class LoadingBand {
    /** Placeholders on screen. */
    var placeholders by mutableIntStateOf(0)

    /** Left edge of the band in the window, in board px; NaN between two crossings. */
    var left by mutableFloatStateOf(Float.NaN)
        private set

    /** Moves the band across a window [width] board px wide while placeholders are on screen; follows the TV's animation scale. */
    suspend fun run(width: Float) {
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor?.takeIf { it > 0f } ?: 1f
        snapshotFlow { placeholders > 0 }.collectLatest { shown ->
            left = Float.NaN
            if (!shown) return@collectLatest
            var start = -1L
            while (true) {
                withFrameMillis { now ->
                    if (start < 0) start = now
                    val t = ((now - start) / scale).toLong() % AnLoad.NORMAL_BAND_EVERY
                    left = if (t < AnLoad.NORMAL_BAND) -AnLoad.NORMAL_BAND_WIDTH + (width + AnLoad.NORMAL_BAND_WIDTH) * t / AnLoad.NORMAL_BAND else Float.NaN
                }
            }
        }
    }
}

internal val LocalLoadingBand = staticCompositionLocalOf<LoadingBand?> { null }

/** Provides the loading band at Normal. */
@Composable
internal fun ProvideLoadingBand(motion: Motion, content: @Composable () -> Unit) {
    val band = remember { LoadingBand() }
    LaunchedEffect(band, motion) { if (motion == Motion.Normal) band.run(BOARD_WIDTH) }
    CompositionLocalProvider(LocalLoadingBand provides band.takeIf { motion == Motion.Normal }, content = content)
}

/**
 * The grey of a placeholder in [shape]; at Normal the loading band lights it as it passes (CSS
 * mix-blend-mode: color-dodge of a #000000–#595959–#000000 gradient at 100°, board AnLoadNorm).
 * [band] false: never lit (the top bar's tabs, which the boards draw above the band).
 */
fun Modifier.placeholderFill(shape: Shape, band: Boolean = true): Modifier =
    background(Colors.Placeholder, shape).then(if (band) BandElement(shape) else Modifier)

private data class BandElement(val shape: Shape) : ModifierNodeElement<BandNode>() {
    override fun create() = BandNode(shape)

    override fun update(node: BandNode) {
        node.shape = shape
    }
}

private class BandNode(var shape: Shape) : Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode, CompositionLocalConsumerModifierNode {
    private var band: LoadingBand? = null
    private var coordinates: LayoutCoordinates? = null

    override fun onDetach() {
        band?.let { it.placeholders-- }
        band = null
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        // Counted from its first frame: the band moves while a placeholder is drawn.
        if (band == null) band = currentValueOf(LocalLoadingBand)?.also { it.placeholders++ }
        val left = band?.left ?: return
        if (left.isNaN()) return
        val where = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: return
        // The band's box, in this element's coordinates: BAND_WIDTH board px wide, the window's height.
        val px = 1.bp.toPx()
        val boxLeft = left * px - where.x
        val boxTop = -where.y
        val w = AnLoad.NORMAL_BAND_WIDTH * px
        val h = BOARD_HEIGHT * px
        // CSS gradient line at 100°: through the box's centre, as long as the box seen along it.
        val dx = sin(ANGLE)
        val dy = -cos(ANGLE)
        val half = (w * dx + h * dy) / 2
        val centre = Offset(boxLeft + w / 2, boxTop + h / 2)
        val brush = Brush.linearGradient(*BAND_STOPS, start = centre - Offset(dx, dy) * half, end = centre + Offset(dx, dy) * half)
        drawOutline(shape.createOutline(size, layoutDirection, this), brush)
    }
}

/** Board size in board px. */
private const val BOARD_WIDTH = 1920f
private const val BOARD_HEIGHT = 1080f

/** 100° in radians. */
private const val ANGLE = 1.7453293f

/**
 * #1C1C1C under the band, colour-dodged by its gradient (#000000 at the edges, #595959 in the middle):
 * base / (1 - band), sampled along the gradient.
 */
private val BAND_STOPS: Array<Pair<Float, Color>> = Array(9) { i ->
    val stop = i / 8f
    val band = 0x59 / 255f * (1f - kotlin.math.abs(stop - 0.5f) * 2f)
    val base = 0x1C / 255f
    val v = (base / (1f - band)).coerceAtMost(1f)
    stop to Color(v, v, v)
}

/**
 * When the parts of a screen arrive: [rememberArrival] opens it for the frame in which one of them
 * arrives, and what [arrive] marks and appears in that frame fades in. A key pressed meanwhile ends
 * the fades at once.
 */
@Stable
class Arrival internal constructor() {
    internal var open = false
    internal var motion = Motion.None
}

/**
 * The arrival of a screen whose parts are [loaded] (by index): a part that was loading
 * (placeholders) and whose content comes makes what appears with it fade in. A part seen loaded the
 * first time does not.
 */
@Composable
fun rememberArrival(vararg loaded: Boolean): Arrival {
    val arrival = remember { Arrival() }
    val before = remember { HashMap<Int, Boolean>() }
    arrival.motion = LocalMotion.current
    var arrived = false
    loaded.forEachIndexed { i, now ->
        if (now && before[i] == false) arrived = true
        before[i] = now
    }
    val arrivals = remember { IntArray(1) }
    if (arrived && arrival.motion != Motion.None) {
        arrival.open = true
        arrivals[0]++
    }
    LaunchedEffect(arrivals[0]) {
        // Open for two frames: the parts, the lazy items composed with them and those of a scroll
        // the screen makes once they are there have appeared.
        if (arrival.open) repeat(2) { withFrameMillis { } }
        arrival.open = false
    }
    return arrival
}

/**
 * [content] once [loaded], else [placeholder], both laid out in this element's box. When the content
 * arrives at Minimal or Normal, the placeholder fades out under it in the time of the top part
 * ([AnLoad.MINIMAL], [AnLoad.NORMAL_PART]) while the content fades in ([arrive]): the boards draw the
 * content covering the placeholders. A key ends it at once. Meanwhile [LocalLeaving] is true in the
 * placeholder: what it shows that the content shows too (data the opener knew) is left out there.
 */
@Composable
fun Loadable(
    arrival: Arrival,
    loaded: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    var under by remember { mutableStateOf(false) }
    val alpha = remember { mutableFloatStateOf(1f) }
    val before = remember { booleanArrayOf(loaded) }
    if (loaded && !before[0] && arrival.motion != Motion.None) {
        under = true
        alpha.floatValue = 1f
    }
    before[0] = loaded
    if (under) {
        LaunchedEffect(Unit) {
            val millis = if (arrival.motion == Motion.Normal) AnLoad.NORMAL_PART else AnLoad.MINIMAL
            untilKey { animate(1f, 0f, animationSpec = ease(millis)) { value, _ -> alpha.floatValue = value } }
            under = false
        }
    }
    Layout(
        {
            Box(if (under) Modifier.graphicsLayer { this.alpha = alpha.floatValue } else Modifier) {
                if (!loaded || under) CompositionLocalProvider(LocalLeaving provides under) { placeholder() }
            }
            Box { if (loaded) content() }
        },
        modifier,
    ) { measurables, constraints ->
        val shown = measurables.map { it.measure(constraints) }
        val size = shown[if (loaded) 1 else 0]
        layout(size.width, size.height) { shown.forEach { it.place(0, 0) } }
    }
}

/** Runs [animation] until it ends or a key is pressed. */
private suspend fun untilKey(animation: suspend () -> Unit) = coroutineScope {
    val presses = Keys.presses
    val cut = launch { snapshotFlow { Keys.presses }.first { it != presses } }
    val run = launch { animation() }
    select {
        cut.onJoin { run.cancel() }
        run.onJoin { cut.cancel() }
    }
}

/**
 * Fades this element in when it appears as [arrival]'s part arrives: in [minimal] ms at Minimal (0:
 * at once); at Normal in [millis] after [delay] ms (0 for the top part, [AnLoad.cardDelay] for a
 * card), growing from [scale].
 */
fun Modifier.arrive(arrival: Arrival, delay: Int = 0, millis: Int = AnLoad.NORMAL_PART, scale: Float = 1f, minimal: Int = AnLoad.MINIMAL): Modifier =
    this then ArriveElement(arrival, Appearance(delay, millis, scale, minimal))

private data class Appearance(val delay: Int, val millis: Int, val scale: Float, val minimal: Int)

private data class ArriveElement(val arrival: Arrival, val appearance: Appearance) : ModifierNodeElement<ArriveNode>() {
    override fun create() = ArriveNode(arrival, appearance)

    override fun update(node: ArriveNode) = Unit
}

private class ArriveNode(private val arrival: Arrival, private val appearance: Appearance) : Modifier.Node(), LayoutModifierNode {
    private var progress by mutableFloatStateOf(1f)

    override fun onAttach() {
        if (!arrival.open) return
        val spec = when {
            arrival.motion == Motion.Normal -> ease<Float>(appearance.millis, appearance.delay)
            appearance.minimal > 0 -> ease(appearance.minimal)
            else -> return
        }
        progress = 0f
        coroutineScope.launch {
            try {
                // A key ends the fade: what it shows is there at once.
                untilKey { animate(0f, 1f, animationSpec = spec) { value, _ -> progress = value } }
            } finally {
                progress = 1f
            }
        }
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                alpha = progress
                if (arrival.motion == Motion.Normal && appearance.scale != 1f) {
                    val s = appearance.scale + (1f - appearance.scale) * progress
                    scaleX = s
                    scaleY = s
                }
            }
        }
    }
}
