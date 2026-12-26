package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.Passthrough
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.ChoiceWindow
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.ConfirmWindow
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.MenuRow
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.Window
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.deviceText
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings_advanced
import dev.naison.crossfin.ui.resources.settings_ass
import dev.naison.crossfin.ui.resources.settings_ass_text
import dev.naison.crossfin.ui.resources.settings_audio_formats
import dev.naison.crossfin.ui.resources.settings_auto
import dev.naison.crossfin.ui.resources.settings_burn
import dev.naison.crossfin.ui.resources.settings_burn_text
import dev.naison.crossfin.ui.resources.settings_cache_size
import dev.naison.crossfin.ui.resources.settings_cache_size_text
import dev.naison.crossfin.ui.resources.settings_cache_used
import dev.naison.crossfin.ui.resources.settings_clear
import dev.naison.crossfin.ui.resources.settings_clear_cache
import dev.naison.crossfin.ui.resources.settings_clear_cache_ask
import dev.naison.crossfin.ui.resources.settings_clear_cache_text
import dev.naison.crossfin.ui.resources.settings_clear_cache_title
import dev.naison.crossfin.ui.resources.settings_custom
import dev.naison.crossfin.ui.resources.settings_dd
import dev.naison.crossfin.ui.resources.settings_dd_text
import dev.naison.crossfin.ui.resources.settings_ddp
import dev.naison.crossfin.ui.resources.settings_ddp_text
import dev.naison.crossfin.ui.resources.settings_dts
import dev.naison.crossfin.ui.resources.settings_dts_text
import dev.naison.crossfin.ui.resources.settings_h264
import dev.naison.crossfin.ui.resources.settings_h264_text
import dev.naison.crossfin.ui.resources.settings_hdr
import dev.naison.crossfin.ui.resources.settings_hdr_choice_text
import dev.naison.crossfin.ui.resources.settings_hdr_dolby_vision
import dev.naison.crossfin.ui.resources.settings_hdr_text
import dev.naison.crossfin.ui.resources.settings_hdr_window_text
import dev.naison.crossfin.ui.resources.settings_hevc
import dev.naison.crossfin.ui.resources.settings_hevc_text
import dev.naison.crossfin.ui.resources.settings_level
import dev.naison.crossfin.ui.resources.settings_megabytes
import dev.naison.crossfin.ui.resources.settings_off
import dev.naison.crossfin.ui.resources.settings_on
import dev.naison.crossfin.ui.resources.settings_one_gigabyte
import dev.naison.crossfin.ui.resources.settings_pgs
import dev.naison.crossfin.ui.resources.settings_pgs_text
import dev.naison.crossfin.ui.resources.settings_software_decoding
import dev.naison.crossfin.ui.resources.settings_software_decoding_text
import dev.naison.crossfin.ui.resources.settings_storage
import dev.naison.crossfin.ui.resources.settings_subtitle_formats
import dev.naison.crossfin.ui.resources.settings_truehd
import dev.naison.crossfin.ui.resources.settings_truehd_text
import dev.naison.crossfin.ui.resources.settings_video_formats
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings › Advanced (boards SetAdv, SetAdvMid, SetAdvEnd). "Clear image cache" has no value until
 * the space used is known.
 */
