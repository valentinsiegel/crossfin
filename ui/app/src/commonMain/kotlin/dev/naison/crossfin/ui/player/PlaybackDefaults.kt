package dev.naison.crossfin.ui.player

import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.ClockSetting
import dev.naison.crossfin.core.LanguageSettings
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.SegmentAction
import dev.naison.crossfin.core.SegmentKind
import kotlin.time.Duration

/**
 * The playback settings, at the value drawn on their Settings board: "the value drawn on the Settings
 * boards is the default" (HandSettings). The settings ones are the defaults of the settings model of core.
 */
internal object PlaybackDefaults {
    private val playback = PlaybackSettings()

    /** "Jump length" (SetJump): 10 seconds. */
    val JumpLength: Duration = playback.jumpLength

    /** "Resume a little earlier" (SetResume): Off. */
    val ResumeEarlier: Duration = playback.resumeEarlier

    /**
     * "Video quality" (SetQuality): Auto. The boards do not say what Auto allows: the highest value of
     * the board's list, 120 Mbps, in bits per second.
     */
    const val MAX_BITRATE = 120_000_000

    /** "Sound output" (SetAudioOut): Passthrough, not Stereo, so up to 8 channels as jellyfin-androidtv. */
    const val MAX_AUDIO_CHANNELS = 8

    /**
     * "PGS subtitles" (SetAdv): On, read by the player. "ASS subtitles": Off, so ASS is not in the
     * player's formats and the server draws it into the video (it cannot convert ASS to text).
     * "Burn subtitles into the video": Off, as the data layer asks.
     */
    val PGS_SUBTITLES = AdvancedSettings().pgsSubtitles

    /** "Software decoding" (SetAdvMid): On. H.264 level, HEVC level, HDR formats: Auto, what the decoders report. */
    val SOFTWARE_DECODING = AdvancedSettings().softwareDecoding

    // Subtitle look (SetSubs): text size Medium, colour White, background None, position Low. Sizes
    // in board px, from the player boards: 40 px text, its line ends 92 px above the bottom of the
    // screen (PlPlaying), 268 px while the controls show (PlControls).
    const val SUBTITLE_TEXT_SIZE = 40
    const val SUBTITLE_BOTTOM = 92
    const val SUBTITLE_BOTTOM_RAISED = 268

    /** With the chapters row (PlayerChapters): the line ends 578 px above the bottom. */
    const val SUBTITLE_BOTTOM_CHAPTERS = 578

    /** "Play the next episode by itself" (SetPlayEnd): On. */
    val PLAY_NEXT_BY_ITSELF = playback.playNextByItself

    /** "“Up next” card" (SetPlayEnd): 10 seconds. */
    val UpNextTime: Duration = playback.upNextTime!!

    /** "Ask if you’re still watching" (SetStill): after 3 episodes. */
    val STILL_WATCHING_AFTER = playback.stillWatchingAfter!!

    /** "Intro", "Recap", "Preview", "Credits", "Ads" (SetPlaySeg, HandSettings): all on "Show a Skip button". */
    val SegmentActions: Map<SegmentKind, SegmentAction> = playback.segments

    /** "Skip button" (SetSkipTime): 10 seconds, owner's rule (the board says 8). */
    val SkipButtonTime: Duration = playback.skipButtonTime!!

    /** "Keep my choice for the next episode" of Subtitles (SetSubs) and of Audio (SetAudio): On. */
    val KEEP_AUDIO_CHOICE = LanguageSettings().keepAudio
    val KEEP_SUBTITLE_CHOICE = LanguageSettings().keepSubtitles

    /** "Clock" (SetClock, HandNew): While browsing, so not in the player. During playback or Always would show it (PlClock). */
    val CLOCK_IN_PLAYER = DisplaySettings().clock.let { it == ClockSetting.DuringPlayback || it == ClockSetting.Always }
}
