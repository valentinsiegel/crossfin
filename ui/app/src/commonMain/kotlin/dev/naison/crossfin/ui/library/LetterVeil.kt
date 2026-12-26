package dev.naison.crossfin.ui.library

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import dev.naison.crossfin.ui.design.AnLetter
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.spec

/**
 * While a letter of the rail is chosen, the titles of the other letters are covered by a black veil
 * (AnLetterMin, AnLetterNorm, TbAnLetter).
 */
@Stable
internal class LetterVeil {
    private var letter by mutableStateOf<Char?>(null)
    private val opacity = Animatable(0f)

    /** Shows the veil for [chosen]; null: the rail is left, the veil goes. */
    suspend fun show(chosen: Char?, motion: Motion) {
        if (chosen == null) {
            opacity.animateTo(0f, motion.spec(ease(AnLetter.NORMAL_OUT)))
            letter = null
        } else {
            opacity.snapTo(0f)
            letter = chosen
            opacity.animateTo(1f, motion.spec(ease(AnLetter.NORMAL_IN)))
        }
    }

    /** How much a title of [own] is covered, from 0 to 1. */
    fun over(own: Char?): Float = if (letter == null || own == letter) 0f else opacity.value
}

/** The veil for the letter [chosen]; null while none is. */
@Composable
internal fun rememberLetterVeil(chosen: Char?): LetterVeil {
    val veil = remember { LetterVeil() }
    val motion = LocalMotion.current
    LaunchedEffect(chosen, motion) { veil.show(chosen, motion) }
    return veil
}

/** Covers a card, picture and texts, whose title starts with [letter]. */
internal fun Modifier.letterVeil(veil: LetterVeil, letter: () -> Char?): Modifier =
    drawWithContent {
        drawContent()
        val opacity = veil.over(letter())
        if (opacity > 0f)
            drawRoundRect(
                Colors.LetterVeil,
                cornerRadius = CornerRadius(14.bp.toPx()),
                alpha = opacity,
            )
    }
