package dev.naison.crossfin.ui.design

import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/*
 * Focus rules (board HandSystem):
 * - one focused element per screen: gradient ring + glow;
 * - buttons, pills, tabs, rows: white fill and black text when focused, with a black gap between ring and fill;
 * - cards and buttons enlarge by a factor read on each board;
 * - selected, not focused: 2 px outline white 75 %;
 * - unavailable: 35 % opacity, and focus skips it.
 */

/**
 * Focusable and clickable with the remote's OK key (and Enter), no press effect.
 * [onLongClick] is "hold OK". [onFocusChange] reports whether this element has the focus.
 *
 * Repeated key downs of a held OK are dropped: after a hold opens a window, the focus moves to its
 * first line while OK is still down, and the clickable would take a repeat for a new press and click
 * that line on release. The long press itself is timed from the first key down.
 */
fun Modifier.focusClick(
    onClick: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
): Modifier = onFocusChanged { onFocusChange(it.isFocused) }
    .onPreviewKeyEvent { it.type == KeyEventType.KeyDown && it.key in OK_KEYS && it.isRepeat() }
    // Overrides the clickable's own focusability, which drops it in touch mode.
    .focusProperties { canFocus = enabled }
    .combinedClickable(
        interactionSource = null,
        indication = null,
        enabled = enabled,
        onLongClick = onLongClick,
        onClick = onClick,
    )

/** Whether this key down is an automatic repeat of a held key. */
internal expect fun KeyEvent.isRepeat(): Boolean

private val OK_KEYS = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * The focus ring: a gradient band [ring] wide outside the element's bounds, its glow, and a black
 * line [gap] wide just inside the element's edge. Draws outside the bounds; the layout does not move.
 */
fun Modifier.focusRing(focused: Boolean, shape: RoundedCornerShape, ring: Dp, gap: Dp = 3.bp): Modifier {
    if (!focused) return this
    return dropShadow(shape, Shadow(radius = GLOW_BLUR, color = Colors.Glow, spread = ring))
        .drawWithContent {
            val r = ring.toPx()
            val corner = shape.topStart.toPx(size, this) + r
            val w = size.width + 2 * r
            val h = size.height + 2 * r
            drawPath(
                Path().apply { addRoundRect(RoundRect(-r, -r, size.width + r, size.height + r, CornerRadius(corner))) },
                ringBrush(Offset(-r, -r), w, h),
            )
            drawContent()
        }
        .border(gap, Colors.Background, shape)
}

/** Selected, not focused: a 2 px outline. */
fun Modifier.selectedOutline(selected: Boolean, shape: RoundedCornerShape): Modifier =
    if (selected) border(2.bp, Colors.Selected, shape) else this

/** Enlarges the element around its centre while focused and draws it above its neighbours. */
fun Modifier.enlarge(focused: Boolean, factor: Float): Modifier = zIndex(if (focused) 1f else 0f)
    .graphicsLayer {
        val s = if (focused) factor else 1f
        scaleX = s
        scaleY = s
    }

/**
 * Enlarges the element from its start edge while focused and pushes the next elements of the row,
 * as the "Continue watching" cards do on Home.
 */
fun Modifier.enlargeFromStart(focused: Boolean, factor: Float): Modifier = zIndex(if (focused) 1f else 0f)
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val s = if (focused) factor else 1f
        layout((placeable.width * s).roundToInt(), placeable.height) {
            placeable.placeWithLayer(0, 0) {
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
        }
    }

/** 35 % opacity when the element cannot be used. */
fun Modifier.unavailable(unavailable: Boolean): Modifier = if (unavailable) alpha(UNAVAILABLE_ALPHA) else this

/** CSS linear-gradient(135deg, …) over a box of [w]×[h] at [topLeft]. */
internal fun ringBrush(topLeft: Offset, w: Float, h: Float): Brush {
    val half = (w + h) * DIAGONAL / 2
    val center = Offset(topLeft.x + w / 2, topLeft.y + h / 2)
    val d = Offset(DIAGONAL * half, DIAGONAL * half)
    return Brush.linearGradient(RingColors, start = center - d, end = center + d)
}

private const val DIAGONAL = 0.70710677f

/** CSS box-shadow 0 0 36px. */
private val GLOW_BLUR = 36.bp

/**
 * A scrolling list given this does not scroll by itself to show the focused element: the screen
 * moves it with its own rule (library grid by whole rows, Search results row by row).
 */
val NoScrollToFocus: BringIntoViewSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}
