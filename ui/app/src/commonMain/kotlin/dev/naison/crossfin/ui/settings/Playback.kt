package dev.naison.crossfin.ui.settings

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.SegmentAction
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.player.QUALITIES
import dev.naison.crossfin.ui.player.units
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings_ads
import dev.naison.crossfin.ui.resources.settings_ads_text
import dev.naison.crossfin.ui.resources.settings_after_episodes
import dev.naison.crossfin.ui.resources.settings_auto
import dev.naison.crossfin.ui.resources.settings_credits
import dev.naison.crossfin.ui.resources.settings_credits_text
import dev.naison.crossfin.ui.resources.settings_do_nothing
import dev.naison.crossfin.ui.resources.settings_fit
import dev.naison.crossfin.ui.resources.settings_fit_crop
import dev.naison.crossfin.ui.resources.settings_fit_fit
import dev.naison.crossfin.ui.resources.settings_fit_stretch
import dev.naison.crossfin.ui.resources.settings_fit_text
import dev.naison.crossfin.ui.resources.settings_fit_window_text
import dev.naison.crossfin.ui.resources.settings_intro
import dev.naison.crossfin.ui.resources.settings_intro_text
import dev.naison.crossfin.ui.resources.settings_jump
import dev.naison.crossfin.ui.resources.settings_jump_text
import dev.naison.crossfin.ui.resources.settings_never
import dev.naison.crossfin.ui.resources.settings_next_episode
import dev.naison.crossfin.ui.resources.settings_play_next
import dev.naison.crossfin.ui.resources.settings_play_next_text
import dev.naison.crossfin.ui.resources.settings_playback
import dev.naison.crossfin.ui.resources.settings_preview
import dev.naison.crossfin.ui.resources.settings_preview_text
import dev.naison.crossfin.ui.resources.settings_quality
import dev.naison.crossfin.ui.resources.settings_quality_text
import dev.naison.crossfin.ui.resources.settings_recap
import dev.naison.crossfin.ui.resources.settings_recap_text
import dev.naison.crossfin.ui.resources.settings_resume
import dev.naison.crossfin.ui.resources.settings_resume_text
import dev.naison.crossfin.ui.resources.settings_segments
import dev.naison.crossfin.ui.resources.settings_show_skip
import dev.naison.crossfin.ui.resources.settings_skip_button
import dev.naison.crossfin.ui.resources.settings_skip_button_text
import dev.naison.crossfin.ui.resources.settings_skip_itself
import dev.naison.crossfin.ui.resources.settings_skip_until
import dev.naison.crossfin.ui.resources.settings_still_watching
import dev.naison.crossfin.ui.resources.settings_still_watching_text
import dev.naison.crossfin.ui.resources.settings_video
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Settings › Playback (boards SetLay2, SetPlayEnd, SetSwitch). */
@Composable
internal fun Playback(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_playback)) {
        val playback = state.playback
        SettingsSection(stringResource(Res.string.settings_next_episode)) {
            Switch(
                Res.string.settings_play_next,
                Res.string.settings_play_next_text,
                playback.playNextByItself,
                "play-next",
                focus,
            ) {
                actions.changePlayback { it.copy(playNextByItself = !it.playNextByItself) }
            }
            ChoiceRow(
                Res.string.settings_still_watching,
                Res.string.settings_still_watching_text,
                stillWatchingText(playback.stillWatchingAfter),
                SettingWindow.StillWatching,
                "still-watching",
                state.window,
                actions,
                focus,
                divider = false,
            )
        }
        SettingsSection(stringResource(Res.string.settings_segments)) {
            SegmentKind.entries.forEach { kind ->
                val (name, description) = segmentTexts(kind)
                val action = playback.segments[kind] ?: SegmentAction.ShowSkipButton
                ChoiceRow(
                    name,
                    description,
                    stringResource(segmentActionName(action)),
                    SettingWindow.Segment(kind),
                    "segment-${kind.name}",
                    state.window,
                    actions,
                    focus,
                )
            }
            ChoiceRow(
                Res.string.settings_skip_button,
                Res.string.settings_skip_button_text,
                skipTimeText(playback.skipButtonTime),
                SettingWindow.SkipButtonTime,
                "skip-button",
                state.window,
                actions,
                focus,
                divider = false,
            )
        }
        SettingsSection(stringResource(Res.string.settings_video)) {
            ChoiceRow(
                Res.string.settings_quality,
                Res.string.settings_quality_text,
                qualityText(playback.maxBitrate),
                SettingWindow.VideoQuality,
                "quality",
                state.window,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_fit,
                Res.string.settings_fit_text,
                stringResource(fitName(playback.pictureFit)),
                SettingWindow.PictureFit,
                "fit",
                state.window,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_jump,
                Res.string.settings_jump_text,
                durationText(playback.jumpLength),
                SettingWindow.JumpLength,
                "jump",
                state.window,
                actions,
                focus,
            )
            ChoiceRow(
                Res.string.settings_resume,
                Res.string.settings_resume_text,
                durationText(playback.resumeEarlier),
                SettingWindow.ResumeEarlier,
                "resume",
                state.window,
                actions,
                focus,
                divider = false,
            )
        }
    }

