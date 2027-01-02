package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/*
 * Scrolling (HandNew9). A row moves only when the focused card would leave the screen, and then by
 * one card (AnRow): it slides by animating its scroll position. A page that scrolls up and down
 * (Home, the detail screens' header and rows) jumps to its new place, then a translation in its
 * layer draws the slide from where it was (AnDown); the library grid and the Search results slide by
 * their scroll position. At Normal they slide after an arrow key; at Minimal, for a held key and for
 * a focus the app gives, they jump.
 */

/**
 * A page's vertical slide (AnDownNorm): [moveTo] its new position at once, and [offset] draws it
 * where it was, back to 0 in [millis] ([AnDown.NORMAL]). A new move during a slide starts from
 * where the page is drawn.
 */
@Stable
class Slide
internal constructor(
    private val scope: CoroutineScope,
    private val millis: Int,
    private val animated: () -> Boolean,
) {
    /** Observed, so that what [share] draws also follows a page that jumps. */
    private var position by mutableFloatStateOf(Float.NaN)
    private var job: Job? = null

    /** [offset] when the running slide started; 0 when none runs. */
    private var startOffset = 0f

    /** What to add to the page's position to draw it, in px. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** Whether a slide runs. Reading it observes [offset]. */
    val running: Boolean
        get() = offset != 0f

    /**
     * How much a state that holds where [at] (the page's position, px) says shows now: 1 or 0 when
     * no slide runs; during a slide, from its value at the start to its value at the end, as the
     * page moves.
     */
    fun share(at: (Float) -> Boolean): Float {
        val to = if (at(position)) 1f else 0f
        if (!running || startOffset == 0f) return to
        val from = if (at(position + startOffset)) 1f else 0f
        return from + (to - from) * (1f - offset / startOffset)
    }

    /** Where the page is drawn now, in px. */
    val drawnAt: Float
        get() = position + offset

    /** The page is laid out at [y] px. */
    fun moveTo(y: Float) {
        val before = Snapshot.withoutReadObservation { position }
        if (before == y) return
        position = y
        if (before.isNaN()) return
        job?.cancel()
        if (!animated()) {
            offset = 0f
            startOffset = 0f
            return
        }
        offset += before - y
        startOffset = offset
        job = scope.launch {
            animate(offset, 0f, animationSpec = ease(millis)) { value, _ -> offset = value }
        }
    }
}

/**
 * A [Slide] in [millis] that animates at Normal after an arrow key. [always]: whatever moves the
 * page, unless a key is held.
 */
@Composable
fun rememberSlide(millis: Int = AnDown.NORMAL, always: Boolean = false): Slide {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val keys = LocalKeys.current
    return remember(scope, motion, millis, always) {
        Slide(scope, millis) {
            motion == Motion.Normal && if (always) !keys.held else keys.arrowMove()
        }
    }
}

/**
 * Draws this element where it was before [position] (px, read when it is placed) changed, then
 * slides it to its place (AnDown). The layout moves at once; only the layer moves.
 */
@Composable
fun Modifier.slideY(position: Density.() -> Float): Modifier {
    val slide = rememberSlide()
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            slide.moveTo(position())
            placeable.placeWithLayer(0, 0) { translationY = slide.offset }
        }
    }
}

/**
 * Draws this element [position] px lower (negative: higher) than its place, and slides it there
 * with [slide] (AnDown): only its layer moves. [unbounded]: measured with no height limit, as a
 * page taller than the screen.
 */
fun Modifier.slideTo(
    slide: Slide,
    unbounded: Boolean = false,
    position: Density.() -> Float,
): Modifier = this then SlideToElement(slide, unbounded, position)

private data class SlideToElement(
    val slide: Slide,
    val unbounded: Boolean,
    val position: Density.() -> Float,
) : ModifierNodeElement<SlideToNode>() {
    override fun create() = SlideToNode(slide, unbounded, position)

    override fun update(node: SlideToNode) {
        node.slide = slide
        node.unbounded = unbounded
        node.position = position
    }
}

