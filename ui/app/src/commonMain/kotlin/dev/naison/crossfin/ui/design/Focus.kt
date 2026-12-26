package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.isUnspecified
import androidx.compose.ui.graphics.shadow.DropShadowPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateLayer
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/*
 * Focus rules (board HandSystem):
 * - one focused element per screen: gradient ring + glow;
 * - buttons, pills, tabs, rows: white fill and black text when focused, with a black gap between ring and fill;
 * - cards and buttons enlarge by a factor read on each board;
 * - selected, not focused: 2 px outline white 75 %;
 * - unavailable: 35 % opacity, and focus skips it.
 */

/**
 * One screen of the back stack. [shown]: it is the one on top. A screen that leaves (another one
 * opened over it, or it was closed) stays drawn during the screen change: its windows and menus
 * then let the focus go to the new screen.
 *
 * Until an element of the screen has had the focus, the screen itself can take it, without a ring:
 * when the element focused on the screen before goes away, the TV gives the focus to the screen,
 * not to its first element (Back, a tab), and the screen puts it on its main element once that is
 * there.
 */
@Composable
fun ScreenShown(shown: Boolean, content: @Composable () -> Unit) {
    var holding by remember { mutableStateOf(true) }
    val requester = remember { FocusRequester() }
    val hold = remember {
        {
            holding = true
            requester.requestFocus()
            Unit
        }
    }
    Box(
        Modifier.fillMaxSize()
            .onFocusChanged { if (it.hasFocus && !it.isFocused) holding = false }
            .focusRequester(requester)
            .focusProperties { canFocus = holding }
            .focusTarget(),
    ) {
        CompositionLocalProvider(
            LocalScreenShown provides shown,
            LocalHoldFocus provides hold,
            content = content,
        )
    }
}

/** False while the screen leaves: see [ScreenShown]. */
val LocalScreenShown = compositionLocalOf { true }

/**
 * Gives the focus back to the screen itself, as before any of its elements had it (see
 * [ScreenShown]): for a window that closes before the screen had focused anything.
 */
val LocalHoldFocus = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Focusable and clickable with the remote's OK key (and Enter). [onLongClick] is "hold OK".
 * [onFocusChange] reports whether this element has the focus.
 *
 * Focused, the element is drawn above its neighbours and enlarged by [enlarge] around [enlargeFrom]
 * (factors of HandSystem; 1: not enlarged). At Normal, after an arrow key, the size changes in
 * [AnFocus.NORMAL], the element drawn under its neighbours meanwhile so that the ring glides under
 * them (AnFocusNorm). At Normal OK first shrinks the element by [AnPress.NORMAL_SHRINK] and back,
 * then calls [onClick] (AnPressNorm); a key pressed meanwhile calls it at once and does nothing
 * else. At Minimal and None both happen at once.
 *
 * On a phone or a tablet ([LocalTouch]) a tap is [onClick] and touch and hold is [onLongClick]; the
 * element does not take the focus after a touch. The [ripple] shows the touch; with [presses], the
 * picture of the element shows it instead ([pressedImage]).
 *
 * Repeated key downs of a held OK are dropped: after a hold opens a window, the focus moves to its
 * first line while OK is still down, and the clickable would take a repeat for a new press and
 * click that line on release. The long press itself is timed from the first key down.
 *
 * Composable so that the link to the scale node and the lambdas below are remembered: with the same
 * arguments the modifier is equal from one composition to the next, and its nodes are left alone.
 */
@Composable
fun Modifier.focusClick(
    onClick: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    enlarge: Float = 1f,
    enlargeFrom: TransformOrigin = TransformOrigin.Center,
    ripple: Ripple = Ripple(Corners.Full),
    presses: MutableInteractionSource? = null,
): Modifier {
    val press = remember { PressLink() }
    val touch = LocalTouch.current
    // On a TV the element takes the focus in touch mode too: this overrides the clickable's own
    // rule. On a phone or a tablet the clickable's rule stands: no focus after a touch, the focus
    // of a keyboard otherwise.
    val focusable = if (touch) Modifier else Modifier.focusProperties { canFocus = enabled }
    return this then
        FocusScaleElement(enlarge, enlargeFrom, press)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .onPreviewKeyEvent {
                it.type == KeyEventType.KeyDown && it.key in OK_KEYS && it.isRepeat()
            }
            .then(focusable)
            .combinedClickable(
                interactionSource = presses,
                indication = ripple.takeIf { touch && presses == null },
                enabled = enabled,
                onLongClick = onLongClick,
                onClick = { press.run(onClick) },
            )
}

