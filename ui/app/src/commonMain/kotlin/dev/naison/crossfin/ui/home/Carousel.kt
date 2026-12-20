package dev.naison.crossfin.ui.home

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
import dev.naison.crossfin.ui.design.ease
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** A picture or the texts of one slide on screen, as they are drawn now. [rise] and [metaRise] in board px. */
@Stable
internal class HeroLayer(slide: Slide) {
    var slide by mutableStateOf(slide)
    var alpha by mutableFloatStateOf(1f)
    var metaAlpha by mutableFloatStateOf(1f)
    var rise by mutableFloatStateOf(0f)
    var metaRise by mutableFloatStateOf(0f)
    var zoom by mutableFloatStateOf(1f)
    var job: Job? = null
}

/**
 * The carousel's pictures and texts while the slide changes (AnHeroMin, AnHeroNorm): two pictures
 * and two sets of texts at most. Minimal: the new picture and texts crossfade with the old ones in
 * [AnHero.MINIMAL]. Normal: the old texts fade out in [AnHero.NORMAL_TEXT_OUT]; the new picture fades
 * in over the old one in [AnHero.NORMAL_PICTURE] and grows to [AnHero.NORMAL_ZOOM] until the end of
 * its slide; the new title, then facts and summary fade in and rise. A change during another starts
 * from what is drawn: the picture fading in becomes the one under, the texts on screen fade out.
 * The first slide shows at once. Everything stops with [scope].
 */
@Stable
internal class HeroMotion(first: Slide, private val scope: CoroutineScope, motion: Motion) {
    val pictures = mutableStateListOf(HeroLayer(first).also { zoom(it, motion) })
    val texts = mutableStateListOf(HeroLayer(first))
    private var pictureJob: Job? = null
    private var textJob: Job? = null

    /** [slide] is the slide shown now. */
    fun show(slide: Slide, motion: Motion) {
        val current = texts.last()
        if (slide.id == current.slide.id) {
            // The same slide with new facts (the number of seasons, a reload): no change to animate.
            current.slide = slide
            pictures.last().slide = slide
            return
        }
        pictureJob?.cancel()
        textJob?.cancel()
        if (motion == Motion.None) {
            pictures.forEach { it.job?.cancel() }
            pictures.clear()
            pictures += HeroLayer(slide)
            texts.clear()
            texts += HeroLayer(slide)
            return
        }
        val normal = motion == Motion.Normal
        // Pictures: the one fading in becomes the one under.
        while (pictures.size > 1) pictures.removeAt(0).job?.cancel()
        pictures.last().alpha = 1f
        val picture = HeroLayer(slide).apply { alpha = 0f }
        pictures += picture
        if (normal) zoom(picture, motion)
        pictureJob = scope.launch {
            animate(0f, 1f, animationSpec = ease(if (normal) AnHero.NORMAL_PICTURE else AnHero.MINIMAL)) { value, _ -> picture.alpha = value }
            while (pictures.size > 1) pictures.removeAt(0).job?.cancel()
        }
        // Texts: those on screen fade out from where they are.
        while (texts.size > 1) texts.removeAt(0)
        val out = texts.last()
        val rise = if (normal) AnHero.NORMAL_RISE.toFloat() else 0f
        val incoming = HeroLayer(slide).apply {
            alpha = 0f
            metaAlpha = 0f
            this.rise = rise
            metaRise = rise
        }
        texts += incoming
        textJob = scope.launch {
            coroutineScope {
                val outMillis = if (normal) AnHero.NORMAL_TEXT_OUT else AnHero.MINIMAL
                launch { animate(out.alpha, 0f, animationSpec = ease(outMillis)) { value, _ -> out.alpha = value } }
                launch { animate(out.metaAlpha, 0f, animationSpec = ease(outMillis)) { value, _ -> out.metaAlpha = value } }
                val title = if (normal) ease<Float>(AnHero.NORMAL_TITLE, AnHero.NORMAL_TITLE_DELAY) else ease(AnHero.MINIMAL)
                val meta = if (normal) ease<Float>(AnHero.NORMAL_META, AnHero.NORMAL_META_DELAY) else ease(AnHero.MINIMAL)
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
            texts.remove(out)
        }
    }

    /** At Normal the picture grows, linearly, from its change to the end of its slide's crossfade. */
    private fun zoom(layer: HeroLayer, motion: Motion) {
        if (motion != Motion.Normal) return
        val millis = SLIDE_TIME.inWholeMilliseconds.toInt() + AnHero.NORMAL_PICTURE
        layer.job = scope.launch {
            animate(1f, AnHero.NORMAL_ZOOM, animationSpec = tween(millis, easing = LinearEasing)) { value, _ -> layer.zoom = value }
        }
    }
}