private class SlideToNode(
    var slide: Slide,
    var unbounded: Boolean,
    var position: Density.() -> Float,
) : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable =
            measurable.measure(
                if (unbounded) constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                else constraints,
            )
        return layout(
            constraints.constrainWidth(placeable.width),
            constraints.constrainHeight(placeable.height),
        ) {
            val y = position()
            slide.moveTo(y)
            placeable.placeWithLayer(0, 0) { translationY = y + slide.offset }
        }
    }
}

/**
 * Draws a page that [slide] moves ([slideTo], at 0 at its top) as AnDownNorm does: while it slides,
 * nothing of it shows in the top strip behind the top bar ([TOP_STRIP]), and the strip shows the
 * page as it is at its top, fading in or out as the slide goes to or leaves the top (the boards
 * fade in the top strip of the state the page goes to). [still]: how it is drawn when no slide
 * runs.
 */
fun Modifier.slidingPage(
    slide: Slide,
    still: ContentDrawScope.() -> Unit = { drawContent() },
): Modifier = this then SlidingPageElement(slide, still)

private data class SlidingPageElement(val slide: Slide, val still: ContentDrawScope.() -> Unit) :
    ModifierNodeElement<SlidingPageNode>() {
    override fun create() = SlidingPageNode(slide, still)

    override fun update(node: SlidingPageNode) {
        node.slide = slide
        node.still = still
    }
}

private class SlidingPageNode(var slide: Slide, var still: ContentDrawScope.() -> Unit) :
    Modifier.Node(), DrawModifierNode {
    override fun ContentDrawScope.draw() {
        if (!slide.running) return still()
        val strip = TOP_STRIP.toPx()
        clipRect(top = strip) { this@draw.drawContent() }
        val top = slide.share { it == 0f }
        if (top > 0f) {
            clipRect(bottom = strip) {
                translate(top = -slide.drawnAt) { this@draw.drawContent() }
                drawRect(Color.Black, size = Size(size.width, strip), alpha = 1f - top)
            }
        }
    }
}

/**
 * Height of the top strip that stays still while a page slides: 126 board px (clip-path of
 * AnDownNorm).
 */
val TOP_STRIP = 126.bp

/**
 * Scrolls a row of cards of one width (AnRowMin, AnRowNorm): when the focused card would leave the
 * screen, the row moves by one card, so that the card is the last one shown (or the first, going
 * left). At Normal after an arrow key it slides in [AnRow.NORMAL]; else it jumps.
 */