/** Whether this key down is an automatic repeat of a held key. */
internal expect fun KeyEvent.isRepeat(): Boolean

/** The keys that click: the remote's OK, and Enter. */
internal val OK_KEYS = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/** Hands the click of [focusClick] to its scale node, which plays the press first. */
private class PressLink {
    var node: FocusScaleNode? = null

    fun run(action: () -> Unit) = node?.press(action) ?: action()
}

private data class FocusScaleElement(
    val factor: Float,
    val origin: TransformOrigin,
    val press: PressLink,
) : ModifierNodeElement<FocusScaleNode>() {
    override fun create() = FocusScaleNode(factor, origin).also { press.node = it }

    override fun update(node: FocusScaleNode) {
        press.node = node
        if (node.factor != factor || node.origin != origin) {
            node.factor = factor
            node.origin = origin
            node.settle()
        }
    }
}

/** Scale and drawing order of a focusable element, and its OK press. */
private class FocusScaleNode(var factor: Float, var origin: TransformOrigin) :
    Modifier.Node(),
    LayoutModifierNode,
    FocusEventModifierNode,
    KeyInputModifierNode,
    CompositionLocalConsumerModifierNode {
    private var focused = false

    /** Growing after a key move: drawn under its neighbours, as the ring that glides to it. */
    private var under = false
    private var scale by mutableFloatStateOf(1f)
    private var job: Job? = null
    private var pending: (() -> Unit)? = null
    private val layer: GraphicsLayerScope.() -> Unit = {
        scaleX = scale
        scaleY = scale
        transformOrigin = origin
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0, zIndex = z(), layerBlock = layer)
        }
    }

    private fun z() =
        when {
            !focused -> 0f
            under -> -1f
            else -> 1f
        }

    /**
     * Tells the box around this element, if any, its new drawing order, before the layout that uses
     * it.
     */
    private fun restack() {
        if (isAttached) currentValueOf(LocalStacking)?.z = z()
    }

    override fun onAttach() = restack()

    override fun onFocusEvent(focusState: FocusState) {
        if (focusState.isFocused == focused) return
        focused = focusState.isFocused
        finishPress()
        if (!isAttached) return
        restack()
        invalidatePlacement()
        if (keyMove(this)) {
            drawUnder(focused)
            val glide = currentValueOf(LocalKeys).glideMillis()
            launch {
                animate(scale, target(), animationSpec = ease(glide)) { value, _ ->
                    scale = value
                }
                drawUnder(false)
            }
        } else {
            settle()
        }
    }

    override fun onDetach() {
        // The element is gone (its screen or its list changed): what OK would have done is dropped.
        pending = null
        under = false
    }

    /** OK: the press, then [action]. */
    fun press(action: () -> Unit) {
        finishPress()
        if (
            !isAttached ||
                currentValueOf(LocalTouch) ||
                currentValueOf(LocalMotion) != Motion.Normal
        )
            return action()
        pending = action
        drawUnder(false)
        launch {
            animate(
                scale,
                factor - AnPress.NORMAL_SHRINK,
                animationSpec = ease(AnPress.NORMAL_DOWN),
            ) { value, _ ->
                scale = value
            }
            animate(scale, factor, animationSpec = ease(AnPress.NORMAL_UP)) { value, _ ->
                scale = value
            }
            pending?.also { pending = null }?.invoke()
        }
    }

    /**
     * A key during the press: the action runs at once, and the key does nothing else, nor its
     * release.
     */
    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown || pending == null) return false
        finishPress()
        currentValueOf(LocalKeys).swallowRelease(event.key)
        return true
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false

    /** Cuts a press still playing and runs its action at once. */
    private fun finishPress() {
        val action = pending ?: return
        pending = null
        settle()
        action()
    }

    /** The size of the current focus state, at once. */
    fun settle() {
        job?.cancel()
        scale = target()
        drawUnder(false)
        if (isAttached) invalidateLayer()
    }

    private fun drawUnder(value: Boolean) {
        if (under == value) return
        under = value
        restack()
        if (isAttached) invalidatePlacement()
    }

    private fun target() = if (focused) factor else 1f

    private fun launch(block: suspend CoroutineScope.() -> Unit) {
        job?.cancel()
        job = coroutineScope.launch(block = block)
    }
}

