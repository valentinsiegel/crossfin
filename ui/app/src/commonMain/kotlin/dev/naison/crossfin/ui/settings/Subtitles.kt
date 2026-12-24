package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.naison.crossfin.core.SoundOutput
import dev.naison.crossfin.core.SubtitleBackground
import dev.naison.crossfin.core.SubtitleColour
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.SubtitleSize
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.bsp
import dev.naison.crossfin.ui.player.SUBTITLE_LINE_HEIGHT
import dev.naison.crossfin.ui.player.SubtitleText
import dev.naison.crossfin.ui.player.languageName
import dev.naison.crossfin.ui.player.subtitleBottom
import dev.naison.crossfin.ui.player.subtitleColour
import dev.naison.crossfin.ui.player.subtitleTextSize
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings_audio
import dev.naison.crossfin.ui.resources.settings_audio_language_text
import dev.naison.crossfin.ui.resources.settings_background
import dev.naison.crossfin.ui.resources.settings_background_dark
import dev.naison.crossfin.ui.resources.settings_background_light
import dev.naison.crossfin.ui.resources.settings_background_none
import dev.naison.crossfin.ui.resources.settings_background_text
import dev.naison.crossfin.ui.resources.settings_colour_cyan
import dev.naison.crossfin.ui.resources.settings_colour_green
import dev.naison.crossfin.ui.resources.settings_colour_light_grey
import dev.naison.crossfin.ui.resources.settings_colour_pink
import dev.naison.crossfin.ui.resources.settings_colour_white
import dev.naison.crossfin.ui.resources.settings_colour_yellow
import dev.naison.crossfin.ui.resources.settings_language
import dev.naison.crossfin.ui.resources.settings_language_english
import dev.naison.crossfin.ui.resources.settings_language_french
import dev.naison.crossfin.ui.resources.settings_language_german
import dev.naison.crossfin.ui.resources.settings_language_italian
import dev.naison.crossfin.ui.resources.settings_language_japanese
import dev.naison.crossfin.ui.resources.settings_language_spanish
import dev.naison.crossfin.ui.resources.settings_look
import dev.naison.crossfin.ui.resources.settings_none
import dev.naison.crossfin.ui.resources.settings_original_language
import dev.naison.crossfin.ui.resources.settings_original_language_detail
import dev.naison.crossfin.ui.resources.settings_passthrough
import dev.naison.crossfin.ui.resources.settings_position
import dev.naison.crossfin.ui.resources.settings_position_high
import dev.naison.crossfin.ui.resources.settings_position_low
import dev.naison.crossfin.ui.resources.settings_position_middle
import dev.naison.crossfin.ui.resources.settings_position_text
import dev.naison.crossfin.ui.resources.settings_prefer_external
import dev.naison.crossfin.ui.resources.settings_prefer_external_text
import dev.naison.crossfin.ui.resources.settings_preferred_language
import dev.naison.crossfin.ui.resources.settings_preview_label
import dev.naison.crossfin.ui.resources.settings_preview_whole_screen
import dev.naison.crossfin.ui.resources.settings_size_extra_large
import dev.naison.crossfin.ui.resources.settings_size_large
import dev.naison.crossfin.ui.resources.settings_size_medium
import dev.naison.crossfin.ui.resources.settings_size_small
import dev.naison.crossfin.ui.resources.settings_sound
import dev.naison.crossfin.ui.resources.settings_sound_output
import dev.naison.crossfin.ui.resources.settings_sound_output_text
import dev.naison.crossfin.ui.resources.settings_stereo
import dev.naison.crossfin.ui.resources.settings_subtitle_language_text
import dev.naison.crossfin.ui.resources.settings_subtitle_language_window_text
import dev.naison.crossfin.ui.resources.settings_subtitle_sample
import dev.naison.crossfin.ui.resources.settings_subtitles
import dev.naison.crossfin.ui.resources.settings_text_colour
import dev.naison.crossfin.ui.resources.settings_text_colour_text
import dev.naison.crossfin.ui.resources.settings_text_colour_window_text
import dev.naison.crossfin.ui.resources.settings_text_size
import dev.naison.crossfin.ui.resources.settings_text_size_text
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings › Subtitles (boards SetSubs, SetSubsLook). The language settings are the server's: no
 * value until they arrive.
 */