@Stable
class RowScroller
internal constructor(
    private val state: LazyListState,
    private val scope: CoroutineScope,
    private val keys: Keys,
    private val animated: () -> Boolean,
) {
    private var job: Job? = null

    /** Where a slide that runs ends, in cards: the card at the row's start. */
    private var aim = 0f

    /** How far the slide that runs is in its time, 0 to 1. */
    private var time = 0f

    /**
     * A slide that a reorder stopped ([keep]): the card of [key] had the focus, its end put that
     * card at [place] (in cards from the row's start), and it was at [time] of its time.
     */
    private class Resume(val key: Any, val place: Float, val time: Float)

    private var resume: Resume? = null

    /** Card [index] took the focus. */
    fun focus(index: Int) {
        resume = null
        move(index)
    }

    /**
     * Moves the row for card [index] with the focus. [resumedFrom] and [resumedTime]: where a slide
     * that a reorder stopped was going (the card at the row's start) and how far it was in its
     * time.
     */
    private fun move(index: Int, resumedFrom: Float? = null, resumedTime: Float = 0f) {
        val info = state.layoutInfo
        if (info.visibleItemsInfo.isEmpty()) return
        val pitch = pitch(info)
        val now = scrolled(pitch)
        val at = if (job?.isActive == true) aim else now / pitch
        val from = resumedFrom ?: at
        val first = place(index, from, info, pitch) ?: from
        if (first == at) return
        job?.cancel()
        if (resumedFrom != null || animated()) {
            keys.rowSlides()
            aim = first
            // Each frame places the card that ends at the row's start, not the row by a distance: a
            // card that grows or shrinks meanwhile (AnFocus) does not put the row off its place.
            val anchor = floor(first).toInt()
            val end = -(first - anchor) * pitch
            // A stopped slide goes on from its time, on the rest of its curve.
            val start = resumedTime
            val done = Ease.transform(start)
            time = start
            job = scope.launch {
                state.scroll {
                    val origin = offsetOf(anchor, pitch)
                    val millis = (AnRow.NORMAL * (1f - start)).roundToInt()
                    animate(start, 1f, animationSpec = tween(millis, easing = LinearEasing)) { t, _
                        ->
                        time = t
                        val share = if (done < 1f) (Ease.transform(t) - done) / (1f - done) else 1f
                        scrollBy(offsetOf(anchor, pitch) - (origin + (end - origin) * share))
                    }
                }
            }
        } else {
            job = null
            state.dispatchRawDelta(first * pitch - now)
        }
    }

    /**
     * Where the row goes, in cards (the card at its start), for card [index] with the focus when
     * the row is at [first]: moved by whole cards so that the card shows whole; null when it does.
     */
    private fun place(index: Int, first: Float, info: LazyListLayoutInfo, pitch: Float): Float? {
        val size =
            info.visibleItemsInfo.firstOrNull { it.index == index }?.size
                ?: (pitch.toInt() - info.mainAxisItemSpacing)
        val left = (index - first) * pitch
        return when {
            left < info.viewportStartOffset -> index.toFloat()
            left + size > info.viewportEndOffset ->
                first + ceil((left + size - info.viewportEndOffset) / pitch)
            else -> null
        }
    }

    /**
     * Width of a card and the space after it, in px: the narrowest card laid out, as one not
     * focused.
     */
    private fun pitch(info: LazyListLayoutInfo) =
        (info.visibleItemsInfo.minOf { it.size } + info.mainAxisItemSpacing).toFloat()

    /** How far the row is scrolled, in px. */
    private fun scrolled(pitch: Float) =
        state.firstVisibleItemIndex * pitch + state.firstVisibleItemScrollOffset

    /**
     * The row's items change to the ones of [keys], with the focus on the card of key [focused]:
     * that card stays where it is on screen, or as near as the row allows. Without this, the list
     * keeps the card at the row's start in place by key, and the focused card moves when cards
     * before it change places (the card played comes first in "Continue watching"). Called in
     * composition, before the row is laid out with them, so that no frame shows the row elsewhere.
     * A slide that runs stops there; [changed] takes it on to its end, counted from the focused
     * card, in the rest of its time. With no focus in the row, the list's rule stays.
     */
    internal fun keep(keys: List<Any>, focused: Any?) = Snapshot.withoutReadObservation {
        val info = state.layoutInfo
        val card = info.visibleItemsInfo.firstOrNull { it.key == focused }
        val index = focused?.let { keys.indexOf(it) } ?: -1
        if (resume?.key != focused) resume = null
        if (card != null && focused != null && index >= 0) {
            // The slide's end is an index: the cards before the focused one change, so it is kept
            // as the focused card's place.
            if (job?.isActive == true) resume = Resume(focused, card.index - aim, time)
            job?.cancel()
            val pitch = pitch(info)
            val first = (index - card.offset / pitch).coerceAtLeast(0f)
            val anchor = floor(first).toInt()
            state.requestScrollToItem(anchor, ((first - anchor) * pitch).roundToInt())
        }
    }

    /**
     * The row's items changed to the ones of [keys]: once the row is laid out with them, the card
     * that has the focus then, of key [focused], moves the row as a focus move does ([focus]).
     */
    internal suspend fun changed(keys: List<Any>, focused: () -> Any?) {
        snapshotFlow { state.layoutInfo }
            .first { info -> info.visibleItemsInfo.all { keys.getOrNull(it.index) == it.key } }
        val key = focused()
        val index = key?.let { keys.indexOf(it) } ?: -1
        val stopped = resume?.takeIf { it.key == key }
        resume = null
        if (index >= 0)
            move(
                index,
                stopped?.let { (index - it.place).coerceAtLeast(0f) },
                stopped?.time ?: 0f,
            )
    }

    /**
     * Where card [index] starts in the row's viewport, in px; counted in cards from the first one
     * shown when it is not laid out.
     */
    private fun offsetOf(index: Int, pitch: Float): Float {
        val items = state.layoutInfo.visibleItemsInfo
        items
            .firstOrNull { it.index == index }
            ?.let {
                return it.offset.toFloat()
            }
        val first = items.firstOrNull() ?: return 0f
        return first.offset + (index - first.index) * pitch
    }
}

