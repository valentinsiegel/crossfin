package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.Layout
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
import kotlin.coroutines.coroutineContext
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select

/*
 * Loading (AnLoadMin, AnLoadNorm, AnSearchMin, AnSearchNorm). At Normal a light band crosses the
 * placeholders; at Minimal they stay still. When the content of a part arrives, what takes the place
 * of its placeholders fades in: one fade at Minimal; at Normal the top part first, then the cards
 * from left to right ([AnLoad.cardDelay]). What the screen showed already (data the opener knew)
 * does not fade again.
 */

/**
 * The light band of AnLoadNorm, one for the whole app: it moves while at least one placeholder is
 * on screen, and stops when the last one goes.
 */
@Stable
internal class LoadingBand {
    /** Placeholders on screen. */
    var placeholders by mutableIntStateOf(0)

    /** How far the band is in its crossing, 0 to 1; NaN between two crossings. */
    var phase by mutableFloatStateOf(Float.NaN)
        private set

    /**
     * Moves the band while placeholders are on screen: a crossing frame by frame, then a wait with
     * no frame until the next one. Follows the TV's animation scale, read at each crossing.
     */
    suspend fun run() {
        snapshotFlow { placeholders > 0 }
            .collectLatest { shown ->
                phase = Float.NaN
                if (!shown) return@collectLatest
                while (true) {
                    val scale =
                        coroutineContext[MotionDurationScale]?.scaleFactor?.takeIf { it > 0f } ?: 1f
                    val start = withFrameMillis { it }
                    var t = 0f
                    while (t < AnLoad.NORMAL_BAND) {
                        phase = t / AnLoad.NORMAL_BAND
                        t = withFrameMillis { now -> (now - start) / scale }
                    }
                    phase = Float.NaN
                    animationDelay(AnLoad.NORMAL_BAND_EVERY - AnLoad.NORMAL_BAND)
                }
            }
    }
}

internal val LocalLoadingBand = staticCompositionLocalOf<LoadingBand?> { null }

/** Provides the loading band at Normal. */
@Composable
internal fun ProvideLoadingBand(motion: Motion, content: @Composable () -> Unit) {
    val band = remember { LoadingBand() }
    LaunchedEffect(band, motion) { if (motion == Motion.Normal) band.run() }
    CompositionLocalProvider(
        LocalLoadingBand provides band.takeIf { motion == Motion.Normal },
        content = content,
    )
}

/**
 * The box the band crosses, in board px: from its left edge minus the band's width to its right
 * edge.
 */
data class BandBox(val left: Float, val top: Float, val width: Float, val height: Float)

/** The window: the band of AnLoadNorm. */
private val WINDOW = BandBox(0f, 0f, BOARD_WIDTH, BOARD_HEIGHT)

/** The band of the placeholders in [content] crosses [box] (AnSearchNorm: the results' box). */
@Composable
fun InBandBox(box: BandBox, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalBandBox provides box, content = content)

private val LocalBandBox = staticCompositionLocalOf { WINDOW }

/**
 * The grey of a placeholder in [shape]; at Normal the loading band lights it as it passes (CSS
 * mix-blend-mode: color-dodge of a #000000–#595959–#000000 gradient at 100°, board AnLoadNorm).
 * [band] false: never lit (the top bar's tabs, which the boards draw above the band). Under content
 * arriving ([Loadable]), it stays until the part at its place has faded in ([LeaveAfter]).
 */
fun Modifier.placeholderFill(shape: Shape, band: Boolean = true): Modifier =
    this then FillElement(shape, band)

private data class FillElement(val shape: Shape, val band: Boolean) :
    ModifierNodeElement<FillNode>() {
    override fun create() = FillNode(shape, band)

    override fun update(node: FillNode) = node.update(shape, band)
}

