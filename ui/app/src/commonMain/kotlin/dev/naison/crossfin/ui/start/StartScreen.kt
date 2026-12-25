package dev.naison.crossfin.ui.start

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import dev.naison.crossfin.ui.design.RingColors
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.animationDelay
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.app_name
import kotlin.coroutines.coroutineContext
import org.jetbrains.compose.resources.stringResource

/**
 * Start screen (boards StartScreen, StartAnim): the icon and the name, centred. Plays the start
 * animation once, then the squiggle every 3 s; when the TV's animations are turned off, the still
 * screen. The app moves on whenever it is ready, wherever the animation is.
 */
@Composable
internal fun StartScreen(modifier: Modifier = Modifier) {
    val millis = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        // Android: the TV's "Animator duration scale". 0 = animations turned off.
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale == 0f) {
            millis.longValue = STILL
            return@LaunchedEffect
        }
        val start = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { ((it - start) / scale).toLong() }
            millis.longValue = now
            // Nothing moves between two squiggles: no frame until the next one.
            val rest = Frame.restAt(now)
            if (rest > 0) animationDelay(rest)
        }
    }
    StartLogo(millis::longValue, modifier)
}

/**
 * The start screen [millis] after the animation started; [STILL] for the still screen. [millis] is
 * read when drawing: a new value draws the logo again without composing it again.
 */
@Composable
internal fun StartLogo(millis: () -> Long, modifier: Modifier = Modifier) {
    val fin = remember { Path() }
    val line = remember { Path().apply { addRoundRect(RoundRect(LINE, CornerRadius(3.5f))) } }
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(200.bp)) {
            val frame = Frame.at(millis())
            scale(size.width / VIEW_BOX, pivot = Offset.Zero) {
                // The fin shows only above the water line.
                clipRect(-20f, -20f, 120f, 80.5f) {
                    translate(top = frame.finDrop) {
                        fin.fin(frame.k)
                        val brush = boxGradient(fin.getBounds())
                        drawPath(fin, brush)
                        drawPath(fin, brush, style = Stroke(width = 7f, join = StrokeJoin.Round))
                    }
                }
                scale(frame.lineScale, 1f, pivot = Offset(50f, 87.5f)) {
                    drawPath(line, LINE_BRUSH)
                }
            }
        }
        BasicText(
            stringResource(Res.string.app_name),
            Modifier.padding(top = 28.bp).graphicsLayer {
                val frame = Frame.at(millis())
                alpha = frame.nameAlpha
                translationY = frame.nameDrop * 1.bp.toPx()
            },
            style = Type.StartName,
            maxLines = 1,
        )
    }
}

/** Value of [millis] for the still screen. */
internal const val STILL = Long.MAX_VALUE

/** Positions at one moment of board StartAnim. */
private class Frame(
    val lineScale: Float,
    val finDrop: Float,
    val nameAlpha: Float,
    val nameDrop: Float,
    val k: Float,
) {
    companion object {
        private val Still =
            Frame(lineScale = 1f, finDrop = 0f, nameAlpha = 1f, nameDrop = 0f, k = 0f)

        fun at(t: Long): Frame {
            if (t == STILL) return Still
            val line = EMERGE.at(t, 0, 250)
            val fin = EMERGE.at(t, 150, 600)
            val name = EaseOut.at(t, 500, 800)
            return Frame(line, 72f * (1 - fin), name, 8f * (1 - name), squiggle(t))
        }

        /** The time from [t] to the next squiggle, when nothing moves until then; else 0. */
        fun restAt(t: Long): Int {
            val s = (t - SQUIGGLE_START) % SQUIGGLE_EVERY
            return if (t < SQUIGGLE_START || s < SQUIGGLE_TIMES.last()) 0
            else (SQUIGGLE_EVERY - s).toInt()
        }

        /** k of the fin path: plays from 0.7 s, then every 3 s. */
        private fun squiggle(t: Long): Float {
            if (t < SQUIGGLE_START) return 0f
            val s = (t - SQUIGGLE_START) % SQUIGGLE_EVERY
            val i = SQUIGGLE_TIMES.indexOfLast { it <= s }
            if (i == SQUIGGLE_TIMES.lastIndex) return 0f
            val p = EaseInOut.at(s, SQUIGGLE_TIMES[i], SQUIGGLE_TIMES[i + 1])
            return SQUIGGLE_K[i] + (SQUIGGLE_K[i + 1] - SQUIGGLE_K[i]) * p
        }
    }
}

/** Eased progress of a step from [from] to [to] milliseconds. */
private fun Easing.at(t: Long, from: Long, to: Long): Float =
    transform(((t - from).toFloat() / (to - from)).coerceIn(0f, 1f))

/** Board StartAnim: M15 74 C 33−3k 56, 45−5k 30, 69+5k 13 C 66+3k 37, 71−4k 57, 86 74 Z. */
private fun Path.fin(k: Float) {
    rewind()
    moveTo(15f, 74f)
    cubicTo(33 - 3 * k, 56f, 45 - 5 * k, 30f, 69 + 5 * k, 13f)
    cubicTo(66 + 3 * k, 37f, 71 - 4 * k, 57f, 86f, 74f)
    close()
}

/**
 * SVG linearGradient x1=0 y1=0 x2=1 y2=1 over the shape's box: the colour is constant along the
 * box's other diagonal.
 */
private fun boxGradient(box: Rect): Brush {
    val w = box.width
    val h = box.height
    val s = 2f / (1f / (w * w) + 1f / (h * h))
    return Brush.linearGradient(
        RingColors,
        start = box.topLeft,
        end = Offset(box.left + s / w, box.top + s / h),
    )
}

/** The icon is drawn in a square of 100 units. */
private const val VIEW_BOX = 100f
private val LINE = Rect(9f, 84f, 91f, 91f)
private val LINE_BRUSH = boxGradient(LINE)

/** cubic-bezier(0.2, 0.8, 0.2, 1): the line and the fin. */
private val EMERGE = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
private const val SQUIGGLE_START = 700L
private const val SQUIGGLE_EVERY = 3_000L
private val SQUIGGLE_TIMES = longArrayOf(0, 135, 340, 540, 720, 900)
private val SQUIGGLE_K = floatArrayOf(0f, 1f, -0.75f, 0.45f, -0.2f, 0f)