@Composable
internal fun Advanced(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_advanced)) {
        val advanced = state.advanced
        SettingsSection(stringResource(Res.string.settings_subtitle_formats)) {
            Switch(
                Res.string.settings_ass,
                Res.string.settings_ass_text,
                advanced.assSubtitles,
                "ass",
                focus,
            ) {
                actions.changeAdvanced { it.copy(assSubtitles = !it.assSubtitles) }
            }
            Switch(
                Res.string.settings_pgs,
                Res.string.settings_pgs_text,
                advanced.pgsSubtitles,
                "pgs",
                focus,
            ) {
                actions.changeAdvanced { it.copy(pgsSubtitles = !it.pgsSubtitles) }
            }
            Switch(
                Res.string.settings_burn,
                Res.string.settings_burn_text,
                advanced.burnSubtitles,
                "burn",
                focus,
                divider = false,
            ) {
                actions.changeAdvanced { it.copy(burnSubtitles = !it.burnSubtitles) }
            }
        }
        SettingsSection(stringResource(Res.string.settings_video_formats)) {
            ChoiceRow(
                Res.string.settings_h264,
                Res.string.settings_h264_text,
                levelText(advanced.h264Level),
                SettingWindow.H264Level,
                "h264",
                state.window,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_hevc,
                Res.string.settings_hevc_text,
                levelText(advanced.hevcLevel),
                SettingWindow.HevcLevel,
                "hevc",
                state.window,
                actions,
                focus,
            )
            SettingRow(
                stringResource(Res.string.settings_hdr),
                stringResource(deviceText(Res.string.settings_hdr_text)),
                actions::openHdr,
                Modifier.focusMemory(focus, "hdr"),
                // The boards draw Auto only; "Custom" once a format is forced.
                value =
                    stringResource(
                        if (state.hdr.isEmpty()) Res.string.settings_auto
                        else Res.string.settings_custom,
                    ),
                arrow = true,
                selected = state.hdrWindow,
                divider = true,
            )
            Switch(
                Res.string.settings_software_decoding,
                Res.string.settings_software_decoding_text,
                advanced.softwareDecoding,
                "software-decoding",
                focus,
                divider = false,
            ) {
                actions.changeAdvanced { it.copy(softwareDecoding = !it.softwareDecoding) }
            }
        }
        // Passthrough is for an amplifier or a sound bar behind a TV: not on a phone or a tablet.
        if (!LocalTouch.current)
            SettingsSection(stringResource(Res.string.settings_audio_formats)) {
                Passthrough.entries.forEach { format ->
                    val (name, description) = passthroughTexts(format)
                    ChoiceRow(
                        name,
                        description,
                        choiceText(advanced.passthrough[format] ?: HdrChoice.Auto),
                        SettingWindow.PassthroughChoice(format),
                        "passthrough-${format.name}",
                        state.window,
                        actions,
                        focus,
                        divider = format != Passthrough.entries.last(),
                    )
                }
            }
        SettingsSection(stringResource(Res.string.settings_storage)) {
            ChoiceRow(
                Res.string.settings_cache_size,
                Res.string.settings_cache_size_text,
                cacheSizeText(advanced.imageCacheMegabytes),
                SettingWindow.ImageCacheSize,
                "cache-size",
                state.window,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_clear_cache,
                Res.string.settings_clear_cache_text,
                state.imageCacheUsed?.let {
                    stringResource(Res.string.settings_cache_used, megabytes(it))
                },
                SettingWindow.ClearImageCache,
                "clear-cache",
                state.window,
                actions,
                focus,
                divider = false,
            )
        }
    }

/**
 * The windows of Settings › Advanced: levels (SetAdvLevel), passthrough (SetAdvPass), image cache
 * (SetAdvCache, SetAdvClear).
 */
@Composable
internal fun AdvancedWindow(
    window: SettingWindow.Advanced,
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val advanced = state.advanced
    when (window) {
        SettingWindow.H264Level ->
            Choices(
                Res.string.settings_h264,
                Res.string.settings_h264_text,
                H264_LEVELS,
                advanced.h264Level,
                actions,
                { levelText(it) },
            ) { level ->
                actions.changeAdvanced { it.copy(h264Level = level) }
            }
        SettingWindow.HevcLevel ->
            Choices(
                Res.string.settings_hevc,
                Res.string.settings_hevc_text,
                HEVC_LEVELS,
                advanced.hevcLevel,
                actions,
                { levelText(it) },
            ) { level ->
                actions.changeAdvanced { it.copy(hevcLevel = level) }
            }
        is SettingWindow.PassthroughChoice -> {
            val (name, description) = passthroughTexts(window.format)
            Choices(
                name,
                description,
                HdrChoice.entries,
                advanced.passthrough[window.format] ?: HdrChoice.Auto,
                actions,
                { choiceText(it) },
            ) { choice ->
                actions.changeAdvanced {
                    it.copy(
                        passthrough =
                            if (choice == HdrChoice.Auto) it.passthrough - window.format
                            else it.passthrough + (window.format to choice),
                    )
                }
            }
        }
        SettingWindow.ImageCacheSize ->
            Choices(
                Res.string.settings_cache_size,
                Res.string.settings_cache_size_text,
                CACHE_SIZES,
                advanced.imageCacheMegabytes,
                actions,
                { cacheSizeText(it) },
            ) { size ->
                actions.changeAdvanced { it.copy(imageCacheMegabytes = size) }
            }
        SettingWindow.ClearImageCache ->
            ConfirmWindow(
                stringResource(Res.string.settings_clear_cache_title),
                stringResource(
                    Res.string.settings_clear_cache_ask,
                    megabytes(state.imageCacheUsed ?: 0),
                ),
                stringResource(Res.string.settings_clear),
                onConfirm = actions::clearImageCache,
                onCancel = actions::closeWindow,
                width = 680,
            )
    }
}