@Composable
internal fun Subtitles(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_subtitles)) {
        val subtitles = state.subtitles
        val languages = state.languages
        SettingsSection(stringResource(Res.string.settings_language)) {
            ChoiceRow(
                Res.string.settings_preferred_language,
                Res.string.settings_subtitle_language_text,
                languages?.let { languageText(it.subtitles, Res.string.settings_none) },
                SettingWindow.SubtitleLanguage,
                "subtitle-language",
                state,
                actions,
                focus,
            )
            Switch(
                Res.string.settings_prefer_external,
                Res.string.settings_prefer_external_text,
                subtitles.preferExternal,
                "prefer-external",
                focus,
                divider = false,
            ) {
                actions.changeSubtitles { it.copy(preferExternal = !it.preferExternal) }
            }
        }
        SettingsSection(stringResource(Res.string.settings_look)) {
            PagePreview(subtitles)
            ChoiceRow(
                Res.string.settings_text_size,
                Res.string.settings_text_size_text,
                stringResource(sizeName(subtitles.size)),
                SettingWindow.TextSize,
                "text-size",
                state,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_text_colour,
                Res.string.settings_text_colour_text,
                stringResource(colourName(subtitles.colour)),
                SettingWindow.TextColour,
                "text-colour",
                state,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_background,
                Res.string.settings_background_text,
                stringResource(backgroundName(subtitles.background)),
                SettingWindow.Background,
                "background",
                state,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_position,
                Res.string.settings_position_text,
                stringResource(positionName(subtitles.position)),
                SettingWindow.Position,
                "position",
                state,
                actions,
                focus,
                divider = false,
            )
        }
    }

/** Settings › Audio (boards SetAudio). */
@Composable
internal fun Audio(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_audio)) {
        val languages = state.languages
        SettingsSection(stringResource(Res.string.settings_language)) {
            ChoiceRow(
                Res.string.settings_preferred_language,
                Res.string.settings_audio_language_text,
                languages?.let { languageText(it.audio, Res.string.settings_original_language) },
                SettingWindow.AudioLanguage,
                "audio-language",
                state,
                actions,
                focus,
                divider = false,
            )
        }
        SettingsSection(stringResource(Res.string.settings_sound)) {
            ChoiceRow(
                Res.string.settings_sound_output,
                Res.string.settings_sound_output_text,
                stringResource(soundOutputName(state.audio.soundOutput)),
                SettingWindow.SoundOutput,
                "sound-output",
                state,
                actions,
                focus,
                divider = false,
            )
        }
    }

/**
 * The windows of Settings › Subtitles and Audio (boards SetSubsLang, SetSubsSize, SetSubsColour,
 * SetSubsBg, SetSubsPos, SetAudioLang, SetAudioOut). The preview of the look windows follows the
 * focused choice.
 */
@Composable
internal fun LanguageWindow(
    window: SettingWindow,
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val subtitles = state.subtitles
    when (window) {
        SettingWindow.SubtitleLanguage -> {
            val current = state.languages?.subtitles?.let(::bibliographic)
            val codes = LANGUAGES + listOfNotNull(current?.takeIf { it !in LANGUAGES })
            Choices(
                Res.string.settings_preferred_language,
                Res.string.settings_subtitle_language_window_text,
                codes,
                current,
                actions,
                { languageText(it, Res.string.settings_none) },
            ) { code ->
                actions.changeLanguages { it.copy(subtitles = code) }
            }
        }
        SettingWindow.AudioLanguage -> {
            val current = state.languages?.audio?.let(::bibliographic)
            val codes = LANGUAGES + listOfNotNull(current?.takeIf { it !in LANGUAGES })
            Choices(
                Res.string.settings_preferred_language,
                Res.string.settings_audio_language_text,
                codes,
                current,
                actions,
                { languageText(it, Res.string.settings_original_language) },
                details = listOf(stringResource(Res.string.settings_original_language_detail)),
            ) { code ->
                actions.changeLanguages { it.copy(audio = code) }
            }
        }
        SettingWindow.TextSize ->
            Choices(
                Res.string.settings_text_size,
                Res.string.settings_text_size_text,
                SubtitleSize.entries,
                subtitles.size,
                actions,
                { stringResource(sizeName(it)) },
                preview = { focused ->
                    WindowPreview(subtitles.copy(size = SubtitleSize.entries[focused]))
                },
            ) { size ->
                actions.changeSubtitles { it.copy(size = size) }
            }
        SettingWindow.TextColour ->
            Choices(
                Res.string.settings_text_colour,
                Res.string.settings_text_colour_window_text,
                SubtitleColour.entries,
                subtitles.colour,
                actions,
                { stringResource(colourName(it)) },
                swatches = SubtitleColour.entries.map { subtitleColour(it) },
                preview = { focused ->
                    WindowPreview(subtitles.copy(colour = SubtitleColour.entries[focused]))
                },
            ) { colour ->
                actions.changeSubtitles { it.copy(colour = colour) }
            }
        SettingWindow.Background ->
            Choices(
                Res.string.settings_background,
                Res.string.settings_background_text,
                SubtitleBackground.entries,
                subtitles.background,
                actions,
                { stringResource(backgroundName(it)) },
                preview = { focused ->
                    WindowPreview(subtitles.copy(background = SubtitleBackground.entries[focused]))
                },
            ) { background ->
                actions.changeSubtitles { it.copy(background = background) }
            }
        SettingWindow.Position ->
            Choices(
                Res.string.settings_position,
                Res.string.settings_position_text,
                SubtitlePosition.entries,
                subtitles.position,
                actions,
                { stringResource(positionName(it)) },
                preview = { focused ->
                    PositionPreview(subtitles.copy(position = SubtitlePosition.entries[focused]))
                },
            ) { position ->
                actions.changeSubtitles { it.copy(position = position) }
            }
        else ->
            Choices(
                Res.string.settings_sound_output,
                Res.string.settings_sound_output_text,
                SoundOutput.entries,
                state.audio.soundOutput,
                actions,
                {
                    stringResource(soundOutputName(it))
                },
            ) { output ->
                actions.changeAudio { it.copy(soundOutput = output) }
            }
    }
}

