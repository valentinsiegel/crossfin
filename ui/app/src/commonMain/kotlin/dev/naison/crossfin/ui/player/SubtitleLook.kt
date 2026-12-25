package dev.naison.crossfin.ui.player

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.naison.crossfin.core.SubtitleBackground
import dev.naison.crossfin.core.SubtitleColour
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.core.SubtitleSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp

/*
 * The subtitle look of Settings › Subtitles, in board px, for the player's text subtitles and the preview in Settings
 * (boards SubSizes, SubColours, SubBackgrounds, SetSubsPos).
 */

/** Text size in board px (SubSizes). */
internal fun subtitleTextSize(size: SubtitleSize): Int =
    when (size) {
        SubtitleSize.Small -> 32
        SubtitleSize.Medium -> 40
        SubtitleSize.Large -> 50
        SubtitleSize.ExtraLarge -> 62
    }

/** The colours of SubColours. */
internal fun subtitleColour(colour: SubtitleColour): Color =
    when (colour) {
        SubtitleColour.White -> Color.White
        SubtitleColour.LightGrey -> Colors.SubtitleLightGrey
        SubtitleColour.Yellow -> Colors.SubtitleYellow
        SubtitleColour.Green -> Colors.SubtitleGreen
        SubtitleColour.Cyan -> Colors.SubtitleCyan
        SubtitleColour.Pink -> Colors.SubtitlePink
    }

/** The box behind the text (SubBackgrounds): None is no box. */
internal fun subtitleBackground(background: SubtitleBackground): Color =
    when (background) {
        SubtitleBackground.None -> Color.Transparent
        SubtitleBackground.Light -> Colors.SubtitleBoxLight
        SubtitleBackground.Dark -> Color.Black
    }

/**
 * Board px from the bottom of the screen to the end of the last line, controls hidden (SetSubsPos,
 * SetSubsPosMid, SetSubsPosHigh).
 */
internal fun subtitleBottom(position: SubtitlePosition): Int =
    when (position) {
        SubtitlePosition.Low -> 92
        SubtitlePosition.Middle -> 184
        SubtitlePosition.High -> 276
    }

/**
 * A subtitle, [textSize] board px high whatever the system's font size. With no background: a black
 * outline outside the letters and the CSS shadow 0 2px 6px rgba(0,0,0,0.9), 0 0 2px #000000. With
 * one: a square box behind all the lines, as wide as the longest. The box goes past the text's
 * place at the top and the bottom, so the text does not move with it.
 */
@Composable
internal fun SubtitleText(
    text: String,
    textSize: Float,
    colour: SubtitleColour,
    background: SubtitleBackground,
    modifier: Modifier = Modifier,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val size = (textSize / 2).dp
    val fontSize = with(LocalDensity.current) { size.toSp() }
    BasicText(
        text,
        modifier.padding(horizontal = size * BOX_PADDING_X).drawBehind {
            val drawn = layout ?: return@drawBehind
            if (background == SubtitleBackground.None) outline(drawn, size.toPx())
            else box(drawn, size.toPx(), subtitleBackground(background))
        },
        style =
            Type.SettingName.copy(
                color = subtitleColour(colour),
                fontSize = fontSize,
                lineHeight = fontSize * SUBTITLE_LINE_HEIGHT,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
        onTextLayout = { layout = it },
    )
}

private fun DrawScope.outline(text: TextLayoutResult, size: Float) {
    // Half of the stroke is inside the letters, under the text.
    val stroke = Stroke(size * OUTLINE * 2, join = StrokeJoin.Round)
    drawText(
        text,
        Color.Black,
        shadow = Shadow(Colors.SubtitleOutlineShadow, Offset(0f, 2.bp.toPx()), blurRadius(6)),
        drawStyle = stroke,
    )
    drawText(
        text,
        Color.Black,
        shadow = Shadow(Color.Black, Offset.Zero, blurRadius(2)),
        drawStyle = stroke,
    )
}

/**
 * The radius that gives the CSS blur of [blur] board px: CSS's sigma is half of it, Android's is
 * 0.57735 × radius + 0.5.
 */
private fun DrawScope.blurRadius(blur: Int) =
    ((blur.bp.toPx() / 2 - 0.5f) / 0.57735f).coerceAtLeast(0.1f)

private fun DrawScope.box(text: TextLayoutResult, size: Float, colour: Color) {
    val left = (0 until text.lineCount).minOf(text::getLineLeft) - size * BOX_PADDING_X
    val right = (0 until text.lineCount).maxOf(text::getLineRight) + size * BOX_PADDING_X
    val padding = size * BOX_PADDING_Y
    drawRect(colour, Offset(left, -padding), Size(right - left, text.size.height + 2 * padding))
}

internal const val SUBTITLE_LINE_HEIGHT = 1.3f

/** In shares of the text size. */
private const val OUTLINE = 0.05f
private const val BOX_PADDING_X = 0.5f
private const val BOX_PADDING_Y = 0.15f