/**
 * The drawing order that a focusable element inside a box of its own asks of that box: a lazy row's
 * item (see TitledRow) places its box with it, so that the focused card is drawn above, or while it
 * grows under, the cards around it.
 */
internal class Stacking {
    var z by mutableFloatStateOf(0f)
}

internal val LocalStacking = staticCompositionLocalOf<Stacking?> { null }

/** Places this element with the drawing order of [stacking]. */
internal fun Modifier.stacked(stacking: Stacking): Modifier = this then StackedElement(stacking)

private data class StackedElement(val stacking: Stacking) : ModifierNodeElement<StackedNode>() {
    override fun create() = StackedNode(stacking)

    override fun update(node: StackedNode) {
        node.stacking = stacking
    }
}

private class StackedNode(var stacking: Stacking) : Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.place(0, 0, zIndex = stacking.z)
        }
    }
}

/**
 * Whether the focus change [node] sees is a move from one element to another made by an arrow key,
 * at Normal: only that one animates. The first focus of a screen or a window, a held key and a
 * focus the app gives show at once.
 */
private fun <T> keyMove(node: T): Boolean
    where T : Modifier.Node, T : CompositionLocalConsumerModifierNode =
    node.isAttached &&
        node.currentValueOf(LocalRingTrail)?.last != null &&
        node.currentValueOf(LocalMotion) == Motion.Normal &&
        node.currentValueOf(LocalKeys).arrowMove()

/**
 * The focus ring: a gradient band [ring] wide outside the element's bounds, its glow, and a black
 * line [gap] wide just inside the element's edge. Draws outside the bounds; the layout does not
 * move. [fill]: the white pill of a top-bar tab, drawn with the ring.
 *
 * At Normal, after an arrow key, the ring glides in [AnFocus.NORMAL] from where the ring of the
 * element focused before is, in the same [FocusRingArea] (AnFocusNorm): it has this element's size
 * and corners from the start and only moves. A tab's pill glides with it from another tab and takes
 * its width (AnTabFocusNorm). At Minimal and None it shows at once.
 *
 * The ring and the element are drawn in a layer of their own: a frame of a glide draws them again,
 * not the rest of the card (its texts). The element's content cannot have a layer of its own: on
 * the TV (hardware drawing) the ring then no longer shows.
 */
fun Modifier.focusRing(
    focused: Boolean,
    shape: RoundedCornerShape,
    ring: Dp,
    gap: Dp = 3.bp,
    fill: Color = Color.Unspecified,
): Modifier = graphicsLayer() then FocusRingElement(focused, shape, ring, gap, fill)

/**
 * Gives [content] its own focus ring: the ring glides between elements of one screen or one window,
 * never from one to another. The app gives one to each screen; [Window] to each window.
 */
@Composable
fun FocusRingArea(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalRingTrail provides remember { RingTrail() }, content = content)

/** The ring focused last in a [FocusRingArea]. */
internal class RingTrail {
    var last: FocusRingNode? = null
}

internal val LocalRingTrail = staticCompositionLocalOf<RingTrail?> { null }

private data class FocusRingElement(
    val focused: Boolean,
    val shape: RoundedCornerShape,
    val ring: Dp,
    val gap: Dp,
    val fill: Color,
) : ModifierNodeElement<FocusRingNode>() {
    override fun create() = FocusRingNode(shape, ring, gap, fill).also { it.focused = focused }

    override fun update(node: FocusRingNode) = node.update(focused, shape, ring, gap, fill)
}