/**
 * The strip of the page (SetSubsLook): the sample text at 75 % of its real size. The position does
 * not change it.
 */
@Composable
private fun PagePreview(look: SubtitleSettings) =
    PreviewBox(200, Res.string.settings_preview_label, Modifier.padding(bottom = 12.bp)) {
        SampleText(look, 0.75f, 18)
    }

/**
 * The preview of the size, colour and background windows (SetSubsSize): the sample text at 70 % of
 * its real size.
 */
@Composable
private fun WindowPreview(look: SubtitleSettings) =
    PreviewBox(WINDOW_PREVIEW_HEIGHT, Res.string.settings_preview_label, WINDOW_PREVIEW) {
        SampleText(look, WINDOW_TEXT_SCALE, previewBottom(SubtitlePosition.Low))
    }

/**
 * The preview of the position window: the heights of the whole screen at small scale (SetSubsPos),
 * the text as big as in the other windows (owner's rule). A pale bar, as wide as the text, is in
 * the middle of its line at the other heights.
 */
@Composable
private fun PositionPreview(look: SubtitleSettings) =
    PreviewBox(WINDOW_PREVIEW_HEIGHT, Res.string.settings_preview_whole_screen, WINDOW_PREVIEW) {
        val textSize = subtitleTextSize(look.size) * WINDOW_TEXT_SCALE
        SubtitlePosition.entries
            .filter { it != look.position }
            .forEach {
                val bottom =
                    previewBottom(it) +
                        ((textSize * SUBTITLE_LINE_HEIGHT - POSITION_BAR_HEIGHT) / 2).roundToInt()
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .padding(bottom = bottom.bp)
                        .size((textSize * 9.5f).roundToInt().bp, POSITION_BAR_HEIGHT.bp)
                        .background(POSITION_BAR, Corners.Full),
                )
            }
        SampleText(look, WINDOW_TEXT_SCALE, previewBottom(look.position))
    }

/**
 * The height of [position] in a window's preview, which is as wide as the screen at small scale.
 */
private fun previewBottom(position: SubtitlePosition) =
    (subtitleBottom(position) * WINDOW_PREVIEW_HEIGHT / 1080f).roundToInt()

/**
 * A neutral checker grid, never a picture from an item (HandSettings), [height] px high; framed in
 * a window.
 */
@Composable
private fun PreviewBox(
    height: Int,
    label: StringResource,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val frame =
        if (height == WINDOW_PREVIEW_HEIGHT) Modifier.border(2.bp, PREVIEW_FRAME, Corners.Card)
        else Modifier
    Box(
        modifier
            .fillMaxWidth()
            .height(height.bp)
            .clip(Corners.Card)
            .drawBehind { checker() }
            .then(frame),
    ) {
        content()
        BasicText(
            stringResource(label),
            Modifier.offset(x = 14.bp, y = 12.bp)
                .background(PREVIEW_LABEL, Corners.Full)
                .padding(horizontal = 12.bp, vertical = 2.bp),
            style =
                Type.SettingDescription.copy(
                    color = Colors.TextSecondary,
                    fontSize = 18.bsp,
                    lineHeight = 26.bsp,
                ),
        )
    }
}

