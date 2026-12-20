package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.ceil

/*
 * Scrolling (HandNew9). A row moves only when the focused card would leave the screen, and then by
 * one card (AnRow). A page that scrolls up and down jumps to its new place, then a translation in
 * its layer draws the slide from where it was (AnDown). At Normal both slide after an arrow key; at
 * Minimal, for a held key and for a focus the app gives, they jump.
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

    /** What to add to the page's position to draw it, in px. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** The page is laid out at [y] px. */
    fun moveTo(y: Float) {
        val before = position
        position = y
        if (before.isNaN() || before == y) return
        job?.cancel()
        if (!animated()) {
            offset = 0f
            return
        }
        offset += before - y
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
 * Scrolls a row of cards of one width (AnRowMin, AnRowNorm): when the focused card would leave the
 * screen, the row moves by one card, so that the card is the last one shown (or the first, going
 * left). At Normal after an arrow key it slides in [AnRow.NORMAL]; else it jumps.
 */
@Stable
class RowScroller internal constructor(private val state: LazyListState, private val scope: CoroutineScope, private val animated: () -> Boolean) {
    private var job: Job? = null

    /** Where a slide that runs ends, in px from the row's start. */
    private var aim = 0f

    /** Card [index] took the focus. */
    fun focus(index: Int) {
        val info = state.layoutInfo
        val items = info.visibleItemsInfo
        if (items.isEmpty()) return
        val pitch = (items.minOf { it.size } + info.mainAxisItemSpacing).toFloat()
        val size = items.firstOrNull { it.index == index }?.size ?: (pitch.toInt() - info.mainAxisItemSpacing)
        val now = state.firstVisibleItemIndex * pitch + state.firstVisibleItemScrollOffset
        val from = if (job?.isActive == true) aim else now
        // The row's position, in cards: the card at the row's start.
        var first = from / pitch
        val left = (index - first) * pitch
        when {
            left < info.viewportStartOffset -> first = index.toFloat()
            left + size > info.viewportEndOffset -> first += ceil((left + size - info.viewportEndOffset) / pitch)
            else -> return
        }
        val delta = first * pitch - now
        job?.cancel()
        if (animated()) {
            Keys.rowSlides()
            aim = first * pitch
            job = scope.launch { state.animateScrollBy(delta, ease(AnRow.NORMAL)) }
        } else {
            job = null
            state.dispatchRawDelta(delta)
        }
    }
}

/** A [RowScroller] for [state] that slides at Normal after an arrow key. */
@Composable
fun rememberRowScroller(state: LazyListState): RowScroller {
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    return remember(state, scope, motion) { RowScroller(state, scope) { motion == Motion.Normal && Keys.arrowMove() } }
}