private fun passthroughTexts(format: Passthrough): Pair<StringResource, StringResource> =
    when (format) {
        Passthrough.DolbyDigital -> Res.string.settings_dd to Res.string.settings_dd_text
        Passthrough.DolbyDigitalPlus -> Res.string.settings_ddp to Res.string.settings_ddp_text
        Passthrough.Dts -> Res.string.settings_dts to Res.string.settings_dts_text
        Passthrough.TrueHd -> Res.string.settings_truehd to Res.string.settings_truehd_text
    }

/** "Auto", "Level 4.1" (SetAdvLevel). */
@Composable
private fun levelText(level: Int?) =
    if (level == null) stringResource(Res.string.settings_auto)
    else stringResource(Res.string.settings_level, "${level / 10}.${level % 10}")

/** "500 MB", "1 GB" (SetAdvCache). */
@Composable
private fun cacheSizeText(megabytes: Int) =
    if (megabytes >= 1000) stringResource(Res.string.settings_one_gigabyte)
    else stringResource(Res.string.settings_megabytes, megabytes)

/** Bytes in whole megabytes. */
private fun megabytes(bytes: Long) = ((bytes + MEGABYTE / 2) / MEGABYTE).toInt()

/** The levels of SetAdvLevel, × 10; HEVC has the same list without 4.2 (HandSettings). */
private val H264_LEVELS = listOf(null, 40, 41, 42, 50, 51, 52, 60, 61, 62)
private val HEVC_LEVELS = H264_LEVELS - 42

/** The choices of SetAdvCache, in megabytes. */
private val CACHE_SIZES = listOf(100, 250, 500, 1000)

/**
 * The "HDR formats" window (SetAdvHdr) and, over it, the choices of one format (SetAdvHdrPick). On
 * a phone or a tablet the choices take the place of the formats, which come back once one is chosen
 * and on Back: one window at a time.
 */
@Composable
internal fun HdrWindows(state: SettingsUiState, actions: SettingsActions) {
    if (LocalTouch.current) {
        val close = if (state.hdrPick != null) actions::closeHdrPick else actions::closeHdr
        WindowHost(state.hdrWindow, close) {
            val format = state.hdrPick
            if (format == null) HdrFormats(state, actions)
            else key(format) { HdrChoices(format, state, actions, HDR_WIDTH) }
        }
    } else {
        WindowHost(state.hdrWindow, actions::closeHdr) { HdrFormats(state, actions) }
        WindowHost(state.hdrPick, actions::closeHdrPick) { HdrChoices(it, state, actions, 560) }
    }
}

/**
 * The formats of "HDR formats" (SetAdvHdr). Focus starts on HDR10, and comes back to the format's
 * line when its choices close.
 */
@Composable
private fun HdrFormats(state: SettingsUiState, actions: SettingsActions) {
    val lines = remember { HdrSetting.entries.associateWith { FocusRequester() } }
    var last by remember { mutableStateOf(HdrSetting.Hdr10) }
    Window(HDR_WIDTH, covered = state.hdrPick != null) {
        BasicText(
            stringResource(Res.string.settings_hdr),
            Modifier.padding(horizontal = 20.bp),
            style = Type.WindowTitle,
        )
        BasicText(
            stringResource(deviceText(Res.string.settings_hdr_window_text)),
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
            withFrameNanos {}
            lines.getValue(last).requestFocus()
        }
    }
}

/** The choices of [format] (SetAdvHdrPick), in a window of [width] px. */
@Composable
private fun HdrChoices(
    format: HdrSetting,
    state: SettingsUiState,
    actions: SettingsActions,
    width: Int,
) {
    val current = state.hdr[format] ?: HdrChoice.Auto
    ChoiceWindow(
        hdrName(format),
        stringResource(deviceText(Res.string.settings_hdr_choice_text)),
        HdrChoice.entries.map { choiceText(it) },
        current.ordinal,
        { actions.chooseHdr(format, HdrChoice.entries[it]) },
        width = width,
    )
}

/** Width of the "HDR formats" window. */
private const val HDR_WIDTH = 680

@Composable
private fun hdrName(format: HdrSetting): String =
    when (format) {
        HdrSetting.Hdr10 -> "HDR10"
        HdrSetting.Hdr10Plus -> "HDR10+"
        HdrSetting.DolbyVision5 -> stringResource(Res.string.settings_hdr_dolby_vision, 5)
        HdrSetting.DolbyVision7 -> stringResource(Res.string.settings_hdr_dolby_vision, 7)
        HdrSetting.DolbyVision8 -> stringResource(Res.string.settings_hdr_dolby_vision, 8)
    }

@Composable
internal fun choiceText(choice: HdrChoice): String =
    stringResource(
        when (choice) {
            HdrChoice.Auto -> Res.string.settings_auto
            HdrChoice.On -> Res.string.settings_on
            HdrChoice.Off -> Res.string.settings_off
        },
    )