/** The sample text in [look] at [scale] of its real size, [bottom] px above the bottom. */
@Composable
private fun BoxScope.SampleText(look: SubtitleSettings, scale: Float, bottom: Int) =
    SubtitleText(
        stringResource(Res.string.settings_subtitle_sample),
        subtitleTextSize(look.size) * scale,
        look.colour,
        look.background,
        Modifier.align(Alignment.BottomCenter).padding(bottom = bottom.bp),
    )

/** CSS repeating-conic-gradient(#6E6E6E 0% 25%, #525252 0% 50%) 0 0 / 40px 40px: 20 px squares. */
private fun DrawScope.checker() {
    val cell = 20.bp.toPx()
    var y = 0
    while (y * cell < size.height) {
        var x = 0
        while (x * cell < size.width) {
            drawRect(
                if ((x + y) % 2 == 1) CHECKER_LIGHT else CHECKER_DARK,
                Offset(x * cell, y * cell),
                Size(cell, cell),
            )
            x++
        }
        y++
    }
}

/** The language of [code] (ISO 639-2); [none] for no preference. */
@Composable
private fun languageText(code: String?, none: StringResource): String =
    when (code?.let(::bibliographic)) {
        null -> stringResource(none)
        "eng" -> stringResource(Res.string.settings_language_english)
        "fre" -> stringResource(Res.string.settings_language_french)
        "ger" -> stringResource(Res.string.settings_language_german)
        "ita" -> stringResource(Res.string.settings_language_italian)
        "jpn" -> stringResource(Res.string.settings_language_japanese)
        "spa" -> stringResource(Res.string.settings_language_spanish)
        else -> languageName(code) ?: code
    }

/**
 * The code Jellyfin's language list gives (ISO 639-2/B) for the other code of French and German
 * (ISO 639-2/T).
 */
internal fun bibliographic(code: String) =
    when (code.lowercase()) {
        "fra" -> "fre"
        "deu" -> "ger"
        else -> code.lowercase()
    }

/** The languages of SetSubsLang and SetAudioLang, after None or Original language. */
private val LANGUAGES = listOf(null, "eng", "fre", "ger", "ita", "jpn", "spa")

private fun sizeName(size: SubtitleSize): StringResource =
    when (size) {
        SubtitleSize.Small -> Res.string.settings_size_small
        SubtitleSize.Medium -> Res.string.settings_size_medium
        SubtitleSize.Large -> Res.string.settings_size_large
        SubtitleSize.ExtraLarge -> Res.string.settings_size_extra_large
    }

private fun colourName(colour: SubtitleColour): StringResource =
    when (colour) {
        SubtitleColour.White -> Res.string.settings_colour_white
        SubtitleColour.LightGrey -> Res.string.settings_colour_light_grey
        SubtitleColour.Yellow -> Res.string.settings_colour_yellow
        SubtitleColour.Green -> Res.string.settings_colour_green
        SubtitleColour.Cyan -> Res.string.settings_colour_cyan
        SubtitleColour.Pink -> Res.string.settings_colour_pink
    }

private fun backgroundName(background: SubtitleBackground): StringResource =
    when (background) {
        SubtitleBackground.None -> Res.string.settings_background_none
        SubtitleBackground.Light -> Res.string.settings_background_light
        SubtitleBackground.Dark -> Res.string.settings_background_dark
    }

private fun positionName(position: SubtitlePosition): StringResource =
    when (position) {
        SubtitlePosition.Low -> Res.string.settings_position_low
        SubtitlePosition.Middle -> Res.string.settings_position_middle
        SubtitlePosition.High -> Res.string.settings_position_high
    }

private fun soundOutputName(output: SoundOutput): StringResource =
    when (output) {
        SoundOutput.Passthrough -> Res.string.settings_passthrough
        SoundOutput.Stereo -> Res.string.settings_stereo
    }

/** 16:9 like the TV: the window leaves it 638 px of width. */
private const val WINDOW_PREVIEW_HEIGHT = 359
private const val WINDOW_TEXT_SCALE = 0.7f
private const val POSITION_BAR_HEIGHT = 9
private val WINDOW_PREVIEW = Modifier.padding(start = 4.bp, end = 4.bp, bottom = 8.bp)
private val PREVIEW_FRAME = Color(0x99FFFFFF)
private val POSITION_BAR = Color(0x4DFFFFFF)
private val PREVIEW_LABEL = Color(0x99000000)
private val CHECKER_LIGHT = Color(0xFF6E6E6E)
private val CHECKER_DARK = Color(0xFF525252)