internal class FocusRingNode(
    private var shape: RoundedCornerShape,
    private var ring: Dp,
    private var gap: Dp,
    private var fill: Color,
) :
    Modifier.Node(),
    DrawModifierNode,
    LayoutAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    var focused = false
    private var glow: DropShadowPainter? = null
    private var parts: RingParts? = null
    private var coordinates: LayoutCoordinates? = null

    /** Where the glide started, in local coordinates; null: no glide. */
    private var from: Rect? = null
    private var fillGlides = false
    private var progress by mutableFloatStateOf(1f)
    private var job: Job? = null

    fun update(focused: Boolean, shape: RoundedCornerShape, ring: Dp, gap: Dp, fill: Color) {
        if (shape != this.shape || ring != this.ring) glow = null
        // Kept while the element has the focus only.
        if (!focused || shape != this.shape || ring != this.ring || gap != this.gap) parts = null
        val gained = focused && !this.focused
        this.focused = focused
        this.shape = shape
        this.ring = ring
        this.gap = gap
        this.fill = fill
        // A ring that goes stays where it is: the next one starts from there.
        if (gained) glide() else if (!focused) job?.cancel()
        invalidateDraw()
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    /**
     * A ring added already focused (the carousel dots' ring) is the one the next ring glides from.
     */
    override fun onAttach() {
        if (focused) glide()
    }

    private fun glide() {
        val trail = currentValueOf(LocalRingTrail) ?: return
        val previous = trail.last
        val move = keyMove(this)
        trail.last = this
        job?.cancel()
        from = null
        progress = 1f
        if (!move || previous == null || previous === this) return
        val mine = coordinates?.takeIf { it.isAttached } ?: return
        val theirs = previous.coordinates?.takeIf { previous.isAttached && it.isAttached } ?: return
        val rect = previous.drawnRect(theirs)
        from =
            Rect(
                mine.localPositionOf(theirs, rect.topLeft),
                mine.localPositionOf(theirs, rect.bottomRight),
            )
        fillGlides = fill.isSpecified && previous.fill.isSpecified
        progress = 0f
        val millis = if (fillGlides) AnTabFocus.NORMAL else currentValueOf(LocalKeys).glideMillis()
        job = coroutineScope.launch {
            animate(0f, 1f, animationSpec = ease(millis)) { value, _ -> progress = value }
        }
    }

    /** The centre of this element in [other]'s coordinates, while both are on screen. */
    fun centreIn(other: LayoutCoordinates): Offset? {
        val mine =
            coordinates?.takeIf { isAttached && it.isAttached && other.isAttached } ?: return null
        return other.localPositionOf(mine, mine.size.toSize().center)
    }

    /** The bounds the ring goes around now, in this element's coordinates. */
    private fun drawnRect(coordinates: LayoutCoordinates): Rect {
        val bounds = Rect(Offset.Zero, coordinates.size.toSize())
        val start = from ?: return bounds
        return if (fillGlides) lerp(start, bounds, progress)
        else bounds.translate(lerp(start.center - bounds.center, Offset.Zero, progress))
    }

    override fun ContentDrawScope.draw() {
        if (!focused) return drawContent()
        val start = from
        if (start == null || progress >= 1f) {
            drawRing(size)
            if (fill.isSpecified) drawPill(size)
        } else if (fillGlides) {
            // The pill takes the new tab's place and width (AnTabFocusNorm): drawn at its size,
            // never stretched.
            val rect = lerp(start, Rect(Offset.Zero, size), progress)
            translate(rect.left, rect.top) {
                drawRing(rect.size)
                drawPill(rect.size)
            }
        } else {
            // Ring and glow keep this element's size and only move. They do not cover the element.
            val shift = lerp(start.center - size.center, Offset.Zero, progress)
            if (fill.isSpecified) drawPill(size)
            translate(shift.x, shift.y) {
                clipPath(parts(size).inside, ClipOp.Difference) { drawRing(size) }
            }
        }
        drawContent()
        if (fill.isUnspecified) drawGap(size)
    }

    private fun DrawScope.drawRing(size: Size) {
        val painter =
            glow
                ?: currentValueOf(LocalGraphicsContext)
                    .shadowContext
                    .createDropShadowPainter(
                        shape,
                        Shadow(radius = GLOW_BLUR, color = Colors.Glow, spread = ring),
                    )
                    .also { glow = it }
        with(painter) { draw(size) }
        val parts = parts(size)
        drawPath(parts.band, parts.gradient)
    }

    /**
     * What the ring is drawn with around an element of [size], built once: a glide draws them at
     * each frame.
     */
    private fun DrawScope.parts(size: Size): RingParts {
        parts
            ?.takeIf { it.size == size && it.density == density && it.direction == layoutDirection }
            ?.let {
                return it
            }
        val r = ring.toPx()
        val corner = shape.topStart.toPx(size, this) + r
        val outline = shape.createOutline(size, layoutDirection, this)
        return RingParts(
                size,
                density,
                layoutDirection,
                band =
                    Path().apply {
                        addRoundRect(
                            RoundRect(
                                -r,
                                -r,
                                size.width + r,
                                size.height + r,
                                CornerRadius(corner),
                            ),
                        )
                    },
                gradient = ringBrush(Offset(-r, -r), size.width + 2 * r, size.height + 2 * r),
                outline = outline,
                inside = Path().apply { addOutline(outline) },
                gap = Stroke(ceil(gap.toPx())),
            )
            .also { parts = it }
    }

    /** The pill and its black gap, drawn as Modifier.background and Modifier.border draw them. */
    private fun DrawScope.drawPill(size: Size) {
        drawOutline(parts(size).outline, fill)
        drawGap(size)
    }

    /** The black line between the ring and the element, drawn as Modifier.border draws it. */
    private fun DrawScope.drawGap(size: Size) {
        val line = parts(size).gap
        val half = line.width / 2
        drawRoundRect(
            Colors.Background,
            topLeft = Offset(half, half),
            size = Size(size.width - line.width, size.height - line.width),
            cornerRadius = CornerRadius(shape.topStart.toPx(size, this) - half),
            style = line,
        )
    }
}

