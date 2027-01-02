package dev.naison.crossfin.ui.home

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.naison.crossfin.ui.design.AnHero
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.RealTime
import dev.naison.crossfin.ui.design.ease
import kotlin.math.abs
import kotlin.math.sign
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * A picture or the texts of one slide on screen, as they are drawn now. [rise] and [metaRise] in
 * board px.
 */
@Stable
internal class CarouselLayer(slide: Slide) {
    var slide by mutableStateOf(slide)
    var alpha by mutableFloatStateOf(1f)
    var metaAlpha by mutableFloatStateOf(1f)
    var rise by mutableFloatStateOf(0f)
    var metaRise by mutableFloatStateOf(0f)
    var zoom by mutableFloatStateOf(1f)
    private var zoomJob: Job? = null

    /** [job] makes [zoom] grow from now on: the job that did stops. */
    fun zoomWith(job: Job?) {
        zoomJob?.cancel()
        zoomJob = job
    }
}

/** The slide beside the one shown, which a finger brings in: its picture and its texts. */
internal class CarouselNeighbour(val image: CarouselLayer, val texts: CarouselLayer)

/**
 * The carousel's pictures and texts while the slide changes (AnHeroMin, AnHeroNorm): two pictures
 * and two sets of texts at most. Minimal: the new picture and texts crossfade with the old ones in
 * [AnHero.MINIMAL]. Normal: the old texts fade out in [AnHero.NORMAL_TEXT_OUT]; the new picture
 * fades in over the old one in [AnHero.NORMAL_IMAGE]; the new title, then facts and summary fade in
 * and rise. While the carousel moves, the picture grows to [AnHero.NORMAL_ZOOM] ([zoom]). A change
 * during a crossfade keeps, of the two pictures, the one that shows more and drops the other (a
 * third full-screen layer would be needed to keep both), and the texts that show more fade out from
 * where they are. The first slide shows at once. Everything stops with [scope].
 */
@Stable
internal class CarouselMotion(first: Slide, private val scope: CoroutineScope) {
    val images = mutableStateListOf(CarouselLayer(first))
    val texts = mutableStateListOf(CarouselLayer(first))

    private var changes = 0

    /** The slide last given to [show]: behind the one on screen for a moment after [land]. */
    private var asked = first.id

    private var neighbour: CarouselNeighbour? = null

    private var motion = Motion.None

    /**
     * [slide] is the slide shown now. Written in composition, as rememberUpdatedState does: the new
     * layers are composed, unseen, in the frame of the change; [play] animates them. Returns the
     * number of slide changes so far: each one is to restart [play].
     */
    fun show(slide: Slide, motion: Motion): Int {
        val current = texts.last()
        if (slide.id == current.slide.id) {
            // The same slide with new facts (the number of seasons, a reload), or the one a finger
            // brought: no change to animate.
            asked = slide.id
            current.slide = slide
            images.last().slide = slide
            return changes
        }
        // A finger has just brought another slide: the state follows.
        if (slide.id == asked) return changes
        asked = slide.id
        changes++
        this.motion = motion
        if (motion == Motion.None) {
            images.forEach { it.zoomWith(null) }
            images.clear()
            images += CarouselLayer(slide)
            texts.clear()
            texts += CarouselLayer(slide)
            return changes
        }
        if (images.size > 1) {
            // Past half-way the picture coming in stays, at full opacity; before, it goes.
            val incoming = images.last()
            val dropped = if (incoming.alpha >= 0.5f) images.first() else incoming
            images.remove(dropped)
            dropped.zoomWith(null)
            images.last().alpha = 1f
        }
        images += CarouselLayer(slide).apply { alpha = 0f }
        if (texts.size > 1) {
            val kept = texts.maxBy { maxOf(it.alpha, it.metaAlpha) }
            texts.retainAll { it === kept }
        }
        val rise = if (motion == Motion.Normal) AnHero.NORMAL_RISE.toFloat() else 0f
        texts +=
            CarouselLayer(slide).apply {
                alpha = 0f
                metaAlpha = 0f
                this.rise = rise
                metaRise = rise
            }
        return changes
    }

    /** [slide] beside the slide shown; the same layers as long as it is the same slide. */
    fun neighbour(slide: Slide): CarouselNeighbour =
        neighbour?.takeIf { it.image.slide == slide }
            ?: CarouselNeighbour(CarouselLayer(slide), CarouselLayer(slide)).also { neighbour = it }

    /**
     * A finger brought [slide]: its layers, already drawn, are now those of the slide shown, and
     * the slide that leaves is its neighbour until [settled].
     */
    fun land(slide: Slide) {
        val landed = neighbour(slide)
        neighbour = CarouselNeighbour(images.last(), texts.last())
        images.forEach { it.zoomWith(null) }
        images.clear()
        images += landed.image
        texts.clear()
        texts += landed.texts
    }

