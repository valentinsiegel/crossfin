package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animate
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor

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
 * where it was, back to 0 in [AnDown.NORMAL]. A new move during a slide starts from where the page
 * is drawn.
 */
@Stable
class Slide internal constructor(private val scope: CoroutineScope, private val animated: () -> Boolean) {
    private var position = Float.NaN
    private var job: Job? = null

    /** [offset] when the running slide started; 0 when none runs. */
    private var startOffset = 0f

    /** What to add to the page's position to draw it, in px. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** Whether a slide runs. Reading it observes [offset]. */
    val running: Boolean get() = offset != 0f

    /**
     * How much a state that holds where [at] (the page's position, px) says shows now: 1 or 0 when no
     * slide runs; during a slide, from its value at the start to its value at the end, as the page moves.
     */
    fun share(at: (Float) -> Boolean): Float {
        val to = if (at(position)) 1f else 0f
        if (!running || startOffset == 0f) return to
        val from = if (at(position + startOffset)) 1f else 0f
        return from + (to - from) * (1f - offset / startOffset)
    }

    /** Where the page is drawn now, in px. */
    val drawnAt: Float get() = position + offset

    /** The page is laid out at [y] px. */
    fun moveTo(y: Float) {
        val before = position
        position = y
        if (before.isNaN() || before == y) return
        job?.cancel()
        if (!animated()) {
            offset = 0f
            startOffset = 0f
            return
        }
        offset += before - y
        startOffset = offset
        job = scope.launch { animate(offset, 0f, animationSpec = ease(AnDown.NORMAL)) { value, _ -> offset = value } }
    }
}

/** A [Slide] that animates at Normal after an arrow key. */
@Composable
fun rememberSlide(): Slide {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    return remember(scope, motion) { Slide(scope) { motion == Motion.Normal && Keys.arrowMove() } }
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
 * Draws this element [position] px lower (negative: higher) than its place, and slides it there with
 * [slide] (AnDown): only its layer moves. [unbounded]: measured with no height limit, as a page
 * taller than the screen.
 */
fun Modifier.slideTo(slide: Slide, unbounded: Boolean = false, position: Density.() -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(if (unbounded) constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity) else constraints)
    layout(constraints.constrainWidth(placeable.width), constraints.constrainHeight(placeable.height)) {
        val y = position()
        slide.moveTo(y)
        placeable.placeWithLayer(0, 0) { translationY = y + slide.offset }
    }
}

/**
 * Draws a page that [slide] moves ([slideTo], at 0 at its top) as AnDownNorm does: while it slides,
 * nothing of it shows in the top strip behind the top bar ([TOP_STRIP]), and the strip shows the page
 * as it is at its top, fading in or out as the slide goes to or leaves the top (the boards fade in
 * the top strip of the state the page goes to). [still]: how it is drawn when no slide runs.
 */
fun Modifier.slidingPage(slide: Slide, still: ContentDrawScope.() -> Unit = { drawContent() }): Modifier = drawWithContent {
    if (!slide.running) return@drawWithContent still()
    val strip = TOP_STRIP.toPx()
    clipRect(top = strip) { this@drawWithContent.drawContent() }
    val top = slide.share { it == 0f }
    if (top > 0f) {
        clipRect(bottom = strip) {
            translate(top = -slide.drawnAt) { this@drawWithContent.drawContent() }
            drawRect(Color.Black, size = Size(size.width, strip), alpha = 1f - top)
        }
    }
}

/** Height of the top strip that stays still while a page slides: 126 board px (clip-path of AnDownNorm). */
val TOP_STRIP = 126.bp

/**
 * Scrolls a row of cards of one width (AnRowMin, AnRowNorm): when the focused card would leave the
 * screen, the row moves by one card, so that the card is the last one shown (or the first, going
 * left). At Normal after an arrow key it slides in [AnRow.NORMAL]; else it jumps.
 */
@Stable
class RowScroller internal constructor(private val state: LazyListState, private val scope: CoroutineScope, private val animated: () -> Boolean) {
    private var job: Job? = null

    /** Where a slide that runs ends, in cards: the card at the row's start. */
    private var aim = 0f

    /** Card [index] took the focus. */
    fun focus(index: Int) {
        val info = state.layoutInfo
        val items = info.visibleItemsInfo
        if (items.isEmpty()) return
        val pitch = (items.minOf { it.size } + info.mainAxisItemSpacing).toFloat()
        val size = items.firstOrNull { it.index == index }?.size ?: (pitch.toInt() - info.mainAxisItemSpacing)
        val now = state.firstVisibleItemIndex * pitch + state.firstVisibleItemScrollOffset
        val from = if (job?.isActive == true) aim * pitch else now
        // The row's position, in cards: the card at the row's start.
        var first = from / pitch
        val left = (index - first) * pitch
        when {
            left < info.viewportStartOffset -> first = index.toFloat()
            left + size > info.viewportEndOffset -> first += ceil((left + size - info.viewportEndOffset) / pitch)
            else -> return
        }
        job?.cancel()
        if (animated()) {
            Keys.rowSlides()
            aim = first
            // Each frame places the card that ends at the row's start, not the row by a distance: a
            // card that grows or shrinks meanwhile (AnFocus) does not put the row off its place.
            val anchor = floor(first).toInt()
            val end = -(first - anchor) * pitch
            job = scope.launch {
                state.scroll {
                    val start = offsetOf(anchor, pitch)
                    animate(0f, 1f, animationSpec = ease(AnRow.NORMAL)) { value, _ -> scrollBy(offsetOf(anchor, pitch) - (start + (end - start) * value)) }
                }
            }
        } else {
            job = null
            state.dispatchRawDelta(first * pitch - now)
        }
    }

    /**
     * Card [index], of [key], kept the focus while its place in the row changed: [focus] once the row
     * is laid out with the card there, or without it on screen.
     */
    internal suspend fun moved(index: Int, key: Any) {
        snapshotFlow { state.layoutInfo }.first { info -> info.visibleItemsInfo.none { it.key == key && it.index != index } }
        focus(index)
    }

    /** Where card [index] starts in the row's viewport, in px; counted in cards from the first one shown when it is not laid out. */
    private fun offsetOf(index: Int, pitch: Float): Float {
        val items = state.layoutInfo.visibleItemsInfo
        items.firstOrNull { it.index == index }?.let { return it.offset.toFloat() }
        val first = items.firstOrNull() ?: return 0f
        return first.offset + (index - first.index) * pitch
    }
}

/**
 * Card [index], of [key], of the row of [scroller]: when it keeps the focus while its place in the
 * row changes (the row's items changed under it, as a card played that comes first in "Continue
 * watching"), the row moves for it as for a focus move ([RowScroller.focus]), once laid out again.
 * [focused]: whether the card has the focus.
 */
@Composable
fun FollowFocus(scroller: RowScroller, index: Int, key: Any, focused: () -> Boolean) {
    val place = remember { intArrayOf(index) }
    LaunchedEffect(index) {
        if (place[0] == index) return@LaunchedEffect
        place[0] = index
        if (focused()) scroller.moved(index, key)
    }
}

/** A [RowScroller] for [state] that slides at Normal after an arrow key. */
@Composable
fun rememberRowScroller(state: LazyListState): RowScroller {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    return remember(state, scope, motion) { RowScroller(state, scope) { motion == Motion.Normal && Keys.arrowMove() } }
}