/** A [RowScroller] for [state] that slides at Normal after an arrow key. */
@Composable
fun rememberRowScroller(state: LazyListState): RowScroller {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val keys = LocalKeys.current
    return remember(state, scope, motion) {
        RowScroller(state, scope, keys) { motion == Motion.Normal && keys.arrowMove() }
    }
}

/**
 * A page of settings, in the box of [modifier], [top] under its top: its lines scroll so that the
 * focused one shows [focusTop] under the box's top and [focusBottom] over its end; their end stops
 * 54 px above the bottom of the screen. The scroll position jumps and only the drawing slides from
 * where it was, in [AnFocus.NORMAL] with the focus ring, at Normal after an arrow key (owner's
 * rule: snappier than HandNew9); a held key jumps. A dark fade covers the top when lines are hidden
 * above, the bottom when lines are hidden below.
 */
@Composable
fun ScrollingPage(
    modifier: Modifier,
    focusTop: Dp,
    focusBottom: Dp,
    top: Dp = 16.bp,
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val spec =
        remember(density, focusTop, focusBottom) {
            PageScroll(with(density) { focusTop.toPx() }, with(density) { focusBottom.toPx() })
        }
    val slide = rememberSlide(AnFocus.NORMAL)
    // Composed again when lines start or stop being hidden above, not at each scroll position.
    val scrolled by remember(scroll) { derivedStateOf { scroll.value > 0 } }
    Box(modifier) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            Column(
                Modifier.fillMaxSize()
                    .slidingScroll(scroll, slide)
                    .padding(start = 40.bp, top = top, end = 40.bp, bottom = 54.bp),
                verticalArrangement = Arrangement.spacedBy(24.bp),
            ) {
                content()
            }
        }
        if (scrolled) {
            // The room over the usual 16 px, there for the first line's glow, shows no line.
            val hidden = top - 16.bp
            Box(Modifier.fillMaxWidth().height(hidden).background(Color.Black))
            Box(
                Modifier.offset(y = hidden).fillMaxWidth().height(56.bp).background(FADE_FROM_TOP),
            )
        }
        if (scroll.canScrollForward) {
            Box(
                Modifier.align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(88.bp)
                    .background(FADE_TO_BOTTOM),
            )
        }
    }
}

/** The dark fades over the lines of a [ScrollingPage] at its top and at its bottom. */
private val FADE_FROM_TOP = Brush.verticalGradient(listOf(Color.Black, Color.Transparent))
private val FADE_TO_BOTTOM = Brush.verticalGradient(listOf(Color.Transparent, Color.Black))

/**
 * Scrolls up and down by [scroll], which jumps; the drawing slides there from where it was with
 * [slide].
 */
private fun Modifier.slidingScroll(scroll: ScrollState, slide: Slide): Modifier =
    verticalScroll(scroll) then SlidingScrollElement(scroll, slide)

private data class SlidingScrollElement(val scroll: ScrollState, val slide: Slide) :
    ModifierNodeElement<SlidingScrollNode>() {
    override fun create() = SlidingScrollNode(scroll, slide)

    override fun update(node: SlidingScrollNode) {
        node.scroll = scroll
        node.slide = slide
    }
}

private class SlidingScrollNode(var scroll: ScrollState, var slide: Slide) :
    Modifier.Node(), LayoutModifierNode, DrawModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            slide.moveTo(-scroll.value.toFloat())
            placeable.place(0, 0)
        }
    }

    // Drawn, not laid out, where it was: the next focus move measures from the real place.
    override fun ContentDrawScope.draw() {
        translate(top = slide.offset) { this@draw.drawContent() }
    }
}

/**
 * How a settings page scrolls to the focused line: at once, as little as it takes to show it [top]
 * px under the page's top (with its section's title above the first line) and [bottom] px over its
 * end (with the end of the last section). An animated spec would not keep its time: the scroll
 * restarts it at each frame from where it is.
 */
internal class PageScroll(private val top: Float, private val bottom: Float) : BringIntoViewSpec {
    @Suppress("OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float> = snap()

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        when {
            offset < top -> offset - top
            offset + size > containerSize - bottom -> offset + size - (containerSize - bottom)
            else -> 0f
        }
}