private class FillNode(private var shape: Shape, private var band: Boolean) :
    Modifier.Node(),
    DrawModifierNode,
    LayoutAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    private var counted: LoadingBand? = null
    private var coordinates: LayoutCoordinates? = null
    private var leave: Leave? = null
    private var delay = -1

    /** The shape at [outlineSize], built once: the band draws it at each frame. */
    private var outline: Outline? = null
    private var outlineSize = Size.Unspecified

    fun update(shape: Shape, band: Boolean) {
        if (shape != this.shape) outline = null
        this.shape = shape
        this.band = band
    }

    override fun onDetach() {
        counted?.let { it.placeholders-- }
        counted = null
        delay = -1
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        // Read on its first frame, before its content can arrive: the Loadable then knows when the
        // last placeholder goes.
        if (delay < 0) {
            leave = currentValueOf(LocalLeave)
            delay = currentValueOf(LocalLeaveDelay)
            leave?.waitFor(delay)
        }
        if (leave?.gone(delay) == true) return drawContent()
        val outline =
            outline?.takeIf { outlineSize == size }
                ?: shape.createOutline(size, layoutDirection, this).also {
                    outline = it
                    outlineSize = size
                }
        drawOutline(outline, Colors.Placeholder)
        drawContent()
        if (!band) return
        // Counted from its first frame: the band moves while a placeholder is drawn.
        if (counted == null) counted = currentValueOf(LocalLoadingBand)?.also { it.placeholders++ }
        val phase = counted?.phase ?: return
        if (phase.isNaN()) return
        val where = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: return
        // The band, in this element's coordinates: BAND_WIDTH board px wide, as high as its box.
        val box = currentValueOf(LocalBandBox)
        val px = 1.bp.toPx()
        val left =
            box.left - AnLoad.NORMAL_BAND_WIDTH + (box.width + AnLoad.NORMAL_BAND_WIDTH) * phase
        val bandLeft = left * px - where.x
        val bandTop = box.top * px - where.y
        val w = AnLoad.NORMAL_BAND_WIDTH * px
        val h = box.height * px
        // CSS gradient line at 100°: through the band's centre, as long as the band seen along it.
        val dx = sin(ANGLE)
        val dy = -cos(ANGLE)
        val half = (w * dx + h * dy) / 2
        val centre = Offset(bandLeft + w / 2, bandTop + h / 2)
        val brush =
            Brush.linearGradient(
                *LoadingBandStops,
                start = centre - Offset(dx, dy) * half,
                end = centre + Offset(dx, dy) * half,
            )
        drawOutline(outline, brush)
    }
}

/** Board size in board px. */
private const val BOARD_WIDTH = 1920f
private const val BOARD_HEIGHT = 1080f

/** 100° in radians. */
private const val ANGLE = 1.7453293f

/**
 * When the parts of a screen arrive: [rememberArrival] opens it for the frame in which one of them
 * arrives, and what [arrive] marks and appears in that frame fades in. A key pressed meanwhile ends
 * the fades at once.
 */
@Stable
class Arrival internal constructor(internal val keys: Keys) {
    internal var open by mutableStateOf(false)
    internal var motion by mutableStateOf(Motion.None)
}

/**
 * The arrival of a screen whose parts are [loaded] (by index): a part that was loading
 * (placeholders) and whose content comes makes what appears with it fade in. A part seen loaded the
 * first time does not.
 */
@Composable
fun rememberArrival(vararg loaded: Boolean): Arrival {
    val keys = LocalKeys.current
    val arrival = remember { Arrival(keys) }
    val before = remember { HashMap<Int, Boolean>() }
    arrival.motion = LocalMotion.current
    var arrived = false
    loaded.forEachIndexed { i, now ->
        if (now && before[i] == false) arrived = true
        before[i] = now
    }
    val arrivals = remember { IntArray(1) }
    // Written in composition: they must be set before the nodes of that composition attach
    // (ArriveNode reads them then), which an effect would be too late for. No composable reads
    // `open`, so writing it triggers no recomposition; the effect closes the arrival.
    if (arrived && arrival.motion != Motion.None) {
        arrival.open = true
        arrivals[0]++
    }
    LaunchedEffect(arrivals[0]) {
        // Open for two frames: the parts, the lazy items composed with them and those of a scroll
        // the screen makes once they are there have appeared.
        if (arrival.open) repeat(2) { withFrameMillis {} }
        arrival.open = false
    }
    return arrival
}

/**
 * The placeholders of a [Loadable] while its content arrives: each stays until the part at its
 * place has faded in (AnLoadNorm, AnLoadMin: the boards draw the content covering them).
 */
@Stable
internal class Leave {
    /** The content is arriving: the placeholder is composed under it. */
    var leaving by mutableStateOf(false)

    /** Ms since the content arrived, read when drawing. */
    var elapsed by mutableFloatStateOf(0f)
    private var motion = Motion.None

    /** The latest [LeaveAfter] delay among the placeholders. */
    private var lastDelay = 0

    /** The content arrives at [motion]. */
    fun start(motion: Motion) {
        this.motion = motion
        elapsed = 0f
        leaving = true
    }

