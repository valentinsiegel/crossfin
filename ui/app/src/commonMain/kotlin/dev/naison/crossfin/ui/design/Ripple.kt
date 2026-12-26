package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * What a touched element shows ([AnTouch]), clipped to [shape]: a disc grows from the finger over
 * the element, stays while the finger is down and fades on release. At Minimal the layer covers the
 * element at once. [onWhite]: the element has the white fill of a main action.
 */
data class Ripple(val shape: Shape, val onWhite: Boolean = false) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        RippleNode(interactionSource, this)
}

private class RippleNode(private val source: InteractionSource, private val ripple: Ripple) :
    Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var finger by mutableStateOf(Offset.Zero)

    /** Size of the disc, from 0 to 1, where it covers the element; and its opacity. */
    private val growth = Animatable(0f, Float.VectorConverter)
    private val opacity = Animatable(0f, Float.VectorConverter)
    private var job: Job? = null
    private val path = Path()
    private var pathSize = Size.Unspecified

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> press(it.pressPosition)
                    is PressInteraction.Release,
                    is PressInteraction.Cancel -> release()
                }
            }
        }
    }

    private fun press(at: Offset) {
        job?.cancel()
        finger = at
        job = coroutineScope.launch {
            growth.snapTo(0f)
            opacity.snapTo(1f)
            growth.animateTo(1f, currentValueOf(LocalMotion).spec(ease(AnTouch.NORMAL_GROW)))
        }
    }

    /** The disc goes on growing while it fades: a short tap shows it too. */
    private fun release() {
        coroutineScope.launch {
            val fade = ease<Float>(AnTouch.FADE)
            opacity.animateTo(0f, currentValueOf(LocalMotion).spec(fade, fade))
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (opacity.value == 0f) return
        if (size != pathSize) {
            pathSize = size
            path.rewind()
            path.addOutline(ripple.shape.createOutline(size, layoutDirection, this))
        }
        val farthest =
            hypot(maxOf(finger.x, size.width - finger.x), maxOf(finger.y, size.height - finger.y))
        clipPath(path) {
            drawCircle(
                if (ripple.onWhite) Colors.TouchOnWhite else Colors.TouchOnDark,
                farthest * growth.value,
                finger,
                opacity.value,
            )
        }
    }
}

/**
 * The touches of a card, whose ripple shows on its picture only: given to [focusClick] or [tap],
 * and to [pressedImage] on the picture. Null on a TV.
 */
@Composable
fun rememberPresses(): MutableInteractionSource? =
    if (LocalTouch.current) remember { MutableInteractionSource() } else null

/** Shows the ripple of [presses] ([rememberPresses]) on this picture, which has [shape]. */
fun Modifier.pressedImage(presses: InteractionSource?, shape: Shape): Modifier =
    if (presses == null) this else indication(presses, Ripple(shape))