/**
 * The choices windows of Settings › Playback (boards SetStill, SetPlaySeg, SetSkipTime, SetQuality,
 * SetFit, SetJump, SetResume).
 */
@Composable
internal fun PlaybackWindow(
    window: SettingWindow.Playback,
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val playback = state.playback
    when (window) {
        SettingWindow.StillWatching ->
            Choices(
                Res.string.settings_still_watching,
                Res.string.settings_still_watching_text,
                STILL_WATCHING,
                playback.stillWatchingAfter,
                actions,
                { stillWatchingText(it) },
            ) { after ->
                actions.changePlayback { it.copy(stillWatchingAfter = after) }
            }
        is SettingWindow.Segment -> {
            val (name, description) = segmentTexts(window.kind)
            Choices(
                name,
                description,
                SegmentAction.entries,
                playback.segments[window.kind] ?: SegmentAction.ShowSkipButton,
                actions,
                { stringResource(segmentActionName(it)) },
            ) { action ->
                actions.changePlayback { it.copy(segments = it.segments + (window.kind to action)) }
            }
        }
        SettingWindow.SkipButtonTime ->
            Choices(
                Res.string.settings_skip_button,
                Res.string.settings_skip_button_text,
                SKIP_BUTTON,
                playback.skipButtonTime,
                actions,
                { skipTimeText(it) },
            ) { time ->
                actions.changePlayback { it.copy(skipButtonTime = time) }
            }
        SettingWindow.VideoQuality ->
            Choices(
                Res.string.settings_quality,
                Res.string.settings_quality_text,
                QUALITY,
                playback.maxBitrate,
                actions,
                { qualityText(it) },
            ) { bitrate ->
                actions.changePlayback { it.copy(maxBitrate = bitrate) }
            }
        SettingWindow.PictureFit ->
            Choices(
                Res.string.settings_fit,
                Res.string.settings_fit_window_text,
                PictureFit.entries,
                playback.pictureFit,
                actions,
                { stringResource(fitName(it)) },
            ) { fit ->
                actions.changePlayback { it.copy(pictureFit = fit) }
            }
        SettingWindow.JumpLength ->
            Choices(
                Res.string.settings_jump,
                Res.string.settings_jump_text,
                JUMP,
                playback.jumpLength,
                actions,
                { durationText(it) },
            ) { length ->
                actions.changePlayback { it.copy(jumpLength = length) }
            }
        SettingWindow.ResumeEarlier ->
            Choices(
                Res.string.settings_resume,
                Res.string.settings_resume_text,
                RESUME,
                playback.resumeEarlier,
                actions,
                { durationText(it) },
            ) { earlier ->
                actions.changePlayback { it.copy(resumeEarlier = earlier) }
            }
    }
}

private fun segmentTexts(kind: SegmentKind): Pair<StringResource, StringResource> =
    when (kind) {
        SegmentKind.Intro -> Res.string.settings_intro to Res.string.settings_intro_text
        SegmentKind.Recap -> Res.string.settings_recap to Res.string.settings_recap_text
        SegmentKind.Preview -> Res.string.settings_preview to Res.string.settings_preview_text
        SegmentKind.Credits -> Res.string.settings_credits to Res.string.settings_credits_text
        SegmentKind.Ad -> Res.string.settings_ads to Res.string.settings_ads_text
    }

private fun segmentActionName(action: SegmentAction): StringResource =
    when (action) {
        SegmentAction.ShowSkipButton -> Res.string.settings_show_skip
        SegmentAction.SkipByItself -> Res.string.settings_skip_itself
        SegmentAction.DoNothing -> Res.string.settings_do_nothing
    }

private fun fitName(fit: PictureFit): StringResource =
    when (fit) {
        PictureFit.Fit -> Res.string.settings_fit_fit
        PictureFit.AutoCrop -> Res.string.settings_fit_crop
        PictureFit.Stretch -> Res.string.settings_fit_stretch
    }

@Composable
private fun skipTimeText(time: Duration?) =
    if (time == null) stringResource(Res.string.settings_skip_until) else durationText(time)

@Composable
private fun stillWatchingText(after: Int?) =
    if (after == null) stringResource(Res.string.settings_never)
    else pluralStringResource(Res.plurals.settings_after_episodes, after, after)

/** "Auto", "120 Mbps", "720 kbps" (SetQuality). */
@Composable
private fun qualityText(bitrate: Int?) =
    if (bitrate == null) stringResource(Res.string.settings_auto) else units().bitrate(bitrate)

/**
 * The choices of the boards SetStill, SetQuality (the player's Quality list without its 420 kbps),
 * SetJump, SetResume; the Skip button's are the "Up next" card's of SetPick2 (owner's rule: one
 * setting for both).
 */
private val STILL_WATCHING = listOf(2, 3, 5, 8, null)
private val SKIP_BUTTON = listOf(5.seconds, 10.seconds, 15.seconds, 20.seconds, 30.seconds, null)
private val QUALITY = listOf(null) + QUALITIES.filter { it >= 720_000 }
private val JUMP = listOf(5, 10, 15, 20, 25, 30).map { it.seconds }
private val RESUME =
    listOf(0, 3, 5, 7, 10, 20, 30).map { it.seconds } + listOf(1, 2, 5).map { it.minutes }