/**
 * The parts of a focus ring for an element of [size] at [density], laid out in [direction]: the
 * gradient [band], the element's [outline] and its [inside] (what a gliding ring does not cover),
 * and the line of the [gap].
 */
private class RingParts(
    val size: Size,
    val density: Float,
    val direction: LayoutDirection,
    val band: Path,
    val gradient: Brush,
    val outline: Outline,
    val inside: Path,
    val gap: Stroke,
)

/**
 * For an element that shows its focus without the ring (the player's progress bar): the next ring
 * shows at once, as from no ring, and does not glide from the ring focused before this element.
 */
@Composable
fun Modifier.withoutRing(): Modifier {
    val trail = LocalRingTrail.current
    return onFocusChanged { if (it.isFocused) trail?.last = null }
}

/**
 * Enlarges this element by [factor] while [focused], with the timing of [focusClick]: for a part of
 * an element whose focus is on a parent (the circle of a sign-in tile).
 */
@Composable
fun Modifier.enlarge(focused: Boolean, factor: Float): Modifier {
    val move = LocalRingTrail.current?.last != null
    val scale by
        animateFloatAsState(
            if (focused) factor else 1f,
            LocalMotion.current.spec(
                if (move && LocalKeys.current.arrowMove()) ease(AnFocus.NORMAL) else null,
            ),
        )
    return zIndex(if (focused) 1f else 0f).graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Selected, not focused: a 2 px outline, 2 dp on a phone or a tablet. */
@Composable
fun Modifier.selectedOutline(selected: Boolean, shape: RoundedCornerShape): Modifier =
    if (selected) border(if (LocalTouch.current) 3.bp else 2.bp, Colors.Selected, shape) else this

/**
 * Makes room for an element that [focusClick] enlarges by [factor] from its start edge: the next
 * elements of the row move at once, as the "Continue watching" cards do on Home. Their slide is
 * drawn by each of them (see ContinueCard).
 */
fun Modifier.widenWhenFocused(focused: Boolean, factor: Float): Modifier =
    this then WidenElement(focused, factor)

private data class WidenElement(val focused: Boolean, val factor: Float) :
    ModifierNodeElement<WidenNode>() {
    override fun create() = WidenNode(focused, factor)

    override fun update(node: WidenNode) {
        node.focused = focused
        node.factor = factor
    }
}

private class WidenNode(var focused: Boolean, var factor: Float) :
    Modifier.Node(), LayoutModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(
            if (focused) widened(placeable.width, factor) else placeable.width,
            placeable.height,
        ) {
            placeable.place(0, 0)
        }
    }
}

/** Width of an element of [width] px widened by [factor]. */
internal fun widened(width: Int, factor: Float) = (width * factor).roundToInt()

/** 35 % opacity when the element cannot be used. */
fun Modifier.unavailable(unavailable: Boolean): Modifier =
    if (unavailable) alpha(UNAVAILABLE_ALPHA) else this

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
 * moves it with its own rule (rows by one card when the focus would leave the screen,
 * [RowScroller]; the library grid by whole rows; the Search results row by row; the player's
 * lists).
 */
val NoScrollToFocus: BringIntoViewSpec =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
    }
