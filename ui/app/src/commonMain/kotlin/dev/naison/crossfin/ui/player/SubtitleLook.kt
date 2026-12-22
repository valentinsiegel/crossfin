package dev.naison.crossfin.ui.player

import androidx.compose.ui.graphics.Color
import dev.naison.crossfin.core.SubtitleBackground
import dev.naison.crossfin.core.SubtitleColour
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.core.SubtitleSize

/*
 * The subtitle look of Settings › Subtitles (SetSubsSize, SetSubsColour, SetSubsBg, SetSubsPos), in board px, for the
 * player's text subtitles. The boards draw Medium, every colour, None and Low: a choice they do not draw gives the
 * drawn default.
 */

/** Text size in board px: Medium is 40 px (PlPlaying). */
internal fun subtitleTextSize(size: SubtitleSize): Int = when (size) {
    SubtitleSize.Medium -> 40
    SubtitleSize.Small, SubtitleSize.Large, SubtitleSize.ExtraLarge -> 40
}

/** The colours of SetSubsColour. */
internal fun subtitleColour(colour: SubtitleColour): Color = when (colour) {
    SubtitleColour.White -> Color(0xFFFFFFFF)
    SubtitleColour.LightGrey -> Color(0xFFC8C8C8)
    SubtitleColour.Yellow -> Color(0xFFFFE14D)
    SubtitleColour.Green -> Color(0xFF5CE08A)
    SubtitleColour.Cyan -> Color(0xFF5CD6F0)
    SubtitleColour.Pink -> Color(0xFFFF8FC7)
}

/** The box behind the text: None is no box. */
internal fun subtitleBackground(background: SubtitleBackground): Color = when (background) {
    SubtitleBackground.None -> Color.Transparent
    SubtitleBackground.Light, SubtitleBackground.Dark -> Color.Transparent
}

/** Board px from the bottom of the screen to the end of the last line, controls hidden: Low is 92 px (PlPlaying). */
internal fun subtitleBottom(position: SubtitlePosition): Int = when (position) {
    SubtitlePosition.Low -> 92
    SubtitlePosition.Middle, SubtitlePosition.High -> 92
}
