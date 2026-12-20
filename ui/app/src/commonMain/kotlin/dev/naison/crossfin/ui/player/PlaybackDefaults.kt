package dev.naison.crossfin.ui.player

import dev.naison.crossfin.core.SegmentKind
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The playback settings, at the value drawn on their Settings board: "the value drawn on the Settings
 * boards is the default" (HandSettings).
 */
internal object PlaybackDefaults {
    /** "Jump length" (SetJump): 10 seconds. */
    val JumpLength: Duration = 10.seconds

    /** "Resume a little earlier" (SetResume): Off. */
    val ResumeEarlier: Duration = Duration.ZERO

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
    const val PGS_SUBTITLES = true

    /** "Software decoding" (SetAdvMid): On. H.264 level, HEVC level, HDR formats: Auto, what the decoders report. */
    const val SOFTWARE_DECODING = true

    // Subtitle look (SetSubs): text size Medium, colour White, background None, position Low. Sizes
    // in board px, from the player boards: 40 px text, its line ends 92 px above the bottom of the
    // screen (PlPlaying), 268 px while the controls show (PlControls).
    const val SUBTITLE_TEXT_SIZE = 40
    const val SUBTITLE_BOTTOM = 92
    const val SUBTITLE_BOTTOM_RAISED = 268

    /** With the chapters row (PlayerChapters): the line ends 578 px above the bottom. */
    const val SUBTITLE_BOTTOM_CHAPTERS = 578

    /** "Play the next episode by itself" (SetPlayEnd): On. */
    const val PLAY_NEXT_BY_ITSELF = true

    /** "“Up next” card" (SetPlayEnd): 10 seconds. */
    val UpNextTime: Duration = 10.seconds

    /** "Ask if you’re still watching" (SetStill): after 3 episodes. */
    const val STILL_WATCHING_AFTER = 3

    /** "Intro", "Recap", "Preview", "Credits", "Ads" (SetPlaySeg, HandSettings): all on "Show a Skip button". */
    val SegmentActions: Map<SegmentKind, SegmentAction> = SegmentKind.entries.associateWith { SegmentAction.ShowSkipButton }

    /** "Skip button" (SetSkipTime): 10 seconds, owner's rule (the board says 8). */
    val SkipButtonTime: Duration = 10.seconds

    /** "Keep my choice for the next episode" of Subtitles (SetSubs) and of Audio (SetAudio): On. */
    const val KEEP_AUDIO_CHOICE = true
    const val KEEP_SUBTITLE_CHOICE = true

    /** "Clock" (SetClock, HandNew): While browsing, so not in the player. During playback or Always would show it (PlClock). */
    const val CLOCK_IN_PLAYER = false
}

/** Choices of the segment settings (SetPlaySeg). */
enum class SegmentAction { ShowSkipButton, SkipByItself, DoNothing }
