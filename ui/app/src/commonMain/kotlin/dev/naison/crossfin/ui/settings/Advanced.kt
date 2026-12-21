package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.ChoiceWindow
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.MenuRow
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.Window
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings_advanced
import dev.naison.crossfin.ui.resources.settings_auto
import dev.naison.crossfin.ui.resources.settings_custom
import dev.naison.crossfin.ui.resources.settings_hdr
import dev.naison.crossfin.ui.resources.settings_hdr_choice_text
import dev.naison.crossfin.ui.resources.settings_hdr_dolby_vision
import dev.naison.crossfin.ui.resources.settings_hdr_text
import dev.naison.crossfin.ui.resources.settings_hdr_window_text
import dev.naison.crossfin.ui.resources.settings_off
import dev.naison.crossfin.ui.resources.settings_on
import dev.naison.crossfin.ui.resources.settings_video_formats
import org.jetbrains.compose.resources.stringResource

/** Settings › Advanced, with "HDR formats" only (board SetAdvMid). */
@Composable
internal fun Advanced(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) = Page(stringResource(Res.string.settings_advanced)) {
    SettingsSection(stringResource(Res.string.settings_video_formats)) {
        SettingRow(
            stringResource(Res.string.settings_hdr),
            stringResource(Res.string.settings_hdr_text),
            actions::openHdr,
            Modifier.focusMemory(focus, "hdr"),
            // The boards draw Auto only; "Custom" once a format is forced.
            value = stringResource(if (state.hdr.isEmpty()) Res.string.settings_auto else Res.string.settings_custom),
            arrow = true,
            selected = state.hdrWindow,
        )
    }
}

/**
 * The "HDR formats" window (SetAdvHdr) and, over it, the choices of one format (SetAdvHdrPick). Focus starts on
 * HDR10, and comes back to the format's line when its choices close.
 */
@Composable
internal fun HdrWindows(state: SettingsUiState, actions: SettingsActions) {
    WindowHost(state.hdrWindow) {
        val lines = remember { HdrSetting.entries.associateWith { FocusRequester() } }
        var last by remember { mutableStateOf(HdrSetting.Hdr10) }
        Window(680, covered = state.hdrPick != null) {
            BasicText(stringResource(Res.string.settings_hdr), Modifier.padding(horizontal = 20.bp), style = Type.WindowTitle)
            BasicText(
                stringResource(Res.string.settings_hdr_window_text),
                Modifier.padding(start = 20.bp, top = 8.bp, end = 20.bp, bottom = 18.bp),
                style = Type.WindowText.copy(color = Colors.TextSecondary),
            )
            HdrSetting.entries.forEach { format ->
                MenuRow(
                    hdrName(format),
                    { actions.pickHdr(format) },
                    Modifier.focusRequester(lines.getValue(format)),
                    detail = choiceText(state.hdr[format] ?: HdrChoice.Auto),
                    arrow = true,
                    enlarge = false,
                    iconSpace = false,
                    outlined = state.hdrPick == format,
                    arrowSize = 24,
                    detailStyle = Type.SettingValue,
                )
            }
        }
        LaunchedEffect(state.hdrPick) {
            val pick = state.hdrPick
            if (pick != null) {
                last = pick
            } else {
                // A frame later: the choices window has started closing and lets the focus out.
                withFrameNanos { }
                lines.getValue(last).requestFocus()
            }
        }
    }
    WindowHost(state.hdrPick) { format ->
        val current = state.hdr[format] ?: HdrChoice.Auto
        ChoiceWindow(
            hdrName(format),
            stringResource(Res.string.settings_hdr_choice_text),
            HdrChoice.entries.map { choiceText(it) },
            current.ordinal,
            { actions.chooseHdr(format, HdrChoice.entries[it]) },
            width = 560,
        )
    }
}

@Composable
private fun hdrName(format: HdrSetting): String = when (format) {
    HdrSetting.Hdr10 -> "HDR10"
    HdrSetting.Hdr10Plus -> "HDR10+"
    HdrSetting.DolbyVision5 -> stringResource(Res.string.settings_hdr_dolby_vision, 5)
    HdrSetting.DolbyVision7 -> stringResource(Res.string.settings_hdr_dolby_vision, 7)
    HdrSetting.DolbyVision8 -> stringResource(Res.string.settings_hdr_dolby_vision, 8)
}

@Composable
private fun choiceText(choice: HdrChoice): String = stringResource(
    when (choice) {
        HdrChoice.Auto -> Res.string.settings_auto
        HdrChoice.On -> Res.string.settings_on
        HdrChoice.Off -> Res.string.settings_off
    },
)