    /** The slide shown is in its place: the next neighbour starts anew. */
    fun settled() {
        neighbour = null
    }

    /**
     * Plays the last change: the new picture fades in over the other, the texts on screen fade out
     * and the new ones in.
     */
    suspend fun play() {
        if (motion == Motion.None) return
        val normal = motion == Motion.Normal
        coroutineScope {
            val image = images.last()
            launch {
                animate(
                    image.alpha,
                    1f,
                    animationSpec = ease(if (normal) AnHero.NORMAL_IMAGE else AnHero.MINIMAL),
                ) { value, _ ->
                    image.alpha = value
                }
                while (images.size > 1) images.removeAt(0).zoomWith(null)
            }
            if (texts.size < 2) return@coroutineScope
            val out = texts.first()
            val incoming = texts.last()
            val rise = incoming.rise
            val outMillis = if (normal) AnHero.NORMAL_TEXT_OUT else AnHero.MINIMAL
            launch {
                animate(out.alpha, 0f, animationSpec = ease(outMillis)) { value, _ ->
                    out.alpha = value
                }
            }
            launch {
                animate(out.metaAlpha, 0f, animationSpec = ease(outMillis)) { value, _ ->
                    out.metaAlpha = value
                }
            }
            val title =
                if (normal) ease<Float>(AnHero.NORMAL_TITLE, AnHero.NORMAL_TITLE_DELAY)
                else ease(AnHero.MINIMAL)
            val meta =
                if (normal) ease<Float>(AnHero.NORMAL_META, AnHero.NORMAL_META_DELAY)
                else ease(AnHero.MINIMAL)
            launch {
                animate(0f, 1f, animationSpec = title) { value, _ ->
                    incoming.alpha = value
                    incoming.rise = rise * (1 - value)
                }
            }
            launch {
                animate(0f, 1f, animationSpec = meta) { value, _ ->
                    incoming.metaAlpha = value
                    incoming.metaRise = rise * (1 - value)
                }
            }
        }
        while (texts.size > 1) texts.removeAt(0)
    }

    /**
     * At Normal the picture of the slide shown grows linearly from 1, at its change, to
     * [AnHero.NORMAL_ZOOM] at the end of the next slide's crossfade. It grows while the carousel
     * [moving]: paused, it stays where it is. [shown]: the time its slide has shown, on the clock
     * of the slide's timer (real time, whatever the TV's animation scale). The picture going away
     * keeps growing until it has gone.
     */
    fun zoom(motion: Motion, moving: Boolean, shown: Duration) {
        val layer = images.last()
        layer.zoomWith(null)
        if (motion != Motion.Normal || !moving) return
        val span = SLIDE_TIME + AnHero.NORMAL_IMAGE.milliseconds
        val from = 1f + (AnHero.NORMAL_ZOOM - 1f) * (shown / span).toFloat().coerceIn(0f, 1f)
        val millis = (span - shown).inWholeMilliseconds.toInt().coerceAtLeast(0)
        layer.zoomWith(
            scope.launch(RealTime) {
                animate(
                    from,
                    AnHero.NORMAL_ZOOM,
                    animationSpec = tween(millis, easing = LinearEasing),
                ) { value, _ ->
                    layer.zoom = value
                }
            },
        )
    }
}

/**
 * A finger on the carousel: the slide follows it and the next or the previous one comes in beside
 * it. Released, the carousel goes on to that slide past half of the width or when it is flung, else
 * it comes back. [onHold]: the finger holds the carousel, until it is in place again. [onLand]: the
 * slide 1 (next) or -1 (previous) place away takes the place of the one shown, as soon as the
 * finger leaves: the dots and the buttons do not wait for the movement to end.
 */
@Stable
internal class CarouselDrag(
    private val scope: CoroutineScope,
    private val onHold: (Boolean) -> Unit,
    private val onLand: (Int) -> Unit,
) {
    /** Where the slide shown is, in carousel widths: -1 is out at the left, 1 at the right. */
    var offset by mutableFloatStateOf(0f)
        private set

    private var settling: Job? = null

    /** A finger takes the carousel, where it is. */
    fun start() {
        settling?.cancel()
        onHold(true)
    }

    fun move(widths: Float) {
        offset = (offset + widths).coerceIn(-1f, 1f)
    }

    /** The finger leaves. [fling]: the way it was flung (-1 left, 1 right), 0 when it was not. */
    fun release(fling: Float, spec: FiniteAnimationSpec<Float>) {
        val side = sign(offset)
        val lands = if (fling != 0f) fling == side else abs(offset) > 0.5f
        if (lands) {
            offset -= side
            onLand(-side.toInt())
        }
        settling = scope.launch {
            animate(offset, 0f, animationSpec = spec) { value, _ -> offset = value }
            onHold(false)
        }
    }
}