    /** A placeholder stays until the part that arrives [delay] ms after the top part is there. */
    fun waitFor(delay: Int) {
        lastDelay = maxOf(lastDelay, delay)
    }

    /** Whether the placeholder of the part arriving [delay] ms after the top part is gone. */
    fun gone(delay: Int): Boolean {
        return leaving &&
            elapsed >= if (motion == Motion.Normal) delay + AnLoad.NORMAL_PART else AnLoad.MINIMAL
    }

    /** Ms from the arrival to the moment the last placeholder goes. */
    fun end() = if (motion == Motion.Normal) lastDelay + AnLoad.NORMAL_PART else AnLoad.MINIMAL
}

private val LocalLeave = staticCompositionLocalOf<Leave?> { null }
private val LocalLeaveDelay = staticCompositionLocalOf { 0 }

/**
 * The placeholders in [content] stand for a part that arrives [delay] ms after the top part (a
 * card: [AnLoad.cardDelay] of its place): under the arriving content they stay until that part has
 * faded in.
 */
@Composable
fun LeaveAfter(delay: Int, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLeaveDelay provides delay, content = content)

/**
 * [content] once [loaded], else [placeholder], both laid out in this element's box. When the
 * content arrives at Minimal or Normal, the placeholder stays under it while the content fades in
 * ([arrive]), each grey block until the part at its place has faded in ([LeaveAfter]). A key ends
 * it at once. Meanwhile [LocalLeaving] is true in the placeholder: what it shows that the content
 * shows too (data the opener knew) is left out there.
 */
@Composable
fun Loadable(
    arrival: Arrival,
    loaded: Boolean,
    modifier: Modifier = Modifier,
    placeholder: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val leave = remember { Leave() }
    val before = remember { booleanArrayOf(loaded) }
    // Written in composition, as rememberUpdatedState does: the frame in which the content arrives
    // composes the placeholder under it. The fade itself runs in the effect below.
    if (loaded && !before[0] && arrival.motion != Motion.None) {
        leave.start(arrival.motion)
    } else if (!loaded) {
        leave.leaving = false
    }
    before[0] = loaded
    val under = loaded && leave.leaving
    val keys = LocalKeys.current
    if (under) {
        LaunchedEffect(leave) {
            val end = leave.end()
            untilKey(keys) {
                animate(0f, end.toFloat(), animationSpec = tween(end, easing = LinearEasing)) {
                    value,
                    _ ->
                    leave.elapsed = value
                }
            }
            leave.leaving = false
        }
    }
    Layout(
        {
            Box {
                if (!loaded || under)
                    CompositionLocalProvider(
                        LocalLeave provides leave,
                        LocalLeaving provides under,
                    ) {
                        placeholder()
                    }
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
private suspend fun untilKey(keys: Keys, animation: suspend () -> Unit) = coroutineScope {
    val presses = keys.presses
    val cut = launch { snapshotFlow { keys.presses }.first { it != presses } }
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
fun Modifier.arrive(
    arrival: Arrival,
    delay: Int = 0,
    millis: Int = AnLoad.NORMAL_PART,
    scale: Float = 1f,
    minimal: Int = AnLoad.MINIMAL,
): Modifier = this then ArriveElement(arrival, Appearance(delay, millis, scale, minimal))

private data class Appearance(val delay: Int, val millis: Int, val scale: Float, val minimal: Int)

private data class ArriveElement(val arrival: Arrival, val appearance: Appearance) :
    ModifierNodeElement<ArriveNode>() {
    override fun create() = ArriveNode(arrival, appearance)

    override fun update(node: ArriveNode) {
        node.arrival = arrival
        node.appearance = appearance
    }
}

private class ArriveNode(var arrival: Arrival, var appearance: Appearance) :
    Modifier.Node(), LayoutModifierNode {
    private var progress by mutableFloatStateOf(1f)

    override fun onAttach() {
        if (!arrival.open) return
        val spec =
            when {
                arrival.motion == Motion.Normal -> ease<Float>(appearance.millis, appearance.delay)
                appearance.minimal > 0 -> ease(appearance.minimal)
                else -> return
            }
        progress = 0f
        coroutineScope.launch {
            try {
                // A key ends the fade: what it shows is there at once.
                untilKey(arrival.keys) {
                    animate(0f, 1f, animationSpec = spec) { value, _ -> progress = value }
                }
            } finally {
                progress = 1f
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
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
